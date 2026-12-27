package com.elyas.tamarkuz.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import com.elyas.tamarkuz.data.CallRules
import com.elyas.tamarkuz.data.Store

/** The glue between [CallRules] and the phone: contact lookups and logging. */
object CallDecider {

    /**
     * @param contactWithoutPermission what to assume when contacts cannot be read.
     *   The screening service is only ever shown non-contacts, so it passes false;
     *   the ringing fallback sees everyone and fails open with true, so a missing
     *   permission never silences family.
     * @return true when the call should be rejected (and it has been logged).
     */
    fun shouldBlock(context: Context, number: String?, contactWithoutPermission: Boolean): Boolean {
        Store.init(context)
        if (!Store.ready) return false
        val reason = CallRules.decide(number, Store.state.value) { isContact(context, it, contactWithoutPermission) }
            ?: return false
        Store.logBlockedCall(number.orEmpty(), reason)
        return true
    }

    private fun isContact(context: Context, number: String, fallback: Boolean): Boolean {
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return fallback
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        return runCatching {
            context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                ?.use { it.moveToFirst() } ?: fallback
        }.getOrDefault(fallback)
    }
}
