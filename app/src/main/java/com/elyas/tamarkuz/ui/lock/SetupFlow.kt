package com.elyas.tamarkuz.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AppBlocking
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.PhoneLocked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.security.CodeRules
import com.elyas.tamarkuz.security.DeviceLocks
import com.elyas.tamarkuz.security.LockConfig
import com.elyas.tamarkuz.security.LockType
import com.elyas.tamarkuz.ui.components.HSpace
import com.elyas.tamarkuz.ui.components.VSpace
import kotlinx.coroutines.launch

/** What the first-run guide can ask the activity to do. */
interface SetupActions {
    /** Saves the code and returns the one-time recovery code. */
    suspend fun createCode(type: LockType, code: String): String
    /** The owner has written the recovery code down. */
    fun recoverySaved()
    fun setOwnKey(key: UnlockKey, on: Boolean)
    fun pickTheme(theme: LockTheme)
    fun pickPhoto()
    fun activateAdmin()
    fun finishSetup()
}

enum class SetupStep { WELCOME, CODE, UNLOCK, THEME, ADMIN }

/** The guide a fresh install opens with. Someone updating from the built-in code starts at CODE. */
@Composable
fun SetupFlow(
    start: SetupStep,
    config: LockConfig,
    locks: DeviceLocks,
    adminActive: Boolean,
    actions: SetupActions,
) {
    var step by remember { mutableStateOf(start) }
    val steps = SetupStep.entries.filter { it != SetupStep.UNLOCK || (UnlockKey.entries - UnlockKey.CODE).any { k -> locks.has(k) || locks.notEnrolled(k) } }
    fun next() {
        val i = steps.indexOf(step)
        if (i == steps.lastIndex) actions.finishSetup() else step = steps[i + 1]
    }
    AnimatedContent(step, label = "setup") { current ->
        when (current) {
            SetupStep.WELCOME -> WelcomeStep(::next)
            SetupStep.CODE -> CreateCodeFlow(
                theme = config.theme, photoVersion = config.photoVersion, title = "خپل کوډ جوړ کړئ",
                onCreate = actions::createCode,
                onDone = {
                    actions.recoverySaved()
                    next()
                },
                onCancel = null,
            )
            SetupStep.UNLOCK -> UnlockStep(config, locks, actions, ::next)
            SetupStep.THEME -> ThemeStep(config, actions, ::next)
            SetupStep.ADMIN -> AdminStep(config, adminActive, actions, ::next)
        }
    }
}

@Composable
private fun Heading(theme: LockTheme, icon: ImageVector, title: String, text: String) {
    HaloIcon(icon, theme, 80.dp)
    VSpace(16.dp)
    Text(title, style = MaterialTheme.typography.headlineSmall, color = theme.ink, textAlign = TextAlign.Center)
    VSpace(6.dp)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = theme.ink.copy(alpha = 0.87f), textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 420.dp))
    VSpace(20.dp)
}

@Composable
private fun Choice(theme: LockTheme, icon: ImageVector, title: String, text: String, selected: Boolean = false, trailing: @Composable (() -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .clip(shape)
            .background(theme.ink.copy(alpha = if (selected) 0.24f else 0.12f))
            .border(if (selected) 1.6.dp else 0.8.dp, theme.ink.copy(alpha = if (selected) 0.8f else 0.2f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = theme.accent, modifier = Modifier.size(28.dp))
        HSpace(14.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = theme.ink)
            Text(text, style = MaterialTheme.typography.bodySmall, color = theme.ink.copy(alpha = 0.82f))
        }
        if (trailing != null) {
            HSpace(10.dp)
            trailing()
        }
    }
}

@Composable
private fun WelcomeStep(onNext: () -> Unit) {
    val theme = LockTheme.TAMARKUZ
    LockFrame(theme, 0) { _, _ ->
        Heading(theme, Icons.Rounded.SelfImprovement, "تمرکز ته ښه راغلاست", "ارام ذهن، ژوره مطالعه. په څو ګامونو کې به ستاسو قفل او ساتنه چمتو کړو.")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Choice(theme, Icons.Rounded.PhoneLocked, "ناببره زنګونه نه", "یوازې هغه څوک چې تاسو یې غواړئ")
            Choice(theme, Icons.Rounded.AppBlocking, "ټولنیزې رسنۍ نه", "بند اپونه، حتی که وروسته نصب شي")
            Choice(theme, Icons.Rounded.Fingerprint, "د اپونو قفل", "شخصي اپونه یوازې ستاسو په ګوته، مخ یا کوډ خلاصېږي")
            Choice(theme, Icons.Rounded.AdminPanelSettings, "ټینګه ساتنه", "نه پخپله ویده کېږي، نه په اسانۍ حذفېږي")
        }
        VSpace(26.dp)
        LockButton("راځئ پیل وکړو", theme, onClick = onNext)
    }
}

/** Choose a kind of code, enter it, enter it again, then write down the recovery code. */
@Composable
fun CreateCodeFlow(
    theme: LockTheme,
    photoVersion: Long,
    title: String,
    onCreate: suspend (LockType, String) -> String,
    onDone: () -> Unit,
    onCancel: (() -> Unit)?,
    startType: LockType? = null,
    startRecovery: String? = null,
) {
    var type by remember { mutableStateOf(startType) }
    var length by remember { mutableIntStateOf(4) }
    var first by remember { mutableStateOf<String?>(null) }
    var recovery by remember { mutableStateOf(startRecovery) }

    BackHandler(enabled = recovery != null || type != null || onCancel != null) {
        when {
            recovery != null -> Unit // the code is already saved; this screen must be read
            first != null -> first = null
            type != null -> type = null
            else -> onCancel?.invoke()
        }
    }

    recovery?.let {
        RecoveryStep(it, theme, photoVersion, onDone)
        return
    }
    val chosen = type
    if (chosen == null) {
        LockFrame(theme, photoVersion) { _, _ ->
            Heading(theme, Icons.Rounded.Key, title, "دا کوډ اپ خلاصوي، بند اپونه خلاصوي، او د ساتنې د بندولو مخه نیسي. کوم ډول غواړئ؟")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Choice(theme, Icons.Rounded.Dialpad, "شمېرې", "4، 6 یا 8 رقمه — چټک او اسانه") { type = LockType.PIN }
                Choice(theme, Icons.Rounded.Gesture, "بڼه (نقشه)", "په نهو ټکو یوه کرښه رسم کړئ") { type = LockType.PATTERN }
                Choice(theme, Icons.Rounded.Password, "پټنوم", "توري، شمېرې او نښې — تر ټولو پیاوړی") { type = LockType.PASSWORD }
            }
            if (onCancel != null) {
                VSpace(14.dp)
                TextButton(onClick = onCancel) { Text("لغوه", color = theme.ink) }
            }
        }
        return
    }
    LockFrame(theme, photoVersion) { keySize, _ ->
        Text(if (first == null) title else "یو ځل بیا یې ولیکئ", style = MaterialTheme.typography.headlineSmall, color = theme.ink, textAlign = TextAlign.Center)
        VSpace(6.dp)
        Text(
            if (first == null) when (chosen) {
                LockType.PIN -> "داسې شمېره چې بل څوک یې اټکل نه کړي"
                LockType.PATTERN -> "ګوته پر ټکو تېره کړئ، لږ تر لږه 4 ټکي"
                LockType.PASSWORD -> "لږ تر لږه 6 توري"
            } else "د ډاډ لپاره چې سم مو په یاد دی",
            style = MaterialTheme.typography.bodyMedium, color = theme.ink.copy(alpha = 0.87f), textAlign = TextAlign.Center,
        )
        VSpace(18.dp)
        if (chosen == LockType.PIN && first == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CodeRules.PIN_LENGTHS.forEach { n ->
                    val on = n == length
                    Text(
                        "$n رقمه",
                        color = if (on) theme.base else theme.ink,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clip(CircleShape).background(theme.ink.copy(alpha = if (on) 1f else 0.14f)).clickable { length = n }.padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                }
            }
            VSpace(18.dp)
        }
        // A new key gives the second round its own empty field.
        key(first == null, length) {
            LockPanel(
                chosen, length, theme, keySize = keySize, creating = first == null && chosen == LockType.PASSWORD,
                onSubmit = { code ->
                    val before = first
                    when {
                        before == null -> {
                            val weak = CodeRules.weakness(chosen, code)
                            if (weak == null) first = code
                            EntryReply(weak == null, weak)
                        }
                        before != code -> {
                            first = null
                            EntryReply(false, "سره برابر نه وو — له سره یې ولیکئ")
                        }
                        else -> {
                            recovery = onCreate(chosen, code)
                            EntryReply(true)
                        }
                    }
                },
            )
        }
        TextButton(onClick = { if (first != null) first = null else type = null }) { Text("شاته", color = theme.ink.copy(alpha = 0.85f)) }
    }
}

@Composable
private fun RecoveryStep(code: String, theme: LockTheme, photoVersion: Long, onDone: () -> Unit) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var written by remember { mutableStateOf(false) }
    LockFrame(theme, photoVersion) { _, _ ->
        Heading(
            theme, Icons.Rounded.Key, "د بېرته راوستلو کوډ",
            "که خپل کوډ هېر کړئ، یوازې دا مو ژغوري. په کاغذ یې ولیکئ او په خوندي ځای کې یې وساتئ. دا به بیا ونه ښودل شي.",
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                code,
                fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 34.sp, color = theme.ink, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).clip(RoundedCornerShape(22.dp)).background(theme.ink.copy(alpha = 0.14f))
                    .border(1.dp, theme.accent.copy(alpha = 0.6f), RoundedCornerShape(22.dp)).padding(vertical = 22.dp, horizontal = 8.dp),
            )
        }
        TextButton(onClick = {
            clipboard.setText(AnnotatedString(code))
            copied = true
        }) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = theme.ink, modifier = Modifier.size(18.dp))
            HSpace(8.dp)
            Text(if (copied) "کاپي شو" else "کاپي یې کړه", color = theme.ink)
        }
        VSpace(6.dp)
        Row(
            Modifier.clip(RoundedCornerShape(16.dp)).clickable { written = !written }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (written) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, contentDescription = null, tint = theme.accent)
            HSpace(10.dp)
            Text("ومې لیکه او خوندي مې کړ", color = theme.ink, style = MaterialTheme.typography.titleSmall)
        }
        VSpace(12.dp)
        LockButton("مخکې", theme, enabled = written, onClick = onDone)
    }
}

@Composable
private fun UnlockStep(config: LockConfig, locks: DeviceLocks, actions: SetupActions, onNext: () -> Unit) {
    val theme = config.theme
    @Composable
    fun Mark(on: Boolean) = Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, contentDescription = null, tint = theme.accent)
    LockFrame(theme, config.photoVersion) { _, _ ->
        Heading(theme, Icons.Rounded.Fingerprint, "چټک خلاصول", "سربېره پر کوډ، د تلیفون خپل قفلونه هم کارولی شئ.")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (key in listOf(UnlockKey.FINGER, UnlockKey.FACE, UnlockKey.PHONE)) {
                if (!locks.has(key) && !locks.notEnrolled(key)) continue
                val on = key in config.keys && locks.has(key)
                Choice(
                    theme, keyIcon(key), key.label,
                    when {
                        locks.notEnrolled(key) -> "لا ثبت نه دی — ټک وکړئ چې ثبت یې کړئ"
                        key == UnlockKey.PHONE -> "پام: هر څوک چې د تلیفون کوډ پېژني، تمرکز هم خلاصولی شي"
                        else -> "په یوه شېبه کې خلاصېږي"
                    },
                    selected = on, trailing = { Mark(on) }, onClick = { actions.setOwnKey(key, !on) },
                )
            }
        }
        VSpace(26.dp)
        LockButton("مخکې", theme, onClick = onNext)
    }
}

fun keyIcon(key: UnlockKey): ImageVector = when (key) {
    UnlockKey.CODE -> Icons.Rounded.Dialpad
    UnlockKey.FINGER -> Icons.Rounded.Fingerprint
    UnlockKey.FACE -> Icons.Rounded.Face
    UnlockKey.PHONE -> Icons.Rounded.Smartphone
}

@Composable
private fun ThemeStep(config: LockConfig, actions: SetupActions, onNext: () -> Unit) {
    val theme = config.theme
    LockFrame(theme, config.photoVersion) { _, _ ->
        Text("د قفل بڼه مو خوښه کړئ", style = MaterialTheme.typography.headlineSmall, color = theme.ink, textAlign = TextAlign.Center)
        VSpace(6.dp)
        Text("وروسته یې هر وخت بدلولی شئ.", style = MaterialTheme.typography.bodyMedium, color = theme.ink.copy(alpha = 0.87f))
        VSpace(18.dp)
        ThemeGallery(config.theme, config.photoVersion, theme.ink, onPick = actions::pickTheme, onPhoto = actions::pickPhoto)
        VSpace(22.dp)
        LockButton("مخکې", theme, onClick = onNext)
    }
}

@Composable
private fun AdminStep(config: LockConfig, active: Boolean, actions: SetupActions, onNext: () -> Unit) {
    val theme = config.theme
    LockFrame(theme, config.photoVersion) { _, _ ->
        Heading(
            theme, Icons.Rounded.AdminPanelSettings, "د وسیلې سرپرست",
            "تمرکز د تلیفون سرپرست کړئ. بیا که څوک یې حذف کول وغواړي، Android لومړی وايي: «دا اپ سرپرست دی، لومړی سرپرستي بنده کړئ».",
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Choice(theme, Icons.Rounded.CheckCircle, "حذف نه منل کېږي", "تر هغه چې سرپرستي فعاله وي")
            Choice(theme, Icons.Rounded.CheckCircle, "په زوره نه بندېږي", "د «Force stop» تڼۍ غیر فعاله کېږي")
            Choice(theme, Icons.Rounded.CheckCircle, "نه ویده کېږي", "Android سرپرست اپونه د خوب له لیسته باسي")
        }
        VSpace(26.dp)
        if (active) {
            LockButton("سرپرستي فعاله ده ✓ — پای", theme, onClick = onNext)
        } else {
            LockButton("سرپرستي فعاله کړه", theme, onClick = actions::activateAdmin)
            TextButton(onClick = onNext) { Text("وروسته", color = theme.ink.copy(alpha = 0.85f)) }
        }
    }
}

/** The way back in for someone who forgot the code. */
@Composable
fun ForgotScreen(
    config: LockConfig,
    onVerify: suspend (String) -> EntryReply,
    onCreate: suspend (LockType, String) -> String,
    onDone: () -> Unit,
    onCancel: () -> Unit,
) {
    val theme = config.theme
    val scope = rememberCoroutineScope()
    var verified by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    if (verified) {
        CreateCodeFlow(theme, config.photoVersion, "نوی کوډ جوړ کړئ", onCreate, onDone, onCancel = null)
        return
    }
    BackHandler(onBack = onCancel)
    LockFrame(theme, config.photoVersion) { _, _ ->
        Heading(theme, Icons.Rounded.Key, "کوډ مو هېر شوی؟", "د بېرته راوستلو هغه کوډ ولیکئ چې د کوډ د جوړولو پر مهال مو لیکلی و.")
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> text = v.uppercase().take(16); error = null },
                singleLine = true,
                placeholder = { Text("XXXX-XXXX-XXXX") },
                textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = theme.ink, unfocusedTextColor = theme.ink, cursorColor = theme.accent,
                    focusedBorderColor = theme.accent, unfocusedBorderColor = theme.ink.copy(alpha = 0.45f),
                    focusedPlaceholderColor = theme.ink.copy(alpha = 0.5f), unfocusedPlaceholderColor = theme.ink.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
            )
        }
        Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) {
            error?.let { Text(it, color = if (theme.isLight) Color(0xFFB3261E) else Color(0xFFFFD5DA), style = MaterialTheme.typography.bodyMedium) }
        }
        LockButton("وګوره", theme, enabled = !busy && CodeRules.normalizeRecovery(text).length == 12) {
            busy = true
            scope.launch {
                val reply = onVerify(text)
                busy = false
                verified = reply.ok
                if (!reply.ok) error = if (reply.lockMs > 0) "${countdown(reply.lockMs)} وروسته بیا هڅه وکړئ" else "دا کوډ سم نه دی"
            }
        }
        TextButton(onClick = onCancel) { Text("شاته", color = theme.ink.copy(alpha = 0.85f)) }
    }
}
