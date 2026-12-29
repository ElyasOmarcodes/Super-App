package com.elyas.tamarkuz.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.CallMode
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.data.PhoneEntry
import com.elyas.tamarkuz.data.PhoneList
import com.elyas.tamarkuz.data.Relock
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.security.DeviceLocks
import com.elyas.tamarkuz.security.LockConfig
import com.elyas.tamarkuz.service.SetupItem
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.ui.components.AuroraBackground
import com.elyas.tamarkuz.ui.components.GlassNavBar
import com.elyas.tamarkuz.ui.components.NavItem
import com.elyas.tamarkuz.ui.lock.LockTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Four places, one question each: how am I, who may call, which apps may open, and everything set once. */
enum class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME("کور", Icons.Outlined.Home, Icons.Rounded.Home),
    CALLS("زنګونه", Icons.Outlined.Call, Icons.Rounded.Call),
    APPS("اپونه", Icons.Outlined.GridView, Icons.Rounded.GridView),
    SETTINGS("تنظیمات", Icons.Outlined.Settings, Icons.Rounded.Settings),
}

/** A page one step below a tab. Each holds a single subject. */
sealed interface Route {
    data object CallHistory : Route
    data class AddApps(val rule: AppRule) : Route
    data class App(val id: String) : Route
    data object Code : Route
    data object Design : Route
    data object AppDefaults : Route
    data object Door : Route
    data object Permissions : Route
    data object Awake : Route
    data object Guard : Route
    data object Fortress : Route
    data object Remove : Route
}

/** Every action the UI can ask for, so screens stay free of Android plumbing. */
interface ShellActions {
    fun selectTab(tab: Tab)
    /** The apps tab has two halves: blocked apps and locked apps. */
    fun openApps(locked: Boolean)
    fun open(route: Route)
    fun back()
    fun lockNow()

    fun setCallShield(on: Boolean)
    fun setCallMode(mode: CallMode)
    fun setBlockNonContacts(on: Boolean)
    fun setBlockHidden(on: Boolean)
    fun addNumber(list: PhoneList, name: String, number: String)
    fun removeNumber(list: PhoneList, entry: PhoneEntry)
    fun pickContact(list: PhoneList)
    fun clearLog()

    fun setAppShield(on: Boolean)
    fun setLockShield(on: Boolean)
    fun setRule(app: BlockedApp, rule: AppRule)
    /** Turns every time-limited app into a locked one, which never closes while in use. */
    fun lockTimed()
    fun setAppKeys(app: BlockedApp, keys: Set<UnlockKey>?)
    fun setAppRelock(app: BlockedApp, relock: Relock?)
    fun setDefaultKeys(keys: Set<UnlockKey>)
    fun setDefaultRelock(relock: Relock)
    fun openTimed(app: BlockedApp)
    fun removeApp(id: String)
    fun loadInstalled(): List<InstalledApp>
    fun addApps(apps: List<InstalledApp>, rule: AppRule)
    fun setUnlockMinutes(min: Int)

    /** The next step towards the lock without a curtain. */
    fun door()
    fun openDeveloper()
    fun setup(item: SetupItem)
    fun setStrictMode(on: Boolean)
    fun setBlockFactoryReset(on: Boolean)
    fun setBlockSafeBoot(on: Boolean)
    fun releaseAll()

    fun changeCode()
    fun setOwnKey(key: UnlockKey, on: Boolean)
    fun enrol()
    fun setCodeForSensitive(on: Boolean)
    fun setShuffle(on: Boolean)
    fun setAutoLock(ms: Long)
    fun setTheme(theme: LockTheme)
    fun pickPhoto()
}

/** Tabs keep clear of the status bar on top and the floating bar below. */
fun PaddingValues.screen() = PaddingValues(
    start = 16.dp,
    end = 16.dp,
    top = calculateTopPadding() + 10.dp,
    bottom = calculateBottomPadding() + 68.dp + 34.dp,
)

@Composable
fun MainShell(
    tab: Tab,
    route: Route?,
    lockedApps: Boolean,
    state: AppState,
    setup: SetupStatus,
    installed: Set<String>,
    lock: LockConfig,
    locks: DeviceLocks,
    actions: ShellActions,
) {
    val haze = rememberHazeState()
    val insets = WindowInsets.systemBars.asPaddingValues()
    BackHandler(enabled = route != null || tab != Tab.HOME) {
        if (route != null) actions.back() else actions.selectTab(Tab.HOME)
    }

    AnimatedContent(
        targetState = route,
        // A page slides in from the reading direction's end and back out the same way.
        transitionSpec = {
            val into = targetState != null
            (slideInHorizontally(tween(240)) { if (into) -it / 5 else it / 5 } + fadeIn(tween(220))) togetherWith
                (slideOutHorizontally(tween(200)) { if (into) it / 8 else -it / 5 } + fadeOut(tween(140)))
        },
        label = "route",
    ) { page ->
        if (page != null) {
            when (page) {
                Route.CallHistory -> CallHistoryPage(state, actions, insets)
                is Route.AddApps -> AddAppsPage(page.rule, state, actions, insets)
                is Route.App -> AppPage(page.id, state, installed, locks, actions, insets)
                Route.Code -> CodePage(lock, locks, actions, insets)
                Route.Design -> DesignPage(lock, actions, insets)
                Route.AppDefaults -> AppDefaultsPage(state, locks, actions, insets)
                Route.Door -> DoorPage(setup, actions, insets)
                Route.Permissions -> PermissionsPage(setup, actions, insets)
                Route.Awake -> AwakePage(setup, actions, insets)
                Route.Guard -> GuardPage(state, setup, actions, insets)
                Route.Fortress -> FortressPage(state, setup, actions, insets)
                Route.Remove -> RemovePage(actions, insets)
            }
            return@AnimatedContent
        }
        Box(Modifier.fillMaxSize()) {
            AuroraBackground(Modifier.fillMaxSize().hazeSource(haze)) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                    label = "tab",
                    modifier = Modifier.fillMaxSize(),
                ) { current ->
                    when (current) {
                        Tab.HOME -> HomeScreen(state, setup, actions, insets)
                        Tab.CALLS -> CallsScreen(state, setup, actions, insets)
                        Tab.APPS -> AppsScreen(lockedApps, state, setup, installed, actions, insets)
                        Tab.SETTINGS -> SettingsScreen(state, setup, lock, actions, insets)
                    }
                }
            }
            GlassNavBar(
                items = Tab.entries.map {
                    NavItem(it.label, it.icon, it.selectedIcon, badge = it == Tab.SETTINGS && !setup.basicDone)
                },
                selected = tab.ordinal,
                onSelect = { actions.selectTab(Tab.entries[it]) },
                hazeState = haze,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }
}
