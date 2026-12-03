package app.lastcall.android.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.lastcall.android.Prefs

/** Starts watching again after the phone restarts or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON" -> {
                if (Prefs(context).enabled) {
                    try {
                        BatteryMonitorService.start(context)
                    } catch (_: Exception) {
                        // Some phones refuse very early starts; the app starts it again when opened.
                    }
                }
            }
        }
    }
}
