package com.elyas.tamarkuz.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.ui.components.AppIcon
import com.elyas.tamarkuz.security.LockConfig
import com.elyas.tamarkuz.ui.components.VSpace
import com.elyas.tamarkuz.ui.screens.greeting
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.util.Locale
import kotlinx.coroutines.delay

/** The clock the lock screens show; fixed in screenshot tests. */
val LocalLockTime = staticCompositionLocalOf<LocalDateTime?> { null }

/** Centres a screen's content over the backdrop, scrolls when it cannot fit, and sizes the keys to the phone. */
@Composable
fun LockFrame(theme: LockTheme, photoVersion: Long, content: @Composable ColumnScope.(keySize: Dp, roomy: Boolean) -> Unit) {
    LockBackdrop(theme, photoVersion, Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            val keySize = minOf(maxHeight * 0.092f, maxWidth * 0.2f).coerceIn(52.dp, 80.dp)
            val roomy = maxHeight > 640.dp
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) { content(keySize, roomy) }
        }
    }
}

@Composable
fun HaloIcon(icon: ImageVector, theme: LockTheme, size: Dp = 96.dp) {
    val shape = if (theme == LockTheme.TILE) androidx.compose.foundation.shape.CutCornerShape(29) else CircleShape
    Box(Modifier.size(size).clip(shape).background(theme.ink.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 0.73f).clip(shape).background(theme.ink.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = theme.accent, modifier = Modifier.size(size * 0.38f))
        }
    }
}

private fun dayName(day: DayOfWeek) = when (day) {
    DayOfWeek.SATURDAY -> "شنبه"
    DayOfWeek.SUNDAY -> "یکشنبه"
    DayOfWeek.MONDAY -> "دوشنبه"
    DayOfWeek.TUESDAY -> "سه‌شنبه"
    DayOfWeek.WEDNESDAY -> "چهارشنبه"
    DayOfWeek.THURSDAY -> "پنجشنبه"
    DayOfWeek.FRIDAY -> "جمعه"
}

@Composable
private fun LockHeader(theme: LockTheme, roomy: Boolean) {
    val fixed = LocalLockTime.current
    val now by produceState(fixed ?: LocalDateTime.now(), fixed) {
        while (fixed == null) {
            value = LocalDateTime.now()
            delay(1_000L * (60 - value.second))
        }
    }
    val line = "${dayName(now.dayOfWeek)} · ${greeting(now.hour)}"
    val time = "%02d:%02d".format(Locale.US, now.hour, now.minute)

    @Composable
    fun Line(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, color = theme.ink.copy(alpha = 0.88f), textAlign = TextAlign.Center)

    when {
        theme.header == HeaderStyle.ICON -> {
            HaloIcon(Icons.Rounded.SelfImprovement, theme, if (roomy) 96.dp else 64.dp)
            VSpace(14.dp)
            Text("تمرکز", style = MaterialTheme.typography.headlineLarge, color = theme.ink)
            VSpace(4.dp)
            Line(greeting(now.hour))
        }
        theme.header == HeaderStyle.BIG_CLOCK || !roomy -> {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = theme.accent, modifier = Modifier.size(22.dp))
            Text(time, color = theme.ink, fontSize = if (roomy) 68.sp else 44.sp, lineHeight = if (roomy) 78.sp else 52.sp, fontWeight = FontWeight.Bold)
            Line(line)
        }
        theme.header == HeaderStyle.THIN_CLOCK -> {
            Line(line)
            Text(time, color = theme.ink, fontSize = 76.sp, lineHeight = 86.sp, fontWeight = FontWeight.Normal)
        }
        else -> {
            Text("%02d".format(Locale.US, now.hour), color = theme.accent, fontSize = 64.sp, lineHeight = 62.sp, fontWeight = FontWeight.ExtraBold)
            Text("%02d".format(Locale.US, now.minute), color = theme.ink, fontSize = 64.sp, lineHeight = 62.sp, fontWeight = FontWeight.ExtraBold)
            Line(line)
        }
    }
}

/** The picture for the phone-side keys on offer. */
fun phoneKeyIcon(keys: Set<UnlockKey>): ImageVector = when {
    UnlockKey.FINGER in keys -> Icons.Rounded.Fingerprint
    UnlockKey.FACE in keys -> Icons.Rounded.Face
    else -> Icons.Rounded.Smartphone
}

fun phoneKeyText(keys: Set<UnlockKey>): String = when {
    UnlockKey.FINGER in keys && UnlockKey.FACE in keys -> "ګوته یا مخ"
    UnlockKey.FINGER in keys -> "ګوته کېږدئ"
    UnlockKey.FACE in keys -> "مخ وښایئ"
    else -> "د تلیفون قفل خلاص کړئ"
}

/** The code entry, the phone's own locks, or both: whatever [keys] allows. */
@Composable
private fun UnlockArea(
    config: LockConfig,
    theme: LockTheme,
    keys: Set<UnlockKey>,
    onSubmit: suspend (String) -> EntryReply,
    onPhone: () -> Unit,
    keySize: Dp,
    initial: String = "",
    initialLockMs: Long = 0,
    notice: String? = null,
) {
    val phone = keys - UnlockKey.CODE
    if (notice != null) {
        Text(notice, style = MaterialTheme.typography.bodySmall, color = theme.ink.copy(alpha = 0.9f), textAlign = TextAlign.Center)
        VSpace(10.dp)
    }
    if (UnlockKey.CODE in keys) {
        LockPanel(
            config.type, config.length, theme, onSubmit,
            shuffle = config.shuffle, initial = initial, initialLockMs = initialLockMs, keySize = keySize,
            onPhone = onPhone.takeIf { phone.isNotEmpty() }, phoneIcon = phoneKeyIcon(phone),
        )
        return
    }
    Box(
        Modifier.size(keySize * 2f).clip(CircleShape).background(theme.ink.copy(alpha = 0.14f))
            .border(1.5.dp, theme.accent.copy(alpha = 0.6f), CircleShape).clickable(onClick = onPhone),
        contentAlignment = Alignment.Center,
    ) {
        Icon(phoneKeyIcon(phone), contentDescription = null, tint = theme.accent, modifier = Modifier.size(keySize))
    }
    VSpace(14.dp)
    Text(phoneKeyText(phone), style = MaterialTheme.typography.titleSmall, color = theme.ink)
    VSpace(14.dp)
}

/** The gate in front of the whole app. */
@Composable
fun LockScreen(
    config: LockConfig,
    onSubmit: suspend (String) -> EntryReply,
    theme: LockTheme = config.theme,
    keys: Set<UnlockKey> = setOf(UnlockKey.CODE),
    initial: String = "",
    initialLockMs: Long = 0,
    onPhone: () -> Unit = {},
    onForgot: (() -> Unit)? = null,
    notice: String? = null,
    /** Shown for choosing a design, not for opening anything. */
    picture: Boolean = false,
) {
    var typing by remember(theme) { mutableStateOf(!picture) }
    if (theme == LockTheme.ONEUI && !typing) {
        OneUiEntry(LocalContext.current.packageName, theme, config.photoVersion, keys, onPhone) { typing = true }
        return
    }
    LockFrame(theme, config.photoVersion) { keySize, roomy ->
        LockHeader(theme, roomy)
        VSpace(if (roomy) 26.dp else 14.dp)
        Text(
            if (config.legacy) "خپل پخوانی کوډ ولیکئ" else "د ننوتلو لپاره خپل قفل خلاص کړئ",
            style = MaterialTheme.typography.titleSmall,
            color = theme.ink.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
        )
        VSpace(14.dp)
        UnlockArea(config, theme, keys, onSubmit, onPhone, keySize, initial, initialLockMs, notice)
        if (onForgot != null) {
            TextButton(onClick = onForgot) { Text("کوډ مې هېر شوی", color = theme.ink.copy(alpha = 0.85f)) }
        }
    }
}

/** What stands behind Android's own window while it asks: the app's emblem and nothing else to press. */
@Composable
fun GateEmblem(pkg: String?, appLabel: String, config: LockConfig) {
    LockBackdrop(config.theme, config.photoVersion, Modifier.fillMaxSize()) {
        AndroidView({ Emblem(it).apply { show(pkg?.let { p -> Emblem.iconOf(context, p) }, appLabel, config.theme) } }, Modifier.fillMaxSize())
    }
}

/** Shown over a locked, timed or blocked app. */
@Composable
fun BlockScreen(
    appLabel: String,
    pkg: String?,
    rule: AppRule,
    unlockMinutes: Int,
    config: LockConfig,
    keys: Set<UnlockKey>,
    onHome: () -> Unit,
    onSubmit: suspend (String) -> EntryReply,
    /** Begin asking, whichever way comes first. */
    onAsk: () -> Unit,
    /** From the code page to the phone's own locks. */
    onPhone: () -> Unit,
    typing: Boolean = false,
    initialLockMs: Long = 0,
    notice: String? = null,
) {
    val theme = config.theme
    LockFrame(theme, config.photoVersion) { keySize, roomy ->
        if (rule == AppRule.LOCK) {
            AppIcon(pkg, appLabel, theme.accent, size = if (roomy) 76.dp else 52.dp)
        } else {
            HaloIcon(if (rule == AppRule.BLOCK) Icons.Rounded.Block else Icons.Rounded.Timer, theme, if (roomy) 96.dp else 64.dp)
        }
        VSpace(16.dp)
        Text(
            if (rule == AppRule.LOCK) "$appLabel قفل دی" else "$appLabel بند دی",
            style = MaterialTheme.typography.headlineMedium, color = theme.ink, textAlign = TextAlign.Center,
        )
        if (rule != AppRule.LOCK) {
            VSpace(8.dp)
            Text(
                if (rule == AppRule.BLOCK) "دا د تمرکز وخت دی. دا اپ په بشپړه توګه بند شوی او نه خلاصېږي."
                else "دا اپ یوازې د $unlockMinutes دقیقو لپاره خلاصېږي، بیا پخپله بندېږي.",
                style = MaterialTheme.typography.bodyLarge, color = theme.ink.copy(alpha = 0.88f), textAlign = TextAlign.Center,
            )
        }
        if (rule == AppRule.LOCK || (rule == AppRule.TIMED && typing)) {
            VSpace(24.dp)
            UnlockArea(config, theme, keys, onSubmit, onPhone, keySize, initialLockMs = initialLockMs, notice = notice)
            TextButton(onClick = onHome) { Text(if (rule == AppRule.LOCK) "کور پاڼې ته" else "بېرته مطالعې ته", color = theme.ink) }
        } else {
            VSpace(22.dp)
            Box(
                Modifier.fillMaxWidth().widthIn(max = 420.dp).clip(RoundedCornerShape(24.dp))
                    .background(theme.ink.copy(alpha = 0.13f)).border(0.8.dp, theme.ink.copy(alpha = 0.22f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "«هر لوی کار له یوې کوچنۍ شېبې تمرکز څخه پیلېږي.»",
                    modifier = Modifier.padding(18.dp), color = theme.ink,
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                )
            }
            VSpace(26.dp)
            LockButton("بېرته مطالعې ته", theme, onClick = onHome)
            if (rule == AppRule.TIMED) {
                VSpace(8.dp)
                TextButton(onClick = onAsk) { Text("زه یې خلاصول غواړم", color = theme.ink) }
            }
        }
    }
}

@Composable
fun LockButton(text: String, theme: LockTheme, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().widthIn(max = 420.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = theme.ink, contentColor = theme.base,
            disabledContainerColor = theme.ink.copy(alpha = 0.25f), disabledContentColor = theme.ink.copy(alpha = 0.55f),
        ),
        contentPadding = PaddingValues(vertical = 15.dp),
    ) { Text(text, style = MaterialTheme.typography.titleSmall) }
}

/** Asks who it is again before a protection is relaxed. */
@Composable
fun CodeSheetContent(
    title: String,
    config: LockConfig,
    keys: Set<UnlockKey>,
    onSubmit: suspend (String) -> EntryReply,
    onCancel: () -> Unit,
    initialLockMs: Long = 0,
    onPhone: () -> Unit = {},
) {
    val theme = config.theme
    val phone = keys - UnlockKey.CODE
    LockBackdrop(theme, config.photoVersion, Modifier.fillMaxWidth().widthIn(max = 420.dp).clip(RoundedCornerShape(34.dp))) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HaloIcon(Icons.Rounded.Lock, theme, 72.dp)
            VSpace(12.dp)
            Text(title, style = MaterialTheme.typography.titleLarge, color = theme.ink, textAlign = TextAlign.Center)
            VSpace(4.dp)
            Text(
                if (phone.isEmpty()) "د تایید لپاره خپل کوډ ولیکئ" else "د تایید لپاره کوډ ولیکئ، یا د تلیفون قفل وکاروئ",
                style = MaterialTheme.typography.bodyMedium, color = theme.ink.copy(alpha = 0.85f), textAlign = TextAlign.Center,
            )
            VSpace(18.dp)
            UnlockArea(config, theme, keys, onSubmit, onPhone, 62.dp, initialLockMs = initialLockMs)
            TextButton(onClick = onCancel) { Text("لغوه", color = theme.ink) }
        }
    }
}

@Composable
fun CodeSheet(
    title: String,
    config: LockConfig,
    keys: Set<UnlockKey>,
    onSubmit: suspend (String) -> EntryReply,
    onCancel: () -> Unit,
    initialLockMs: Long = 0,
    onPhone: () -> Unit = {},
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onCancel,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.padding(16.dp)) { CodeSheetContent(title, config, keys, onSubmit, onCancel, initialLockMs, onPhone) }
    }
}
