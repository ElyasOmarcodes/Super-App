package com.elyas.tamarkuz

import android.app.Application
import android.content.Context
import android.os.UserManager
import com.elyas.tamarkuz.data.Store
import com.elyas.tamarkuz.security.Credentials
import com.elyas.tamarkuz.service.Door
import com.elyas.tamarkuz.service.Notifications
import com.elyas.tamarkuz.service.Watchdog

class TamarkuzApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Notifications.createChannels(this)
        openCredentials(this)
        Door.init(this)
        runCatching { Watchdog.schedule(this) }
    }

    companion object {
        /**
         * The code lives in ordinary encrypted storage, closed until the phone's first
         * unlock after boot. Screens call this again, as they only exist after it.
         */
        fun openCredentials(context: Context) {
            if (context.getSystemService(UserManager::class.java)?.isUserUnlocked == false) return
            Store.init(context)
            Credentials.init(context) {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                Store.used && info.firstInstallTime != info.lastUpdateTime
            }
        }
    }
}
