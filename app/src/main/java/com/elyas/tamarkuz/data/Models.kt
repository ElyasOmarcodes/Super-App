package com.elyas.tamarkuz.data

enum class BlockMode { ABSOLUTE, CODE }

/** Whitelist: only listed numbers ring. Blacklist: everyone rings except listed numbers. */
enum class CallMode { WHITELIST, BLACKLIST }

enum class PhoneList { WHITE, BLACK }

data class PhoneEntry(val name: String, val number: String)

data class BlockedApp(
    val id: String,
    val label: String,
    val packages: List<String>,
    val mode: BlockMode,
    val enabled: Boolean,
    val color: Long,
) {
    val isCustom: Boolean get() = id.startsWith(CUSTOM_PREFIX)

    companion object {
        const val CUSTOM_PREFIX = "custom:"
    }
}

enum class BlockReason(val label: String) {
    NOT_WHITELISTED("په سپین لیست کې نه وه"),
    BLACKLISTED("په تور لیست کې وه"),
    UNKNOWN("ناثبت شمېره"),
    HIDDEN("پټه شمېره"),
}

data class BlockedCall(val number: String, val time: Long, val reason: BlockReason = BlockReason.NOT_WHITELISTED)

data class AppState(
    val callShield: Boolean = true,
    val callMode: CallMode = CallMode.WHITELIST,
    val whitelist: List<PhoneEntry> = emptyList(),
    val blacklist: List<PhoneEntry> = emptyList(),
    /** Blacklist mode: also reject numbers that are not saved in the phone's contacts. */
    val blockNonContacts: Boolean = false,
    /** Blacklist mode: also reject withheld numbers. Whitelist mode always rejects them. */
    val blockHidden: Boolean = true,
    val appShield: Boolean = true,
    val apps: List<BlockedApp> = emptyList(),
    val unlockMinutes: Int = 10,
    /** Strict mode guards Settings and the uninstaller, and asks for the code before any shield is relaxed. */
    val strictMode: Boolean = false,
    /** Device-owner only: refuse factory reset and safe mode. */
    val blockFactoryReset: Boolean = false,
    val blockSafeBoot: Boolean = false,
    val blockedCalls: List<BlockedCall> = emptyList(),
    val blockedOpens: Int = 0,
    val unlockedUntil: Map<String, Long> = emptyMap(),
    /** Packages this app suspended as device owner, so it knows what to release. */
    val suspended: Set<String> = emptySet(),
) {
    fun appFor(pkg: String): BlockedApp? = apps.firstOrNull { it.enabled && pkg in it.packages }

    fun list(which: PhoneList) = if (which == PhoneList.WHITE) whitelist else blacklist
}

data class InstalledApp(val label: String, val pkg: String)
