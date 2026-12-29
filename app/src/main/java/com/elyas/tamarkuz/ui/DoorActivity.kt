package com.elyas.tamarkuz.ui

import android.content.Context
import android.content.Intent

/** The lock of an app that never got to start. See-through, so that only Android's own prompt appears. */
class DoorActivity : BlockActivity() {
    override val atDoor = true

    companion object {
        fun intent(context: Context, appId: String, pkg: String, icon: String?): Intent =
            intent(context, appId, pkg, DoorActivity::class.java).putExtra(EXTRA_ICON, icon)
    }
}
