package app.lastcall.android

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Applies the language chosen in the app (TR / EN / DE) on top of the system language. */
object LocaleHelper {
    fun wrap(base: Context): Context {
        val lang = Prefs(base).language
        if (lang == Prefs.LANG_SYSTEM) return base
        val locale = Locale(lang)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}
