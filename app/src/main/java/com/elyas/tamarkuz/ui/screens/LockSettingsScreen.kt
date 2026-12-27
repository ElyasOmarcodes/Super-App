package com.elyas.tamarkuz.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PhoneLocked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.elyas.tamarkuz.security.DeviceLocks
import com.elyas.tamarkuz.security.LockConfig
import com.elyas.tamarkuz.security.LockType
import com.elyas.tamarkuz.ui.components.AuroraBackground
import com.elyas.tamarkuz.ui.components.Chevron
import com.elyas.tamarkuz.ui.components.GroupDivider
import com.elyas.tamarkuz.ui.components.GroupRow
import com.elyas.tamarkuz.ui.components.HSpace
import com.elyas.tamarkuz.ui.components.Section
import com.elyas.tamarkuz.ui.components.SegmentedPill
import com.elyas.tamarkuz.ui.components.SoftSwitch
import com.elyas.tamarkuz.ui.components.SquircleIcon
import com.elyas.tamarkuz.ui.components.VSpace
import com.elyas.tamarkuz.ui.lock.EntryReply
import com.elyas.tamarkuz.ui.lock.LockScreen
import com.elyas.tamarkuz.ui.lock.LockTheme
import com.elyas.tamarkuz.ui.lock.ThemeGallery
import com.elyas.tamarkuz.ui.lock.biometricName
import com.elyas.tamarkuz.ui.theme.Brand

private val autoLock = listOf(0L to "سمدستي", 60_000L to "1 دقیقه", 300_000L to "5 دقیقې")

/** Everything about getting in: the code, the phone's own locks, and how the lock screen looks. */
@Composable
fun LockSettingsScreen(config: LockConfig, locks: DeviceLocks, actions: ShellActions, insets: PaddingValues, startPreview: LockTheme? = null) {
    var preview by remember { mutableStateOf(startPreview) }
    BackHandler { if (preview != null) preview = null else actions.closeLockSettings() }

    preview?.let { theme ->
        ThemePreview(theme, config, onUse = {
            actions.setTheme(theme)
            preview = null
        }, onClose = { preview = null })
        return
    }

    AuroraBackground(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, insets.calculateTopPadding() + 8.dp, 16.dp, insets.calculateBottomPadding() + 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = actions::closeLockSettings) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "شاته") }
                    HSpace(4.dp)
                    Text("قفل او کوډ", style = MaterialTheme.typography.headlineMedium)
                }
            }
            item {
                Section("کوډ") {
                    GroupRow(
                        Icons.Rounded.Key, Brand.Violet, "کوډ بدل کړه",
                        "اوس: ${config.type.label}" + (if (config.type == LockType.PIN) "، ${config.length} رقمه" else "") + ". د بېرته راوستلو نوی کوډ هم درکول کېږي",
                        onClick = actions::changeCode,
                    ) { Chevron() }
                    if (config.type == LockType.PIN) {
                        GroupDivider()
                        GroupRow(Icons.Rounded.Dialpad, Brand.Sky, "ګډوډې تڼۍ", "شمېرې هر ځل ځای بدلوي، چې څوک یې د ګوتې له حرکته ونه پېژني") {
                            SoftSwitch(config.shuffle, actions::setShuffle)
                        }
                    }
                }
            }
            item {
                Section("د تلیفون قفلونه") {
                    if (locks.biometric || locks.biometricNotEnrolled) {
                        GroupRow(
                            Icons.Rounded.Fingerprint, Brand.Mint, biometricName(locks),
                            if (locks.biometricNotEnrolled) "په تلیفون کې لا ثبت نه دی — لومړی یې ثبت کړئ" else "اپ په یوه لمس خلاصوي",
                        ) { SoftSwitch(config.biometric && locks.biometric, actions::setBiometric) }
                        GroupDivider()
                    }
                    GroupRow(
                        Icons.Rounded.PhoneLocked, Brand.Sky, "د تلیفون خپل قفل",
                        if (locks.credential) "د تلیفون نقشه، شمېره یا پټنوم. پام: هر څوک چې هغه پېژني، تمرکز هم خلاصولی شي" else "ستاسو تلیفون لا قفل نه لري",
                    ) { SoftSwitch(config.deviceCredential && locks.credential, actions::setDeviceCredential) }
                    GroupDivider()
                    GroupRow(
                        Icons.Rounded.Security, Brand.Coral, "حساسې کړنې یوازې په کوډ",
                        "د ساتنې بندول، د ډالونو کمزوري کول او د کوډ بدلول په ګوته نه کېږي",
                    ) { SoftSwitch(config.codeForSensitive, actions::setCodeForSensitive) }
                }
            }
            item {
                Section("پخپله قفل کېدل") {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SquircleIcon(Icons.Rounded.LockClock, Brand.Amber)
                            HSpace(14.dp)
                            Text("له اپ څخه تر وتلو وروسته", style = MaterialTheme.typography.titleSmall)
                        }
                        VSpace(12.dp)
                        SegmentedPill(
                            autoLock.map { it.second },
                            autoLock.indexOfFirst { it.first == config.autoLockMs }.coerceAtLeast(0),
                            onSelect = { actions.setAutoLock(autoLock[it].first) },
                        )
                    }
                }
            }
            item {
                Section("د قفل بڼه") {
                    Box(Modifier.padding(14.dp)) {
                        ThemeGallery(
                            config.theme, config.photoVersion, MaterialTheme.colorScheme.onSurface,
                            onPick = { preview = it }, onPhoto = actions::pickPhoto,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePreview(theme: LockTheme, config: LockConfig, onUse: () -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        LockScreen(config, theme = theme, onSubmit = { EntryReply(false, "دا یوازې کتنه ده") })
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(14.dp).clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(theme.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(theme.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onClose) { Text("شاته") }
            Button(onClick = onUse) { Text("وکاروه") }
        }
    }
}
