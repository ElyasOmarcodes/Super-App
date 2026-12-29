package com.elyas.tamarkuz.ui.lock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elyas.tamarkuz.data.AppRule
import com.elyas.tamarkuz.data.UnlockKey
import com.elyas.tamarkuz.security.LockConfig
import com.elyas.tamarkuz.ui.components.AppIcon
import com.elyas.tamarkuz.ui.components.HSpace
import com.elyas.tamarkuz.ui.components.VSpace

/*
 * The window One UI 9.5's App Lock asks in: a pale card low on the home
 * screen, the app's icon and name on top, and one underlined way to the code.
 * Sizes, spacing and colours are measured from photographs of it.
 */

private val Ink = Color(0xFF111114)
private val InkSoft = Color(0xFF3A3A40)

/** Where an under-screen sensor sits, as a share of the screen's height. */
private const val SENSOR_AT = 0.757f

/** Loops of a fingertip, as five round strokes. */
@Composable
fun RidgeIcon(size: Dp, color: Color, modifier: Modifier = Modifier) = Canvas(modifier.size(size)) { ridges(color) }

private fun DrawScope.ridges(color: Color) {
    val s = size.minDimension / 502f
    withTransform({
        scale(s, s, Offset.Zero)
        translate(-204f, -250f)
    }) {
        val stroke = Stroke(28f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(Path().apply {
            moveTo(265f, 690f)
            cubicTo(228f, 612f, 213f, 562f, 213f, 508f)
            cubicTo(213f, 370f, 322f, 265f, 455f, 265f)
            cubicTo(592f, 265f, 695f, 368f, 695f, 500f)
            cubicTo(695f, 575f, 645f, 628f, 578f, 628f)
            cubicTo(510f, 628f, 460f, 580f, 452f, 510f)
        }, color, style = stroke)
        drawPath(Path().apply {
            moveTo(312f, 445f)
            cubicTo(342f, 386f, 394f, 350f, 455f, 350f)
            cubicTo(550f, 350f, 622f, 416f, 622f, 502f)
            cubicTo(622f, 530f, 604f, 548f, 579f, 548f)
            cubicTo(553f, 548f, 538f, 530f, 535f, 500f)
            cubicTo(530f, 456f, 500f, 428f, 458f, 428f)
            cubicTo(411f, 428f, 380f, 462f, 380f, 512f)
            cubicTo(380f, 618f, 462f, 702f, 570f, 708f)
        }, color, style = stroke)
        drawPath(Path().apply {
            moveTo(298f, 522f)
            cubicTo(302f, 612f, 344f, 688f, 410f, 736f)
        }, color, style = stroke)
    }
}

/** Frosted glass that has caught a little of every colour behind it. */
private fun DrawScope.frost() {
    drawRect(Color(0xF7EDE8E8))
    fun tint(c: Color, x: Float, y: Float, r: Float) {
        val o = Offset(size.width * x, size.height * y)
        drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), o, size.width * r), size.width * r, o)
    }
    tint(Color(0xFFFBE6D6), 0.72f, 0.10f, 0.50f)
    tint(Color(0xFFCBE5FA), 0.29f, 0.56f, 0.30f)
    tint(Color(0xFFF3CFDD), 0.22f, 1.05f, 0.34f)
    tint(Color(0xFFDDE8E3), 0.62f, 1.00f, 0.26f)
    tint(Color(0xFFDFD6E6), 1.00f, 0.72f, 0.34f)
}

@Composable
private fun Tap(text: String, onClick: () -> Unit, underline: Boolean, color: Color = if (underline) Ink else InkSoft) = Text(
    text,
    color = color,
    fontSize = 15.sp,
    fontWeight = if (underline) FontWeight.Normal else FontWeight.Bold,
    textDecoration = if (underline) TextDecoration.Underline else null,
    textAlign = TextAlign.Center,
    modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 9.dp),
)

/** The card itself. [middle] is the bold line between the text and the link, as "try face again" is. */
@Composable
fun OneUiCard(
    pkg: String?,
    label: String,
    title: String,
    text: String,
    glyph: Boolean,
    onGlyph: () -> Unit,
    middle: Pair<String, () -> Unit>?,
    link: Pair<String, () -> Unit>?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier.widthIn(max = 420.dp).fillMaxWidth()
            .shadow(10.dp, shape, ambientColor = Color(0x33000000), spotColor = Color(0x33000000))
            .clip(shape).drawBehind { frost() }
            // Taps on the card are not taps beside it.
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 25.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The icon stands left of the name, as on the original, whatever the language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(pkg, label, Color(0xFF7F52FF), size = 25.dp)
                HSpace(7.dp)
                Text(label, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
        VSpace(14.dp)
        Text(title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (glyph) {
            VSpace(1.dp)
            Box(Modifier.clip(CircleShape).clickable(onClick = onGlyph).padding(6.dp).semantics { contentDescription = "ګوته" }) {
                RidgeIcon(27.dp, InkSoft)
            }
            VSpace(4.dp)
        } else VSpace(2.dp)
        Text(text, color = InkSoft, fontSize = 15.sp, textAlign = TextAlign.Center)
        if (middle != null) {
            VSpace(5.dp)
            Tap(middle.first, middle.second, underline = false)
        }
        if (link != null) {
            VSpace(if (middle != null) 8.dp else 6.dp)
            Tap(link.first, link.second, underline = true)
        } else VSpace(12.dp)
    }
}

/** Places the card just above the sensor, and draws the sensor's button when [onSensor] is given. */
@Composable
private fun OneUiStage(onSensor: (() -> Unit)?, onOutside: (() -> Unit)?, card: @Composable (Modifier) -> Unit) {
    val moving = LocalBackdropMotion.current
    val rise = remember { Animatable(if (moving) 0f else 1f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(220)) }
    BoxWithConstraints(
        Modifier.fillMaxSize().then(
            if (onOutside != null) Modifier.clickable(remember { MutableInteractionSource() }, indication = null, onClick = onOutside) else Modifier
        )
    ) {
        val sensor = maxHeight * SENSOR_AT
        val roomy = maxHeight > 560.dp
        Box(
            Modifier.align(if (roomy) Alignment.BottomCenter else Alignment.Center)
                .padding(horizontal = 9.dp)
                .padding(bottom = if (roomy) maxHeight - sensor + 70.dp else 0.dp)
                .graphicsLayer {
                    alpha = rise.value
                    translationY = (1f - rise.value) * 24.dp.toPx()
                },
        ) { card(Modifier) }
        if (roomy && onSensor != null) {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = sensor - 43.dp).size(86.dp).clip(CircleShape)
                    .background(Color(0xF2E4E2E6)).clickable(onClick = onSensor),
                contentAlignment = Alignment.Center,
            ) { RidgeIcon(51.dp, Color.Black) }
        }
    }
}

private fun scanText(keys: Set<UnlockKey>) = when {
    UnlockKey.FINGER in keys -> "خپله ګوته سکن کړئ."
    UnlockKey.FACE in keys -> "خپل مخ تلیفون ته ونیسئ."
    UnlockKey.PHONE in keys -> "د تلیفون خپل قفل خلاص کړئ."
    else -> "خپل کوډ ولیکئ."
}

/**
 * A locked, timed or blocked app, asked for over the home screen.
 * [hidden] while Android shows a window of its own, so there are never two.
 */
@Composable
fun OneUiGate(
    appLabel: String,
    pkg: String?,
    rule: AppRule,
    unlockMinutes: Int,
    config: LockConfig,
    keys: Set<UnlockKey>,
    hidden: Boolean,
    notice: String?,
    onHome: () -> Unit,
    onSubmit: suspend (String) -> EntryReply,
    onFinger: () -> Unit,
    onFace: () -> Unit,
    onPhone: () -> Unit,
    onTyping: () -> Unit,
    initialLockMs: Long = 0,
    startTyping: Boolean = false,
    /** Only for pictures: on a real phone Android itself lights up the sensor. */
    drawSensor: Boolean = false,
) {
    var typing by remember { mutableStateOf(startTyping) }
    var asking by remember { mutableStateOf(rule == AppRule.LOCK) }
    if (typing) {
        LockFrame(config.theme, config.photoVersion) { keySize, roomy ->
            AppIcon(pkg, appLabel, config.theme.accent, size = if (roomy) 60.dp else 44.dp)
            VSpace(14.dp)
            Text(appLabel, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            VSpace(4.dp)
            Text("خپل کوډ ولیکئ", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
            VSpace(26.dp)
            LockPanel(config.type, config.length, config.theme, onSubmit, shuffle = config.shuffle, initialLockMs = initialLockMs, keySize = keySize)
            VSpace(10.dp)
            Tap("لغوه", onHome, underline = true, color = Color.White)
        }
        return
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.16f)))
    if (hidden) return
    val typeCode: Pair<String, () -> Unit>? = when {
        UnlockKey.CODE in keys -> "کوډ وکاروئ" to { onTyping(); typing = true }
        UnlockKey.PHONE in keys -> "د تلیفون کوډ وکاروئ" to onPhone
        else -> null
    }
    val finger = UnlockKey.FINGER in keys
    val face = UnlockKey.FACE in keys
    OneUiStage(onSensor = onFinger.takeIf { drawSensor && finger && asking }, onOutside = onHome) { m ->
        when {
            rule == AppRule.BLOCK -> OneUiCard(
                pkg, appLabel, "دا اپ بند دی", "دا د تمرکز وخت دی.", glyph = false, onGlyph = {}, middle = null, link = "سمه ده" to onHome, modifier = m,
            )
            !asking -> OneUiCard(
                pkg, appLabel, "دا اپ بند دی", "یوازې د $unlockMinutes دقیقو لپاره خلاصېږي.", glyph = false, onGlyph = {},
                middle = "بېرته مطالعې ته" to onHome,
                link = "زه یې خلاصول غواړم" to { asking = true; if (finger) onFinger() else if (face) onFace() }, modifier = m,
            )
            else -> OneUiCard(
                pkg, appLabel, "خپل هویت تایید کړئ", notice ?: scanText(keys),
                glyph = finger && face, onGlyph = onFinger,
                middle = when {
                    face -> (if (finger) "د مخ پېژندنه وکاروئ" else "بیا مخ وښایئ") to onFace
                    // Under-screen sensors listen by themselves; this is for after a refusal.
                    finger && notice != null -> "ګوته بیا وآزمویئ" to onFinger
                    else -> null
                },
                link = typeCode, modifier = m,
            )
        }
    }
}

/** The same card in front of Tamarkuz itself. */
@Composable
fun OneUiEntry(pkg: String?, theme: LockTheme, photoVersion: Long, keys: Set<UnlockKey>, onPhone: () -> Unit, onType: () -> Unit) {
    LockBackdrop(theme, photoVersion, Modifier.fillMaxSize()) {
        OneUiStage(onSensor = onPhone.takeIf { UnlockKey.FINGER in keys }, onOutside = null) { m ->
            OneUiCard(
                pkg, "تمرکز", "خپل هویت تایید کړئ", scanText(keys),
                glyph = UnlockKey.FINGER in keys && UnlockKey.FACE in keys, onGlyph = onPhone,
                middle = if (UnlockKey.FACE in keys) "د مخ پېژندنه وکاروئ" to onPhone else null,
                link = "کوډ وکاروئ" to onType, modifier = m,
            )
        }
    }
}
