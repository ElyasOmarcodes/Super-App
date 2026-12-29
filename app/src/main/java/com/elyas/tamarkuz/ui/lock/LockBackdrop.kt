package com.elyas.tamarkuz.ui.lock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Off in previews and screenshot tests, where a moving picture never settles. */
val LocalBackdropMotion = staticCompositionLocalOf { true }

private const val TAU = (2 * PI).toFloat()

/**
 * Draws a theme's backdrop behind [content]. Every design is painted from
 * code, so it is sharp at any size, from the full screen to a gallery tile.
 */
@Composable
fun LockBackdrop(theme: LockTheme, photoVersion: Long, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val still = remember { mutableFloatStateOf(0.18f) }
    // Read only while drawing: the picture moves without recomposing the screen.
    val phase: State<Float> = if (LocalBackdropMotion.current && theme.moves) {
        rememberInfiniteTransition(label = "backdrop").animateFloat(
            0f, 1f, infiniteRepeatable(tween(26_000, easing = LinearEasing), RepeatMode.Restart), label = "phase",
        )
    } else still
    val photo = if (theme == LockTheme.PHOTO) rememberPhoto(photoVersion) else null

    Box(modifier.clipToBounds()) {
        Canvas(Modifier.matchParentSize()) { backdrop(theme, phase.value, photo) }
        content()
    }
}

private fun DrawScope.backdrop(theme: LockTheme, phase: Float, photo: ImageBitmap?) = when (theme) {
    LockTheme.TAMARKUZ -> tamarkuz(phase)
    LockTheme.ONEUI -> oneUi()
    LockTheme.GALAXY -> galaxy(phase)
    LockTheme.GLASS -> glass(phase)
    LockTheme.PIXEL -> pixel()
    LockTheme.MOUNTAINS -> mountains()
    LockTheme.AURORA -> aurora(phase)
    LockTheme.TILE -> tile()
    LockTheme.AMOLED -> amoled()
    LockTheme.PAPER -> paper()
    LockTheme.PHOTO -> photo(photo)
}

/** The backdrop as a picture, as it looks when its screen first opens. Half the size is plenty for soft shapes. */
fun backdropPicture(context: Context, theme: LockTheme, width: Int, height: Int): Bitmap {
    val image = ImageBitmap((width / 2).coerceAtLeast(1), (height / 2).coerceAtLeast(1))
    val photo = if (theme == LockTheme.PHOTO) runCatching { BitmapFactory.decodeFile(LockPhoto.file(context).path)?.asImageBitmap() }.getOrNull() else null
    CanvasDrawScope().draw(Density(context.resources.displayMetrics.density / 2), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
        backdrop(theme, 0f, photo)
    }
    return image.asAndroidBitmap()
}

private val LockTheme.moves get() = this == LockTheme.TAMARKUZ || this == LockTheme.GALAXY || this == LockTheme.GLASS || this == LockTheme.AURORA

private fun wave(phase: Float, shift: Float = 0f) = sin((phase + shift) * TAU)

private fun DrawScope.glow(color: Color, x: Float, y: Float, r: Float) {
    val c = Offset(size.width * x, size.height * y)
    val radius = max(size.width, 1f) * r
    drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), c, radius), radius, c)
}

private fun DrawScope.tamarkuz(p: Float) {
    drawRect(Brush.linearGradient(listOf(Color(0xFF7F52FF), Color(0xFFC811E2), Color(0xFFE54857)), Offset.Zero, Offset(size.width, size.height)))
    val w = size.width
    drawCircle(Color.White.copy(alpha = 0.10f), w * 0.36f, Offset(w * (0.92f + 0.03f * wave(p)), size.height * (0.08f + 0.01f * wave(p, 0.25f))))
    drawCircle(Color.White.copy(alpha = 0.07f), w * 0.42f, Offset(w * (0.08f - 0.03f * wave(p)), size.height * 0.93f))
    drawCircle(Color.White.copy(alpha = 0.05f), w * 0.22f, Offset(w * 0.2f, size.height * (0.34f + 0.012f * wave(p, 0.5f))))
}

private fun DrawScope.galaxy(p: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0C1445), Color(0xFF27348B), Color(0xFF5B3FA6), Color(0xFF14103A))))
    glow(Color(0xFF4F8CFF).copy(alpha = 0.75f), 0.10f + 0.06f * wave(p), 0.20f, 0.75f)
    glow(Color(0xFFFF7AB8).copy(alpha = 0.55f), 0.95f, 0.42f + 0.03f * wave(p, 0.3f), 0.70f)
    glow(Color(0xFF7DE2FF).copy(alpha = 0.35f), 0.55f + 0.05f * wave(p, 0.6f), 0.68f, 0.55f)
    glow(Color(0xFF8F5BFF).copy(alpha = 0.60f), 0.05f, 0.92f, 0.65f)
    // A soft planet edge catching the light.
    val c = Offset(size.width * 0.5f, size.height * 1.42f)
    val r = size.height * 0.62f
    drawCircle(Color(0xFF0A0D30).copy(alpha = 0.55f), r, c)
    drawCircle(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), c.y - r, c.y - r + size.height * 0.12f), r, c, style = Stroke(size.width * 0.006f))
}

/** Soft violet with broad, quiet ribbons. */
private fun DrawScope.oneUi() {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFFB3A0DC), Color(0xFF8D7BC8), Color(0xFF6B5BB4), Color(0xFF574A9E))))
    fun ribbon(a: Color, b: Color, x: Float, y: Float, r: Float, width: Float) = drawCircle(
        Brush.linearGradient(listOf(a, b), Offset(w * (x - r), h * y - w * r), Offset(w * (x + r), h * y + w * r)),
        w * r, Offset(w * x, h * y), style = Stroke(w * width),
    )
    ribbon(Color(0x00FFFFFF), Color(0x663A2C86), 0.92f, 0.30f, 0.62f, 0.26f)
    ribbon(Color(0x55D9CCFF), Color(0x334A3BA6), 0.10f, 0.72f, 0.66f, 0.22f)
    ribbon(Color(0x22FFFFFF), Color(0x554536A0), 0.86f, 0.86f, 0.44f, 0.16f)
}

private fun DrawScope.glass(p: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF052B47), Color(0xFF0B6E8A), Color(0xFFF2A65A), Color(0xFFE4572E))))
    val bands = listOf(
        listOf(Color(0xFF0FA3B1), Color(0xFF05668D)),
        listOf(Color(0xFF57C4C9), Color(0xFF1B7F9C)),
        listOf(Color(0xFFF7C59F), Color(0xFFEF8354)),
        listOf(Color(0xFFFF9F6B), Color(0xFFD7263D)),
        listOf(Color(0xFF8E2A5B), Color(0xFF2E1A47)),
    )
    bands.forEachIndexed { i, colors ->
        val top = size.height * (0.16f + i * 0.17f)
        val amp = size.height * 0.055f
        val path = Path().apply {
            moveTo(0f, top + amp * wave(p, i * 0.17f))
            cubicTo(
                size.width * 0.35f, top - amp * (1.6f + 0.4f * wave(p, i * 0.2f)),
                size.width * 0.65f, top + amp * (2.2f + 0.4f * wave(p, 0.4f + i * 0.1f)),
                size.width, top - amp * wave(p, i * 0.13f),
            )
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path, Brush.linearGradient(colors.map { it.copy(alpha = 0.88f) }, Offset(0f, top), Offset(size.width, top + size.height * 0.35f)))
        drawPath(path, Color.White.copy(alpha = 0.16f), style = Stroke(size.width * 0.004f))
    }
    drawRect(Color.Black.copy(alpha = 0.14f))
}

/** A soft-cornered flower, the playful shape family of Material design. */
private fun flower(center: Offset, r: Float, petals: Int, depth: Float, turn: Float = 0f) = Path().apply {
    val steps = 180
    for (i in 0..steps) {
        val a = i / steps.toFloat() * TAU
        val rr = r * (1f - depth + depth * cos(a * petals))
        val x = center.x + rr * cos(a + turn)
        val y = center.y + rr * sin(a + turn)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun DrawScope.pixel() {
    drawRect(Color(0xFFF3EAFF))
    val w = size.width
    drawPath(flower(Offset(w * 0.98f, size.height * 0.10f), w * 0.50f, 8, 0.07f, 0.2f), Color(0xFFDCC8FF))
    drawPath(flower(Offset(w * 0.02f, size.height * 0.40f), w * 0.30f, 4, 0.14f, 0.5f), Color(0xFFFFD9E4))
    drawPath(flower(Offset(w * 0.92f, size.height * 0.92f), w * 0.46f, 12, 0.045f), Color(0xFFCFE8D5))
    drawCircle(Color(0xFFFFE7B8), w * 0.20f, Offset(w * 0.10f, size.height * 0.95f))
}

private fun DrawScope.mountains() {
    drawRect(Brush.verticalGradient(0f to Color(0xFF2A1B4F), 0.28f to Color(0xFF7A3468), 0.50f to Color(0xFFE8705F), 0.66f to Color(0xFFFFC27A), 1f to Color(0xFFFFC27A)))
    glow(Color(0xFFFFE9B0).copy(alpha = 0.85f), 0.70f, 0.52f, 0.62f)
    drawCircle(Color(0xFFFFF3D0), size.width * 0.085f, Offset(size.width * 0.70f, size.height * 0.52f))
    val ridges = listOf(
        Triple(0.56f, 0.10f, Color(0xFFB4567A)),
        Triple(0.63f, 0.11f, Color(0xFF7C3B6C)),
        Triple(0.72f, 0.10f, Color(0xFF4A2352)),
        Triple(0.83f, 0.08f, Color(0xFF241233)),
    )
    ridges.forEachIndexed { i, (level, height, color) ->
        val rnd = Random(31 + i * 7)
        val peaks = 5 + i * 2
        val base = size.height * level
        val path = Path().apply {
            moveTo(0f, base)
            for (k in 0..peaks) {
                val x = size.width * k / peaks
                val up = k % 2 == 1
                val y = base - size.height * height * (if (up) 0.55f + rnd.nextFloat() * 0.6f else rnd.nextFloat() * 0.25f)
                // A shoulder between peak and valley keeps the ridge from looking like a saw.
                if (k > 0) {
                    val px = size.width * (k - 0.5f) / peaks
                    lineTo(px, base - size.height * height * (0.28f + rnd.nextFloat() * 0.28f))
                }
                lineTo(x, y)
            }
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path, Brush.verticalGradient(listOf(color, color.copy(red = color.red * 0.75f, green = color.green * 0.7f, blue = color.blue * 0.8f)), base - size.height * height, size.height))
    }
    drawRect(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color(0x80120820)))
}

private fun DrawScope.aurora(p: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF030B1E), Color(0xFF062B33), Color(0xFF041218))))
    val rnd = Random(7)
    repeat(110) { i ->
        val a = 0.25f + 0.55f * rnd.nextFloat()
        val twinkle = 0.75f + 0.25f * sin((p * 6 + i * 0.37f) * TAU)
        drawCircle(Color.White.copy(alpha = a * twinkle), size.width * (0.0012f + 0.0024f * rnd.nextFloat()), Offset(size.width * rnd.nextFloat(), size.height * 0.75f * rnd.nextFloat()))
    }
    val ribbons = listOf(Color(0xFF2CFFB0), Color(0xFF27C8FF), Color(0xFF9B5CFF))
    ribbons.forEachIndexed { i, color ->
        val slices = 64
        val sw = size.width / slices
        for (s in 0 until slices) {
            val x = s / slices.toFloat()
            val y = 0.30f + i * 0.085f + 0.055f * sin((x * 1.3f + p + i * 0.31f) * TAU) + 0.022f * sin((x * 3.1f - p * 2 + i * 0.2f) * TAU)
            val tall = 0.20f + 0.08f * sin((x * 2.2f + p + i * 0.5f) * TAU)
            val glow = 0.20f + 0.14f * sin((x * 4.7f + p * 3 + i) * TAU)
            val top = size.height * (y - tall)
            val bottom = size.height * (y + 0.05f)
            drawRect(
                Brush.verticalGradient(0f to Color.Transparent, 0.8f to color.copy(alpha = glow.coerceIn(0.04f, 1f)), 1f to Color.Transparent, startY = top, endY = bottom),
                Offset(s * sw, top), Size(sw + 1f, bottom - top), blendMode = BlendMode.Plus,
            )
        }
    }
    // Dark pines along the bottom edge.
    val trees = Random(3)
    val path = Path().apply {
        moveTo(0f, size.height)
        var x = 0f
        while (x < size.width) {
            val tw = size.width * (0.035f + 0.045f * trees.nextFloat())
            val th = size.height * (0.03f + 0.055f * trees.nextFloat())
            lineTo(x, size.height * 0.965f)
            lineTo(x + tw / 2, size.height * 0.965f - th)
            lineTo(x + tw, size.height * 0.965f)
            x += tw
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, Color(0xFF010709))
}

/** Eight-pointed stars and crosses, as on the tiles of Herat and Mazar. */
private fun DrawScope.tile() {
    drawRect(Color(0xFF06363B))
    val cell = size.width / 4f
    val gold = Color(0xFFE9C46A)
    val line = Stroke(cell * 0.018f)
    val rows = (size.height / cell).toInt() + 1
    for (row in 0..rows) for (col in 0..4) {
        val c = Offset(col * cell, row * cell)
        val r = cell * 0.5f
        val star = Path().apply {
            for (k in 0 until 16) {
                val a = k / 16f * TAU - TAU / 4
                val rr = if (k % 2 == 0) r else r * 0.765f
                val pt = Offset(c.x + rr * cos(a), c.y + rr * sin(a))
                if (k == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
            close()
        }
        drawPath(star, if ((row + col) % 2 == 0) Color(0xFF0B5259) else Color(0xFF0E4A66))
        drawPath(star, gold.copy(alpha = 0.42f), style = line)
        for (turn in listOf(0f, 45f)) rotate(turn, c) {
            val q = r * 0.42f
            drawRect(gold.copy(alpha = 0.26f), Offset(c.x - q / 1.42f, c.y - q / 1.42f), Size(q * 1.42f, q * 1.42f), style = line)
        }
        drawCircle(gold.copy(alpha = 0.35f), r * 0.10f, c)
    }
    // Calm the middle, where the keys sit.
    drawRect(Brush.radialGradient(listOf(Color(0xE6042A2E), Color(0xB3042A2E), Color(0x33042A2E)), Offset(size.width / 2, size.height * 0.56f), size.height * 0.62f))
}

private fun DrawScope.amoled() {
    drawRect(Color.Black)
    val c = Offset(size.width * 0.5f, size.height * 0.17f)
    for (i in 0..5) {
        val t = i / 5f
        drawCircle(
            Brush.sweepGradient(listOf(Color(0xFF7F52FF), Color(0xFF00E5FF), Color(0xFFFF3D9A), Color(0xFF7F52FF)), c),
            size.width * (0.30f + 0.085f * i), c, alpha = 0.62f * (1f - t) + 0.04f, style = Stroke(size.width * 0.0032f),
        )
    }
}

private fun DrawScope.paper() {
    drawRect(Color(0xFFF7EFDF))
    val gap = size.height / 26f
    var y = gap * 2
    while (y < size.height) {
        drawLine(Color(0xFF7FA3C7).copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), size.width * 0.0025f)
        y += gap
    }
    drawLine(Color(0xFFD9694A).copy(alpha = 0.38f), Offset(size.width * 0.90f, 0f), Offset(size.width * 0.90f, size.height), size.width * 0.004f)
    // The ring a tea glass leaves behind.
    val c = Offset(size.width * 0.16f, size.height * 0.12f)
    drawCircle(Color(0xFFA9713F).copy(alpha = 0.16f), size.width * 0.155f, c, style = Stroke(size.width * 0.018f))
    drawCircle(Color(0xFFA9713F).copy(alpha = 0.10f), size.width * 0.135f, c, style = Stroke(size.width * 0.006f))
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0x22855A2B)), Offset(size.width / 2, size.height / 2), size.height * 0.72f))
}

private fun DrawScope.photo(image: ImageBitmap?) {
    if (image == null) {
        drawRect(Brush.linearGradient(listOf(Color(0xFF3A3A52), Color(0xFF1B1B26))))
        return
    }
    val scale = max(size.width / image.width, size.height / image.height)
    val w = (size.width / scale).toInt().coerceIn(1, image.width)
    val h = (size.height / scale).toInt().coerceIn(1, image.height)
    drawImage(
        image,
        srcOffset = IntOffset((image.width - w) / 2, (image.height - h) / 2), srcSize = IntSize(w, h),
        dstSize = IntSize(size.width.toInt() + 1, size.height.toInt() + 1),
    )
    // Keeps white keys readable on a bright photo.
    drawRect(Brush.verticalGradient(listOf(Color(0x59000000), Color(0x73000000), Color(0x99000000))))
}

/** The owner's own picture, copied in and shrunk so it opens at once and needs no storage permission. */
object LockPhoto {
    private const val MAX_SIDE = 2000

    fun file(context: Context) = File(context.filesDir, "lock_photo.jpg")

    suspend fun save(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val side = max(info.size.width, info.size.height)
                if (side > MAX_SIDE) {
                    val f = MAX_SIDE.toFloat() / side
                    decoder.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val temp = File(context.filesDir, "lock_photo.tmp")
            temp.outputStream().use { check(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it)) }
            check(temp.renameTo(file(context)))
        }.isSuccess
    }
}

@Composable
private fun rememberPhoto(version: Long): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, version) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(LockPhoto.file(context).path)?.asImageBitmap() }.getOrNull()
        }
    }
    return image
}
