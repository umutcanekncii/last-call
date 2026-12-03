package app.lastcall.android

import android.content.Context
import android.content.SharedPreferences

/** All user settings. Read live, so the service always sees the latest values. */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("lastcall_prefs", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", true)
        set(v) { sp.edit().putBoolean("enabled", v).apply() }

    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(v) { sp.edit().putBoolean("onboarding_done", v).apply() }

    /** "system", "tr", "en" or "de". */
    var language: String
        get() = sp.getString("language", LANG_SYSTEM) ?: LANG_SYSTEM
        set(v) { sp.edit().putString("language", v).commit() }

    /** Countdown always starts at this battery level (1..3). */
    var triggerLevel: Int
        get() = sp.getInt("trigger_level", 1)
        set(v) { sp.edit().putInt("trigger_level", v).apply() }

    var smartEstimate: Boolean
        get() = sp.getBoolean("smart_estimate", true)
        set(v) { sp.edit().putBoolean("smart_estimate", v).apply() }

    var vibrationEnabled: Boolean
        get() = sp.getBoolean("vibration_enabled", true)
        set(v) { sp.edit().putBoolean("vibration_enabled", v).apply() }

    var vibrateScreenOnSec: Int
        get() = sp.getInt("vibrate_screen_on_sec", 10)
        set(v) { sp.edit().putInt("vibrate_screen_on_sec", v).apply() }

    var vibrateScreenOffSec: Int
        get() = sp.getInt("vibrate_screen_off_sec", 3)
        set(v) { sp.edit().putInt("vibrate_screen_off_sec", v).apply() }

    var quietEnabled: Boolean
        get() = sp.getBoolean("quiet_enabled", true)
        set(v) { sp.edit().putBoolean("quiet_enabled", v).apply() }

    /** Minutes after midnight. Default 00:00. */
    var quietStartMin: Int
        get() = sp.getInt("quiet_start_min", 0)
        set(v) { sp.edit().putInt("quiet_start_min", v).apply() }

    /** Minutes after midnight. Default 07:00. */
    var quietEndMin: Int
        get() = sp.getInt("quiet_end_min", 7 * 60)
        set(v) { sp.edit().putInt("quiet_end_min", v).apply() }

    var showInFullscreen: Boolean
        get() = sp.getBoolean("show_in_fullscreen", true)
        set(v) { sp.edit().putBoolean("show_in_fullscreen", v).apply() }

    /** Saved position of the minimized bubble (offset from bottom-end), -1 = default. */
    var bubbleX: Int
        get() = sp.getInt("bubble_x", -1)
        set(v) { sp.edit().putInt("bubble_x", v).apply() }

    var bubbleY: Int
        get() = sp.getInt("bubble_y", -1)
        set(v) { sp.edit().putInt("bubble_y", v).apply() }

    companion object {
        const val LANG_SYSTEM = "system"
    }
}
