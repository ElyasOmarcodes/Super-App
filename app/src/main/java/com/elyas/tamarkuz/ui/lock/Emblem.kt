package com.elyas.tamarkuz.ui.lock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import com.elyas.tamarkuz.R

/**
 * The app's icon and name on the lock's backdrop. A plain view, so that it is
 * on screen within a frame; the curtain and the lock screen behind it show the
 * very same one, and the change from one to the other cannot be seen.
 */
class Emblem(context: Context) : View(context) {
    /** Drawn under the icon, or null when something else already does. */
    var backdrop: Bitmap? = null
        set(value) {
            field = value
            invalidate()
        }
    /** Hanging unseen, ready to be drawn. */
    var visible = true
        set(value) {
            field = value
            invalidate()
        }
    private var icon: Bitmap? = null
    private var name = ""

    /** A stand-in for a backdrop that is not painted yet. */
    var base = Color.TRANSPARENT

    private val dp = resources.displayMetrics.density
    private val picture = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val face = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 21 * resources.displayMetrics.scaledDensity
        typeface = runCatching { ResourcesCompat.getFont(context, FONT) }.getOrNull()
    }
    private val box = RectF()

    fun show(picture: Bitmap?, label: String, theme: LockTheme) {
        icon = picture
        name = label
        text.color = theme.ink.toArgb()
        halo.color = ColorUtils.setAlphaComponent(theme.ink.toArgb(), 36)
        contentDescription = label
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (!visible) return
        canvas.drawColor(base)
        backdrop?.let {
            box.set(0f, 0f, width.toFloat(), height.toFloat())
            canvas.drawBitmap(it, null, box, picture)
        }
        val side = 76 * dp
        val cx = width / 2f
        val cy = height * AT
        box.set(cx - side * 0.68f, cy - side * 0.68f, cx + side * 0.68f, cy + side * 0.68f)
        canvas.drawRoundRect(box, side * 0.4f, side * 0.4f, halo)
        box.set(cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2)
        icon?.let {
            face.shader = BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setRectToRect(RectF(0f, 0f, it.width.toFloat(), it.height.toFloat()), box, Matrix.ScaleToFit.FILL) })
            }
            canvas.drawRoundRect(box, side * 0.26f, side * 0.26f, face)
        }
        val shown = TextUtils.ellipsize(name, text, width - 48 * dp, TextUtils.TruncateAt.END).toString()
        canvas.drawText(shown, cx, cy + side * 0.68f + 38 * dp, text)
    }

    companion object {
        fun iconOf(context: Context, pkg: String): Bitmap? =
            runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(192, 192) }.getOrNull()

        private val FONT = R.font.vazirmatn_bold

        /** High enough to stay clear of the phone's own prompt. */
        private const val AT = 0.24f
    }
}
