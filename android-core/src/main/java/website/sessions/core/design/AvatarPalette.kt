package website.sessions.core.design

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The colour a person with no photo, or a team that picked no colour, is drawn
 * in: the web `Avatar`'s `avatarColors`,
 * so a face reads the same on every client. The seed picks one of sixteen
 * small offsets around the theme's accent in OKLCH; the backdrop's lightness
 * then sits in a band that keeps the initials above WCAG AA — a deep tone of
 * the accent under white initials, or, for an accent lighter than 0.72, a
 * light tone under black ones. Plain Kotlin (ARGB ints in, ARGB ints out) so it
 * is tested on the JVM.
 */
object AvatarPalette {
    private data class Slot(val dHue: Double, val dL: Double, val dC: Double)

    /** The web's `AVATAR_PALETTE`, in its order. */
    private val PALETTE = listOf(
        Slot(0.0, 0.0, 0.0),
        Slot(15.0, 0.08, -0.03),
        Slot(-10.0, -0.06, 0.02),
        Slot(22.0, 0.04, -0.01),
        Slot(-20.0, 0.12, -0.04),
        Slot(8.0, -0.1, 0.03),
        Slot(-22.0, 0.0, 0.01),
        Slot(20.0, 0.06, -0.02),
        Slot(-5.0, 0.1, -0.03),
        Slot(12.0, -0.08, 0.02),
        Slot(-18.0, 0.04, -0.01),
        Slot(5.0, 0.14, -0.05),
        Slot(-12.0, -0.04, 0.0),
        Slot(18.0, -0.02, 0.01),
        Slot(2.0, 0.06, -0.04),
        Slot(-15.0, 0.08, -0.02),
    )

    // The web's `AVATAR_BANDS`.
    private const val LIGHT_THRESHOLD = 0.72
    private const val LIGHT_CENTER_MIN = 0.8
    private const val DARK_CENTER_MIN = 0.32
    private const val DARK_CENTER_MAX = 0.44
    private const val LIGHTNESS_MIN = 0.25
    private const val LIGHTNESS_MAX = 0.97
    private const val CHROMA_MAX = 0.18

    /** The web stylesheet's unthemed accent, `#6366f1`. */
    const val DEFAULT_ACCENT: Int = 0xFF6366F1.toInt()

    /** The web's `hashCode`: `hash * 31 + charCode`, 32-bit, then its absolute value. */
    fun hash(seed: String): Long {
        var hash = 0
        for (char in seed) hash = hash * 31 + char.code
        return abs(hash.toLong())
    }

    /** The palette slot a seed lands on — what decides its colour. */
    fun slot(seed: String): Int = (hash(seed) % PALETTE.size).toInt()

    /** The backdrop for [seed] around [accentArgb], as opaque ARGB. */
    fun fill(seed: String, accentArgb: Int): Int {
        val (l, c, h) = toOklch(accentArgb)
        val slot = PALETTE[slot(seed)]
        val light = l > LIGHT_THRESHOLD
        val center = if (light) maxOf(l, LIGHT_CENTER_MIN) else l.coerceIn(DARK_CENTER_MIN, DARK_CENTER_MAX)
        val lightness = (center + slot.dL * 0.5).coerceIn(LIGHTNESS_MIN, LIGHTNESS_MAX)
        val chroma = (c + slot.dC).coerceIn(0.0, CHROMA_MAX)
        val hue = (((h + slot.dHue) % 360) + 360) % 360
        return fromOklch(lightness, chroma, hue)
    }

    /** The initials on [fill]: black under a light accent's light band, white otherwise. */
    fun ink(accentArgb: Int): Int =
        if (toOklch(accentArgb).first > LIGHT_THRESHOLD) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()

    /** WCAG contrast ratio between two opaque ARGB colours. */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun luminance(argb: Int): Double {
        val r = linear(((argb shr 16) and 0xFF) / 255.0)
        val g = linear(((argb shr 8) and 0xFF) / 255.0)
        val b = linear((argb and 0xFF) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun linear(v: Double) = if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    private fun gamma(v: Double) = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055

    internal fun toOklch(argb: Int): Triple<Double, Double, Double> {
        val r = linear(((argb shr 16) and 0xFF) / 255.0)
        val g = linear(((argb shr 8) and 0xFF) / 255.0)
        val b = linear((argb and 0xFF) / 255.0)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        val okL = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
        val okA = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val okB = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        val chroma = sqrt(okA * okA + okB * okB)
        val hue = (Math.toDegrees(atan2(okB, okA)) + 360) % 360
        return Triple(okL, chroma, hue)
    }

    internal fun fromOklch(lightness: Double, chroma: Double, hue: Double): Int {
        val radians = Math.toRadians(hue)
        val a = chroma * cos(radians)
        val b = chroma * sin(radians)
        val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        val r = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        val g = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        val bl = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
        fun channel(v: Double) = Math.round(gamma(v.coerceIn(0.0, 1.0)) * 255).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(bl)
    }
}
