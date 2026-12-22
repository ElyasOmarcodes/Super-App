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
import androidx.compose.material3.AlertDialog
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
        AppPickerDialog(
            apps = remember { actions.loadInstalled() }.filter { i -> state.apps.none { i.pkg in it.packages } },
            onDismiss = { showPicker = false },
            onPick = {
                actions.addApp(it)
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

@Composable
private fun AppPickerDialog(apps: List<InstalledApp>, onDismiss: () -> Unit, onPick: (InstalledApp) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = apps.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("اپ غوره کړئ") },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("لټون…") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                VSpace(8.dp)
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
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
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("بندول") } },
    )
}
