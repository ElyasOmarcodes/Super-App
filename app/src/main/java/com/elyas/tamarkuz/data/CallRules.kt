package com.elyas.tamarkuz.data

/** Decides whether an incoming call rings. Pure, so it is shared by both call guards and tested on its own. */
object CallRules {

    /**
     * @param isContact whether [number] is saved in the phone's contacts.
     * @return why the call is rejected, or null to let it ring.
     */
    fun decide(number: String?, s: AppState, isContact: (String) -> Boolean): BlockReason? {
        if (!s.callShield) return null
        if (number.isNullOrBlank() || PhoneNumbers.digits(number).isEmpty()) {
            return if (s.callMode == CallMode.WHITELIST || s.blockHidden) BlockReason.HIDDEN else null
        }
        return when (s.callMode) {
            CallMode.WHITELIST ->
                if (PhoneNumbers.isAllowed(number, s.whitelist)) null else BlockReason.NOT_WHITELISTED
            CallMode.BLACKLIST -> when {
                PhoneNumbers.isAllowed(number, s.blacklist) -> BlockReason.BLACKLISTED
                // The whitelist still vouches for people who are not saved as contacts.
                PhoneNumbers.isAllowed(number, s.whitelist) -> null
                s.blockNonContacts && !isContact(number) -> BlockReason.UNKNOWN
                else -> null
            }
        }
    }
}
