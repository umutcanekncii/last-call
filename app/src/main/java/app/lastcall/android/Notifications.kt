package app.lastcall.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.lastcall.android.lockscreen.LockScreenActivity
import app.lastcall.android.ui.MainActivity

object Notifications {
    const val CH_SERVICE = "service"
    const val CH_COUNTDOWN = "countdown"
    const val CH_ALERT = "countdown_alert"

    const val ID_SERVICE = 1
    const val ID_COUNTDOWN = 2

    /** [ctx] should already be localized (LocaleHelper.wrap) so channel names use the app language. */
    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return

        val service = NotificationChannel(
            CH_SERVICE, ctx.getString(R.string.channel_service), NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }

        val countdown = NotificationChannel(
            CH_COUNTDOWN, ctx.getString(R.string.channel_countdown), NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }

        // High importance is needed to wake the screen. No sound: we only vibrate ourselves.
        val alert = NotificationChannel(
            CH_ALERT, ctx.getString(R.string.channel_alert), NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannels(listOf(service, countdown, alert))
    }

    private fun openAppIntent(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    fun service(ctx: Context): Notification =
        NotificationCompat.Builder(ctx, CH_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_lastcall)
            .setContentTitle(ctx.getString(R.string.service_notification_title))
            .setContentText(ctx.getString(R.string.service_notification_text))
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent(ctx))
            .build()

    /**
     * Countdown notification. Uses the system chronometer, so it counts down by itself
     * without being updated every second.
     * @param alert use the high-importance channel (needed to wake the screen / heads-up)
     * @param fullScreen attach the full-screen intent that opens the lock-screen countdown
     */
    fun countdown(ctx: Context, endWallClockMs: Long, alert: Boolean, fullScreen: Boolean): Notification {
        val builder = NotificationCompat.Builder(ctx, if (alert) CH_ALERT else CH_COUNTDOWN)
            .setSmallIcon(R.drawable.ic_stat_lastcall)
            .setColor(0xFFE5484D.toInt())
            .setContentTitle(ctx.getString(R.string.countdown_notification_title))
            .setContentText(ctx.getString(R.string.strip_label))
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setWhen(endWallClockMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(if (alert) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_LOW)
            .setContentIntent(lockScreenIntent(ctx))

        if (fullScreen) {
            builder.setFullScreenIntent(lockScreenIntent(ctx), true)
        }
        return builder.build()
    }

    private fun lockScreenIntent(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx, 1,
            Intent(ctx, LockScreenActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}
