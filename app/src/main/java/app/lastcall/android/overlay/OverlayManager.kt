package app.lastcall.android.overlay

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.lastcall.android.LocaleHelper
import app.lastcall.android.Prefs
import app.lastcall.android.R
import app.lastcall.android.countdown.CountdownUi
import app.lastcall.android.countdown.Phase
import kotlin.math.abs
import kotlin.math.roundToInt

private const val RED = 0xFFE5484D.toInt()
private const val GREEN = 0xFF2E7D32.toInt()

/**
 * Draws the countdown bar at the bottom of the screen (on top of every app) and the
 * small round bubble it turns into when minimized.
 */
class OverlayManager(private val service: Context, private val prefs: Prefs) {

    private val windowContext: Context = createWindowContext(service)
    private val wm: WindowManager = windowContext.getSystemService(WindowManager::class.java)

    private var strip: Strip? = null
    private var bubble: Bubble? = null
    private var minimized = false
    private var lastUi: CountdownUi = CountdownUi()
    private var blinkAnimator: ObjectAnimator? = null
    private var blinkTarget: View? = null
    private var isFullscreen = false

    private fun dp(v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, service.resources.displayMetrics).roundToInt()

    private fun canDraw(): Boolean = android.provider.Settings.canDrawOverlays(service)

    // ------------------------------------------------------------------ public

    fun show() {
        if (!canDraw()) return
        minimized = false
        removeBubble()
        if (strip == null) addStrip(animate = true)
    }

    fun update(ui: CountdownUi) {
        lastUi = ui
        if (ui.phase == Phase.IDLE) return
        if (ui.phase == Phase.CHARGING_OK && minimized) {
            // Expand to show the confirmation.
            minimized = false
            removeBubble()
            addStrip(animate = false)
        }
        strip?.render(ui)
        bubble?.render(ui)
        applyBlink(ui.blinking && ui.phase != Phase.CHARGING_OK)
    }

    /** Slides the bar out, then removes it. */
    fun hide() {
        stopBlink()
        removeBubble()
        val s = strip ?: return
        strip = null
        s.card.animate()
            .translationY(dp(140f).toFloat())
            .setDuration(220)
            .withEndAction { safeRemove(s.root) }
            .start()
    }

    fun hideNow() {
        stopBlink()
        removeBubble()
        strip?.let { safeRemove(it.root) }
        strip = null
    }

    // ------------------------------------------------------------------ strip

    private fun baseParams(width: Int, height: Int) = WindowManager.LayoutParams(
        width,
        height,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    )

    private fun addStrip(animate: Boolean) {
        if (!canDraw()) return
        val ctx = LocaleHelper.wrap(service)
        val s = Strip(ctx)
        val params = baseParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM
        }
        s.params = params
        s.minimizeButton.setOnClickListener { minimize() }
        watchFullscreen(s.root) { applyFullscreenVisibility() }
        try {
            wm.addView(s.root, params)
        } catch (_: Exception) {
            return
        }
        strip = s
        s.render(lastUi)
        if (animate) {
            s.card.translationY = dp(140f).toFloat()
            s.card.animate().translationY(0f).setDuration(260).start()
        }
        applyBlink(lastUi.blinking && lastUi.phase != Phase.CHARGING_OK)
        applyFullscreenVisibility()
    }

    private fun minimize() {
        if (lastUi.phase == Phase.CHARGING_OK) return
        minimized = true
        stopBlink()
        strip?.let { safeRemove(it.root) }
        strip = null
        addBubble()
    }

    private fun expand() {
        minimized = false
        stopBlink()
        removeBubble()
        addStrip(animate = true)
    }

    // ------------------------------------------------------------------ bubble

    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble() {
        if (!canDraw()) return
        val b = Bubble(service)
        val params = baseParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = if (prefs.bubbleX >= 0) prefs.bubbleX else dp(16f)
            y = if (prefs.bubbleY >= 0) prefs.bubbleY else dp(120f)
        }
        b.params = params

        val slop = ViewConfiguration.get(service).scaledTouchSlop
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        b.root.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = e.rawX; downRawY = e.rawY
                    startX = params.x; startY = params.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downRawX
                    val dy = e.rawY - downRawY
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) dragging = true
                    if (dragging) {
                        // Gravity is bottom|end, so x grows to the left and y grows upwards.
                        params.x = (startX - dx).roundToInt().coerceAtLeast(0)
                        params.y = (startY - dy).roundToInt().coerceAtLeast(0)
                        try { wm.updateViewLayout(b.root, params) } catch (_: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        prefs.bubbleX = params.x
                        prefs.bubbleY = params.y
                    } else {
                        expand()
                    }
                    true
                }
                else -> false
            }
        }
        watchFullscreen(b.root) { applyFullscreenVisibility() }
        try {
            wm.addView(b.root, params)
        } catch (_: Exception) {
            return
        }
        bubble = b
        b.render(lastUi)
        applyBlink(lastUi.blinking)
        applyFullscreenVisibility()
    }

    private fun removeBubble() {
        bubble?.let { safeRemove(it.root) }
        bubble = null
    }

    // ------------------------------------------------------------------ helpers

    private fun safeRemove(v: View) {
        try {
            if (v.isAttachedToWindow) wm.removeViewImmediate(v)
        } catch (_: Exception) {
        }
    }

    private fun applyBlink(on: Boolean) {
        val target: View? = strip?.card ?: bubble?.root
        if (!on || target == null) {
            stopBlink()
            return
        }
        if (blinkAnimator != null && blinkTarget === target) return
        stopBlink()
        blinkTarget = target
        blinkAnimator = ObjectAnimator.ofFloat(target, View.ALPHA, 1f, 0.35f).apply {
            duration = 500
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun stopBlink() {
        blinkAnimator?.cancel()
        blinkAnimator = null
        blinkTarget?.alpha = 1f
        blinkTarget = null
    }

    /** Detects full-screen apps (status bar hidden) on Android 11+. */
    private fun watchFullscreen(root: View, onChange: () -> Unit) {
        if (Build.VERSION.SDK_INT < 30) return
        root.setOnApplyWindowInsetsListener { v, insets ->
            val fs = !insets.isVisible(WindowInsets.Type.statusBars())
            if (fs != isFullscreen) {
                isFullscreen = fs
                v.post { onChange() }
            }
            insets
        }
    }

    /** When the user turned off "show over full-screen apps", hide (and let touches through). */
    private fun applyFullscreenVisibility() {
        val hidden = isFullscreen && !prefs.showInFullscreen
        strip?.let { setHidden(it.root, it.params, it.card, hidden) }
        bubble?.let { setHidden(it.root, it.params, it.root, hidden) }
    }

    private fun setHidden(root: View, params: WindowManager.LayoutParams?, content: View, hidden: Boolean) {
        content.visibility = if (hidden) View.INVISIBLE else View.VISIBLE
        val p = params ?: return
        val flag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val newFlags = if (hidden) p.flags or flag else p.flags and flag.inv()
        if (newFlags != p.flags) {
            p.flags = newFlags
            try { wm.updateViewLayout(root, p) } catch (_: Exception) {}
        }
    }

    // ------------------------------------------------------------------ views

    private inner class Strip(ctx: Context) {
        val root = FrameLayout(ctx)
        val card = LinearLayout(ctx)
        val icon = ImageView(ctx)
        val number = TextView(ctx)
        val label = TextView(ctx)
        val minimizeButton = ImageButton(ctx)
        val progress = ProgressLine(ctx)
        var params: WindowManager.LayoutParams? = null

        private val redBg = roundedBg(RED)
        private val greenBg = roundedBg(GREEN)

        init {
            root.setPadding(dp(12f), dp(4f), dp(12f), dp(12f))
            root.clipChildren = false
            root.clipToPadding = false

            card.orientation = LinearLayout.VERTICAL
            card.background = redBg
            card.elevation = dp(6f).toFloat()

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16f), dp(10f), dp(6f), dp(6f))
            }

            icon.setImageResource(R.drawable.ic_stat_lastcall)
            row.addView(icon, LinearLayout.LayoutParams(dp(26f), dp(26f)))

            number.setTextColor(Color.WHITE)
            number.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            number.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            number.fontFeatureSettings = "tnum"
            number.includeFontPadding = false
            row.addView(number, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(12f) })

            label.setTextColor(Color.WHITE)
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            label.maxLines = 2
            row.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(12f)
            })

            minimizeButton.setImageResource(R.drawable.ic_minimize)
            minimizeButton.background = null
            minimizeButton.contentDescription = ctx.getString(R.string.minimize)
            minimizeButton.setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
            row.addView(minimizeButton, LinearLayout.LayoutParams(dp(44f), dp(44f)))

            card.addView(row, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            card.addView(progress, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(4f)
            ).apply {
                marginStart = dp(16f); marginEnd = dp(16f); bottomMargin = dp(12f); topMargin = dp(2f)
            })

            root.addView(card, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
            ))
        }

        private fun roundedBg(color: Int) = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16f).toFloat()
            setColor(color)
        }

        fun render(ui: CountdownUi) {
            val ctx = label.context
            when (ui.phase) {
                Phase.COUNTING -> {
                    card.background = redBg
                    number.visibility = View.VISIBLE
                    number.text = ui.secondsLeft.toString()
                    label.text = ctx.getString(R.string.strip_label)
                    progress.visibility = View.VISIBLE
                    progress.fraction = ui.progress
                    minimizeButton.visibility = View.VISIBLE
                }
                Phase.MAY_DIE_NOW -> {
                    card.background = redBg
                    number.visibility = View.GONE
                    label.text = ctx.getString(R.string.may_die_now)
                    progress.visibility = View.VISIBLE
                    progress.fraction = 0f
                    minimizeButton.visibility = View.VISIBLE
                }
                Phase.CHARGING_OK -> {
                    card.background = greenBg
                    number.visibility = View.GONE
                    label.text = ctx.getString(R.string.charging_ok)
                    progress.visibility = View.GONE
                    minimizeButton.visibility = View.INVISIBLE
                }
                Phase.IDLE -> Unit
            }
        }
    }

    private inner class Bubble(ctx: Context) {
        val root = TextView(ctx)
        var params: WindowManager.LayoutParams? = null

        init {
            val size = dp(56f)
            root.width = size
            root.height = size
            root.minWidth = size
            root.minHeight = size
            root.gravity = Gravity.CENTER
            root.setTextColor(Color.WHITE)
            root.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            root.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            root.fontFeatureSettings = "tnum"
            root.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(RED)
            }
            root.elevation = dp(6f).toFloat()
        }

        fun render(ui: CountdownUi) {
            root.text = when (ui.phase) {
                Phase.COUNTING -> ui.secondsLeft.toString()
                Phase.MAY_DIE_NOW -> "!"
                else -> root.text
            }
        }
    }

    /** Thin white bar that shrinks as time runs out. */
    private class ProgressLine(ctx: Context) : View(ctx) {
        private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55FFFFFF }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val rect = RectF()

        var fraction: Float = 1f
            set(value) {
                field = value.coerceIn(0f, 1f)
                invalidate()
            }

        override fun onDraw(canvas: Canvas) {
            val r = height / 2f
            rect.set(0f, 0f, width.toFloat(), height.toFloat())
            canvas.drawRoundRect(rect, r, r, track)
            if (fraction > 0f) {
                rect.set(0f, 0f, width * fraction, height.toFloat())
                canvas.drawRoundRect(rect, r, r, fill)
            }
        }
    }

    companion object {
        private fun createWindowContext(base: Context): Context {
            if (Build.VERSION.SDK_INT < 30) return base
            return try {
                val dm = base.getSystemService(DisplayManager::class.java)
                val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
                base.createDisplayContext(display)
                    .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            } catch (_: Exception) {
                base
            }
        }
    }
}
