package com.elyas.tamarkuz.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.BlockMode
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.CallMode
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.data.PhoneEntry
import com.elyas.tamarkuz.data.PhoneList
import com.elyas.tamarkuz.security.LockConfig
import com.elyas.tamarkuz.service.SetupItem
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.ui.components.AuroraBackground
import com.elyas.tamarkuz.ui.components.GlassNavBar
import com.elyas.tamarkuz.ui.components.NavItem
import com.elyas.tamarkuz.ui.lock.LockTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

enum class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
    HOME("کور", Icons.Outlined.Home, Icons.Rounded.Home),
    CALLS("زنګونه", Icons.Outlined.Call, Icons.Rounded.Call),
    APPS("اپونه", Icons.Outlined.GridView, Icons.Rounded.GridView),
    PROTECTION("ساتنه", Icons.Outlined.Shield, Icons.Rounded.Shield),
}

/** Every action the UI can ask for, so screens stay free of Android plumbing. */
interface ShellActions {
    fun selectTab(tab: Tab)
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
    fun setAppEnabled(id: String, on: Boolean)
    fun setAppMode(id: String, mode: BlockMode)
    fun openUnlocked(app: BlockedApp)
    fun removeApp(id: String)
    fun loadInstalled(): List<InstalledApp>
    fun addApp(app: InstalledApp, mode: BlockMode)

    fun setup(item: SetupItem)
    fun setStrictMode(on: Boolean)
    fun setBlockFactoryReset(on: Boolean)
    fun setBlockSafeBoot(on: Boolean)
    fun setUnlockMinutes(min: Int)
    fun releaseAll()

    fun openLockSettings()
    fun closeLockSettings()
    fun changeCode()
    fun setBiometric(on: Boolean)
    fun setDeviceCredential(on: Boolean)
    fun setCodeForSensitive(on: Boolean)
    fun setShuffle(on: Boolean)
    fun setAutoLock(ms: Long)
    fun setTheme(theme: LockTheme)
    fun pickPhoto()
}

/** Screens get the insets they must keep clear of: the status bar on top, the floating bar below. */
fun PaddingValues.screen() = PaddingValues(
    start = 16.dp,
    end = 16.dp,
    top = calculateTopPadding() + 10.dp,
    bottom = calculateBottomPadding() + 68.dp + 34.dp,
)

@Composable
fun MainShell(
    tab: Tab,
    state: AppState,
    setup: SetupStatus,
    installed: Set<String>,
    lock: LockConfig,
    actions: ShellActions,
) {
    val haze = rememberHazeState()
    val insets = WindowInsets.systemBars.asPaddingValues()

    Box(Modifier.fillMaxSize()) {
        AuroraBackground(Modifier.fillMaxSize().hazeSource(haze)) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.985f)) togetherWith fadeOut(tween(120))
                },
                label = "tab",
                modifier = Modifier.fillMaxSize(),
            ) { current ->
                when (current) {
                    Tab.HOME -> HomeScreen(state, setup, actions, insets)
                    Tab.CALLS -> CallsScreen(state, setup, actions, insets)
                    Tab.APPS -> AppsScreen(state, installed, actions, insets)
                    Tab.PROTECTION -> ProtectionScreen(state, setup, lock, actions, insets)
                }
            }
        }

        GlassNavBar(
            items = Tab.entries.map {
                NavItem(it.label, it.icon, it.selectedIcon, badge = it == Tab.PROTECTION && !setup.basicDone)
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
