package website.sessions.buyer.ui.challenges

import androidx.compose.ui.graphics.Color
import website.sessions.buyer.data.ChallengeColorPair
import website.sessions.buyer.data.ChallengeColors
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A challenge's own colours, as the web's `challengeAppearance` derives
 * them — the Kotlin twin of the iOS `ChallengeAppearance`: the accent, the
 * finished material (pinned card, medal, celebration), the leader's rank-1
 * fill and the winner's material. Authored as `oklch(L C H)` (or hex).
 */
data class ChallengeAppearance(
    val accent: Color?,
    val secondary: Color?,
    val finished: Material,
    val leader: Material?,
    val winner: Material,
) {
    /** A filled surface and the ink that reads on it. */
    data class Material(val base: Color, val secondary: Color, val on: Color)

    fun finish(won: Boolean): Material = if (won) winner else finished

    companion object {
        /** The web's default achievement gold, for a challenge with no colours. */
        val Gold = Material(Color(0xFFD9A521), Color(0xFFA3781A), Color(0xFF111111))

        fun of(colors: ChallengeColors): ChallengeAppearance {
            val accent = colors.accentColor?.let(Oklch::parse)
            val secondary = colors.secondaryColor?.let(Oklch::parse)
            val finished = material(colors.completed) ?: accent?.let {
                val base = it.accentuated()
                val far = secondary?.accentuated() ?: base
                Material(base.color(), far.color(), Oklch.on(base, far))
            } ?: Gold
            val leader = material(colors.leader)
            return ChallengeAppearance(
                accent = accent?.color(),
                secondary = secondary?.color(),
                finished = finished,
                leader = leader,
                winner = material(colors.winner) ?: leader ?: finished,
            )
        }

        private fun material(pair: ChallengeColorPair?): Material? {
            val base = pair?.accentColor?.let(Oklch::parse) ?: return null
            val far = pair.secondaryColor?.let(Oklch::parse) ?: base
            return Material(base.color(), far.color(), Oklch.on(base, far))
        }
    }
}

/** An OKLCH colour, converted to sRGB the way the web does. */
internal data class Oklch(val lightness: Double, val chroma: Double, val hue: Double) {

    fun rgb(): DoubleArray {
        val radians = hue * Math.PI / 180
        val a = chroma * cos(radians)
        val b = chroma * sin(radians)
        val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s = (lightness - 0.0894841775 * a - 1.291485548 * b).pow(3)
        return doubleArrayOf(
            encode(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s),
            encode(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s),
            encode(-0.0041960863 * l - 0.7034186147 * m + 1.707614701 * s),
        )
    }

    fun color(): Color = rgb().let { Color(it[0].toFloat(), it[1].toFloat(), it[2].toFloat()) }

    /** `accentuateChallengeColor`: halfway to a bright lightness, a touch more chroma. */
    fun accentuated() = Oklch(lightness + (0.75 - lightness) / 2, min(chroma * 1.25, 0.37), hue)

    companion object {
        private val Dark = doubleArrayOf(0x11 / 255.0, 0x11 / 255.0, 0x11 / 255.0)

        fun parse(input: String): Oklch? {
            val trimmed = input.trim().lowercase()
            if (trimmed.startsWith("oklch(") && trimmed.endsWith(")")) {
                val parts = trimmed.removePrefix("oklch(").removeSuffix(")")
                    .split(' ', ',').filter { it.isNotBlank() }.mapNotNull { it.toDoubleOrNull() }
                return if (parts.size == 3) Oklch(parts[0], parts[1], parts[2]) else null
            }
            val hex = trimmed.removePrefix("#")
            if (hex.length != 6) return null
            val value = hex.toLongOrNull(16) ?: return null
            return fromRgb(((value shr 16) and 0xff) / 255.0, ((value shr 8) and 0xff) / 255.0, (value and 0xff) / 255.0)
        }

        /** Dark ink on a light material, white on a dark one. */
        fun on(base: Oklch, far: Oklch): Color {
            val luminance = min(luminance(base.rgb()), luminance(far.rgb()))
            val withWhite = 1.05 / (luminance + 0.05)
            val withDark = (luminance + 0.05) / (luminance(Dark) + 0.05)
            return if (withDark >= withWhite) Color(0xFF111111) else Color.White
        }

        private fun encode(linear: Double): Double {
            val c = linear.coerceIn(0.0, 1.0)
            return if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055
        }

        private fun decode(c: Double): Double = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

        private fun luminance(rgb: DoubleArray): Double =
            0.2126 * decode(rgb[0]) + 0.7152 * decode(rgb[1]) + 0.0722 * decode(rgb[2])

        private fun fromRgb(red: Double, green: Double, blue: Double): Oklch {
            val r = decode(red)
            val g = decode(green)
            val b = decode(blue)
            val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
            val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
            val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
            val lightness = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
            val a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
            val bb = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
            var hue = Math.toDegrees(atan2(bb, a))
            if (hue < 0) hue += 360.0
            return Oklch(lightness, sqrt(a * a + bb * bb), hue)
        }
    }
}
