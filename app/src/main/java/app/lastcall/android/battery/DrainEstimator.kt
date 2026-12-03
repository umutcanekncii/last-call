package app.lastcall.android.battery

/**
 * Estimates how many seconds are left before the phone dies.
 *
 * Android does not tell apps when the phone will shut down, so we measure how long
 * each of the last few percent took to drain and assume the phone dies when it reaches 0%.
 * Recent percents are weighted more, because drain speeds up near empty.
 */
class DrainEstimator(
    /** Only learn from drops at or below this level (low-battery behaviour differs from normal). */
    private val learnBelowLevel: Int = 8,
) {
    private var lastLevel = -1
    private var lastDropAtMs = -1L
    private var secondsPerPercent = -1.0

    fun reset() {
        lastLevel = -1
        lastDropAtMs = -1L
        secondsPerPercent = -1.0
    }

    /** Feed every battery update. [nowMs] must be a monotonic clock (elapsedRealtime). */
    fun onSample(nowMs: Long, level: Int, discharging: Boolean) {
        if (!discharging) {
            reset()
            return
        }
        when {
            lastLevel == -1 -> {
                // First sample: we don't know when this level started.
                lastLevel = level
                lastDropAtMs = -1L
            }
            level < lastLevel -> {
                if (lastDropAtMs > 0 && level <= learnBelowLevel) {
                    val perPercent = (nowMs - lastDropAtMs) / 1000.0 / (lastLevel - level)
                    if (perPercent > 0) {
                        secondsPerPercent = if (secondsPerPercent < 0) perPercent
                        else 0.6 * perPercent + 0.4 * secondsPerPercent
                    }
                }
                lastLevel = level
                lastDropAtMs = nowMs
            }
            level > lastLevel -> {
                // Went up without charging (calibration jump): start over.
                lastLevel = level
                lastDropAtMs = -1L
            }
        }
    }

    /** Seconds until the estimated shutdown, or null if we don't know enough yet. */
    fun secondsLeft(nowMs: Long): Double? {
        if (secondsPerPercent <= 0 || lastDropAtMs <= 0 || lastLevel < 0) return null
        val elapsed = (nowMs - lastDropAtMs) / 1000.0
        return lastLevel * secondsPerPercent - elapsed
    }
}
