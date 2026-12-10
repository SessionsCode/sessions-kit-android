package website.sessions.core.design

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * A ThumbHash decoded whole: a ~32 px blurred picture of the photo, for a
 * placeholder big enough that the average colour alone reads as a flat block
 * (a session page's cover). swift-core's `ThumbHash.image(fromBase64:)`, the
 * reference decoder (evanw/thumbhash `thumbHashToRGBA`).
 */
object ThumbHashImage {
    /** The decoded pixels: [width] × [height], each an ARGB int, not premultiplied. */
    class Pixels(val width: Int, val height: Int, val argb: IntArray)

    private val cache = LruCache<String, ImageBitmap>(24)

    /** The picture a base64 ThumbHash holds, decoded once and kept; null when there's none or it doesn't parse. */
    fun image(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        cache.get(base64)?.let { return it }
        val pixels = decode(base64) ?: return null
        val bitmap = Bitmap.createBitmap(pixels.argb, pixels.width, pixels.height, Bitmap.Config.ARGB_8888).asImageBitmap()
        cache.put(base64, bitmap)
        return bitmap
    }

    /** [decode] on a base64 hash (padded or not). */
    fun decode(base64: String): Pixels? {
        val bytes = runCatching { java.util.Base64.getDecoder().decode(base64.trim()) }.getOrNull() ?: return null
        return decode(bytes)
    }

    /** `thumbHashToRGBA`, at most 32 px on the long side. */
    fun decode(hash: ByteArray): Pixels? {
        if (hash.size < 5) return null
        // An all-zero hash ("AAAAAAA=") is an image with no hash, not a picture.
        if (hash.all { it.toInt() == 0 }) return null
        fun b(i: Int) = hash[i].toInt() and 0xFF
        val header24 = b(0) or (b(1) shl 8) or (b(2) shl 16)
        val header16 = b(3) or (b(4) shl 8)
        val lDc = (header24 and 63) / 63.0
        val pDc = ((header24 shr 6) and 63) / 31.5 - 1
        val qDc = ((header24 shr 12) and 63) / 31.5 - 1
        val lScale = ((header24 shr 18) and 31) / 31.0
        val hasAlpha = (header24 shr 23) != 0
        val pScale = ((header16 shr 3) and 63) / 63.0
        val qScale = ((header16 shr 9) and 63) / 63.0
        val isLandscape = (header16 shr 15) != 0
        val lx = max(3, if (isLandscape) (if (hasAlpha) 5 else 7) else header16 and 7)
        val ly = max(3, if (isLandscape) header16 and 7 else (if (hasAlpha) 5 else 7))
        if (hasAlpha && hash.size < 6) return null
        val aDc = if (hasAlpha) (b(5) and 15) / 15.0 else 1.0
        val aScale = if (hasAlpha) (b(5) shr 4) / 15.0 else 0.0

        val acStart = if (hasAlpha) 6 else 5
        var acIndex = 0
        fun channel(nx: Int, ny: Int, scale: Double): DoubleArray? {
            val ac = ArrayList<Double>()
            for (cy in 0 until ny) {
                var cx = if (cy == 0) 1 else 0
                while (cx * ny < nx * (ny - cy)) {
                    val byte = acStart + (acIndex shr 1)
                    if (byte >= hash.size) return null
                    val nibble = (b(byte) shr ((acIndex and 1) shl 2)) and 15
                    ac += (nibble / 7.5 - 1) * scale
                    acIndex++
                    cx++
                }
            }
            return ac.toDoubleArray()
        }
        val lAc = channel(lx, ly, lScale) ?: return null
        val pAc = channel(3, 3, pScale * 1.25) ?: return null
        val qAc = channel(3, 3, qScale * 1.25) ?: return null
        val aAc = if (hasAlpha) channel(5, 5, aScale) ?: DoubleArray(0) else DoubleArray(0)

        val ratio = (if (isLandscape) (if (hasAlpha) 5 else 7) else header16 and 7).toDouble() /
            (if (isLandscape) header16 and 7 else (if (hasAlpha) 5 else 7)).toDouble()
        if (!ratio.isFinite() || ratio <= 0) return null
        val w = (if (ratio > 1) 32.0 else 32 * ratio).roundToInt()
        val h = (if (ratio > 1) 32 / ratio else 32.0).roundToInt()
        if (w <= 0 || h <= 0) return null
        val out = IntArray(w * h)
        val nx = max(lx, if (hasAlpha) 5 else 3)
        val ny = max(ly, if (hasAlpha) 5 else 3)
        val fx = DoubleArray(nx)
        val fy = DoubleArray(ny)
        var i = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                var l = lDc
                var p = pDc
                var q = qDc
                var a = aDc
                for (cx in 0 until nx) fx[cx] = cos(PI / w * (x + 0.5) * cx)
                for (cy in 0 until ny) fy[cy] = cos(PI / h * (y + 0.5) * cy)
                var j = 0
                for (cy in 0 until ly) {
                    var cx = if (cy == 0) 1 else 0
                    val fy2 = fy[cy] * 2
                    while (cx * ly < lx * (ly - cy)) {
                        l += lAc[j] * fx[cx] * fy2
                        j++
                        cx++
                    }
                }
                j = 0
                for (cy in 0 until 3) {
                    var cx = if (cy == 0) 1 else 0
                    val fy2 = fy[cy] * 2
                    while (cx < 3 - cy) {
                        val f = fx[cx] * fy2
                        p += pAc[j] * f
                        q += qAc[j] * f
                        j++
                        cx++
                    }
                }
                if (hasAlpha && aAc.isNotEmpty()) {
                    j = 0
                    for (cy in 0 until 5) {
                        var cx = if (cy == 0) 1 else 0
                        val fy2 = fy[cy] * 2
                        while (cx < 5 - cy) {
                            a += aAc[j] * fx[cx] * fy2
                            j++
                            cx++
                        }
                    }
                }
                val blue = l - 2.0 / 3.0 * p
                val red = (3 * l - blue + q) / 2
                val green = red - q
                fun byte(v: Double) = (v.coerceIn(0.0, 1.0) * 255).roundToInt()
                out[i++] = (byte(a) shl 24) or (byte(red) shl 16) or (byte(green) shl 8) or byte(blue)
            }
        }
        return Pixels(w, h, out)
    }
}
