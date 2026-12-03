package app.lastcall.android.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.lastcall.android.LocaleHelper
import app.lastcall.android.Prefs
import app.lastcall.android.service.BatteryMonitorService

class MainActivity : ComponentActivity() {

    /** Bumped every time the screen comes back, so permission states get re-checked. */
    private var resumeCount by mutableIntStateOf(0)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = Prefs(this)

        setContent {
            LastCallTheme {
                var onboardingDone by remember { mutableStateOf(prefs.onboardingDone) }
                if (!onboardingDone) {
                    OnboardingScreen(
                        resumeCount = resumeCount,
                        onFinish = {
                            prefs.onboardingDone = true
                            onboardingDone = true
                        }
                    )
                } else {
                    SettingsScreen(
                        resumeCount = resumeCount,
                        onLanguageChanged = {
                            BatteryMonitorService.start(this, BatteryMonitorService.ACTION_SETTINGS_CHANGED)
                            recreate()
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
        if (Prefs(this).enabled) {
            try {
                BatteryMonitorService.start(this)
            } catch (_: Exception) {
            }
        }
    }
}
