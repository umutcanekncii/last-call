package app.lastcall.android.countdown

import java.util.Calendar

object QuietHours {
    /** True when [nowMin] (minutes after midnight) falls inside the quiet window. Handles windows past midnight. */
    fun isQuiet(enabled: Boolean, startMin: Int, endMin: Int, nowMin: Int): Boolean {
        if (!enabled || startMin == endMin) return false
        return if (startMin < endMin) {
            nowMin in startMin until endMin
        } else {
            nowMin >= startMin || nowMin < endMin
        }
    }

    fun nowMinutes(): Int {
        val c = Calendar.getInstance()
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    fun format(min: Int): String = "%02d:%02d".format(min / 60, min % 60)
}
