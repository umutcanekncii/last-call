package app.lastcall.android

import android.app.Application

class LastCallApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(LocaleHelper.wrap(this))
    }
}
