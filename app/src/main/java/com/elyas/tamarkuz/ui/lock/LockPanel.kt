package com.elyas.tamarkuz.ui.lock

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elyas.tamarkuz.security.CodeRules
import com.elyas.tamarkuz.security.LockType
import com.elyas.tamarkuz.security.Verdict
import com.elyas.tamarkuz.ui.components.VSpace
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the screen behind a code entry answers: accepted, or why not, or how long to wait. */
data class EntryReply(val ok: Boolean, val message: String? = null, val lockMs: Long = 0)

fun Verdict.reply(): EntryReply = when (this) {
    Verdict.Ok -> EntryReply(true)
    is Verdict.Wrong -> EntryReply(false, if (left <= 2) "کوډ سم نه دی — $left هڅې پاتې دي" else "کوډ سم نه دی، بیا هڅه وکړئ")
    is Verdict.Locked -> EntryReply(false, lockMs = ms)
}

fun countdown(ms: Long): String {
    val s = (ms + 999) / 1000
    return "%d:%02d".format(java.util.Locale.US, s / 60, s % 60)
}

private val Wrong = Color(0xFFFF6B7A)

/** The entry itself, for whichever kind of code the owner chose, in the dress of [theme]. */
@Composable
fun LockPanel(
    type: LockType,
    length: Int,
    theme: LockTheme,
    onSubmit: suspend (String) -> EntryReply,
    modifier: Modifier = Modifier,
    shuffle: Boolean = false,
    initial: String = "",
    initialLockMs: Long = 0,
    keySize: Dp = 74.dp,
    /** While choosing a new password: show how strong it is. */
    creating: Boolean = false,
    /** The phone's own locks as a second way in, with the icon of the one on offer. */
    onPhone: (() -> Unit)? = null,
    phoneIcon: ImageVector = Icons.Rounded.Fingerprint,
) {
    val scope = rememberCoroutineScope()
    val latestSubmit by rememberUpdatedState(onSubmit)
    val haptic = LocalHapticFeedback.current
    var message by remember { mutableStateOf<String?>(null) }
    var failures by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var lockedUntil by remember { mutableLongStateOf(if (initialLockMs > 0) SystemClock.elapsedRealtime() + initialLockMs else 0L) }
    var left by remember { mutableLongStateOf(initialLockMs) }
    LaunchedEffect(lockedUntil) {
        while (lockedUntil > 0) {
            left = lockedUntil - SystemClock.elapsedRealtime()
            if (left <= 0) {
                left = 0
                lockedUntil = 0
                message = null
            }
            delay(250)
        }
    }
    val enabled = !busy && left <= 0

    fun submit(code: String, onRejected: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val reply = latestSubmit(code)
            busy = false
            if (reply.ok) {
                message = null
                onRejected() // a fresh, empty field for whatever comes next
                return@launch
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            message = reply.message
            failures++
            if (reply.lockMs > 0) {
                left = reply.lockMs
                lockedUntil = SystemClock.elapsedRealtime() + reply.lockMs
            }
            delay(350)
            onRejected()
        }
    }

    val note = if (left > 0) "ډېرې ناسمې هڅې — ${countdown(left)} وروسته بیا هڅه وکړئ" else message

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        when (type) {
            LockType.PIN -> {
                var code by remember(length) { mutableStateOf(initial) }
                val order = remember(shuffle) { if (shuffle) "0123456789".toList().shuffled() else "1234567890".toList() }
                CodeDots(length, code.length, failures, message != null && code.isEmpty().not() && !busy, theme)
                Note(note, theme)
                Keypad(
                    order, theme, keySize, enabled,
                    onDigit = { d ->
                        if (code.length < length) {
                            if (code.isEmpty()) message = null
                            code += d
                            if (code.length == length) submit(code) { code = "" }
                        }
                    },
                    onDelete = { code = code.dropLast(1) },
                    onPhone = onPhone,
                    phoneIcon = phoneIcon,
                )
            }
            LockType.PATTERN -> {
                Note(note, theme)
                PatternPad(theme, enabled, failures, size = keySize * 3.6f) { submit(it) {} }
                if (onPhone != null) PhoneButton(theme, phoneIcon, onPhone)
            }
            LockType.PASSWORD -> {
                var text by remember { mutableStateOf(initial) }
                PasswordField(text, { text = it; message = null }, theme, enabled, creating) { submit(text) { text = "" } }
                Note(note, theme)
                Button(
                    onClick = { submit(text) { text = "" } },
                    enabled = enabled && text.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = theme.ink, contentColor = theme.base,
                        disabledContainerColor = theme.ink.copy(alpha = 0.25f), disabledContentColor = theme.ink.copy(alpha = 0.6f),
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp).height(52.dp),
                ) { Text(if (creating) "مخکې" else "خلاص یې کړه", style = MaterialTheme.typography.titleSmall) }
                if (onPhone != null) {
                    VSpace(12.dp)
                    PhoneButton(theme, phoneIcon, onPhone)
                }
            }
        }
    }
}

@Composable
private fun Note(text: String?, theme: LockTheme) {
    Box(Modifier.heightIn(min = 46.dp), contentAlignment = Alignment.Center) {
        if (text != null) {
            Text(
                text,
                color = if (theme.isLight) Color(0xFFB3261E) else Color(0xFFFFD5DA),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PhoneButton(theme: LockTheme, icon: ImageVector, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(60.dp)) {
        Icon(icon, contentDescription = "د ګوتې نښه یا مخ", tint = theme.accent, modifier = Modifier.size(38.dp))
    }
}

/** Dots showing how many digits have been typed; they shake on a wrong code. */
@Composable
private fun CodeDots(length: Int, filled: Int, failures: Int, error: Boolean, theme: LockTheme) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(failures) {
        if (failures == 0) return@LaunchedEffect
        for (x in listOf(18f, -16f, 12f, -8f, 4f, 0f)) shake.animateTo(x, spring(stiffness = Spring.StiffnessHigh))
    }
    val hollow = theme.keys == KeyStyle.PLAIN || theme.keys == KeyStyle.LETTERS || theme.keys == KeyStyle.INK || theme.keys == KeyStyle.OUTLINE
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) },
            horizontalArrangement = Arrangement.spacedBy(if (length > 6) 9.dp else 15.dp),
        ) {
            repeat(length) { i ->
                val on = i < filled
                val dot by animateDpAsState(if (on) 15.dp else 12.dp, spring(dampingRatio = 0.45f), label = "dot")
                val color by animateColorAsState(
                    when {
                        error -> Wrong
                        on -> theme.accent
                        hollow -> Color.Transparent
                        else -> theme.ink.copy(alpha = 0.28f)
                    },
                    label = "dotColor",
                )
                // Material's playful touch: each filled dot is a different little shape.
                val shape: Shape = when {
                    theme.keys == KeyStyle.TILE -> CutCornerShape(50)
                    theme.keys == KeyStyle.TONAL && on -> listOf(CircleShape, RoundedCornerShape(30), CutCornerShape(50), RoundedCornerShape(topStartPercent = 50, bottomEndPercent = 50))[i % 4]
                    else -> CircleShape
                }
                Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(dot).clip(shape).background(color)
                            .then(if (hollow) Modifier.border(1.5.dp, if (error) Wrong else theme.ink.copy(alpha = 0.75f), shape) else Modifier)
                    )
                }
            }
        }
    }
}

private val letters = mapOf('2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL", '6' to "MNO", '7' to "PQRS", '8' to "TUV", '9' to "WXYZ")

/** Always left to right, as phone keypads are. [order] holds the ten digits, the last one going below. */
@Composable
private fun Keypad(
    order: List<Char>,
    theme: LockTheme,
    size: Dp,
    enabled: Boolean,
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    onPhone: (() -> Unit)?,
    phoneIcon: ImageVector,
) {
    val wide = theme.keys == KeyStyle.TONAL
    val gapX = if (wide) 10.dp else size * 0.28f
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(if (wide) 9.dp else size * 0.18f), horizontalAlignment = Alignment.CenterHorizontally) {
            order.take(9).chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gapX)) {
                    row.forEach { d -> DigitKey(d, theme, size, enabled) { onDigit(d) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gapX)) {
                if (onPhone != null) {
                    KeyBox(theme, size, enabled = true, filled = false, label = "د ګوتې نښه یا مخ", onClick = onPhone) {
                        Icon(phoneIcon, contentDescription = null, tint = theme.accent, modifier = Modifier.size(size * 0.46f))
                    }
                } else {
                    Box(Modifier.size(keyWidth(theme, size), size))
                }
                DigitKey(order[9], theme, size, enabled) { onDigit(order[9]) }
                KeyBox(theme, size, enabled, filled = false, label = "پاکول", onClick = onDelete) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = null, tint = theme.ink)
                }
            }
        }
    }
}

private fun keyWidth(theme: LockTheme, size: Dp) = if (theme.keys == KeyStyle.TONAL) size * 1.28f else size

@Composable
private fun DigitKey(d: Char, theme: LockTheme, size: Dp, enabled: Boolean, onClick: () -> Unit) {
    KeyBox(theme, size, enabled, filled = true, label = d.toString(), onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                d.toString(),
                fontSize = (size.value * 0.38f).sp,
                lineHeight = (size.value * 0.42f).sp,
                fontWeight = if (theme.keys == KeyStyle.PLAIN || theme.keys == KeyStyle.LETTERS || theme.keys == KeyStyle.INK) FontWeight.Normal else FontWeight.Medium,
                color = theme.ink,
            )
            if (theme.keys == KeyStyle.PLAIN || theme.keys == KeyStyle.LETTERS) {
                Text(letters[d].orEmpty(), fontSize = 9.sp, lineHeight = 10.sp, letterSpacing = 1.5.sp, color = theme.ink.copy(alpha = 0.75f))
            }
        }
    }
}

@Composable
private fun KeyBox(
    theme: LockTheme,
    size: Dp,
    enabled: Boolean,
    filled: Boolean,
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.5f), label = "press")
    val shape: Shape = when (theme.keys) {
        KeyStyle.TONAL -> RoundedCornerShape(percent = (50 - 28 * press).toInt().coerceIn(18, 50))
        KeyStyle.TILE -> CutCornerShape(29)
        else -> CircleShape
    }
    val fill = when {
        !filled -> Color.Transparent
        theme.keys == KeyStyle.TONAL -> theme.accent.copy(alpha = 0.16f + 0.24f * press)
        theme.keys == KeyStyle.PLAIN -> theme.ink.copy(alpha = 0.22f * press.coerceIn(0f, 1f))
        theme.keys == KeyStyle.OUTLINE -> theme.accent.copy(alpha = 0.30f * press.coerceIn(0f, 1f))
        theme.keys == KeyStyle.INK -> theme.accent.copy(alpha = 0.05f + 0.20f * press.coerceIn(0f, 1f))
        theme.keys == KeyStyle.TILE -> Color(0xFF0B5259).copy(alpha = (0.75f + 0.2f * press).coerceIn(0f, 1f))
        else -> theme.ink.copy(alpha = 0.16f + 0.18f * press)
    }
    val rim = when {
        !filled -> Color.Transparent
        theme.keys == KeyStyle.OUTLINE -> theme.accent.copy(alpha = 0.55f)
        theme.keys == KeyStyle.TILE -> theme.accent.copy(alpha = 0.60f)
        theme.keys == KeyStyle.INK -> theme.ink.copy(alpha = 0.35f)
        theme.keys == KeyStyle.GLASS || theme.keys == KeyStyle.LETTERS -> theme.ink.copy(alpha = 0.22f)
        else -> Color.Transparent
    }
    Box(
        Modifier
            .size(keyWidth(theme, size), size)
            .scale(1f - (if (theme.keys == KeyStyle.TONAL) 0.03f else 0.10f) * press)
            .clip(shape)
            .background(fill)
            .border(0.9.dp, rim, shape)
            .semantics { contentDescription = label }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Nine dots to draw across. The code is the dots in order, counted from the top left. */
@Composable
private fun PatternPad(theme: LockTheme, enabled: Boolean, failures: Int, size: Dp, onDrawn: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val latestDrawn by rememberUpdatedState(onDrawn)
    var path by remember { mutableStateOf(listOf<Int>()) }
    var finger by remember { mutableStateOf<Offset?>(null) }
    var wrong by remember { mutableStateOf(false) }
    LaunchedEffect(failures) {
        if (failures > 0) {
            wrong = true
            delay(700)
            wrong = false
            path = emptyList()
        }
    }
    Canvas(
        Modifier
            .size(size)
            .semantics { contentDescription = "د نقشې ځای: ټکي سره ونښلوئ" }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val cell = this.size.width / 3f
                fun hit(p: Offset): Int? {
                    val col = (p.x / cell).toInt()
                    val row = (p.y / cell).toInt()
                    if (p.x < 0 || p.y < 0 || col !in 0..2 || row !in 0..2) return null
                    val c = Offset((col + 0.5f) * cell, (row + 0.5f) * cell)
                    return if ((p - c).getDistance() < cell * 0.34f) row * 3 + col else null
                }
                fun visit(p: Offset) {
                    val next = hit(p) ?: return
                    if (next in path) return
                    val last = path.lastOrNull()
                    // Passing straight over a dot picks it up, as on the phone's own lock.
                    val middle = last?.let {
                        val r = it / 3 + next / 3
                        val c = it % 3 + next % 3
                        if (r % 2 == 0 && c % 2 == 0) r / 2 * 3 + c / 2 else null
                    }
                    path = path + listOfNotNull(middle?.takeIf { it !in path }, next)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    wrong = false
                    path = emptyList()
                    visit(down.position)
                    while (true) {
                        val change = awaitPointerEvent().changes.first()
                        if (!change.pressed) break
                        finger = change.position
                        visit(change.position)
                        change.consume()
                    }
                    finger = null
                    if (path.size > 1) latestDrawn(path.joinToString("")) else path = emptyList()
                }
            }
    ) {
        val cell = this.size.width / 3f
        fun center(i: Int) = Offset((i % 3 + 0.5f) * cell, (i / 3 + 0.5f) * cell)
        val lineColor = if (wrong) Wrong else theme.accent
        path.zipWithNext { a, b -> drawLine(lineColor.copy(alpha = 0.75f), center(a), center(b), cell * 0.055f, StrokeCap.Round) }
        finger?.let { f -> path.lastOrNull()?.let { drawLine(lineColor.copy(alpha = 0.45f), center(it), f, cell * 0.055f, StrokeCap.Round) } }
        repeat(9) { i ->
            val on = i in path
            if (on) drawCircle(lineColor.copy(alpha = 0.22f), cell * 0.27f, center(i))
            drawCircle(if (on) lineColor else theme.ink.copy(alpha = 0.7f), cell * (if (on) 0.10f else 0.065f), center(i))
        }
    }
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, theme: LockTheme, enabled: Boolean, creating: Boolean, onDone: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        singleLine = true,
        placeholder = { Text("پټنوم") },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (value.isNotEmpty()) onDone() }),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "پټنوم ښکاره کړه")
            }
        },
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = theme.ink, unfocusedTextColor = theme.ink, disabledTextColor = theme.ink.copy(alpha = 0.6f),
            focusedBorderColor = theme.accent, unfocusedBorderColor = theme.ink.copy(alpha = 0.45f), disabledBorderColor = theme.ink.copy(alpha = 0.25f),
            focusedContainerColor = theme.ink.copy(alpha = 0.10f), unfocusedContainerColor = theme.ink.copy(alpha = 0.10f), disabledContainerColor = theme.ink.copy(alpha = 0.05f),
            cursorColor = theme.accent,
            focusedTrailingIconColor = theme.ink, unfocusedTrailingIconColor = theme.ink,
            focusedPlaceholderColor = theme.ink.copy(alpha = 0.6f), unfocusedPlaceholderColor = theme.ink.copy(alpha = 0.6f),
        ),
        modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
    )
    if (creating) {
        val strength = CodeRules.strength(value)
        VSpace(10.dp)
        Row(Modifier.fillMaxWidth().widthIn(max = 360.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            val colors = listOf(Wrong, Color(0xFFFFB84D), Color(0xFF4CD98A))
            repeat(3) { i ->
                Box(
                    Modifier.weight(1f).height(5.dp).clip(CircleShape)
                        .background(if (i < strength) colors[strength - 1] else theme.ink.copy(alpha = 0.2f))
                )
            }
            Text(listOf("لنډ", "کمزوری", "ښه", "پیاوړی")[strength], color = theme.ink, style = MaterialTheme.typography.labelMedium)
        }
    }
}
