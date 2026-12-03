package app.lastcall.android.service

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.lastcall.android.LocaleHelper
import app.lastcall.android.Notifications
import app.lastcall.android.PermissionChecks
import app.lastcall.android.Prefs
import app.lastcall.android.battery.DrainEstimator
import app.lastcall.android.countdown.CountdownState
import app.lastcall.android.countdown.CountdownUi
import app.lastcall.android.countdown.Phase
import app.lastcall.android.countdown.QuietHours
import app.lastcall.android.overlay.OverlayManager
import kotlin.math.ceil

/**
 * Runs all the time in the background (with a quiet notification, as Android requires),
 * listens to battery updates and drives the countdown.
 */
class BatteryMonitorService : Service() {

    companion object {
        const val ACTION_START_TEST = "app.lastcall.android.action.START_TEST"
        const val ACTION_STOP_TEST = "app.lastcall.android.action.STOP_TEST"
        const val ACTION_SETTINGS_CHANGED = "app.lastcall.android.action.SETTINGS_CHANGED"

        private const val TICK_MS = 250L
        private const val CHECK_MS = 10_000L
        private const val SMART_MAX_LEVEL = 5
        private const val CHARGING_OK_MS = 2_000L
        private const val TEST_MAY_DIE_MS = 4_000L

        fun start(ctx: Context, action: String? = null) {
            val intent = Intent(ctx, BatteryMonitorService::class.java)
            if (action != null) intent.action = action
            ContextCompat.startForegroundService(ctx, intent)
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, BatteryMonitorService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: Prefs
    private lateinit var overlay: OverlayManager
    private val estimator = DrainEstimator()

    private var level = 100
    private var charging = true
    private var screenOn = true

    private var phase = Phase.IDLE
    private var isTest = false
    private var countdownEndAt = 0L   // elapsedRealtime when the counter reaches 0
    private var lastVibrateAt = 0L
    private var lastPublished: CountdownUi? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onBattery(intent)
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> screenOn = true
                Intent.ACTION_SCREEN_OFF -> screenOn = false
            }
        }
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            tick()
            if (phase == Phase.COUNTING || phase == Phase.MAY_DIE_NOW) {
                handler.postDelayed(this, TICK_MS)
            }
        }
    }

    private val checkRunnable = object : Runnable {
        override fun run() {
            evaluate()
            if (phase == Phase.IDLE && !charging && level <= SMART_MAX_LEVEL) {
                handler.postDelayed(this, CHECK_MS)
            }
        }
    }

    // ---------------------------------------------------------------- lifecycle

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        overlay = OverlayManager(this, prefs)
        goForeground()

        screenOn = getSystemService(PowerManager::class.java)?.isInteractive ?: true

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(this, screenReceiver, screenFilter, ContextCompat.RECEIVER_NOT_EXPORTED)

        val sticky = ContextCompat.registerReceiver(
            this, batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        if (sticky != null) onBattery(sticky)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        when (intent?.action) {
            ACTION_START_TEST -> startCountdown(test = true)
            ACTION_STOP_TEST -> if (isTest) endCountdown(showCharging = false)
            ACTION_SETTINGS_CHANGED -> {
                Notifications.createChannels(LocaleHelper.wrap(this))
                goForeground()
                evaluate()
            }
        }
        stopIfNotNeeded()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(batteryReceiver) } catch (_: Exception) {}
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
        overlay.hideNow()
        cancelCountdownNotification()
        if (phase != Phase.IDLE) publish(CountdownUi())
        super.onDestroy()
    }

    private fun goForeground() {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(
            this, Notifications.ID_SERVICE, Notifications.service(LocaleHelper.wrap(this)), type
        )
    }

    private fun stopIfNotNeeded() {
        if (!prefs.enabled && phase == Phase.IDLE) stopSelf()
    }

    // ---------------------------------------------------------------- battery

    private fun onBattery(intent: Intent) {
        val raw = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (raw < 0 || scale <= 0) return
        level = raw * 100 / scale
        charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        estimator.onSample(SystemClock.elapsedRealtime(), level, discharging = !charging)
        evaluate()
    }

    /** Decides whether the countdown should start or stop. */
    private fun evaluate() {
        if (isTest) return

        if (charging) {
            handler.removeCallbacks(checkRunnable)
            if (phase == Phase.COUNTING || phase == Phase.MAY_DIE_NOW) endCountdown(showCharging = true)
            return
        }

        if (!prefs.enabled || phase != Phase.IDLE) return

        val hardTrigger = level <= prefs.triggerLevel
        val smartTrigger = prefs.smartEstimate && level <= SMART_MAX_LEVEL &&
            (estimator.secondsLeft(SystemClock.elapsedRealtime())?.let { it <= CountdownUi.COUNTDOWN_SECONDS } == true)

        if (hardTrigger || smartTrigger) {
            handler.removeCallbacks(checkRunnable)
            startCountdown(test = false)
        } else if (level <= SMART_MAX_LEVEL) {
            // Battery updates can be slow; re-check the estimate every few seconds.
            handler.removeCallbacks(checkRunnable)
            handler.postDelayed(checkRunnable, CHECK_MS)
        }
    }

    // ---------------------------------------------------------------- countdown

    private fun startCountdown(test: Boolean) {
        handler.removeCallbacks(tickRunnable)
        handler.removeCallbacks(finishChargingRunnable)
        handler.removeCallbacks(finishTestRunnable)

        isTest = test
        phase = Phase.COUNTING
        countdownEndAt = SystemClock.elapsedRealtime() + CountdownUi.COUNTDOWN_SECONDS * 1000L
        lastVibrateAt = 0L
        lastPublished = null

        val quiet = isQuietNow()
        overlay.show()
        postCountdownNotification(wakeScreen = !screenOn && !quiet)
        tick()
        handler.postDelayed(tickRunnable, TICK_MS)
    }

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        val secondsLeft = ceil((countdownEndAt - now) / 1000.0).toInt().coerceAtLeast(0)

        if (secondsLeft == 0 && phase == Phase.COUNTING) {
            phase = Phase.MAY_DIE_NOW
            if (isTest) handler.postDelayed(finishTestRunnable, TEST_MAY_DIE_MS)
        }

        publish(CountdownUi(phase = phase, secondsLeft = secondsLeft, isTest = isTest))
        maybeVibrate(now)
    }

    private fun maybeVibrate(now: Long) {
        if (!prefs.vibrationEnabled || isQuietNow()) return
        val intervalMs = (if (screenOn) prefs.vibrateScreenOnSec else prefs.vibrateScreenOffSec) * 1000L
        if (lastVibrateAt == 0L || now - lastVibrateAt >= intervalMs) {
            lastVibrateAt = now
            Vibration.pulse(this, screenOn)
        }
    }

    private val finishTestRunnable = Runnable { endCountdown(showCharging = false) }

    private val finishChargingRunnable = Runnable {
        overlay.hide()
        phase = Phase.IDLE
        publish(CountdownUi())
        evaluate()
        stopIfNotNeeded()
    }

    private fun endCountdown(showCharging: Boolean) {
        handler.removeCallbacks(tickRunnable)
        handler.removeCallbacks(finishTestRunnable)
        cancelCountdownNotification()
        isTest = false

        if (showCharging) {
            phase = Phase.CHARGING_OK
            publish(CountdownUi(phase = Phase.CHARGING_OK, secondsLeft = 0))
            handler.postDelayed(finishChargingRunnable, CHARGING_OK_MS)
        } else {
            overlay.hide()
            phase = Phase.IDLE
            publish(CountdownUi())
            evaluate()
            stopIfNotNeeded()
        }
    }

    private fun publish(ui: CountdownUi) {
        if (ui == lastPublished) return
        lastPublished = ui
        CountdownState.publish(ui)
        overlay.update(ui)
    }

    private fun isQuietNow(): Boolean =
        QuietHours.isQuiet(prefs.quietEnabled, prefs.quietStartMin, prefs.quietEndMin, QuietHours.nowMinutes())

    // ---------------------------------------------------------------- notification

    private fun postCountdownNotification(wakeScreen: Boolean) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val endWall = System.currentTimeMillis() + (countdownEndAt - SystemClock.elapsedRealtime())
        // Without the overlay permission the notification is the only warning, so make it pop up.
        val alert = wakeScreen || !PermissionChecks.overlay(this)
        val fullScreen = wakeScreen && PermissionChecks.fullScreen(this)
        try {
            nm.notify(
                Notifications.ID_COUNTDOWN,
                Notifications.countdown(LocaleHelper.wrap(this), endWall, alert, fullScreen)
            )
        } catch (_: SecurityException) {
        }
    }

    private fun cancelCountdownNotification() {
        getSystemService(NotificationManager::class.java)?.cancel(Notifications.ID_COUNTDOWN)
    }
}
