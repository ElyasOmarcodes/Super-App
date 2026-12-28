package com.elyas.tamarkuz.data

import android.content.Context
import android.content.SharedPreferences
import android.os.UserManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Kept in device-protected storage, which is readable from the moment the phone
 * boots: the shields work before the owner first unlocks the screen.
 *
 * Single source of truth for the app, the call guards and the accessibility
 * service. Everything runs in one process, so a StateFlow over SharedPreferences
 * keeps them all in step.
 */
object Store {
    private const val FILE = "tamarkuz"
    private const val K_WHITELIST = "whitelist"
    private const val K_BLACKLIST = "blacklist"
    private const val K_CALL_MODE = "call_mode"
    private const val K_NON_CONTACTS = "block_non_contacts"
    private const val K_HIDDEN = "block_hidden"
    private const val K_APPS = "apps"
    private const val K_CALL_SHIELD = "call_shield"
    private const val K_APP_SHIELD = "app_shield"
    private const val K_LOCK_SHIELD = "lock_shield"
    private const val K_LOCK_KEYS = "lock_keys"
    private const val K_LOCK_RELOCK = "lock_relock"
    private const val K_UNLOCK_MIN = "unlock_minutes"
    private const val K_STRICT = "strict_mode"
    private const val K_FACTORY_RESET = "block_factory_reset"
    private const val K_SAFE_BOOT = "block_safe_boot"
    private const val K_CALLS = "blocked_calls"
    private const val K_OPENS = "blocked_opens"
    private const val K_UNLOCKED = "unlocked_until"
    private const val K_SUSPENDED = "suspended"
    private const val K_MOVED = "in_device_storage"
    private const val MAX_LOG = 100

    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(AppState(apps = SocialCatalog.defaults))
    val state: StateFlow<AppState> = _state.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val app = context.applicationContext
        val device = app.createDeviceProtectedStorageContext()
        val moved = device.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(K_MOVED, false)
        val p = when {
            moved -> device.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            // Just booted and never migrated: the lists cannot be read yet. Try again after unlock.
            app.getSystemService(UserManager::class.java)?.isUserUnlocked == false -> return
            device.moveSharedPreferencesFrom(app, FILE) ->
                device.getSharedPreferences(FILE, Context.MODE_PRIVATE).also { it.edit().putBoolean(K_MOVED, true).commit() }
            else -> app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        }
        prefs = p
        _state.value = load(p)
    }

    /** False only before the first unlock after an update, when nothing is known and nothing may be blocked. */
    val ready: Boolean get() = prefs != null

    /** Whether the owner has ever changed anything, i.e. this is not a fresh install. */
    val used: Boolean get() = prefs?.contains(K_APPS) == true

    // region mutations

    fun setCallShield(on: Boolean) = update { it.copy(callShield = on) }
    fun setCallMode(mode: CallMode) = update { it.copy(callMode = mode) }
    fun setBlockNonContacts(on: Boolean) = update { it.copy(blockNonContacts = on) }
    fun setBlockHidden(on: Boolean) = update { it.copy(blockHidden = on) }
    fun setAppShield(on: Boolean) = update { it.copy(appShield = on) }
    fun setUnlockMinutes(min: Int) = update { it.copy(unlockMinutes = min) }
    fun setStrictMode(on: Boolean) = update { it.copy(strictMode = on) }
    fun setBlockFactoryReset(on: Boolean) = update { it.copy(blockFactoryReset = on) }
    fun setBlockSafeBoot(on: Boolean) = update { it.copy(blockSafeBoot = on) }
    fun setSuspended(packages: Set<String>) = update { it.copy(suspended = packages) }

    /** Adding a number to one list takes it off the other, so a number is never both. */
    fun addNumber(list: PhoneList, name: String, number: String) = update { s ->
        val entry = PhoneEntry(name.trim(), number.trim())
        val white = s.whitelist.filterNot { PhoneNumbers.same(it.number, number) }
        val black = s.blacklist.filterNot { PhoneNumbers.same(it.number, number) }
        when (list) {
            PhoneList.WHITE -> s.copy(whitelist = white + entry, blacklist = black)
            PhoneList.BLACK -> s.copy(whitelist = white, blacklist = black + entry)
        }
    }

    fun removeNumber(list: PhoneList, entry: PhoneEntry) = update { s ->
        when (list) {
            PhoneList.WHITE -> s.copy(whitelist = s.whitelist - entry)
            PhoneList.BLACK -> s.copy(blacklist = s.blacklist - entry)
        }
    }

    fun setLockShield(on: Boolean) = update { it.copy(lockShield = on) }
    fun setLockKeys(keys: Set<UnlockKey>) = update { if (keys.isEmpty()) it else it.copy(lockKeys = keys) }
    fun setLockRelock(relock: Relock) = update { it.copy(lockRelock = relock) }

    fun setRule(id: String, rule: AppRule) = updateApp(id) { it.copy(rule = rule) }

    /** Null goes back to following the general choice; an empty set would leave no way in and is ignored. */
    fun setKeys(id: String, keys: Set<UnlockKey>?) = updateApp(id) { if (keys?.isEmpty() == true) it else it.copy(keys = keys) }
    fun setRelock(id: String, relock: Relock?) = updateApp(id) { it.copy(relock = relock) }

    /** Gives an app a rule, adding it when it is not in the list yet. */
    fun putApp(app: InstalledApp, rule: AppRule) = update { s ->
        val known = s.apps.firstOrNull { app.pkg in it.packages }
        if (known != null) s.copy(apps = s.apps.map { if (it.id == known.id) it.copy(rule = rule) else it })
        else s.copy(
            apps = s.apps + BlockedApp(
                id = BlockedApp.CUSTOM_PREFIX + app.pkg,
                label = app.label,
                packages = listOf(app.pkg),
                rule = rule,
                color = 0xFF7F52FF,
            )
        )
    }

    fun removeCustomApp(id: String) = update { s ->
        s.copy(apps = s.apps.filterNot { it.id == id && it.isCustom })
    }

    fun logBlockedCall(number: String, reason: BlockReason) = update { s ->
        val entry = BlockedCall(number, System.currentTimeMillis(), reason)
        s.copy(blockedCalls = (listOf(entry) + s.blockedCalls).take(MAX_LOG))
    }

    fun clearCallLog() = update { it.copy(blockedCalls = emptyList()) }

    fun countBlockedOpen() = update { it.copy(blockedOpens = it.blockedOpens + 1) }

    fun unlockTemporarily(appId: String) = update { s ->
        val now = System.currentTimeMillis()
        val until = now + s.unlockMinutes * 60_000L
        s.copy(unlockedUntil = s.unlockedUntil.filterValues { it > now } + (appId to until))
    }

    fun isTemporarilyUnlocked(appId: String): Boolean =
        (_state.value.unlockedUntil[appId] ?: 0L) > System.currentTimeMillis()

    // endregion

    private fun updateApp(id: String, change: (BlockedApp) -> BlockedApp) = update { s ->
        s.copy(apps = s.apps.map { if (it.id == id) change(it) else it })
    }

    @Synchronized
    private fun update(change: (AppState) -> AppState) {
        val next = change(_state.value)
        if (next == _state.value) return
        _state.value = next
        prefs?.let { save(it, next) }
    }

    private fun load(p: SharedPreferences): AppState {
        val saved = p.getString(K_APPS, null)?.let { json ->
            JSONArray(json).objects().map { o ->
                BlockedApp(
                    id = o.getString("id"),
                    label = o.getString("label"),
                    packages = o.getJSONArray("packages").strings(),
                    rule = loadRule(o),
                    color = o.optLong("color", 0xFF7F52FF),
                    keys = o.optJSONArray("keys")?.strings()?.keys(),
                    relock = o.optString("relock").takeIf { it.isNotEmpty() }?.let { enumOr(it, Relock.NOW) },
                )
            }
        } ?: emptyList()

        // Keep the user's choices, but let catalog updates add apps and packages.
        val byId = saved.associateBy { it.id }
        val apps = SocialCatalog.defaults.map { def ->
            byId[def.id]?.let { def.copy(rule = it.rule, keys = it.keys, relock = it.relock) } ?: def
        } + saved.filter { it.isCustom }

        val calls = p.getString(K_CALLS, null)?.let { json ->
            JSONArray(json).objects().map {
                BlockedCall(
                    it.getString("number"),
                    it.getLong("time"),
                    enumOr(it.optString("reason"), BlockReason.NOT_WHITELISTED),
                )
            }
        } ?: emptyList()

        val unlocked = p.getString(K_UNLOCKED, null)?.let { json ->
            val o = JSONObject(json)
            o.keys().asSequence().associateWith { o.getLong(it) }
        } ?: emptyMap()

        return AppState(
            callShield = p.getBoolean(K_CALL_SHIELD, true),
            callMode = enumOr(p.getString(K_CALL_MODE, null), CallMode.WHITELIST),
            whitelist = loadNumbers(p, K_WHITELIST),
            blacklist = loadNumbers(p, K_BLACKLIST),
            blockNonContacts = p.getBoolean(K_NON_CONTACTS, false),
            blockHidden = p.getBoolean(K_HIDDEN, true),
            appShield = p.getBoolean(K_APP_SHIELD, true),
            lockShield = p.getBoolean(K_LOCK_SHIELD, true),
            lockKeys = p.getStringSet(K_LOCK_KEYS, null)?.keys() ?: AppState().lockKeys,
            lockRelock = enumOr(p.getString(K_LOCK_RELOCK, null), Relock.NOW),
            apps = apps,
            unlockMinutes = p.getInt(K_UNLOCK_MIN, 10),
            strictMode = p.getBoolean(K_STRICT, false),
            blockFactoryReset = p.getBoolean(K_FACTORY_RESET, false),
            blockSafeBoot = p.getBoolean(K_SAFE_BOOT, false),
            blockedCalls = calls,
            blockedOpens = p.getInt(K_OPENS, 0),
            unlockedUntil = unlocked,
            suspended = p.getStringSet(K_SUSPENDED, emptySet()).orEmpty().toSet(),
        )
    }

    private fun save(p: SharedPreferences, s: AppState) {
        val apps = JSONArray().apply {
            s.apps.forEach { a ->
                put(
                    JSONObject()
                        .put("id", a.id)
                        .put("label", a.label)
                        .put("packages", JSONArray(a.packages))
                        .put("rule", a.rule.name)
                        .put("color", a.color)
                        .apply {
                            a.keys?.let { put("keys", JSONArray(it.map(UnlockKey::name))) }
                            a.relock?.let { put("relock", it.name) }
                        }
                )
            }
        }
        val calls = JSONArray().apply {
            s.blockedCalls.forEach {
                put(JSONObject().put("number", it.number).put("time", it.time).put("reason", it.reason.name))
            }
        }
        val unlocked = JSONObject().apply { s.unlockedUntil.forEach { (k, v) -> put(k, v) } }

        p.edit()
            .putBoolean(K_CALL_SHIELD, s.callShield)
            .putString(K_CALL_MODE, s.callMode.name)
            .putString(K_WHITELIST, numbersJson(s.whitelist))
            .putString(K_BLACKLIST, numbersJson(s.blacklist))
            .putBoolean(K_NON_CONTACTS, s.blockNonContacts)
            .putBoolean(K_HIDDEN, s.blockHidden)
            .putBoolean(K_APP_SHIELD, s.appShield)
            .putBoolean(K_LOCK_SHIELD, s.lockShield)
            .putStringSet(K_LOCK_KEYS, s.lockKeys.map { it.name }.toSet())
            .putString(K_LOCK_RELOCK, s.lockRelock.name)
            .putString(K_APPS, apps.toString())
            .putInt(K_UNLOCK_MIN, s.unlockMinutes)
            .putBoolean(K_STRICT, s.strictMode)
            .putBoolean(K_FACTORY_RESET, s.blockFactoryReset)
            .putBoolean(K_SAFE_BOOT, s.blockSafeBoot)
            .putString(K_CALLS, calls.toString())
            .putInt(K_OPENS, s.blockedOpens)
            .putString(K_UNLOCKED, unlocked.toString())
            .putStringSet(K_SUSPENDED, s.suspended)
            .apply()
    }

    /** Up to 1.0.8 this was a mode plus an on/off switch. */
    private fun loadRule(o: JSONObject): AppRule = when {
        o.has("rule") -> enumOr(o.getString("rule"), AppRule.BLOCK)
        !o.optBoolean("enabled", true) -> AppRule.OPEN
        o.optString("mode") == "CODE" -> AppRule.TIMED
        else -> AppRule.BLOCK
    }

    private fun Iterable<String>.keys(): Set<UnlockKey>? =
        mapNotNull { name -> UnlockKey.entries.firstOrNull { it.name == name } }.toSet().ifEmpty { null }

    private fun loadNumbers(p: SharedPreferences, key: String): List<PhoneEntry> =
        p.getString(key, null)?.let { json ->
            JSONArray(json).objects().map { PhoneEntry(it.getString("name"), it.getString("number")) }
        } ?: emptyList()

    private fun numbersJson(list: List<PhoneEntry>) = JSONArray().apply {
        list.forEach { put(JSONObject().put("name", it.name).put("number", it.number)) }
    }.toString()

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        runCatching { enumValueOf<E>(name!!) }.getOrDefault(fallback)

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
}
