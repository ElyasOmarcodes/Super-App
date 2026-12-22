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
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.PhoneLocked
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elyas.tamarkuz.data.AppState
import com.elyas.tamarkuz.data.CallMode
import com.elyas.tamarkuz.service.SetupStatus
import com.elyas.tamarkuz.ui.components.Chevron
import com.elyas.tamarkuz.ui.components.GroupDivider
import com.elyas.tamarkuz.ui.components.Section
import com.elyas.tamarkuz.ui.components.GroupRow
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
        item { Stats(state) }
        item {
            Section("ډالونه") {
                GroupRow(
                    Icons.Rounded.PhoneLocked, Brand.Violet, "د زنګونو ډال",
                    when (state.callMode) {
                        CallMode.WHITELIST -> "سپین لیست: یوازې ${state.whitelist.size} کسان زنګ وهلای شي"
                        CallMode.BLACKLIST -> "تور لیست: ${state.blacklist.size} کسان بند دي" +
                            if (state.blockNonContacts) " · ناثبت هم" else ""
                    },
                    onClick = { actions.selectTab(Tab.CALLS) },
                ) { SoftSwitch(state.callShield, actions::setCallShield) }
                GroupDivider()
                GroupRow(
                    Icons.Rounded.AppBlocking, Brand.Coral, "د ټولنیزو رسنیو ډال",
                    "${state.apps.count { it.enabled }} اپونه بند دي",
                    onClick = { actions.selectTab(Tab.APPS) },
                ) { SoftSwitch(state.appShield, actions::setAppShield) }
                GroupDivider()
                GroupRow(
                    Icons.Rounded.Gavel, Brand.Magenta, "سخت حالت",
                    if (state.strictMode) "تنظیمات او حذف ساتل کیږي" else "د تنظیماتو او حذف مخه ونیسئ",
                ) { SoftSwitch(state.strictMode, actions::setStrictMode) }
            }
        }
        if (setup.level < 3) {
            item { NextStep(setup) { actions.selectTab(Tab.PROTECTION) } }
        }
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
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 0.dp)
                .size(190.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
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

@Composable
private fun Stats(state: AppState) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile(Modifier.weight(1f), Icons.Rounded.PhoneDisabled, Brand.Violet, state.blockedCalls.size.toString(), "بند زنګونه")
        StatTile(Modifier.weight(1f), Icons.Rounded.AppBlocking, Brand.Coral, state.blockedOpens.toString(), "مخنیول شوي")
        val list = if (state.callMode == CallMode.WHITELIST) state.whitelist else state.blacklist
        StatTile(
            Modifier.weight(1f), Icons.Rounded.VerifiedUser,
            if (state.callMode == CallMode.WHITELIST) Brand.Mint else Color(0xFF3A3A48),
            list.size.toString(),
            if (state.callMode == CallMode.WHITELIST) "سپین لیست" else "تور لیست",
        )
    }
}

@Composable
private fun StatTile(modifier: Modifier, icon: ImageVector, tint: Color, value: String, label: String) {
    SoftCard(modifier, padding = 14.dp) {
        IconBubble(icon, tint, size = 36.dp)
        VSpace(10.dp)
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NextStep(setup: SetupStatus, onClick: () -> Unit) {
    val (title, text) = when {
        !setup.basicDone -> "لومړنی تنظیم بشپړ کړئ" to "${setup.basicCount} له 6 ګامونو بشپړ دي. پاتې یې د ساتنې په پاڼه کې دي."
        setup.level < 2 -> "سخت حالت فعال کړئ" to "د تنظیماتو او حذف مخه ونیسئ، چې تمرکز هیڅکله بند نه شي."
        else -> "کلا جوړه کړئ" to "د کمپیوټر سره یو ځل: بیا Android پخپله د حذف مخه نیسي."
    }
    SoftCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(Icons.Rounded.RocketLaunch, Brand.Amber)
            HSpace(14.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Chevron()
        }
    }
}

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
