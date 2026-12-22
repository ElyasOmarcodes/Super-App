package com.elyas.tamarkuz.service

import android.telecom.Call
import android.telecom.CallScreeningService

/**
 * Runs when this app holds the call-screening role, and rejects calls before
 * the phone rings.
 *
 * Android only shows a screening app calls from numbers that are not saved as
 * contacts, so [CallGuardService] handles contacts as a second line of defence.
 */
class WhitelistScreeningService : CallScreeningService() {

    override fun onScreenCall(details: Call.Details) {
        val incoming = details.callDirection == Call.Details.DIRECTION_INCOMING
        val number = details.handle?.schemeSpecificPart
        val block = incoming && runCatching {
            CallDecider.shouldBlock(applicationContext, number, contactWithoutPermission = false)
        }.getOrDefault(false)

        val response = if (block) {
            CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipNotification(true)
                .setSkipCallLog(false)
                .build()
        } else {
            CallResponse.Builder().build()
        }
        respondToCall(details, response)
    }
}
