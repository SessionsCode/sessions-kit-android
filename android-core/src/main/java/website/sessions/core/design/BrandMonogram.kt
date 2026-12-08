package website.sessions.core.design

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * The fill behind a business's default mark — its initials, drawn wherever it
 * hasn't uploaded an icon. A faithful port of the web's
 * the web's brand monogram (and the colour helpers it leans on),
 * so every client paints the same stops and picks the same ink.
 *
 * The fill is the brand gradient (from → the sRGB midpoint at `balance%` →
 * to, at `angle`). The ink is white or near-black, whichever holds up better
 * across the whole gradient, and it has to clear [CONTRAST_FLOOR] on every
 * sampled point of it; stops that fail are walked in OKLCH lightness (hue
 * held) only as far as they have to move.
 *
 * Pure Kotlin with no Android dependency: ScoreKeep compiles this same file
 * into its JVM `:core`. Rounding follows JavaScript's `Math.round` (half
 * toward +∞) so the hex output matches the web byte for byte.
 */
object BrandMonogram {
    /** Light monogram ink. */
    const val INK_LIGHT = "#ffffff"
    /** Dark monogram ink — the near-black `inkOnColor` uses on a light swatch. */
    const val INK_DARK = "#111114"
    /** Minimum contrast between the initials and any point of the fill (WCAG AA). */
    const val CONTRAST_FLOOR = 4.5

    private const val DEFAULT_BALANCE = 50.0
    private const val DEFAULT_ANGLE = 135.0
    /** Points sampled per gradient segment when measuring the interpolation. */
    private const val SAMPLES_PER_SEGMENT = 16

    data class Stop(
        /** `#rrggbb`. */
        val color: String,
        /** Position along the gradient line, 0–1. */
        val offset: Double,
    )

    data class Fill(
        /** Paint-order stops. One stop is a solid fill. */
        val stops: List<Stop>,
        /** CSS `linear-gradient` angle in degrees (0 points up, clockwise). */
        val angle: Double,
        /** Initials colour, `#rrggbb`. */
        val ink: String,
    )

    /**
     * The monogram fill for a brand gradient, or null when [from] can't be
     * parsed (callers keep their own fallback). [to] null paints [from] solid.
     */
    fun fill(from: String, to: String? = null, balance: Double? = null, angle: Double? = null): Fill? {
        val fromRgb = parseColorRgb(from) ?: return null
        val toRgb = to?.let(::parseColorRgb)
        val resolvedAngle = (angle ?: DEFAULT_ANGLE).coerceIn(0.0, 360.0)
        val resolvedBalance = (balance ?: DEFAULT_BALANCE).coerceIn(0.0, 100.0)

        val offsets = if (toRgb == null) listOf(0.0) else listOf(0.0, resolvedBalance / 100, 1.0)
        val initial = if (toRgb == null) listOf(fromRgb) else listOf(fromRgb, mixRgb(fromRgb, toRgb, 0.5), toRgb)

        val light = parseHex(INK_LIGHT)!!
        val dark = parseHex(INK_DARK)!!
        val useLight = worstContrast(initial, light) >= worstContrast(initial, dark)
        val ink = if (useLight) light else dark

        val stops = legibleStops(initial, ink, if (useLight) 0.0 else 1.0)
        return Fill(
            stops = stops.mapIndexed { index, color -> Stop(rgbToHex(color), offsets[index]) },
            angle = resolvedAngle,
            ink = if (useLight) INK_LIGHT else INK_DARK,
        )
    }

    /** WCAG 1.4.11's floor for graphical objects: the Sessions badge is a mark, not text. */
    const val BADGE_CONTRAST_FLOOR = 3.0

    /** The themed Sessions badge: which brand colour painted it, and its fill and S. */
    data class Badge(val source: Source, val fill: Fill) {
        enum class Source { Gradient, Accent }
    }

    /**
     * The Sessions badge on a business's sign-in sheet, a port of the web's
     * the web's `sessionsBadgeFill`: the brand
     * gradient, else the accent, with a white or near-black S — but only when
     * every point of that fill clears [BADGE_CONTRAST_FLOOR] against the
     * sheet's [surface] (the brand's primary surface background) and the S
     * clears it on every point of the fill. Stops are never walked in
     * lightness: a recoloured brand colour isn't the brand. Null keeps the
     * default badge (the surface's ink, with the S knocked out in the surface).
     */
    fun sessionsBadge(
        surface: String?,
        from: String?,
        to: String? = null,
        balance: Double? = null,
        angle: Double? = null,
        accent: String? = null,
    ): Badge? {
        val surfaceRgb = surface?.let(::parseColorRgb) ?: return null
        val candidates = buildList {
            if (!from.isNullOrEmpty()) add(Triple(Badge.Source.Gradient, from, to))
            if (!accent.isNullOrEmpty()) add(Triple(Badge.Source.Accent, accent, null))
        }
        for ((source, start, end) in candidates) {
            val fromRgb = parseColorRgb(start) ?: continue
            val toRgb = end?.let(::parseColorRgb)
            val stops = if (toRgb == null) listOf(fromRgb) else listOf(fromRgb, mixRgb(fromRgb, toRgb, 0.5), toRgb)
            val gradient = source == Badge.Source.Gradient
            val resolvedBalance = ((if (gradient) balance else null) ?: DEFAULT_BALANCE).coerceIn(0.0, 100.0)
            val resolvedAngle = ((if (gradient) angle else null) ?: DEFAULT_ANGLE).coerceIn(0.0, 360.0)
            val offsets = if (toRgb == null) listOf(0.0) else listOf(0.0, resolvedBalance / 100, 1.0)

            if (worstContrast(stops, surfaceRgb) < BADGE_CONTRAST_FLOOR) continue
            val lightWorst = worstContrast(stops, parseHex(INK_LIGHT)!!)
            val darkWorst = worstContrast(stops, parseHex(INK_DARK)!!)
            if (max(lightWorst, darkWorst) < BADGE_CONTRAST_FLOOR) continue

            return Badge(
                source,
                Fill(
                    stops = stops.mapIndexed { index, color -> Stop(rgbToHex(color), offsets[index]) },
                    angle = resolvedAngle,
                    ink = if (lightWorst >= darkWorst) INK_LIGHT else INK_DARK,
                ),
            )
        }
        return null
    }

    /**
     * Reads a CSS number the way JavaScript's `parseFloat` does — the leading
     * number of a token like `35%` or `160deg` — or null when there is none.
     */
    fun parseLeadingNumber(value: String?): Double? {
        if (value == null) return null
        val match = LEADING_NUMBER.find(value.trimStart()) ?: return null
        return match.value.toDoubleOrNull()
    }

    private val LEADING_NUMBER = Regex("^[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?")

    // region Gradient legibility

    private class Rgb(val red: Int, val green: Int, val blue: Int)

    private class Oklch(val lightness: Double, val chroma: Double, val hue: Double)

    private fun legibleStops(stops: List<Rgb>, ink: Rgb, bound: Double): List<Rgb> {
        if (worstContrast(stops, ink) >= CONTRAST_FLOOR) return stops

        var target = CONTRAST_FLOOR
        var adjusted = stops
        for (attempt in 0 until 8) {
            val currentFloor = target
            adjusted = stops.map { stop ->
                if (rgbContrastRatio(stop, ink) >= currentFloor) return@map stop
                val oklch = hexToOklch(rgbToHex(stop)) ?: return@map stop
                oklchToRgb(searchLightnessForContrast(oklch, ink, currentFloor, bound))
            }
            if (worstContrast(adjusted, ink) >= CONTRAST_FLOOR) break
            target += 0.5
        }
        return adjusted
    }

    /**
     * The lowest contrast [ink] has against any point of the gradient through
     * [stops], interpolated per channel in gamma-encoded sRGB as CSS paints it.
     */
    private fun worstContrast(stops: List<Rgb>, ink: Rgb): Double {
        var worst = Double.POSITIVE_INFINITY
        for (index in stops.indices) {
            val start = stops[index]
            val end = stops.getOrNull(index + 1)
            if (end == null) {
                worst = min(worst, rgbContrastRatio(start, ink))
                continue
            }
            for (step in 0 until SAMPLES_PER_SEGMENT) {
                val point = mixRgb(end, start, step.toDouble() / SAMPLES_PER_SEGMENT)
                worst = min(worst, rgbContrastRatio(point, ink))
            }
        }
        return worst
    }

    /** `searchLightnessForContrast` from color.ts, for a single floor. */
    private fun searchLightnessForContrast(color: Oklch, against: Rgb, minimum: Double, bound: Double): Oklch {
        fun candidate(lightness: Double): Oklch {
            val fitted = clampOklchToGamut(Oklch(max(0.0, min(1.0, lightness)), color.chroma, color.hue))
            return Oklch(
                round(fitted.lightness, 4),
                // Round chroma down: rounding up can step back out of gamut.
                floor(fitted.chroma * 10000) / 10000,
                round(fitted.hue, 2),
            )
        }
        fun worstShare(oklch: Oklch): Double = rgbContrastRatio(oklchToRgb(oklch), against) / minimum

        val start = candidate(color.lightness)
        if (worstShare(start) >= 1) return start

        val steps = 100
        var failing = color.lightness
        var best = start
        var bestShare = worstShare(start)
        for (step in 1..steps) {
            val lightness = color.lightness + ((bound - color.lightness) * step) / steps
            val share = worstShare(candidate(lightness))
            if (share >= 1) {
                var passing = lightness
                for (iteration in 0 until 20) {
                    val middle = (failing + passing) / 2
                    if (worstShare(candidate(middle)) >= 1) passing = middle else failing = middle
                }
                return candidate(passing)
            }
            if (share > bestShare) {
                best = candidate(lightness)
                bestShare = share
            }
            failing = lightness
        }
        return best
    }

    // endregion

    // region Colour primitives (as the web's colour helpers)

    private fun parseColorRgb(input: String): Rgb? =
        parseHex(input) ?: parseOklch(input)?.let(::oklchToRgb) ?: parseRgbFunction(input)

    private val HEX6 = Regex("^[0-9a-fA-F]{6}$")

    private fun parseHex(input: String): Rgb? {
        val hex = input.trim().removePrefix("#")
        val full = if (hex.length == 3) hex.map { "$it$it" }.joinToString("") else hex
        if (!HEX6.matches(full)) return null
        return Rgb(full.substring(0, 2).toInt(16), full.substring(2, 4).toInt(16), full.substring(4, 6).toInt(16))
    }

    private val OKLCH = Regex("oklch\\(\\s*([\\d.]+)\\s+([\\d.]+)\\s+([\\d.]+)\\s*\\)", RegexOption.IGNORE_CASE)

    private fun parseOklch(input: String): Oklch? {
        val match = OKLCH.find(input) ?: return null
        val (l, c, h) = match.destructured
        return Oklch(
            parseLeadingNumber(l) ?: return null,
            parseLeadingNumber(c) ?: return null,
            parseLeadingNumber(h) ?: return null,
        )
    }

    private val RGB_FUNCTION = Regex(
        "^rgba?\\(\\s*([\\d.]+%?)\\s*[\\s,]\\s*([\\d.]+%?)\\s*[\\s,]\\s*([\\d.]+%?)\\s*(?:[,/]\\s*[\\d.]+%?\\s*)?\\)$",
        RegexOption.IGNORE_CASE,
    )

    private fun parseRgbFunction(input: String): Rgb? {
        val match = RGB_FUNCTION.find(input.trim()) ?: return null
        fun channel(value: String): Int? {
            val number = parseLeadingNumber(value) ?: return null
            val scaled = if (value.endsWith("%")) (number / 100) * 255 else number
            return jsRound(max(0.0, min(255.0, scaled))).toInt()
        }
        return Rgb(
            channel(match.groupValues[1]) ?: return null,
            channel(match.groupValues[2]) ?: return null,
            channel(match.groupValues[3]) ?: return null,
        )
    }

    private fun oklchToRgb(oklch: Oklch): Rgb {
        val (linearRed, linearGreen, linearBlue) = oklchToLinear(oklch)
        return Rgb(linearToSrgb(linearRed), linearToSrgb(linearGreen), linearToSrgb(linearBlue))
    }

    private fun oklchToLinear(oklch: Oklch): Triple<Double, Double, Double> {
        val hueRadians = (oklch.hue * Math.PI) / 180
        val labA = oklch.chroma * cos(hueRadians)
        val labB = oklch.chroma * sin(hueRadians)

        val l_ = oklch.lightness + 0.3963377774 * labA + 0.2158037573 * labB
        val m_ = oklch.lightness - 0.1055613458 * labA - 0.0638541728 * labB
        val s_ = oklch.lightness - 0.0894841775 * labA - 1.291485548 * labB

        val lCubed = l_ * l_ * l_
        val mCubed = m_ * m_ * m_
        val sCubed = s_ * s_ * s_

        return Triple(
            4.0767416621 * lCubed - 3.3077115913 * mCubed + 0.2309699292 * sCubed,
            -1.2684380046 * lCubed + 2.6097574011 * mCubed - 0.3413193965 * sCubed,
            -0.0041960863 * lCubed - 0.7034186147 * mCubed + 1.707614701 * sCubed,
        )
    }

    private fun isOklchInGamut(oklch: Oklch): Boolean {
        val (r, g, b) = oklchToLinear(oklch)
        // A half-step of 8-bit quantization either side.
        return listOf(r, g, b).all { it >= -0.0005 && it <= 1.0005 }
    }

    private fun clampOklchToGamut(oklch: Oklch): Oklch {
        if (isOklchInGamut(oklch)) return oklch
        var low = 0.0
        var high = oklch.chroma
        for (index in 0 until 24) {
            val middle = (low + high) / 2
            if (isOklchInGamut(Oklch(oklch.lightness, middle, oklch.hue))) low = middle else high = middle
        }
        return Oklch(oklch.lightness, low, oklch.hue)
    }

    private fun hexToOklch(input: String): Oklch? {
        val rgb = parseHex(input) ?: return null
        fun linear(value: Int): Double {
            val channel = value / 255.0
            return if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
        }
        val red = linear(rgb.red)
        val green = linear(rgb.green)
        val blue = linear(rgb.blue)

        val l = cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue)
        val m = cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue)
        val s = cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue)

        val labA = 1.9779984951 * l - 2.428592205 * m + 0.4505937099 * s
        val labB = 0.0259040371 * l + 0.7827717662 * m - 0.808675766 * s

        return Oklch(
            lightness = 0.2104542553 * l + 0.793617785 * m - 0.0040720468 * s,
            chroma = hypot(labA, labB),
            hue = ((atan2(labB, labA) * 180) / Math.PI + 360) % 360,
        )
    }

    /** WCAG relative luminance (WCAG 2.x's 0.03928 linearization threshold). */
    private fun relativeLuminance(rgb: Rgb): Double {
        fun channel(value: Int): Double {
            val c = value / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(rgb.red) + 0.7152 * channel(rgb.green) + 0.0722 * channel(rgb.blue)
    }

    private fun rgbContrastRatio(a: Rgb, b: Rgb): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /** CSS `color-mix(in srgb, a <amount>, b)`, rounded to 8 bits. */
    private fun mixRgb(a: Rgb, b: Rgb, amount: Double): Rgb {
        val share = max(0.0, min(1.0, amount))
        fun channel(x: Int, y: Int): Int = jsRound(x * share + y * (1 - share)).toInt()
        return Rgb(channel(a.red, b.red), channel(a.green, b.green), channel(a.blue, b.blue))
    }

    private fun linearToSrgb(value: Double): Int {
        val clamped = max(0.0, min(1.0, value))
        val encoded = if (clamped <= 0.0031308) 12.92 * clamped else 1.055 * clamped.pow(1 / 2.4) - 0.055
        return jsRound(encoded * 255).toInt()
    }

    private fun rgbToHex(rgb: Rgb): String =
        "#" + listOf(rgb.red, rgb.green, rgb.blue).joinToString("") { it.toString(16).padStart(2, '0') }

    private fun round(value: Double, decimals: Int): Double {
        val factor = 10.0.pow(decimals)
        return jsRound(value * factor) / factor
    }

    /** JavaScript's `Math.round`: halves round toward +∞ (so -2.5 → -2). */
    private fun jsRound(value: Double): Double = floor(value + 0.5)

    // endregion
}
