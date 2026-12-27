package com.elyas.tamarkuz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.elyas.tamarkuz.security.CodeRules
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.BlockMode
import com.elyas.tamarkuz.data.BlockedApp
import com.elyas.tamarkuz.data.InstalledApp
import com.elyas.tamarkuz.ui.components.AppIcon
import com.elyas.tamarkuz.ui.components.GroupDivider
import com.elyas.tamarkuz.ui.components.HSpace
import com.elyas.tamarkuz.ui.components.LargeHeader
import com.elyas.tamarkuz.ui.components.Pill
import com.elyas.tamarkuz.ui.components.Section
import com.elyas.tamarkuz.ui.components.SegmentedPill
import com.elyas.tamarkuz.ui.components.SoftSwitch
import com.elyas.tamarkuz.ui.components.VSpace
import com.elyas.tamarkuz.ui.theme.Brand

@Composable
fun AppsScreen(state: AppState, installed: Set<String>, actions: ShellActions, insets: PaddingValues) {
    var showPicker by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val anyInstalled = state.apps.any { a -> a.packages.any { it in installed } }
    var filter by remember { mutableIntStateOf(if (anyInstalled) 0 else 1) }

    fun BlockedApp.installedPkg() = packages.firstOrNull { it in installed }
    val shown = state.apps
        .filter { filter == 1 || it.installedPkg() != null || it.isCustom }
        .filter { query.isBlank() || it.label.contains(query, true) || it.packages.any { p -> p.contains(query, true) } }
        .sortedByDescending { it.installedPkg() != null }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = insets.screen(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            LargeHeader("اپونه", "${state.apps.count { it.enabled }} اپونه بند دي — اوس یا وروسته که نصب شي.") {
                RoundAction(Icons.Rounded.Add) { showPicker = true }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("د اپونو ډال", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(start = 6.dp))
                SoftSwitch(state.appShield, actions::setAppShield)
            }
        }
        item { SearchField(query) { query = it } }
        item {
            SegmentedPill(listOf("نصب شوي", "ټول"), filter, onSelect = { filter = it })
        }
        item {
            Section(null) {
                if (shown.isEmpty()) {
                    Text(
                        "هیڅ اپ ونه موندل شو.",
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                shown.forEachIndexed { i, app ->
                    if (i > 0) GroupDivider()
                    AppRow(
                        app = app,
                        installedPkg = app.installedPkg(),
                        onEnabled = { actions.setAppEnabled(app.id, it) },
                        onMode = { actions.setAppMode(app.id, it) },
                        onOpen = { actions.openUnlocked(app) },
                        onRemove = { actions.removeApp(app.id) },
                    )
                }
            }
        }
    }

    if (showPicker) {
        AddAppDialog(
            apps = remember { actions.loadInstalled() }.filter { i -> state.apps.none { i.pkg in it.packages } },
            blocked = state.apps,
            onDismiss = { showPicker = false },
            onAdd = { app, mode ->
                actions.addApp(app, mode)
                filter = 1
                showPicker = false
            },
        )
    }
}

@Composable
fun RoundAction(icon: ImageVector, onClick: () -> Unit) {
    Box(
        Modifier
            .size(46.dp)
            .shadow(10.dp, CircleShape, ambientColor = Color(0x337F52FF), spotColor = Color(0x337F52FF))
            .clip(CircleShape)
            .background(Brand.gradient)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White)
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

@Composable
private fun AppRow(
    app: BlockedApp,
    installedPkg: String?,
    onEnabled: (Boolean) -> Unit,
    onMode: (BlockMode) -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(installedPkg, app.label, Color(app.color))
            HSpace(12.dp)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    if (installedPkg != null) {
                        HSpace(6.dp)
                        Pill("نصب", Brand.Coral)
                    } else if (app.isCustom) {
                        HSpace(6.dp)
                        Pill("نصب ته منتظر", Brand.Amber)
                    }
                }
                Text(
                    app.packages.first(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (app.isCustom) {
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "لرې کول", tint = MaterialTheme.colorScheme.tertiary)
                }
            }
            SoftSwitch(app.enabled, onEnabled)
        }
        if (app.enabled) {
            VSpace(10.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ModeChip("مطلق بند", Icons.Rounded.Block, app.mode == BlockMode.ABSOLUTE, Brand.Coral) { onMode(BlockMode.ABSOLUTE) }
                ModeChip("د کوډ سره", Icons.Rounded.Key, app.mode == BlockMode.CODE, Brand.Violet) { onMode(BlockMode.CODE) }
                if (app.mode == BlockMode.CODE && installedPkg != null) {
                    Box(Modifier.weight(1f))
                    ModeChip("خلاص یې کړه", Icons.Rounded.LockOpen, true, Brand.Mint, onClick = onOpen)
                }
            }
        }
    }
}

@Composable
private fun ModeChip(text: String, icon: ImageVector, selected: Boolean, color: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (selected) color.copy(alpha = 0.14f) else Color.Transparent)
            .border(1.dp, if (selected) color.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        HSpace(5.dp)
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Add from the phone's own apps, or by package name for an app that is not installed yet. */
@Composable
private fun AddAppDialog(apps: List<InstalledApp>, blocked: List<BlockedApp>, onDismiss: () -> Unit, onAdd: (InstalledApp, BlockMode) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var mode by remember { mutableStateOf(BlockMode.ABSOLUTE) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AddAppContent(apps, blocked, tab, { tab = it }, mode, { mode = it }, onDismiss, onAdd)
    }
}

@Composable
fun AddAppContent(
    apps: List<InstalledApp>,
    blocked: List<BlockedApp>,
    tab: Int,
    onTab: (Int) -> Unit,
    mode: BlockMode,
    onMode: (BlockMode) -> Unit,
    onDismiss: () -> Unit,
    onAdd: (InstalledApp, BlockMode) -> Unit,
    initialPackage: String = "",
) {
    Surface(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("بند اپ زیاتول", style = MaterialTheme.typography.titleLarge)
            SegmentedPill(listOf("نصب شوي اپونه", "د پکیج نوم"), tab, onTab)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeChip("مطلق بند", Icons.Rounded.Block, mode == BlockMode.ABSOLUTE, Brand.Coral) { onMode(BlockMode.ABSOLUTE) }
                ModeChip("د کوډ سره", Icons.Rounded.Key, mode == BlockMode.CODE, Brand.Violet) { onMode(BlockMode.CODE) }
            }
            if (tab == 0) InstalledPicker(apps) { onAdd(it, mode) } else PackageForm(blocked, initialPackage) { onAdd(it, mode) }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("لغوه") }
        }
    }
}

@Composable
private fun PackageForm(blocked: List<BlockedApp>, initial: String, onAdd: (InstalledApp) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    var name by remember { mutableStateOf("") }
    val pkg = CodeRules.parsePackage(text)
    val already = blocked.firstOrNull { pkg != null && pkg in it.packages }
    Text(
        "هغه اپ چې لا نصب نه دی هم زیاتولی شئ. هر وخت چې نصب شي، سمدستي به بند وي.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        OutlinedTextField(
            value = text, onValueChange = { text = it },
            placeholder = { Text("com.example.app") }, singleLine = true,
            isError = text.isNotBlank() && pkg == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
        )
    }
    Text(
        when {
            already?.enabled == true -> "«${already.label}» لا له مخکې بند دی."
            already != null -> "دا «${already.label}» دی. په لیست کې شته، خو بند نه دی."
            pkg != null -> "سم دی: $pkg"
            text.isNotBlank() -> "دا سم پکیج نوم نه دی. بڼه یې داسې ده: com.example.app"
            else -> "د پکیج نوم ولیکئ، یا د Play Store لینک دلته ونښلوئ."
        },
        style = MaterialTheme.typography.bodySmall,
        color = when {
            already?.enabled == true || (text.isNotBlank() && pkg == null) -> MaterialTheme.colorScheme.tertiary
            pkg != null -> Brand.Mint
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
    OutlinedTextField(
        value = name, onValueChange = { name = it },
        label = { Text("نوم (اختیاري)") }, singleLine = true,
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = { pkg?.let { p -> onAdd(InstalledApp(already?.label ?: name.trim().ifBlank { p.substringAfterLast('.') }, p)) } },
        enabled = pkg != null && already?.enabled != true,
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
    ) { Text("بند یې کړه") }
}

@Composable
private fun InstalledPicker(apps: List<InstalledApp>, onPick: (InstalledApp) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = apps.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
    SearchField(query) { query = it }
    LazyColumn(Modifier.heightIn(max = 340.dp)) {
        items(shown, key = { it.pkg }) { app ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onPick(app) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(app.pkg, app.label, Brand.Violet, size = 38.dp)
                HSpace(12.dp)
                Column {
                    Text(app.label, style = MaterialTheme.typography.titleSmall)
                    Text(app.pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
