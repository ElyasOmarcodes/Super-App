package com.elyas.tamarkuz.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.elyas.tamarkuz.ui.theme.Brand
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// region surfaces

/** Soft colour blooms behind a screen, the way iOS and the new Telegram tint their backgrounds. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.3f
    val a = if (dark) 0.22f else 0.16f
    Box(
        modifier
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(listOf(Brand.Violet.copy(alpha = a), Color.Transparent), center = Offset(size.width * 0.9f, 0f), radius = size.width * 0.85f),
                    radius = size.width * 0.85f, center = Offset(size.width * 0.9f, 0f),
                )
                drawCircle(
                    Brush.radialGradient(listOf(Brand.Coral.copy(alpha = a * 0.7f), Color.Transparent), center = Offset(0f, size.height * 0.18f), radius = size.width * 0.7f),
                    radius = size.width * 0.7f, center = Offset(0f, size.height * 0.18f),
                )
                drawCircle(
                    Brush.radialGradient(listOf(Brand.Magenta.copy(alpha = a * 0.45f), Color.Transparent), center = Offset(size.width * 0.6f, size.height * 0.75f), radius = size.width * 0.8f),
                    radius = size.width * 0.8f, center = Offset(size.width * 0.6f, size.height * 0.75f),
                )
            }
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) { content() }
    }
}

private fun Color.luminance() = 0.299f * red + 0.587f * green + 0.114f * blue

/** An inset grouped card, as in iOS Settings and Telegram: rows separated by hairlines. */
@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(14.dp, shape, ambientColor = Color(0x187F52FF), spotColor = Color(0x147F52FF))
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), shape),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
    }
}

/** A captioned group, as in iOS Settings. Use inside one lazy item: lazy items overlap multiple children. */
@Composable
fun Section(
    label: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (label != null) GroupLabel(label, trailing = trailing)
        VSpace(4.dp)
        GroupCard(content = content)
    }
}

/** A chevron pointing onward, mirrored for right-to-left. */
@Composable
fun Chevron() {
    Icon(
        Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
        tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(22.dp),
    )
}

/** A card holding free content rather than rows. */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    GroupCard(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(padding),
            content = content,
        )
    }
}

/** A Settings-style row: a solid rounded-square icon, a title, an optional subtitle and a trailing control. */
@Composable
fun GroupRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SquircleIcon(icon, tint)
        HSpace(14.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailing != null) {
            HSpace(10.dp)
            trailing()
        }
    }
}

@Composable
fun GroupDivider() {
    HorizontalDivider(
        Modifier.padding(start = 64.dp),
        thickness = 0.8.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
    )
}

@Composable
fun SquircleIcon(icon: ImageVector, tint: Color, size: Dp = 34.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.78f)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.58f))
    }
}

@Composable
fun IconBubble(icon: ImageVector, tint: Color, size: Dp = 46.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.34f))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
fun LetterAvatar(label: String, color: Color, size: Dp = 44.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0.10f)))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.firstOrNull()?.uppercase() ?: "?",
            color = color,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.42f).sp,
        )
    }
}

/** The real launcher icon when the app is installed, otherwise a tinted letter. */
@Composable
fun AppIcon(pkg: String?, label: String, color: Color, size: Dp = 44.dp) {
    val context = LocalContext.current
    val bitmap: ImageBitmap? = remember(pkg) {
        pkg?.let {
            runCatching {
                context.packageManager.getApplicationIcon(it).toBitmap(128, 128).asImageBitmap()
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap, contentDescription = null,
            modifier = Modifier.size(size).clip(RoundedCornerShape(size * 0.26f)),
        )
    } else {
        LetterAvatar(label, color, size)
    }
}

// endregion

// region headers and labels

/** iOS-style large title. */
@Composable
fun LargeHeader(title: String, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineLarge)
            if (subtitle != null) {
                VSpace(2.dp)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

/** Small grey caption above a group, as in iOS Settings. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        color = color,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
fun DoneMark(done: Boolean) {
    if (done) Icon(Icons.Rounded.CheckCircle, contentDescription = "فعال", tint = Brand.Mint, modifier = Modifier.size(26.dp))
}

// endregion

// region controls

@Composable
fun SoftSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Switch(
        checked = checked,
        onCheckedChange = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCheckedChange(it)
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = Brand.Mint,
            checkedBorderColor = Color.Transparent,
            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            uncheckedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color.White,
        ),
    )
}

/** iOS-style segmented control with a thumb that springs between options. */
@Composable
fun SegmentedPill(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(3.dp)
    ) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * selected, spring(dampingRatio = 0.72f, stiffness = 420f), label = "seg")
        Box(
            Modifier
                .offset(x = x)
                .width(w)
                .fillMaxHeight()
                .shadow(6.dp, RoundedCornerShape(11.dp), ambientColor = Color(0x22000000), spotColor = Color(0x22000000))
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.surface)
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                val color by animateColorAsState(
                    if (i == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "segText",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (i != selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
                }
            }
        }
    }
}

/** A ring that fills with the brand gradient, for the protection score. */
@Composable
fun ProgressRing(progress: Float, size: Dp, stroke: Dp, track: Color, content: @Composable () -> Unit) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "ring")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val inset = s / 2
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - s, this.size.height - s)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(s))
            rotate(-90f) {
                drawArc(
                    Brush.sweepGradient(listOf(Color(0xFFB9F5D0), Color.White, Color(0xFFFFE1E4), Color(0xFFB9F5D0))),
                    0f, 360f * p, false, Offset(inset, inset), arcSize, style = Stroke(s, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

/** An ADB command in a monospace box, copied with one tap. */
@Composable
fun CopyCommand(command: String) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1C1A23))
                .clickable {
                    clipboard.setText(AnnotatedString(command))
                    copied = true
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                command,
                color = Color(0xFFE8E3F2),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                modifier = Modifier.weight(1f),
            )
            HSpace(10.dp)
            Icon(
                if (copied) Icons.Rounded.Done else Icons.Rounded.ContentCopy,
                contentDescription = "کاپي",
                tint = if (copied) Brand.Mint else Color(0xFFB9A3FF),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// endregion

// region code entry

/** Dots showing how many digits have been typed; shakes on a wrong code. */
@Composable
fun CodeDots(length: Int, filled: Int, error: Boolean, onDark: Boolean, shakeKey: Int) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeKey) {
        if (shakeKey == 0) return@LaunchedEffect
        for (x in listOf(18f, -16f, 12f, -8f, 4f, 0f)) shake.animateTo(x, spring(stiffness = Spring.StiffnessHigh))
    }
    val on = if (onDark) Color.White else MaterialTheme.colorScheme.primary
    val off = if (onDark) Color.White.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outline
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            repeat(length) { i ->
                val isOn = i < filled
                val size by animateDpAsState(if (isOn) 16.dp else 13.dp, spring(dampingRatio = 0.45f), label = "dot")
                val color by animateColorAsState(
                    when {
                        error -> Color(0xFFFF6B7A)
                        isOn -> on
                        else -> off
                    },
                    label = "dotColor",
                )
                Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(size).clip(CircleShape).background(color))
                }
            }
        }
    }
}

/** Round, pillowy number pad, always left to right as phone keypads are. */
@Composable
fun Keypad(onDigit: (Char) -> Unit, onDelete: () -> Unit, onDark: Boolean, modifier: Modifier = Modifier, keySize: Dp = 74.dp) {
    val rows = listOf("123", "456", "789")
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            rows.forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    r.forEach { d -> KeyButton(onDark, keySize, onClick = { onDigit(d) }) { KeyLabel(d.toString(), onDark) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                Spacer(Modifier.size(keySize))
                KeyButton(onDark, keySize, onClick = { onDigit('0') }) { KeyLabel("0", onDark) }
                KeyButton(onDark, keySize, filled = false, onClick = onDelete) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Backspace, contentDescription = "پاکول",
                        tint = if (onDark) Color.White else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyLabel(text: String, onDark: Boolean) {
    Text(
        text,
        fontSize = 28.sp,
        fontWeight = FontWeight.Medium,
        color = if (onDark) Color.White else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun KeyButton(onDark: Boolean, size: Dp, filled: Boolean = true, onClick: () -> Unit, content: @Composable () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.45f), label = "key")
    val bg = when {
        !filled -> Color.Transparent
        onDark -> Color.White.copy(alpha = if (pressed) 0.30f else 0.16f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    Box(
        Modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(bg)
            .then(if (filled && onDark) Modifier.border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape) else Modifier)
            .clickable(interactionSource = interaction, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

class CodeEntryState {
    var code by mutableStateOf("")
    var error by mutableStateOf(false)
    var shakeKey by mutableIntStateOf(0)
}

@Composable
fun CodeEntry(
    length: Int,
    onDark: Boolean,
    onComplete: (String) -> Boolean,
    modifier: Modifier = Modifier,
    initial: String = "",
    keySize: Dp = 74.dp,
) {
    val state = remember { CodeEntryState().apply { code = initial } }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CodeDots(length, state.code.length, state.error, onDark, state.shakeKey)
        VSpace(10.dp)
        Box(Modifier.height(22.dp)) {
            if (state.error) {
                Text(
                    "کوډ سم نه دی، بیا هڅه وکړئ",
                    color = if (onDark) Color(0xFFFFD5DA) else MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        VSpace(14.dp)
        Keypad(
            onDark = onDark,
            keySize = keySize,
            onDigit = { d ->
                if (state.code.length >= length) return@Keypad
                state.error = false
                state.code += d
                if (state.code.length == length) {
                    if (!onComplete(state.code)) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        state.error = true
                        state.shakeKey++
                        scope.launch {
                            delay(250)
                            state.code = ""
                        }
                    }
                }
            },
            onDelete = {
                state.error = false
                state.code = state.code.dropLast(1)
            },
        )
    }
}

// endregion

@Composable
fun GradientBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.background(Brand.gradient)) {
        Box(
            Modifier
                .offset(x = (-80).dp, y = (-60).dp)
                .size(280.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 90.dp, y = 60.dp)
                .size(320.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
        )
        content()
    }
}

@Composable
fun GlassSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.16f),
        contentColor = Color.White,
    ) { content() }
}

@Composable
fun HSpace(w: Dp) = Spacer(Modifier.width(w))

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))
