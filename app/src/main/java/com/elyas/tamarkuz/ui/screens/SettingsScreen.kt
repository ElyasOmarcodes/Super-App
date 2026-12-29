package com.elyas.tamarkuz.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AppRegistration
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Castle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.PhoneLocked
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.elyas.tamarkuz.BuildConfig
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.security.DeviceLocks
import com.elyas.tamarkuz.security.LockConfig
import com.elyas.tamarkuz.security.LockType
import com.elyas.tamarkuz.service.Protection
import com.elyas.tamarkuz.service.DoorState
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
import com.elyas.tamarkuz.ui.components.SquircleIcon
import com.elyas.tamarkuz.ui.components.SubPage
import com.elyas.tamarkuz.ui.components.VSpace
import com.elyas.tamarkuz.ui.lock.EntryReply
import com.elyas.tamarkuz.ui.lock.LockScreen
import com.elyas.tamarkuz.ui.lock.LockTheme
import com.elyas.tamarkuz.ui.lock.ThemeGallery
import com.elyas.tamarkuz.ui.lock.keyIcon
import com.elyas.tamarkuz.ui.theme.Brand

/** Everything that is set once and then left alone, sorted by subject. Each row opens its own page. */
@Composable
fun SettingsScreen(state: AppState, setup: SetupStatus, lock: LockConfig, actions: ShellActions, insets: PaddingValues) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = insets.screen(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { LargeHeader("تنظیمات") }
        item {
            Section("قفل") {
                Link(Icons.Rounded.Key, Brand.Violet, "کوډ او خلاصول", "تمرکز خلاصېږي په: ${keysText(lock.keys)}") { actions.open(Route.Code) }
                GroupDivider()
                Link(Icons.Rounded.Palette, Brand.Magenta, "د قفل بڼه", "اوس: ${lock.theme.title}") { actions.open(Route.Design) }
                GroupDivider()
                Link(Icons.Rounded.AppRegistration, Brand.Sky, "د اپونو د قفل تنظیمات", "اپونه خلاصېږي په: ${keysText(state.lockKeys)}") { actions.open(Route.AppDefaults) }
                GroupDivider()
                val ready = setup.door == DoorState.READY
                Link(Icons.Rounded.DoorFront, Brand.Mint, "بې پردې قفل", if (ready) "اپ له ګوتې مخکې هیڅ نه پیلېږي" else "یوازې د ګوتې کړکۍ، پرته له پردې", done = ready) { actions.open(Route.Door) }
            }
        }
        item {
            Section("ساتنه") {
                val missing = setup.permissionsMissing
                Link(
                    Icons.Rounded.VerifiedUser, Brand.Mint, "اجازې",
                    when (missing) { 0 -> "ټولې ورکړل شوې"; 1 -> "یوه پاتې ده"; else -> "$missing پاتې دي" }, done = missing == 0,
                ) { actions.open(Route.Permissions) }
                GroupDivider()
                val awake = setup.battery && setup.hibernationExempt
                Link(
                    Icons.Rounded.MonitorHeart, Brand.Amber, "ویښ پاتې کېدل",
                    if (awake) "تلیفون به تمرکز نه ویده کوي" else "تلیفون یې ویده کولی شي", done = awake,
                ) { actions.open(Route.Awake) }
                GroupDivider()
                val guarded = setup.admin && setup.strict
                Link(
                    Icons.Rounded.AdminPanelSettings, Brand.Coral, "د حذف مخنیوی",
                    when {
                        guarded -> "سرپرست او سخت حالت فعال دي"
                        setup.admin -> "سرپرست فعال، سخت حالت بند"
                        else -> "سرپرستي لا فعاله نه ده"
                    },
                    done = guarded,
                ) { actions.open(Route.Guard) }
                GroupDivider()
                Link(
                    Icons.Rounded.Castle, Brand.Slate, "کلا", if (setup.deviceOwner) "فعاله ده" else "اختیاري · د کمپیوټر سره یو ځل جوړېږي",
                    done = setup.deviceOwner,
                ) { actions.open(Route.Fortress) }
            }
        }
        item {
            Section("نور") {
                GroupRow(Icons.Rounded.Lock, Brand.Slate, "تمرکز اوس قفل کړه", onClick = actions::lockNow)
                GroupDivider()
                Link(Icons.Rounded.DeleteForever, Brand.Coral, "د تمرکز لرې کول", "کله چې اپ نور نه غواړئ") { actions.open(Route.Remove) }
            }
        }
        item {
            Text(
                "تمرکز ${BuildConfig.VERSION_NAME} · شخصي اپ، یوازې ستاسو لپاره",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Link(icon: ImageVector, tint: Color, title: String, subtitle: String, done: Boolean = false, onClick: () -> Unit) {
    GroupRow(icon, tint, title, subtitle, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (done) DoneMark(true)
            Chevron()
        }
    }
}

private val autoLock = listOf(0L to "سمدستي", 60_000L to "1 دقیقه", 300_000L to "5 دقیقې")

/** How Tamarkuz itself is opened. */
@Composable
fun CodePage(config: LockConfig, locks: DeviceLocks, actions: ShellActions, insets: PaddingValues) {
    SubPage("کوډ او خلاصول", "دا د تمرکز د خپل قفل لپاره دي، او هر ځای چې تمرکز کوډ غواړي.", insets, actions::back) {
        item {
            Section("کوډ") {
                Link(
                    Icons.Rounded.Key, Brand.Violet, "کوډ بدل کړه",
                    "اوس: ${config.type.label}" + (if (config.type == LockType.PIN) "، ${config.length} رقمه" else "") + ". د بېرته راوستلو نوی کوډ هم درکول کېږي",
                    onClick = actions::changeCode,
                )
                if (config.type == LockType.PIN) {
                    GroupDivider()
                    GroupRow(Icons.Rounded.Dialpad, Brand.Sky, "ګډوډې تڼۍ", "شمېرې هر ځل ځای بدلوي، چې څوک یې د ګوتې له حرکته ونه پېژني") {
                        SoftSwitch(config.shuffle, actions::setShuffle)
                    }
                }
            }
        }
        item {
            Section("د کوډ تر څنګ") {
                listOf(UnlockKey.FINGER, UnlockKey.FACE, UnlockKey.PHONE).filter { locks.supports(it) }.forEachIndexed { i, key ->
                    if (i > 0) GroupDivider()
                    GroupRow(
                        keyIcon(key), if (locks.has(key)) keyTint(key) else Brand.Slate, key.label, keyNote(key, locks) ?: "تمرکز په یوه شېبه کې خلاصوي",
                        onClick = if (locks.notEnrolled(key)) actions::enrol else null,
                    ) { SoftSwitch(key in config.keys && locks.has(key)) { actions.setOwnKey(key, it) } }
                }
                GroupDivider()
                GroupRow(
                    Icons.Rounded.Security, Brand.Coral, "حساسې کړنې یوازې په کوډ",
                    "که روښانه وي، د ساتنې بندول او د کوډ بدلول په ګوته یا مخ نه کېږي",
                ) { SoftSwitch(config.codeForSensitive, actions::setCodeForSensitive) }
            }
        }
        item {
            Section("له وتلو وروسته پخپله قفل کېدل") {
                Box(Modifier.padding(14.dp)) {
                    SegmentedPill(
                        autoLock.map { it.second },
                        autoLock.indexOfFirst { it.first == config.autoLockMs }.coerceAtLeast(0),
                        onSelect = { actions.setAutoLock(autoLock[it].first) },
                    )
                }
            }
        }
    }
}

@Composable
fun DesignPage(config: LockConfig, actions: ShellActions, insets: PaddingValues, startPreview: LockTheme? = null) {
    var preview by remember { mutableStateOf(startPreview) }
    preview?.let { theme ->
        BackHandler { preview = null }
        ThemePreview(theme, config, onUse = {
            actions.setTheme(theme)
            preview = null
        }, onClose = { preview = null })
        return
    }
    SubPage("د قفل بڼه", "د کتلو لپاره پر هره بڼه ټک وکړئ. قفل شوي اپونه هم همدا بڼه لري.", insets, actions::back) {
        item {
            SoftCard(padding = 14.dp) {
                ThemeGallery(
                    config.theme, config.photoVersion, MaterialTheme.colorScheme.onSurface,
                    onPick = { preview = it }, onPhoto = actions::pickPhoto,
                )
            }
        }
    }
}

@Composable
fun PermissionsPage(setup: SetupStatus, actions: ShellActions, insets: PaddingValues) {
    SubPage("اجازې", "هره اجازه یو کار ته ده. پر «فعال» ټک وکړئ او د تلیفون په پاڼه کې یې ومنئ.", insets, actions::back) {
        item {
            Section("د زنګونو لپاره") {
                Step(Icons.Rounded.PhoneLocked, Brand.Violet, "د زنګ څارونکی", "تمرکز د زنګونو د څارنې اپ وټاکئ", setup.screeningRole) { actions.setup(SetupItem.SCREENING_ROLE) }
                GroupDivider()
                Step(Icons.Rounded.PhoneDisabled, Brand.Sky, "د تلیفون اجازې", "د اړیکو زنګونه هم بندولو لپاره", setup.phone) { actions.setup(SetupItem.PHONE) }
                GroupDivider()
                Step(Icons.Rounded.Contacts, Brand.Mint, "اړیکې", "اختیاري · د «ناثبت شمېرې» قاعدې لپاره", setup.contacts) { actions.setup(SetupItem.CONTACTS) }
            }
        }
        item {
            Section("د اپونو لپاره") {
                Step(
                    Icons.Rounded.AccessibilityNew, Brand.Coral, "د لاسرسي خدمت",
                    if (setup.accessibility) "د اپونو بندول، قفل او سخت حالت کار کوي"
                    else "که «محدود تنظیم» ولیدل شو: د اپ معلومات ← ⋮ ← اجازه",
                    setup.accessibility,
                ) { actions.setup(SetupItem.ACCESSIBILITY) }
            }
        }
        item {
            Section("د خبرولو لپاره") {
                Step(Icons.Rounded.NotificationsActive, Brand.Amber, "خبرتیاوې", "کله چې یو ډال بند شي خبر شئ", setup.notifications) { actions.setup(SetupItem.NOTIFICATIONS) }
            }
        }
    }
}

@Composable
fun AwakePage(setup: SetupStatus, actions: ShellActions, insets: PaddingValues) {
    SubPage("ویښ پاتې کېدل", "تلیفونونه هغه اپونه ویده کوي چې ډېر نه خلاصېږي. دلته یې مخه ونیسئ، او وګورئ چې تمرکز ویښ دی.", insets, actions::back) {
        val pulse = setup.pulse
        if (pulse.lastBeat > 0) item {
            Section("اوسنی حالت") {
                val awake = pulse.gapMs == 0L
                GroupRow(
                    Icons.Rounded.MonitorHeart, if (awake) Brand.Mint else Brand.Amber,
                    if (awake) "تمرکز ویښ دی" else "تمرکز ${pulse.gapMs / 3_600_000} ساعته غلی و",
                    if (awake) "وروستۍ کتنه: ${ago(System.currentTimeMillis() - pulse.lastBeat)}" else "تلیفون یې ویده کړی و. لاندې ګامونه وګورئ.",
                ) { DoneMark(awake) }
                GroupDivider()
                GroupRow(
                    Icons.Rounded.PowerSettingsNew, if (pulse.afterReboot) Brand.Mint else Brand.Slate,
                    if (pulse.afterReboot) "له ریسټارټ وروسته پخپله پیل شو" else "د ریسټارټ ازموینه",
                    if (pulse.afterReboot) "تاسو ته د اپ د خلاصولو اړتیا نه وه" else "تلیفون یو ځل بند او روښانه کړئ، بیا دلته وګورئ",
                ) { DoneMark(pulse.afterReboot) }
            }
        }
        item {
            Section("ګامونه") {
                Step(Icons.Rounded.BatteryChargingFull, Brand.Mint, "د بیټرۍ محدودیت لرې کړئ", "Android به تمرکز ونه وژني", setup.battery) { actions.setup(SetupItem.BATTERY) }
                GroupDivider()
                Step(Icons.Rounded.HourglassEmpty, Brand.Slate, "د ناکارول شوو اپونو پاکول", "Android به د تمرکز اجازې بېرته وانخلي", setup.hibernationExempt) { actions.setup(SetupItem.HIBERNATION) }
                if (setup.autostartAvailable) {
                    GroupDivider()
                    Link(
                        Icons.Rounded.AutoMode, Brand.Magenta,
                        if (setup.samsungSleep) "هیڅکله نه ویده کېدونکي اپونه" else "پخپله پیلېدل",
                        if (setup.samsungSleep) "سامسونګ اپونه له 3 ورځو وروسته ویده کوي. په دې لیست کې + ووهئ او تمرکز زیات کړئ"
                        else "ستاسو د تلیفون جوړونکي ځانګړی تنظیم: تمرکز روښانه کړئ",
                    ) { actions.setup(SetupItem.AUTOSTART) }
                }
            }
        }
    }
}

@Composable
fun GuardPage(state: AppState, setup: SetupStatus, actions: ShellActions, insets: PaddingValues) {
    SubPage("د حذف مخنیوی", "داسې یې کړئ چې تمرکز په یوه کمزورې شېبه کې بند یا حذف نه شي.", insets, actions::back) {
        item { LevelSteps(setup.level) }
        item { AdminCard(setup.admin) { actions.setup(SetupItem.ADMIN) } }
        item {
            Section(null) {
                GroupRow(
                    Icons.Rounded.Gavel, Brand.Magenta, "سخت حالت",
                    "د تمرکز تنظیمات، د حذف کړکۍ او د لاسرسي پاڼه بندوي؛ د هر ډال بندول تایید غواړي",
                ) { SoftSwitch(state.strictMode, actions::setStrictMode) }
            }
        }
        if (!setup.deviceOwner) item {
            Section(null) { Link(Icons.Rounded.Castle, Brand.Slate, "تر دې هم پیاوړې: کلا", "د کمپیوټر سره یو ځل جوړېږي") { actions.open(Route.Fortress) } }
        }
    }
}

/** Setting up the lock that needs no curtain, one step after another. */
@Composable
fun DoorPage(setup: SetupStatus, actions: ShellActions, insets: PaddingValues) {
    val door = setup.door
    SubPage("بې پردې قفل", "پر قفل اپ چې ټک وکړئ، اپ هیڅ نه پیلېږي. یوازې د ګوتې کړکۍ راځي، او اپ له سم ځواب وروسته خلاصېږي.", insets, actions::back) {
        if (door == DoorState.READY) {
            item {
                Section(null) {
                    GroupRow(Icons.Rounded.DoorFront, Brand.Mint, "فعال دی", if (setup.accessibility) "قفل اپونه اوس له پیل مخکې درول کېږي" else "د لاسرسي خدمت هم فعال کړئ، له هغه پرته کار نه کوي") { DoneMark(setup.accessibility) }
                }
            }
        } else {
            item {
                Section("درې ګامونه") {
                    Step(Icons.Rounded.Download, Brand.Sky, "۱. شیزوکو ونصبوئ", "وړیا اپ، په انګلیسي نوم یې Shizuku دی", done = door != DoorState.MISSING, onClick = actions::door)
                    GroupDivider()
                    Step(Icons.Rounded.PlayArrow, Brand.Violet, "۲. شیزوکو چالان کړئ", if (door == DoorState.MISSING) "لومړی یې ونصبوئ" else "لارښود یې لاندې دی", done = door == DoorState.UNASKED || door == DoorState.STARTING, onClick = actions::door)
                    GroupDivider()
                    Step(Icons.Rounded.Key, Brand.Amber, "۳. تمرکز ته اجازه ورکړئ", if (door == DoorState.STARTING) "پیلېږي…" else "په کړکۍ کې «Allow all the time» ووهئ", done = door == DoorState.STARTING, onClick = actions::door)
                }
            }
            item {
                Section("شیزوکو څنګه چالانېږي؟") {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GuideStep(1, "تلیفون له Wi‑Fi سره وصل کړئ.")
                        GuideStep(2, "د تلیفون تنظیمات ← About phone ← Software information ← پر «Build number» اووه ځله ټک وکړئ.")
                        GuideStep(3, "د پراختیا په تنظیماتو کې «USB debugging» او «Wireless debugging» دواړه روښانه کړئ.")
                        FilledTonalButton(onClick = actions::openDeveloper) { Text("د پراختیا تنظیمات خلاص کړه") }
                        GuideStep(4, "په شیزوکو کې «Pairing» ووهئ. بیا په «Wireless debugging» کې «Pair device with pairing code» ووهئ.")
                        GuideStep(5, "شپږ رقمي شمېره د شیزوکو په خبرتیا کې ولیکئ.")
                        GuideStep(6, "بېرته شیزوکو ته راشئ، «Start» ووهئ، او بیا دلته ګام ۳ وکړئ.")
                    }
                }
            }
        }
        item {
            Section("پوه شئ") {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "• چې تلیفون بیا چالان شي، شیزوکو هم باید بیا چالان شي. په Android 13 او پورته کې یې په خپلو تنظیماتو کې «Start on boot» روښانه کړئ، نو پر خپل Wi‑Fi پخپله چالانېږي.\n\n• تر هغه چې شیزوکو ویده وي، تمرکز پخپله پخوانۍ پرده کاروي. اپونه هیڅکله بې‌قفله نه پاتې کېږي.\n\n• که اپ د وروستیو اپونو له لیست یا له خبرتیا څخه خلاص کړئ، هلته لا هم پرده راځي.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun FortressPage(state: AppState, setup: SetupStatus, actions: ShellActions, insets: PaddingValues) {
    SubPage("کلا", if (setup.deviceOwner) "Android پخپله د تمرکز ساتنه کوي." else null, insets, actions::back) {
        item { Fortress(state, setup, actions) }
    }
}

@Composable
private fun Fortress(state: AppState, setup: SetupStatus, actions: ShellActions) {
    Section(null) {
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
fun RemovePage(actions: ShellActions, insets: PaddingValues) {
    SubPage("د تمرکز لرې کول", null, insets, actions::back) {
        item {
            SoftCard {
                Text("دا به لرې شي:", style = MaterialTheme.typography.titleSmall)
                VSpace(6.dp)
                Text(
                    "• کلا، سرپرستي او سخت حالت\n• وروسته به تمرکز د نورو اپونو په څېر حذف کېدای شي\n\nستاسو لیستونه او کوډ تر هغه پاتې کېږي چې اپ حذف کړئ.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                VSpace(16.dp)
                Button(
                    onClick = actions::releaseAll, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Brand.Coral),
                ) { Text("ټولې ساتنې لرې کړه") }
            }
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

/** The administrator role gets its own card: it is the one switch that stops uninstalling, force-stopping and sleeping at once. */
@Composable
private fun AdminCard(active: Boolean, onActivate: () -> Unit) {
    SoftCard(onClick = if (active) null else onActivate) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SquircleIcon(Icons.Rounded.AdminPanelSettings, if (active) Brand.Mint else Brand.Violet, size = 46.dp)
            HSpace(14.dp)
            Column(Modifier.weight(1f)) {
                Text("د وسیلې سرپرست", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (active) "فعال دی. که څوک یې حذف کوي، Android لومړی د سرپرستۍ بندول غواړي."
                    else "تمرکز سرپرست کړئ، چې حذف، په زوره بندول او ویده کېدل ونشي.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (active) {
                HSpace(10.dp)
                DoneMark(true)
            }
        }
        if (!active) {
            VSpace(12.dp)
            Button(onClick = onActivate, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) { Text("سرپرستي فعاله کړه") }
        }
    }
}

private fun ago(ms: Long): String {
    val min = ms / 60_000
    return when {
        min < 1 -> "همدا اوس"
        min < 60 -> "$min دقیقې مخکې"
        else -> "${min / 60} ساعته مخکې"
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

@Composable
private fun ThemePreview(theme: LockTheme, config: LockConfig, onUse: () -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        LockScreen(config, theme = theme, picture = true, keys = if (theme == LockTheme.ONEUI) setOf(UnlockKey.CODE, UnlockKey.FINGER, UnlockKey.FACE) else setOf(UnlockKey.CODE), onSubmit = { EntryReply(false, "دا یوازې کتنه ده") })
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
