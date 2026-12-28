package com.elyas.tamarkuz.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import com.elyas.tamarkuz.ui.components.NeedCard
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AppBlocking
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneLocked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.CallMode
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.ui.components.HSpace
import com.elyas.tamarkuz.ui.components.IconBubble
import com.elyas.tamarkuz.ui.components.ProgressRing
import com.elyas.tamarkuz.ui.components.SoftCard
import com.elyas.tamarkuz.ui.components.SoftSwitch
import com.elyas.tamarkuz.ui.components.VSpace
import com.elyas.tamarkuz.ui.theme.Brand
import java.util.Calendar

private val quotes = listOf(
    "هر لوی کار له یوې کوچنۍ شېبې تمرکز څخه پیلېږي.",
    "پوهه په چوپتیا کې وده کوي.",
    "نن هغه څه زده کړئ چې سبا ته به یې اړتیا ولرئ.",
    "ستاسو پام ستاسو تر ټولو ګران شتمني ده.",
    "لږ خو هره ورځ — دا د بریا راز دی.",
    "کتاب هغه ملګری دی چې هیڅکله مو نه پرېږدي.",
    "د ټولنیزو رسنیو یو ساعت، د کتاب یو فصل دی.",
)

fun greeting(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) = when (hour) {
    in 4..11 -> "سهار مو په خیر ☀️"
    in 12..16 -> "ورځ مو نېکه 🌤"
    in 17..20 -> "ماښام مو په خیر 🌇"
    else -> "شپه مو پسته 🌙"
}

fun levelName(level: Int) = when (level) {
    3 -> "کلا — بشپړه ساتنه"
    2 -> "سخت حالت"
    1 -> "بنسټیزه ساتنه"
    else -> "ساتنه نیمګړې ده"
}

@Composable
fun HomeScreen(state: AppState, setup: SetupStatus, actions: ShellActions, insets: PaddingValues) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = insets.screen(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header(actions) }
        item { Hero(state, setup) }
        nextStep(setup)?.let { step -> item { NextStep(step) { actions.open(step.route) } } }
        item { Tiles(state, setup, actions) }
        item { Quote() }
    }
}

@Composable
private fun Header(actions: ShellActions) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(greeting(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("تمرکز", style = MaterialTheme.typography.headlineLarge)
        }
        Box(
            Modifier
                .size(46.dp)
                .shadow(10.dp, CircleShape, ambientColor = Color(0x227F52FF), spotColor = Color(0x227F52FF))
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable { actions.lockNow() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = "قفل", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun Hero(state: AppState, setup: SetupStatus) {
    val active = state.callShield || state.appShield
    Box(
        Modifier
            .fillMaxWidth()
            .shadow(22.dp, RoundedCornerShape(32.dp), ambientColor = Color(0x557F52FF), spotColor = Color(0x55C811E2))
            .clip(RoundedCornerShape(32.dp))
            .background(Brand.gradient)
    ) {
        // Drawn behind, so it does not stretch the card.
        Box(
            Modifier.matchParentSize().drawBehind {
                drawCircle(Color.White.copy(alpha = 0.08f), radius = 95.dp.toPx(), center = Offset(95.dp.toPx(), size.height * 0.45f))
            }
        )
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(setup.score / 100f, size = 104.dp, stroke = 10.dp, track = Color.White.copy(alpha = 0.22f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${setup.score}٪", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text("ساتنه", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                }
            }
            HSpace(18.dp)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(9.dp).clip(CircleShape)
                            .background(if (active) Color(0xFF7CFFB2) else Color(0xFFFFC2C8))
                    )
                    HSpace(7.dp)
                    Text(
                        if (active) "ډالونه فعال دي" else "ډالونه بند دي",
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                VSpace(6.dp)
                Text(levelName(setup.level), color = Color.White, style = MaterialTheme.typography.titleLarge)
                VSpace(4.dp)
                Text(
                    "نه ناببره زنګونه، نه ټولنیزې رسنۍ — یوازې تاسو او ستاسو مطالعه.",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** The four things Tamarkuz does, each with its state and its own switch. */
@Composable
private fun Tiles(state: AppState, setup: SetupStatus, actions: ShellActions) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTile(
                Icons.Rounded.PhoneLocked, Brand.Violet, "زنګونه",
                if (state.callMode == CallMode.WHITELIST) "یوازې ${state.whitelist.size} کسان" else "${state.blacklist.size} کسان بند",
                "${state.blockedCalls.size} زنګونه بند شوي", state.callShield, actions::setCallShield,
            ) { actions.selectTab(Tab.CALLS) }
            HomeTile(
                Icons.Rounded.AppBlocking, Brand.Coral, "بند اپونه", "${state.blocked.size} اپونه",
                "${state.blockedOpens} ځله مخنیوی", state.appShield, actions::setAppShield,
            ) { actions.openApps(false) }
        }
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTile(
                Icons.Rounded.Lock, Brand.Sky, "قفل اپونه",
                if (state.locked.isEmpty()) "لا هیڅ" else "${state.locked.size} اپونه",
                if (state.locked.isEmpty()) "شخصي اپونه قفل کړئ" else keysText(state.lockKeys), state.lockShield, actions::setLockShield,
            ) { actions.openApps(true) }
            HomeTile(
                Icons.Rounded.Gavel, Brand.Magenta, "سخت حالت", if (state.strictMode) "فعال" else "بند",
                "د حذف او بندولو مخنیوی", state.strictMode, actions::setStrictMode,
            ) { actions.open(Route.Guard) }
        }
    }
}

@Composable
private fun RowScope.HomeTile(
    icon: ImageVector, tint: Color, title: String, value: String, note: String,
    on: Boolean, onSwitch: (Boolean) -> Unit, onClick: () -> Unit,
) {
    SoftCard(Modifier.weight(1f).fillMaxHeight(), onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, if (on) tint else Brand.Slate, size = 40.dp)
            Spacer(Modifier.weight(1f))
            SoftSwitch(on, onSwitch)
        }
        VSpace(10.dp)
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private class Todo(val title: String, val text: String, val route: Route)

/** The single most useful thing left to do, or null when the phone is well guarded. The fortress is optional and not nagged about. */
private fun nextStep(setup: SetupStatus): Todo? = when {
    setup.permissionsMissing > 0 -> Todo(if (setup.permissionsMissing == 1) "یوه اجازه پاتې ده" else "${setup.permissionsMissing} اجازې پاتې دي", "بې له دې ځینې ډالونه کار نه کوي.", Route.Permissions)
    !setup.battery || !setup.hibernationExempt -> Todo("تلیفون تمرکز ویده کولی شي", "په دوو ټکونو یې مخه ونیسئ.", Route.Awake)
    !setup.admin -> Todo("د وسیلې سرپرست فعال کړئ", "چې تمرکز حذف یا په زوره بند نه شي.", Route.Guard)
    else -> null
}

@Composable
private fun NextStep(step: Todo, onClick: () -> Unit) = NeedCard(step.title, step.text, "جوړ یې کړه", onClick)

@Composable
private fun Quote() {
    val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    SoftCard {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.FormatQuote, contentDescription = null, tint = Brand.Magenta.copy(alpha = 0.7f), modifier = Modifier.size(28.dp))
            HSpace(10.dp)
            Column {
                Text("د ورځې خبره", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                VSpace(4.dp)
                Text(quotes[day % quotes.size], style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
