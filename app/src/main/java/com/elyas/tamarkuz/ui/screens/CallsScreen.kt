package com.elyas.tamarkuz.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.BlockedCall
import com.elyas.tamarkuz.data.CallMode
import com.elyas.tamarkuz.data.PhoneEntry
import com.elyas.tamarkuz.data.PhoneList
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.ui.components.GroupDivider
import com.elyas.tamarkuz.ui.components.GroupRow
import com.elyas.tamarkuz.ui.components.HSpace
import com.elyas.tamarkuz.ui.components.IconBubble
import com.elyas.tamarkuz.ui.components.LargeHeader
import com.elyas.tamarkuz.ui.components.LetterAvatar
import com.elyas.tamarkuz.ui.components.Section
import com.elyas.tamarkuz.ui.components.SegmentedPill
import com.elyas.tamarkuz.ui.components.SoftCard
import com.elyas.tamarkuz.ui.components.SoftSwitch
import com.elyas.tamarkuz.ui.components.SubPage
import com.elyas.tamarkuz.ui.components.NeedCard
import com.elyas.tamarkuz.ui.components.Chevron
import com.elyas.tamarkuz.service.SetupItem
import com.elyas.tamarkuz.ui.components.VSpace
import com.elyas.tamarkuz.ui.theme.Brand
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val avatarColors = listOf(Brand.Violet, Brand.Magenta, Brand.Coral, Brand.Mint, Brand.Sky)
private val Ink = Color(0xFF3A3A48)

@Composable
fun CallsScreen(state: AppState, setup: SetupStatus, actions: ShellActions, insets: PaddingValues) {
    var addTo by remember { mutableStateOf<PhoneList?>(null) }
    val black = state.callMode == CallMode.BLACKLIST
    val active = if (black) PhoneList.BLACK else PhoneList.WHITE

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = insets.screen(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            LargeHeader("زنګونه") { SoftSwitch(state.callShield, actions::setCallShield) }
        }
        if (!setup.screeningRole) item {
            NeedCard("یو ګام پاتې دی", "تمرکز د زنګونو څارونکی وټاکئ، چې زنګونه بند کړای شي.", "فعال") { actions.setup(SetupItem.SCREENING_ROLE) }
        }
        item {
            SegmentedPill(
                options = listOf("سپین لیست", "تور لیست"),
                selected = state.callMode.ordinal,
                onSelect = { actions.setCallMode(CallMode.entries[it]) },
            )
        }
        item { ModeCard(black, state) }

        if (black) {
            item {
                Section("قواعد") {
                    GroupRow(
                        Icons.Rounded.PersonOff, Brand.Amber, "ناثبت شمېرې بندې کړه",
                        if (setup.contacts || !state.blockNonContacts) "هغه څوک چې ستاسو په اړیکو کې نه دي"
                        else "د اړیکو لوستلو اجازه ورکړئ",
                    ) { SoftSwitch(state.blockNonContacts, actions::setBlockNonContacts) }
                    GroupDivider()
                    GroupRow(
                        Icons.Rounded.VisibilityOff, Brand.Slate, "پټې شمېرې بندې کړه",
                        "هغه زنګونه چې شمېره یې نه ښکاري",
                    ) { SoftSwitch(state.blockHidden, actions::setBlockHidden) }
                }
            }
        }

        item {
            ListSection(
                title = if (black) "تور لیست · ${state.blacklist.size}" else "سپین لیست · ${state.whitelist.size}",
                entries = state.list(active),
                list = active,
                emptyTitle = if (black) "تور لیست خالي دی" else "لا کومه شمېره نه ده ثبت شوې",
                emptyText = if (black) "هغه شمېرې دلته زیاتې کړئ چې نه غواړئ زنګ ووهي."
                else "تر هغه چې شمېره زیاته نه کړئ، هر زنګ بندېږي.",
                onAdd = { addTo = active },
                onPick = { actions.pickContact(active) },
                onRemove = { actions.removeNumber(active, it) },
            )
        }

        // In blacklist mode the whitelist still lets unsaved people through.
        if (black && state.blockNonContacts) {
            item {
                ListSection(
                    title = "تل اجازه لري · ${state.whitelist.size}",
                    entries = state.whitelist,
                    list = PhoneList.WHITE,
                    emptyTitle = "استثنا نشته",
                    emptyText = "هغه کسان چې په اړیکو کې نه دي خو باید زنګ ووهلای شي.",
                    onAdd = { addTo = PhoneList.WHITE },
                    onPick = { actions.pickContact(PhoneList.WHITE) },
                    onRemove = { actions.removeNumber(PhoneList.WHITE, it) },
                )
            }
        }

        item {
            Section(null) {
                GroupRow(
                    Icons.Rounded.PhoneDisabled, Brand.Coral, "بند شوي زنګونه",
                    if (state.blockedCalls.isEmpty()) "تر اوسه هیڅ" else "${state.blockedCalls.size} زنګونه",
                    onClick = { actions.open(Route.CallHistory) },
                ) { Chevron() }
            }
        }
    }

    addTo?.let { list ->
        AddNumberDialog(
            black = list == PhoneList.BLACK,
            onDismiss = { addTo = null },
            onSave = { name, number ->
                actions.addNumber(list, name, number)
                addTo = null
            },
        )
    }
}

@Composable
private fun ModeCard(black: Boolean, state: AppState) {
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(if (black) Icons.Rounded.Block else Icons.Rounded.VerifiedUser, if (black) Ink else Brand.Mint)
            HSpace(14.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    if (black) "ټول زنګ وهلای شي، پرته له تور لیست" else "یوازې سپین لیست زنګ وهلای شي",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    when {
                        !black -> "نور ټول زنګونه، حتی ستاسو اړیکې او پټې شمېرې، په چوپه خوله بندیږي."
                        state.blockNonContacts -> "تور لیست او هغه شمېرې چې په اړیکو کې نه دي بندیږي."
                        else -> "یوازې هغه کسان بندیږي چې تاسو تور لیست ته زیات کړي."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ListSection(
    title: String,
    entries: List<PhoneEntry>,
    list: PhoneList,
    emptyTitle: String,
    emptyText: String,
    onAdd: () -> Unit,
    onPick: () -> Unit,
    onRemove: (PhoneEntry) -> Unit,
) {
    val black = list == PhoneList.BLACK
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onAdd,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 13.dp),
                colors = if (black) ButtonDefaults.buttonColors(containerColor = Ink) else ButtonDefaults.buttonColors(),
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                HSpace(8.dp)
                Text("شمېره زیاته کړه")
            }
            FilledTonalButton(
                onClick = onPick,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 13.dp),
            ) {
                Icon(Icons.Rounded.Contacts, contentDescription = null)
                HSpace(8.dp)
                Text("له اړیکو")
            }
        }
        Section(title) {
            if (entries.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconBubble(if (black) Icons.Rounded.Block else Icons.Rounded.VerifiedUser, if (black) Ink else Brand.Violet, size = 56.dp)
                    VSpace(10.dp)
                    Text(emptyTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        emptyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            entries.forEachIndexed { i, entry ->
                if (i > 0) GroupDivider()
                PersonRow(entry, black) { onRemove(entry) }
            }
        }
    }
}

@Composable
private fun PersonRow(entry: PhoneEntry, black: Boolean, onRemove: () -> Unit) {
    val color = if (black) Ink else avatarColors[(entry.name.hashCode() and 0x7fffffff) % avatarColors.size]
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        LetterAvatar(entry.name.ifBlank { "#" }, color, size = 40.dp)
        HSpace(12.dp)
        Column(Modifier.weight(1f)) {
            Text(entry.name.ifBlank { "بې نومه" }, style = MaterialTheme.typography.titleSmall)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    entry.number,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "لرې کول", tint = MaterialTheme.colorScheme.tertiary)
        }
    }
}

private val timeFormat = SimpleDateFormat("MM/dd  HH:mm", Locale.US)

@Composable
fun CallHistoryPage(state: AppState, actions: ShellActions, insets: PaddingValues) {
    SubPage("بند شوي زنګونه", "هغه زنګونه چې تمرکز په چوپه خوله بند کړي.", insets, actions::back) {
        item { History(state.blockedCalls, actions::clearLog) }
    }
}

@Composable
private fun History(calls: List<BlockedCall>, onClear: () -> Unit) {
    Section(
        if (calls.isEmpty()) null else "${calls.size} زنګونه",
        trailing = { AnimatedVisibility(calls.isNotEmpty()) { TextButton(onClick = onClear) { Text("پاکول") } } },
    ) {
        if (calls.isEmpty()) {
            GroupRow(Icons.Rounded.PhoneDisabled, Brand.Mint, "تر اوسه کوم زنګ نه دی بند شوی")
        }
        calls.forEachIndexed { i, call ->
            if (i > 0) GroupDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBubble(Icons.Rounded.PhoneDisabled, Brand.Coral, size = 34.dp)
                HSpace(12.dp)
                Column(Modifier.weight(1f)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            call.number.ifBlank { "پټه شمېره" },
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(call.reason.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HSpace(10.dp)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(timeFormat.format(Date(call.time)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AddNumberDialog(black: Boolean, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    val valid = number.count { it.isDigit() } >= 3
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (black) "تور لیست ته زیاتول" else "سپین لیست ته زیاتول") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("نوم") }, singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = number, onValueChange = { v -> number = v.filter { it.isDigit() || it in "+ -" } },
                    label = { Text("د تلیفون شمېره") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(name, number) }, enabled = valid) { Text("ثبت") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغوه") } },
    )
}
