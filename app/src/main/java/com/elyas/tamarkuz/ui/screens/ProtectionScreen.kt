package com.elyas.tamarkuz.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Castle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.PhoneLocked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.elyas.tamarkuz.BuildConfig
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.service.Protection
import com.elyas.tamarkuz.service.SetupItem
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.ui.components.Chevron
import com.elyas.tamarkuz.ui.components.CopyCommand
import com.elyas.tamarkuz.ui.components.DoneMark
import com.elyas.tamarkuz.ui.components.GroupDivider
import com.elyas.tamarkuz.ui.components.GroupRow
import com.elyas.tamarkuz.ui.components.HSpace
import com.elyas.tamarkuz.ui.components.LargeHeader
import com.elyas.tamarkuz.ui.components.Section
import com.elyas.tamarkuz.ui.components.SegmentedPill
import com.elyas.tamarkuz.ui.components.SoftCard
import com.elyas.tamarkuz.ui.components.SoftSwitch
import com.elyas.tamarkuz.ui.components.VSpace
import com.elyas.tamarkuz.ui.theme.Brand

private val minuteOptions = listOf(5, 10, 15, 30)

@Composable
fun ProtectionScreen(state: AppState, setup: SetupStatus, codeLength: Int, actions: ShellActions, insets: PaddingValues) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = insets.screen(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { LargeHeader("ساتنه", "تمرکز داسې ټینګ کړئ چې نه بندیږي او نه حذفیږي.") }
        item { LevelSteps(setup.level) }

        item {
            Section("۱ · بنسټیزه ساتنه") {
                Step(Icons.Rounded.PhoneLocked, Brand.Violet, "د زنګ څارونکی", "تمرکز د زنګونو د څارنې اپ وټاکئ", setup.screeningRole) { actions.setup(SetupItem.SCREENING_ROLE) }
                GroupDivider()
                Step(Icons.Rounded.PhoneDisabled, Brand.Sky, "د تلیفون اجازې", "د اړیکو زنګونه هم بندولو لپاره", setup.phone) { actions.setup(SetupItem.PHONE) }
                GroupDivider()
                Step(Icons.Rounded.Contacts, Brand.Mint, "اړیکې", "د «ناثبت شمېرې» قاعدې لپاره", setup.contacts) { actions.setup(SetupItem.CONTACTS) }
                GroupDivider()
                Step(
                    Icons.Rounded.AccessibilityNew, Brand.Coral, "د لاسرسي خدمت",
                    if (setup.accessibility) "د اپونو بندول او سخت حالت فعال دي"
                    else "که «محدود تنظیم» ولیدل شو: د اپ معلومات ← ⋮ ← اجازه",
                    setup.accessibility,
                ) { actions.setup(SetupItem.ACCESSIBILITY) }
                GroupDivider()
                Step(Icons.Rounded.NotificationsActive, Brand.Amber, "خبرتیاوې", "کله چې یو ډال بند شي خبر شئ", setup.notifications) { actions.setup(SetupItem.NOTIFICATIONS) }
                GroupDivider()
                Step(Icons.Rounded.BatteryChargingFull, Brand.Mint, "د بیټرۍ محدودیت لرې کړئ", "Android به تمرکز ونه وژني", setup.battery) { actions.setup(SetupItem.BATTERY) }
                GroupDivider()
                Step(Icons.Rounded.HourglassEmpty, Brand.Slate, "د ناکارول شوو اپونو پاکول", "Android به د تمرکز اجازې بېرته وانخلي", setup.hibernationExempt) { actions.setup(SetupItem.HIBERNATION) }
                if (setup.autostartAvailable) {
                    GroupDivider()
                    GroupRow(
                        Icons.Rounded.AutoMode, Brand.Magenta, "پخپله پیلېدل",
                        "ستاسو د تلیفون جوړونکي ځانګړی تنظیم: تمرکز روښانه کړئ",
                        onClick = { actions.setup(SetupItem.AUTOSTART) },
                    ) { Chevron() }
                }
            }
        }

        item {
            Section("۲ · سخت حالت") {
                Step(
                    Icons.Rounded.AdminPanelSettings, Brand.Violet, "د وسیلې مدیر",
                    "تر هغه چې دا فعال وي، تمرکز نشي حذف کیدای", setup.admin,
                ) { actions.setup(SetupItem.ADMIN) }
                GroupDivider()
                GroupRow(
                    Icons.Rounded.Gavel, Brand.Magenta, "سخت حالت",
                    "د تمرکز تنظیمات، د حذف کړکۍ او د لاسرسي پاڼه بندوي؛ د هر ډال بندول کوډ غواړي",
                ) { SoftSwitch(state.strictMode, actions::setStrictMode) }
            }
        }

        item { FortressSection(state, setup, actions) }

        item {
            Section("تنظیمات") {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        com.elyas.tamarkuz.ui.components.SquircleIcon(Icons.Rounded.Timer, Brand.Sky)
                        HSpace(14.dp)
                        Column {
                            Text("د خلاصون موده (دقیقې)", style = MaterialTheme.typography.titleSmall)
                            Text("د کوډ سره اپونه دومره وخت خلاص پاتې کیږي", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    VSpace(12.dp)
                    SegmentedPill(
                        minuteOptions.map { it.toString() },
                        minuteOptions.indexOf(state.unlockMinutes).coerceAtLeast(0),
                        onSelect = { actions.setUnlockMinutes(minuteOptions[it]) },
                    )
                }
                GroupDivider()
                GroupRow(
                    Icons.Rounded.Key, Brand.Violet, "ثابت کوډ",
                    "$codeLength رقمي. د بدلولو لپاره په GitHub کې APP_PASSCODE بدل کړئ او نوی APK جوړ کړئ.",
                )
                GroupDivider()
                GroupRow(Icons.Rounded.Lock, Brand.Slate, "اوس قفل یې کړه", onClick = actions::lockNow) { Chevron() }
            }
        }

        item {
            Section("خطرناکه برخه") {
                GroupRow(
                    Icons.Rounded.DeleteForever, Brand.Coral, "ټولې ساتنې لرې کړه",
                    "د حذف کولو مخکې: کلا، مدیر او سخت حالت ټول لرې کوي. کوډ غواړي.",
                    onClick = actions::releaseAll,
                ) { Chevron() }
            }
        }

        item {
            Text(
                "تمرکز ${BuildConfig.VERSION_NAME} · شخصي اپ، یوازې ستاسو لپاره",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Step(icon: ImageVector, tint: Color, title: String, subtitle: String, done: Boolean, onClick: () -> Unit) {
    GroupRow(icon, tint, title, subtitle, onClick = if (done) null else onClick) {
        if (done) DoneMark(true)
        else FilledTonalButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("فعال") }
    }
}

/** Three connected dots: basic, strict, fortress. */
@Composable
private fun LevelSteps(level: Int) {
    val names = listOf("بنسټیزه", "سخته", "کلا")
    SoftCard(padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            names.forEachIndexed { i, name ->
                val reached = level >= i + 1
                val color by animateColorAsState(if (reached) Brand.Violet else MaterialTheme.colorScheme.surfaceContainerHighest, label = "lvl")
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (reached) Brand.gradient else androidx.compose.ui.graphics.SolidColor(color))
                            .then(if (level == i + 1) Modifier.border(3.dp, Brand.Violet.copy(alpha = 0.25f), CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            when (i) { 0 -> Icons.Rounded.Shield; 1 -> Icons.Rounded.Gavel; else -> Icons.Rounded.Castle },
                            contentDescription = null,
                            tint = if (reached) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    VSpace(6.dp)
                    Text(
                        name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                        color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (i < names.lastIndex) {
                    Box(
                        Modifier
                            .weight(0.6f)
                            .padding(bottom = 22.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(if (level >= i + 2) Brand.Violet else MaterialTheme.colorScheme.surfaceContainerHighest)
                    )
                }
            }
        }
        VSpace(12.dp)
        Text(
            when (level) {
                3 -> "ستاسو تلیفون کلا شو: Android پخپله د تمرکز د حذف مخه نیسي او بند اپونه د سیسټم په کچه بند دي."
                2 -> "سخت حالت فعال دی. د بشپړې ساتنې لپاره کلا جوړه کړئ."
                1 -> "بنسټیزه ساتنه بشپړه ده. سخت حالت فعال کړئ چې څوک یې بند یا حذف نه کړي."
                else -> "لاندې ګامونه بشپړ کړئ چې ډالونه هیڅکله بند نه شي."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FortressSection(state: AppState, setup: SetupStatus, actions: ShellActions) {
    Section("۳ · کلا (Device Owner)") {
        if (setup.deviceOwner) {
            GroupRow(Icons.Rounded.Castle, Brand.Violet, "کلا فعاله ده", "حذف بند دی · اپونه د سیسټم په کچه بند دي · اجازې نشي اخیستل کیدای") { DoneMark(true) }
            GroupDivider()
            GroupRow(Icons.Rounded.RestartAlt, Brand.Coral, "فابریکي ریسیټ بند کړه", "څوک نشي کولای تلیفون پاک کړي او تمرکز له منځه یوسي") {
                SoftSwitch(state.blockFactoryReset, actions::setBlockFactoryReset)
            }
            GroupDivider()
            GroupRow(Icons.Rounded.Shield, Brand.Amber, "خوندي حالت (Safe mode) بند کړه", "په خوندي حالت کې ټول اپونه ودریږي") {
                SoftSwitch(state.blockSafeBoot, actions::setBlockSafeBoot)
            }
            GroupDivider()
            GroupRow(
                Icons.Rounded.Healing, Brand.Mint, "ځان رغونه",
                if (setup.selfRepair) "که لاسرسی بند شي، پخپله یې بیا فعالوي" else "لاندې دویم امر یو ځل وچلوئ",
            ) { DoneMark(setup.selfRepair) }
            if (!setup.selfRepair) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) { CopyCommand(Protection.ADB_SECURE_SETTINGS) }
            }
        } else {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "تر ټولو پیاوړې ساتنه. یو ځل د کمپیوټر سره جوړیږي، بیا Android پخپله د تمرکز د حذف او بندولو مخه نیسي، او بند اپونه پرته له لاسرسي خدمت څخه بندیږي.",
                    style = MaterialTheme.typography.bodySmall,
                )
                GuideStep(1, "د تلیفون تنظیمات ← د تلیفون په اړه ← «Build number» اووه ځله ټک کړئ.")
                GuideStep(2, "د پراختیا تنظیماتو کې «USB debugging» روښانه کړئ. (شیاومي: «USB debugging (Security settings)» هم.)")
                GuideStep(3, "تنظیمات ← حسابونه: ټول حسابونه (ګوګل، شیاومي، سامسونګ…) لنډمهاله لرې کړئ. له دې پرته امر نه چلیږي.")
                GuideStep(4, "په کمپیوټر کې د ګوګل «Platform Tools» ښکته کړئ، تلیفون په USB وتړئ او دا امر وچلوئ:")
                CopyCommand(Protection.ADB_DEVICE_OWNER)
                GuideStep(5, "اختیاري خو ګټور — ځان رغونه:")
                CopyCommand(Protection.ADB_SECURE_SETTINGS)
                GuideStep(6, "بیا خپل حسابونه بېرته زیات کړئ. «Success» ولیکل شو؟ کلا جوړه شوه.")
            }
        }
    }
}

@Composable
private fun GuideStep(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(Brand.Violet.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Text("$n", style = MaterialTheme.typography.labelMedium, color = Brand.Violet, fontWeight = FontWeight.Bold)
        }
        HSpace(10.dp)
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}
