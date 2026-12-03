package app.lastcall.android.countdown

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class Phase {
    /** Nothing on screen. */
    IDLE,
    /** Counting 60 -> 1. */
    COUNTING,
    /** Reached 0 but the phone is still alive. */
    MAY_DIE_NOW,
    /** Charger plugged in, showing the short confirmation. */
    CHARGING_OK,
}

data class CountdownUi(
    val phase: Phase = Phase.IDLE,
    val secondsLeft: Int = COUNTDOWN_SECONDS,
    val isTest: Boolean = false,
) {
    val blinking: Boolean
        get() = (phase == Phase.COUNTING && secondsLeft <= BLINK_FROM_SECONDS) || phase == Phase.MAY_DIE_NOW
    val progress: Float
        get() = when (phase) {
            Phase.COUNTING -> secondsLeft / COUNTDOWN_SECONDS.toFloat()
            else -> 0f
        }

    companion object {
        const val COUNTDOWN_SECONDS = 60
        const val BLINK_FROM_SECONDS = 10
    }
}

/** Shared between the service (writer) and the screens (readers). */
object CountdownState {
    private val _ui = MutableStateFlow(CountdownUi())
    val ui: StateFlow<CountdownUi> = _ui

    fun publish(value: CountdownUi) {
        _ui.value = value
    }
}
