package com.elyas.tamarkuz.data

/**
 * What happens when an app is opened, from the most relaxed to the strictest.
 * Every app has exactly one rule, so nothing can be "locked" and "blocked" at once.
 */
enum class AppRule(val label: String) {
    OPEN("خلاص"),
    /** App lock: opens every time, once its owner has proved who they are. */
    LOCK("قفل"),
    /** Opens for a few minutes, then closes again. */
    TIMED("محدود وخت"),
    BLOCK("مطلق بند"),
}

/** The ways to prove it is the owner. */
enum class UnlockKey(val label: String) {
    CODE("د تمرکز کوډ"),
    FINGER("د ګوتې نښه"),
    FACE("د مخ پېژندنه"),
    PHONE("د تلیفون خپل قفل"),
    ;

    val isBiometric: Boolean get() = this == FINGER || this == FACE
}

/** When a locked app asks again once it has been closed. While it is in use it never does. */
enum class Relock(val label: String, val ms: Long) {
    NOW("سمدستي", 0),
    MIN1("1 دقیقه وروسته", 60_000),
    MIN5("5 دقیقې وروسته", 300_000),
    SCREEN_OFF("د سکرین بندېدو سره", Long.MAX_VALUE),
}

/** Whitelist: only listed numbers ring. Blacklist: everyone rings except listed numbers. */
enum class CallMode { WHITELIST, BLACKLIST }

enum class PhoneList { WHITE, BLACK }

data class PhoneEntry(val name: String, val number: String)

data class BlockedApp(
    val id: String,
    val label: String,
    val packages: List<String>,
    val rule: AppRule,
    val color: Long,
    /** This app's own keys, or null to follow the general choice. */
    val keys: Set<UnlockKey>? = null,
    val relock: Relock? = null,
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
    /** Switches timed and blocked apps. */
    val appShield: Boolean = true,
    /** Switches the app lock. */
    val lockShield: Boolean = true,
    val lockKeys: Set<UnlockKey> = setOf(UnlockKey.CODE, UnlockKey.FINGER, UnlockKey.FACE),
    val lockRelock: Relock = Relock.NOW,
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
    val blocked: List<BlockedApp> get() = apps.filter { it.rule == AppRule.BLOCK || it.rule == AppRule.TIMED }
    val locked: List<BlockedApp> get() = apps.filter { it.rule == AppRule.LOCK }

    /** The app whose rule is in force for [pkg], or null when it may simply open. */
    fun appFor(pkg: String): BlockedApp? = apps.firstOrNull { pkg in it.packages }?.takeIf {
        when (it.rule) {
            AppRule.OPEN -> false
            AppRule.LOCK -> lockShield
            AppRule.TIMED, AppRule.BLOCK -> appShield
        }
    }

    /** Whether any rule depends on seeing which app is opened. */
    val watchesApps: Boolean get() = (appShield && blocked.isNotEmpty()) || (lockShield && locked.isNotEmpty())

    fun keysFor(app: BlockedApp) = app.keys ?: lockKeys
    fun relockFor(app: BlockedApp) = app.relock ?: lockRelock

    fun list(which: PhoneList) = if (which == PhoneList.WHITE) whitelist else blacklist
}

data class InstalledApp(val label: String, val pkg: String)
