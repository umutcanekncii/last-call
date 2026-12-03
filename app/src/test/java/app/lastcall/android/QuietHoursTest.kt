package app.lastcall.android

import app.lastcall.android.countdown.CountdownUi
import app.lastcall.android.countdown.Phase
import app.lastcall.android.countdown.QuietHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietHoursTest {

    @Test
    fun defaultMidnightToSeven() {
        assertTrue(QuietHours.isQuiet(true, 0, 420, 0))
        assertTrue(QuietHours.isQuiet(true, 0, 420, 3 * 60))
        assertFalse(QuietHours.isQuiet(true, 0, 420, 7 * 60))
        assertFalse(QuietHours.isQuiet(true, 0, 420, 23 * 60 + 59))
    }

    @Test
    fun windowAcrossMidnight() {
        // 22:00 - 07:00
        assertTrue(QuietHours.isQuiet(true, 22 * 60, 7 * 60, 23 * 60))
        assertTrue(QuietHours.isQuiet(true, 22 * 60, 7 * 60, 2 * 60))
        assertFalse(QuietHours.isQuiet(true, 22 * 60, 7 * 60, 12 * 60))
    }

    @Test
    fun disabledIsNeverQuiet() {
        assertFalse(QuietHours.isQuiet(false, 0, 420, 60))
    }

    @Test
    fun formatsTime() {
        assertEquals("07:05", QuietHours.format(7 * 60 + 5))
    }

    @Test
    fun blinksInLastTenSeconds() {
        assertFalse(CountdownUi(Phase.COUNTING, 11).blinking)
        assertTrue(CountdownUi(Phase.COUNTING, 10).blinking)
        assertTrue(CountdownUi(Phase.MAY_DIE_NOW, 0).blinking)
        assertFalse(CountdownUi(Phase.CHARGING_OK, 0).blinking)
    }
}
