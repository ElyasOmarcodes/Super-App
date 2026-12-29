package com.elyas.tamarkuz.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AppBlocking
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.data.Relock
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.security.CodeRules
import com.elyas.tamarkuz.security.DeviceLocks
import com.elyas.tamarkuz.service.SetupItem
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.ui.components.AppIcon
import com.elyas.tamarkuz.ui.components.Chevron
import com.elyas.tamarkuz.ui.components.ChoiceRow
import com.elyas.tamarkuz.ui.components.GroupDivider
import com.elyas.tamarkuz.ui.components.GroupRow
import com.elyas.tamarkuz.ui.components.HSpace
import com.elyas.tamarkuz.ui.components.IconBubble
import com.elyas.tamarkuz.ui.components.LargeHeader
import com.elyas.tamarkuz.ui.components.NeedCard
import com.elyas.tamarkuz.ui.components.Section
import com.elyas.tamarkuz.ui.components.SegmentedPill
import com.elyas.tamarkuz.ui.components.SoftCard
import com.elyas.tamarkuz.ui.components.SoftSwitch
import com.elyas.tamarkuz.ui.components.SubPage
import com.elyas.tamarkuz.ui.components.VSpace
import com.elyas.tamarkuz.ui.lock.keyIcon
import com.elyas.tamarkuz.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun ruleIcon(rule: AppRule): ImageVector = when (rule) {
    AppRule.OPEN -> Icons.Rounded.LockOpen
    AppRule.LOCK -> Icons.Rounded.Lock
    AppRule.TIMED -> Icons.Rounded.Timer
    AppRule.BLOCK -> Icons.Rounded.Block
}

fun ruleTint(rule: AppRule): Color = when (rule) {
    AppRule.OPEN -> Brand.Slate
    AppRule.LOCK -> Brand.Violet
    AppRule.TIMED -> Brand.Amber
    AppRule.BLOCK -> Brand.Coral
}

private fun shortKey(key: UnlockKey) = when (key) {
    UnlockKey.CODE -> "کوډ"
    UnlockKey.FINGER -> "ګوته"
    UnlockKey.FACE -> "مخ"
    UnlockKey.PHONE -> "د تلیفون قفل"
}

fun keysText(keys: Set<UnlockKey>) = UnlockKey.entries.filter { it in keys }.joinToString("، ", transform = ::shortKey)

private fun BlockedApp.installedPkg(installed: Set<String>) = packages.firstOrNull { it in installed }

/** Which apps may open: one half for apps that distract, one for apps that are private. */
@Composable
fun AppsScreen(locked: Boolean, state: AppState, setup: SetupStatus, installed: Set<String>, actions: ShellActions, insets: PaddingValues) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = insets.screen(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { LargeHeader("اپونه") }
        item {
            SegmentedPill(listOf("بند اپونه", "قفل اپونه"), if (locked) 1 else 0, onSelect = { actions.openApps(it == 1) })
        }
        if (!setup.accessibility) item {
            NeedCard("یو ګام پاتې دی", "د لاسرسي خدمت پرته تمرکز نه پوهېږي چې کوم اپ خلاصېږي.", "فعال") { actions.setup(SetupItem.ACCESSIBILITY) }
        }
        item {
            val on = if (locked) state.lockShield else state.appShield
            Section(null) {
                GroupRow(
                    if (locked) Icons.Rounded.Lock else Icons.Rounded.AppBlocking, if (locked) Brand.Violet else Brand.Coral,
                    if (locked) "د اپونو قفل" else "د اپونو بندول",
                    if (locked) "اپ خلاصېږي، خو یوازې ستاسو په کوډ، ګوته یا مخ" else "د پام ګډوډوونکي اپونه، حتی که وروسته نصب شي",
                ) { SoftSwitch(on, if (locked) actions::setLockShield else actions::setAppShield) }
            }
        }
        item {
            Button(
                onClick = { actions.open(Route.AddApps(if (locked) AppRule.LOCK else AppRule.BLOCK)) },
                shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(vertical = 13.dp), modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                HSpace(8.dp)
                Text(if (locked) "اپ قفل کړه" else "اپ بند کړه")
            }
        }

        val timed = state.apps.count { it.rule == AppRule.TIMED }
        if (locked && timed > 0) item {
            NeedCard(
                "$timed اپونه محدود وخت لري", "دا له ${state.unlockMinutes} دقیقو وروسته بندېږي، که څه هم پکې یاست. که یوازې قفل غواړئ، ټک وکړئ.", "قفل کړه", actions::lockTimed,
            )
        }

        val mine = if (locked) state.locked else state.blocked
        val (here, absent) = mine.partition { it.installedPkg(installed) != null }
        if (mine.isEmpty()) item { EmptyApps(locked) }
        if (here.isNotEmpty()) item {
            Section("په دې تلیفون کې · ${here.size}") { AppRows(here, state, installed, actions) }
        }
        if (absent.isNotEmpty()) item {
            Folded("لا نصب نه دي · ${absent.size}", if (locked) "له نصبېدو سره سم به قفل وي" else "که نصب شي، سمدستي به بند وي", start = here.isEmpty()) {
                AppRows(absent, state, installed, actions)
            }
        }
        val open = state.apps.filter { it.rule == AppRule.OPEN }
        if (!locked && open.isNotEmpty()) item {
            Folded("خلاص پرېښودل شوي · ${open.size}", "تمرکز ورسره کار نه لري", icon = Icons.Rounded.LockOpen) { AppRows(open, state, installed, actions) }
        }
    }
}

@Composable
private fun EmptyApps(locked: Boolean) {
    SoftCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            IconBubble(if (locked) Icons.Rounded.Lock else Icons.Rounded.AppBlocking, if (locked) Brand.Violet else Brand.Coral, size = 60.dp)
            VSpace(12.dp)
            Text(if (locked) "لا کوم اپ قفل نه دی" else "لا کوم اپ بند نه دی", style = MaterialTheme.typography.titleSmall)
            Text(
                if (locked) "ګالري، پیغامونه، بانک یا هر بل شخصي اپ قفل کړئ." else "هغه اپونه بند کړئ چې ستاسو وخت خوري.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
        }
    }
}

/** A group that stays closed until it is wanted, so long lists do not bury short ones. */
@Composable
private fun Folded(title: String, subtitle: String, start: Boolean = false, icon: ImageVector = Icons.Rounded.HistoryToggleOff, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(start) }
    Section(null) {
        GroupRow(icon, Brand.Slate, title, subtitle, onClick = { open = !open }) {
            Icon(if (open) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
        AnimatedVisibility(open) {
            Column {
                GroupDivider()
                content()
            }
        }
    }
}

@Composable
private fun AppRows(apps: List<BlockedApp>, state: AppState, installed: Set<String>, actions: ShellActions) {
    apps.sortedBy { it.label.lowercase() }.forEachIndexed { i, app ->
        if (i > 0) GroupDivider()
        Row(
            Modifier.fillMaxWidth().clickable { actions.open(Route.App(app.id)) }.padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app.installedPkg(installed), app.label, Color(app.color), size = 40.dp)
            HSpace(13.dp)
            Column(Modifier.weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(ruleIcon(app.rule), contentDescription = null, tint = ruleTint(app.rule), modifier = Modifier.size(14.dp))
                    HSpace(5.dp)
                    Text(
                        when (app.rule) {
                            AppRule.LOCK -> keysText(state.keysFor(app))
                            AppRule.TIMED -> "${state.unlockMinutes} دقیقې · ${keysText(state.keysFor(app))}"
                            else -> app.rule.label
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    )
                }
            }
            Chevron()
        }
    }
}

/** Everything about one app: its rule, its keys, when it locks again. */
@Composable
fun AppPage(id: String, state: AppState, installed: Set<String>, locks: DeviceLocks, actions: ShellActions, insets: PaddingValues) {
    val app = state.apps.firstOrNull { it.id == id }
    SubPage(app?.label ?: "اپ", null, insets, actions::back) {
        if (app == null) return@SubPage
        val pkg = app.installedPkg(installed)
        item {
            SoftCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(pkg, app.label, Color(app.color), size = 56.dp)
                    HSpace(14.dp)
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.titleMedium)
                        Text(pkg ?: app.packages.first(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (pkg == null) Text("لا نصب نه دی — قاعده به له نصبېدو سره سم پلې شي", style = MaterialTheme.typography.bodySmall, color = Brand.Amber)
                    }
                }
            }
        }
        item {
            val blocked = app.rule == AppRule.TIMED || app.rule == AppRule.BLOCK
            Section("دا اپ") {
                ChoiceRow(ruleIcon(AppRule.OPEN), ruleTint(AppRule.OPEN), "خلاص", "هیڅ محدودیت نشته", app.rule == AppRule.OPEN) { actions.setRule(app, AppRule.OPEN) }
                GroupDivider()
                ChoiceRow(
                    ruleIcon(AppRule.LOCK), ruleTint(AppRule.LOCK), "قفل", "په کیلي خلاصېږي. تر څو چې پکې یاست، بیا نه قفلېږي", app.rule == AppRule.LOCK,
                ) { actions.setRule(app, AppRule.LOCK) }
                GroupDivider()
                ChoiceRow(ruleIcon(AppRule.BLOCK), ruleTint(AppRule.BLOCK), "بند", "د تمرکز لپاره، چې وخت مو ونه خوري", blocked) {
                    if (!blocked) actions.setRule(app, AppRule.BLOCK)
                }
            }
        }
        if (app.rule == AppRule.TIMED || app.rule == AppRule.BLOCK) item {
            Section("څومره بند وي؟") {
                ChoiceRow(ruleIcon(AppRule.BLOCK), ruleTint(AppRule.BLOCK), "مطلق بند", "هیڅ نه خلاصېږي، حتی په کوډ", app.rule == AppRule.BLOCK) {
                    actions.setRule(app, AppRule.BLOCK)
                }
                GroupDivider()
                ChoiceRow(
                    ruleIcon(AppRule.TIMED), ruleTint(AppRule.TIMED), "محدود وخت", "په کیلي خلاصېږي، خو له ${state.unlockMinutes} دقیقو وروسته بېرته بندېږي",
                    app.rule == AppRule.TIMED,
                ) { actions.setRule(app, AppRule.TIMED) }
                if (app.rule == AppRule.TIMED) {
                    GroupDivider()
                    Column(Modifier.padding(14.dp)) {
                        SegmentedPill(
                            minuteOptions.map { "$it دقیقې" }, minuteOptions.indexOf(state.unlockMinutes).coerceAtLeast(0),
                            onSelect = { actions.setUnlockMinutes(minuteOptions[it]) },
                        )
                        VSpace(8.dp)
                        Text("دا وخت د ټولو «محدود وخت» اپونو لپاره یو دی.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (app.rule == AppRule.LOCK || app.rule == AppRule.TIMED) {
            item {
                Section("په څه خلاص شي؟") {
                    GroupRow(
                        Icons.Rounded.Tune, Brand.Slate, "د ټولو اپونو په څېر", "عمومي انتخاب: ${keysText(state.lockKeys)}",
                    ) { SoftSwitch(app.keys == null) { follow -> actions.setAppKeys(app, if (follow) null else state.lockKeys) } }
                    app.keys?.let { keys ->
                        GroupDivider()
                        KeyRows(keys, locks, actions::enrol) { actions.setAppKeys(app, it) }
                    }
                }
            }
        }
        if (app.rule == AppRule.LOCK) item {
            Section("چې اپ بند کړئ، کله بیا قفل شي؟") {
                RelockRows(app.relock, state.lockRelock) { actions.setAppRelock(app, it) }
            }
        }
        if (app.rule == AppRule.TIMED && pkg != null) item {
            Section(null) {
                GroupRow(Icons.Rounded.PlayArrow, Brand.Mint, "اوس یې خلاص کړه", "د ${state.unlockMinutes} دقیقو لپاره", onClick = { actions.openTimed(app) }) { Chevron() }
            }
        }
        if (app.isCustom) item {
            Section(null) {
                GroupRow(Icons.Rounded.DeleteOutline, Brand.Coral, "له لیسته یې لرې کړه", onClick = { actions.removeApp(app.id) }) { Chevron() }
            }
        }
    }
}

/** A switch for each key. The last one stays on: an app without a key could never be opened. */
@Composable
fun KeyRows(keys: Set<UnlockKey>, locks: DeviceLocks, onEnrol: () -> Unit, onChange: (Set<UnlockKey>) -> Unit) {
    val offered = UnlockKey.entries.filter { locks.supports(it) }
    offered.forEachIndexed { i, key ->
        if (i > 0) GroupDivider()
        val ready = locks.has(key)
        GroupRow(
            keyIcon(key), if (ready) keyTint(key) else Brand.Slate, key.label, keyNote(key, locks),
            onClick = if (locks.notEnrolled(key)) onEnrol else null,
        ) {
            SoftSwitch(key in keys && ready) { on ->
                when {
                    !ready && on -> onEnrol()
                    on -> onChange(keys + key)
                    (keys - key).any { locks.has(it) } -> onChange(keys - key)
                }
            }
        }
    }
    val hint = when {
        UnlockKey.FACE in keys && UnlockKey.FINGER !in keys && locks.finger ->
            "Android اپونو ته اجازه نه ورکوي چې یوازې مخ وغواړي. ستاسو په تلیفون کې ښايي ګوته هم ومنل شي."
        keys.filter { locks.has(it) }.size == 1 -> "یوازې همدا یوه کیلي ده. که یې ګوته یا مخ بدل شي، ستاسو کوډ به یې ځای ونیسي."
        else -> null
    }
    if (hint != null) {
        GroupDivider()
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
    }
}

fun keyTint(key: UnlockKey) = when (key) {
    UnlockKey.CODE -> Brand.Violet
    UnlockKey.FINGER -> Brand.Mint
    UnlockKey.FACE -> Brand.Sky
    UnlockKey.PHONE -> Brand.Amber
}

fun keyNote(key: UnlockKey, locks: DeviceLocks) = when {
    locks.notEnrolled(key) -> "په تلیفون کې لا ثبت نه دی — د ثبتولو لپاره ټک وکړئ"
    key == UnlockKey.CODE -> "هغه کوډ چې تاسو په تمرکز کې جوړ کړی"
    key == UnlockKey.PHONE && !locks.credential -> "ستاسو تلیفون لا قفل نه لري"
    key == UnlockKey.PHONE -> "هر څوک چې د تلیفون کوډ پېژني، خلاصولی یې شي"
    else -> null
}

@Composable
private fun RelockRows(selected: Relock?, general: Relock, onPick: (Relock?) -> Unit) {
    ChoiceRow(Icons.Rounded.Tune, Brand.Slate, "د ټولو اپونو په څېر", "عمومي انتخاب: ${general.label}", selected == null) { onPick(null) }
    Relock.entries.forEach { r ->
        GroupDivider()
        ChoiceRow(Icons.Rounded.Schedule, Brand.Sky, r.label, null, selected == r) { onPick(r) }
    }
}

/** What every locked app does unless it has its own choice. */
@Composable
fun AppDefaultsPage(state: AppState, locks: DeviceLocks, actions: ShellActions, insets: PaddingValues) {
    SubPage("د اپونو د قفل تنظیمات", "دا د ټولو قفل اپونو لپاره دي. تر څو چې په اپ کې یاست، هېڅکله نه قفلېږي. هر اپ خپل جلا انتخاب هم درلودای شي.", insets, actions::back) {
        item {
            Section("اپونه په څه خلاصېږي؟") { KeyRows(state.lockKeys, locks, actions::enrol, actions::setDefaultKeys) }
        }
        item {
            Section("چې قفل اپ بند کړئ، کله بیا قفل شي؟") {
                Relock.entries.forEachIndexed { i, r ->
                    if (i > 0) GroupDivider()
                    ChoiceRow(Icons.Rounded.Schedule, Brand.Sky, r.label, null, state.lockRelock == r) { actions.setDefaultRelock(r) }
                }
            }
        }
    }
}

private val minuteOptions = listOf(5, 10, 15, 30)

/** Pick any number of the phone's apps at once, or name one that is not installed yet. */
@Composable
fun AddAppsPage(
    rule: AppRule,
    state: AppState,
    actions: ShellActions,
    insets: PaddingValues,
    known: List<InstalledApp>? = null,
    startTab: Int = 0,
    startPicked: Set<String> = emptySet(),
    startPackage: String = "",
) {
    val locking = rule == AppRule.LOCK
    val loaded by produceState(known) { if (value == null) value = withContext(Dispatchers.IO) { actions.loadInstalled() } }
    var tab by remember { mutableIntStateOf(startTab) }
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(startPicked) }
    var text by remember { mutableStateOf(startPackage) }
    var name by remember { mutableStateOf("") }

    fun sameRule(pkg: String) = state.apps.firstOrNull { pkg in it.packages }?.rule == rule
    val typed = CodeRules.parsePackage(text)
    val choice = when {
        tab == 0 -> loaded.orEmpty().filter { it.pkg in picked }
        typed == null || sameRule(typed) -> emptyList()
        else -> {
            val label = loaded?.firstOrNull { it.pkg == typed }?.label ?: name.trim().ifBlank { typed.substringAfterLast('.') }
            listOf(InstalledApp(label, typed))
        }
    }

    SubPage(
        if (locking) "اپونه قفل کړئ" else "اپونه بند کړئ", null, insets, actions::back,
        footer = {
            Button(
                onClick = { actions.addApps(choice, rule) }, enabled = choice.isNotEmpty(),
                shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(vertical = 15.dp), modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    when {
                        choice.isEmpty() && tab == 0 -> "اپونه وټاکئ"
                        locking -> "${choice.size} اپ قفل کړه"
                        else -> "${choice.size} اپ بند کړه"
                    }
                )
            }
        },
    ) {
        item { SegmentedPill(listOf("نصب شوي اپونه", "د پکیج نوم"), tab, onSelect = { tab = it }) }
        if (tab == 1) {
            item {
                PackageForm(text, { text = it }, name, { name = it }, typed, already = typed != null && sameRule(typed), locking)
            }
            return@SubPage
        }
        item { SearchField(query) { query = it } }
        val list = loaded
        if (list == null) {
            item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            return@SubPage
        }
        val shown = list.filter { !sameRule(it.pkg) && (query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true)) }
        items(shown, key = { it.pkg }) { app ->
            val on = app.pkg in picked
            Section(null) {
                Row(
                    Modifier.fillMaxWidth().clickable { picked = if (on) picked - app.pkg else picked + app.pkg }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app.pkg, app.label, Brand.Violet, size = 40.dp)
                    HSpace(13.dp)
                    Column(Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        val now = state.apps.firstOrNull { app.pkg in it.packages && it.rule != AppRule.OPEN }
                        if (now != null) Text("اوس: ${now.rule.label}", style = MaterialTheme.typography.bodySmall, color = ruleTint(now.rule))
                    }
                    Icon(
                        if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, contentDescription = null,
                        tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PackageForm(
    text: String, onText: (String) -> Unit, name: String, onName: (String) -> Unit, pkg: String?, already: Boolean, locking: Boolean,
) {
    SoftCard {
        Text(
            "هغه اپ چې لا نصب نه دی هم زیاتولی شئ. هر وخت چې نصب شي، سمدستي به ${if (locking) "قفل" else "بند"} وي.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        VSpace(12.dp)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = text, onValueChange = onText, placeholder = { Text("com.example.app") }, singleLine = true,
                isError = text.isNotBlank() && pkg == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            )
        }
        VSpace(6.dp)
        Text(
            when {
                already -> "دا اپ لا له مخکې په لیست کې دی."
                pkg != null -> "سم دی: $pkg"
                text.isNotBlank() -> "دا سم پکیج نوم نه دی. بڼه یې داسې ده: com.example.app"
                else -> "د پکیج نوم ولیکئ، یا د Play Store لینک دلته ونښلوئ."
            },
            style = MaterialTheme.typography.bodySmall,
            color = when {
                already || (text.isNotBlank() && pkg == null) -> MaterialTheme.colorScheme.tertiary
                pkg != null -> Brand.Mint
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        VSpace(12.dp)
        OutlinedTextField(
            value = name, onValueChange = onName, label = { Text("نوم (اختیاري)") }, singleLine = true,
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text("لټون…") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
