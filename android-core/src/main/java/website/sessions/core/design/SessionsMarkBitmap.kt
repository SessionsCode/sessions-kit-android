package website.sessions.core.design

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb

/**
 * The Sessions S as a bitmap, for surfaces that can't run Compose drawing — a Glance widget.
 * [field]: on Sessions Go's icon field, in a rounded square; otherwise the bare lanes in white,
 * for the caller to tint.
 */
fun sessionsMarkBitmap(sizePx: Int, field: Boolean = true): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val side = sizePx.toFloat()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    if (field) {
        val corner = side * 0.28f
        val clip = Path().apply { addRoundRect(RectF(0f, 0f, side, side), corner, corner, Path.Direction.CW) }
        canvas.clipPath(clip)
        paint.shader = LinearGradient(
            0f, 0f, side, side,
            SessionsMarkArt.fieldStops.map { it.toArgb() }.toIntArray(),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, side, side, paint)
        val glow = SessionsMarkArt.glowColor
        paint.shader = RadialGradient(
            SessionsMarkArt.GLOW_X * side,
            SessionsMarkArt.GLOW_Y * side,
            SessionsMarkArt.GLOW_RADIUS * side,
            intArrayOf(glow.copy(alpha = SessionsMarkArt.GLOW_OPACITY).toArgb(), glow.copy(alpha = 0f).toArgb()),
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, side, side, paint)
        paint.shader = null
    } else {
        // No field round it: the S fills more of the square.
        canvas.scale(1.15f, 1.15f, side / 2, side / 2)
    }
    SessionsMarkArt.lanes.forEachIndexed { index, points ->
        val path = Path().apply {
            moveTo(points[0] * side, points[1] * side)
            var i = 2
            while (i < points.size) {
                lineTo(points[i] * side, points[i + 1] * side)
                i += 2
            }
            close()
        }
        paint.color = android.graphics.Color.WHITE
        paint.alpha = (255 * SessionsMarkArt.laneOpacity[index]).toInt()
        canvas.drawPath(path, paint)
    }
    return bitmap
}
