package com.elyas.tamarkuz.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elyas.tamarkuz.data.BlockMode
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

/** The gate in front of the whole app. */
@Composable
fun LockScreen(
    config: LockConfig,
    onSubmit: suspend (String) -> EntryReply,
    theme: LockTheme = config.theme,
    initial: String = "",
    initialLockMs: Long = 0,
    onBiometric: (() -> Unit)? = null,
    onForgot: (() -> Unit)? = null,
) {
    LockFrame(theme, config.photoVersion) { keySize, roomy ->
        LockHeader(theme, roomy)
        VSpace(if (roomy) 26.dp else 14.dp)
        Text(
            when {
                config.legacy -> "خپل پخوانی کوډ ولیکئ"
                else -> "د ننوتلو لپاره خپل قفل خلاص کړئ"
            },
            style = MaterialTheme.typography.titleSmall,
            color = theme.ink.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
        )
        VSpace(14.dp)
        LockPanel(
            config.type, config.length, theme, onSubmit,
            shuffle = config.shuffle, initial = initial, initialLockMs = initialLockMs, keySize = keySize, onBiometric = onBiometric,
        )
        if (onForgot != null) {
            TextButton(onClick = onForgot) { Text("کوډ مې هېر شوی", color = theme.ink.copy(alpha = 0.85f)) }
        }
    }
}

/** Shown over a blocked social app. */
@Composable
fun BlockScreen(
    appLabel: String,
    mode: BlockMode,
    unlockMinutes: Int,
    config: LockConfig,
    onHome: () -> Unit,
    onSubmit: suspend (String) -> EntryReply,
    startWithCode: Boolean = false,
    initialLockMs: Long = 0,
    onBiometric: (() -> Unit)? = null,
) {
    val theme = config.theme
    var askCode by remember { mutableStateOf(startWithCode) }
    LockFrame(theme, config.photoVersion) { keySize, roomy ->
        HaloIcon(if (mode == BlockMode.ABSOLUTE) Icons.Rounded.Block else Icons.Rounded.Lock, theme, if (roomy) 96.dp else 64.dp)
        VSpace(18.dp)
        Text("$appLabel بند دی", style = MaterialTheme.typography.headlineMedium, color = theme.ink, textAlign = TextAlign.Center)
        VSpace(8.dp)
        Text(
            if (mode == BlockMode.ABSOLUTE) "دا د تمرکز وخت دی. دا اپ په بشپړه توګه بند شوی او نه خلاصېږي."
            else "دا اپ یوازې د ځانګړي کوډ په لیکلو سره د $unlockMinutes دقیقو لپاره خلاصېږي.",
            style = MaterialTheme.typography.bodyLarge, color = theme.ink.copy(alpha = 0.88f), textAlign = TextAlign.Center,
        )
        if (mode == BlockMode.CODE && askCode) {
            VSpace(24.dp)
            LockPanel(
                config.type, config.length, theme, onSubmit,
                shuffle = config.shuffle, initialLockMs = initialLockMs, keySize = keySize, onBiometric = onBiometric,
            )
            TextButton(onClick = onHome) { Text("بېرته مطالعې ته", color = theme.ink) }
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
            if (mode == BlockMode.CODE) {
                VSpace(8.dp)
                TextButton(onClick = {
                    askCode = true
                    onBiometric?.invoke()
                }) { Text("زه یې خلاصول غواړم", color = theme.ink) }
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

/** The code asked for again before a protection is relaxed. */
@Composable
fun CodeSheetContent(
    title: String,
    subtitle: String,
    config: LockConfig,
    onSubmit: suspend (String) -> EntryReply,
    onCancel: () -> Unit,
    initialLockMs: Long = 0,
    onBiometric: (() -> Unit)? = null,
) {
    val theme = config.theme
    LockBackdrop(theme, config.photoVersion, Modifier.fillMaxWidth().widthIn(max = 420.dp).clip(RoundedCornerShape(34.dp))) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HaloIcon(Icons.Rounded.Lock, theme, 72.dp)
            VSpace(12.dp)
            Text(title, style = MaterialTheme.typography.titleLarge, color = theme.ink, textAlign = TextAlign.Center)
            VSpace(4.dp)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = theme.ink.copy(alpha = 0.85f), textAlign = TextAlign.Center)
            VSpace(18.dp)
            LockPanel(
                config.type, config.length, theme, onSubmit,
                shuffle = config.shuffle, initialLockMs = initialLockMs, keySize = 62.dp, onBiometric = onBiometric,
            )
            TextButton(onClick = onCancel) { Text("لغوه", color = theme.ink) }
        }
    }
}

@Composable
fun CodeSheet(
    title: String,
    subtitle: String,
    config: LockConfig,
    onSubmit: suspend (String) -> EntryReply,
    onCancel: () -> Unit,
    initialLockMs: Long = 0,
    onBiometric: (() -> Unit)? = null,
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onCancel,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.padding(16.dp)) { CodeSheetContent(title, subtitle, config, onSubmit, onCancel, initialLockMs, onBiometric) }
    }
}
