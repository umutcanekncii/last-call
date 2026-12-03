package app.lastcall.android

import app.lastcall.android.battery.DrainEstimator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrainEstimatorTest {

    private val min = 60_000L

    @Test
    fun noEstimateUntilAFullPercentWasMeasured() {
        val e = DrainEstimator()
        e.onSample(0, 5, discharging = true)
        assertNull(e.secondsLeft(0))
        e.onSample(2 * min, 4, discharging = true) // first drop: start time of 4% known
        assertNull(e.secondsLeft(2 * min))
    }

    @Test
    fun estimatesFromPercentDuration() {
        val e = DrainEstimator()
        e.onSample(0, 4, discharging = true)
        e.onSample(1 * min, 3, discharging = true)       // 3% starts
        e.onSample(3 * min, 2, discharging = true)       // 3% lasted 2 minutes -> 120 s / percent
        // At 2%, right after the drop: 2 * 120 = 240 s left
        assertEquals(240.0, e.secondsLeft(3 * min)!!, 0.01)
        // One minute later: 180 s left
        assertEquals(180.0, e.secondsLeft(4 * min)!!, 0.01)
    }

    @Test
    fun recentPercentsWeighMore() {
        val e = DrainEstimator()
        e.onSample(0, 4, discharging = true)
        e.onSample(1 * min, 3, discharging = true)
        e.onSample(3 * min, 2, discharging = true)       // 120 s / percent
        e.onSample(4 * min, 1, discharging = true)       // 60 s -> 0.6*60 + 0.4*120 = 84
        assertEquals(84.0, e.secondsLeft(4 * min)!!, 0.01)
    }

    @Test
    fun chargingResets() {
        val e = DrainEstimator()
        e.onSample(0, 4, discharging = true)
        e.onSample(1 * min, 3, discharging = true)
        e.onSample(3 * min, 2, discharging = true)
        e.onSample(4 * min, 2, discharging = false)
        assertNull(e.secondsLeft(4 * min))
    }

    @Test
    fun ignoresHighLevels() {
        val e = DrainEstimator(learnBelowLevel = 8)
        e.onSample(0, 50, discharging = true)
        e.onSample(1 * min, 49, discharging = true)
        e.onSample(2 * min, 48, discharging = true)
        assertNull(e.secondsLeft(2 * min))
    }
}
