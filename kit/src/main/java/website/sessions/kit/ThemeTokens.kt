package website.sessions.kit

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.BrandToken
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Turns each [SessionsTheme] source into the `--sessions-*` brand tokens
 * every Sessions screen reads ([BrandTheme]), the way the server
 * resolves a business's brand: the accent's ink
 * (text on it) is white or black, whichever clears more contrast, and the
 * accent as text on the page is walked darker or lighter until it reads at
 * 4.5:1. Pure, so the mapping is unit-tested on the JVM.
 */
internal object ThemeTokens {
    /** WCAG AA for body text. */
    const val READABLE = 4.5

    /**
     * The theme for [SessionsTheme.Custom]. A background is dark when white
     * has at least as much contrast on it as black (the web's
     * `toneOf`); with none, [systemDark] decides. Cards
     * default to a step off the background; text (the host's or the ink)
     * and subdued text are adjusted to read at 4.5:1 on every surface.
     */
    fun custom(theme: SessionsTheme.Custom, systemDark: Boolean): BrandTheme {
        val dark = theme.background?.let(::isDark) ?: systemDark
        val page = theme.background ?: if (dark) Color(0xFF000000) else Color(0xFFF2F2F7)
        // Text first reads on what the host chose (its page, its surface)…
        val text = readableOn(
            theme.text ?: if (dark) Color.White else Color.Black,
            listOfNotNull(page, theme.surface),
            towardDark = !dark,
        )
        // …then the surfaces the kit derives step off the page and, where a step would cost the
        // text its 4.5:1 (a page near the light/dark crossover), go on away from the text until it reads.
        fun derived(lift: Float, system: Color): Color = when {
            theme.background == null -> system
            dark -> Color.White.copy(alpha = lift).compositeOver(page)
            else -> Color.White.copy(alpha = lift * 8f).compositeOver(page)
        }.let { fit(it, text) }
        val card = theme.surface ?: derived(0.08f, if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF))
        val raised = theme.surface?.let { fit(if (dark) Color.White.copy(alpha = 0.06f).compositeOver(it) else it, text) }
            ?: derived(0.11f, if (dark) Color(0xFF2C2C2E) else Color(0xFFFFFFFF))
        val grounds = listOf(card, page, raised)
        val readable = readableOn(text, grounds, towardDark = !dark)
        return brand(
            dark = dark,
            page = page,
            card = card,
            raised = raised,
            text = readable,
            subdued = subdued(readable, card, grounds, dark),
            border = readable.copy(alpha = 0.16f).compositeOver(card),
            accent = theme.accent,
            accentOn = null,
            critical = null,
            radii = radiusTokens(theme.corners),
        )
    }

    /** [surface], stepped away from [text] (darker under light text, lighter under dark) until the text reads on it. */
    private fun fit(surface: Color, text: Color): Color {
        var ground = surface
        val away = if (text.luminance() > surface.luminance()) Color.Black else Color.White
        repeat(40) {
            if (contrast(text, ground) >= READABLE) return ground
            ground = away.copy(alpha = 0.06f).compositeOver(ground)
        }
        return ground
    }

    /**
     * The theme for [SessionsTheme.App], from the host's Material
     * [scheme] and [shapes]: `primary` is the accent (its `onPrimary` the ink
     * where that reads), `surface` the page, `surfaceContainerLow` cards and
     * sheets, `surfaceContainerHigh` what's raised over them; `onSurface` and
     * `onSurfaceVariant`, adjusted where they don't read at 4.5:1 on all three.
     */
    fun app(scheme: ColorScheme, shapes: Shapes?, density: Density): BrandTheme {
        val page = scheme.surface
        val card = scheme.surfaceContainerLow
        val raised = scheme.surfaceContainerHigh
        val dark = isDark(page)
        val grounds = listOf(card, page, raised)
        val text = readableOn(scheme.onSurface, grounds, towardDark = !dark)
        return brand(
            dark = dark,
            page = page,
            card = card,
            raised = raised,
            text = text,
            subdued = readableOn(scheme.onSurfaceVariant, grounds, towardDark = !dark),
            border = scheme.outlineVariant,
            accent = scheme.primary,
            accentOn = scheme.onPrimary,
            critical = scheme.error,
            radii = shapes?.let { appRadiusTokens(it, density) }.orEmpty(),
        )
    }

    /** `toneOf`: dark when white has at least as much contrast on [background] as black. */
    fun isDark(background: Color): Boolean = contrast(Color.White, background) >= contrast(Color.Black, background)

    /** White or black: whichever reads better on [fill]. */
    fun inkOn(fill: Color): Color =
        if (contrast(Color.White, fill) >= contrast(Color.Black, fill)) Color.White else Color.Black

    /** WCAG contrast ratio between two opaque colours, 1…21. */
    fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    /**
     * [color] as text on every one of [grounds]: unchanged where it already
     * reads at 4.5:1, otherwise its lightness walked darker ([towardDark],
     * on light surfaces) or lighter until it does; black or white at worst.
     */
    fun readableOn(color: Color, grounds: List<Color>, towardDark: Boolean = grounds.first().luminance() >= 0.5f): Color {
        fun reads(candidate: Color) = grounds.all { contrast(candidate, it) >= READABLE }
        if (reads(color)) return color
        val (h, s, l) = hsl(color)
        var lightness = l
        repeat(100) {
            lightness = (if (towardDark) lightness - 0.01f else lightness + 0.01f).coerceIn(0f, 1f)
            val candidate = Color.hsl(h, s, lightness)
            if (reads(candidate)) return candidate
        }
        return if (towardDark) Color.Black else Color.White
    }

    /** `#rrggbb`, the form the brand tokens carry. */
    fun hex(color: Color): String {
        fun channel(value: Float) = (value * 255f + 0.5f).toInt().coerceIn(0, 255)
        return String.format(java.util.Locale.ROOT, "#%02x%02x%02x", channel(color.red), channel(color.green), channel(color.blue))
    }

    /** The corner tokens for [corners], in the web's px (the web branding's scale). */
    fun radiusTokens(corners: SessionsCorners): List<BrandToken> = when (corners) {
        SessionsCorners.Rounded -> emptyList()
        SessionsCorners.Square -> scale(0f)
        SessionsCorners.Pill -> listOf(
            BrandToken("--sessions-radius-full", "999px"),
            BrandToken("--sessions-button-border-radius", "999px"),
            BrandToken("--sessions-field-border-radius", "999px"),
        )
        is SessionsCorners.Radius -> scale(corners.base.value.coerceAtLeast(0f))
    }

    private fun brand(
        dark: Boolean,
        page: Color,
        card: Color,
        raised: Color,
        text: Color,
        subdued: Color,
        border: Color,
        accent: Color,
        accentOn: Color?,
        critical: Color?,
        radii: List<BrandToken>,
    ): BrandTheme {
        val ink = accentOn?.takeIf { contrast(it, accent) >= READABLE } ?: inkOn(accent)
        val accentText = readableOn(accent, listOf(page, card, raised), towardDark = !dark)
        val tokens = buildList {
            add(BrandToken("--sessions-color-scheme", if (dark) "dark" else "light"))
            add(BrandToken("--sessions-color-surface-secondary-background", hex(page)))
            add(BrandToken("--sessions-color-surface-primary-background", hex(card)))
            add(BrandToken("--sessions-color-surface-tertiary-background", hex(raised)))
            add(BrandToken("--sessions-color-surface-primary-text", hex(text)))
            add(BrandToken("--sessions-color-surface-primary-text-subdued", hex(subdued)))
            add(BrandToken("--sessions-color-surface-primary-border", hex(border)))
            add(BrandToken("--sessions-color-accent", hex(accent)))
            add(BrandToken("--sessions-color-accent-on", hex(ink)))
            add(BrandToken("--sessions-color-accent-text", hex(accentText)))
            critical?.let { add(BrandToken("--sessions-color-critical", hex(readableOn(it, listOf(card, page), towardDark = !dark)))) }
            addAll(radii)
        }
        return BrandTheme(if (dark) BrandColorScheme.Dark else BrandColorScheme.Light, tokens)
    }

    /** [text] faded toward [card] as far as it still reads at 4.5:1 on every one of [grounds]. */
    private fun subdued(text: Color, card: Color, grounds: List<Color>, dark: Boolean): Color {
        var alpha = 0.6f
        while (alpha < 1f) {
            val candidate = text.copy(alpha = alpha).compositeOver(card)
            if (grounds.all { contrast(candidate, it) >= READABLE }) return candidate
            alpha += 0.05f
        }
        return readableOn(text, grounds, towardDark = !dark)
    }

    /** Every step of the radius scale from a [base] in px: the web's 4 / 8 / 12 / 16 / 24 around a 12 base. */
    private fun scale(base: Float): List<BrandToken> {
        fun px(value: Float) = "${trim(value)}px"
        return listOf(
            BrandToken("--sessions-radius-xs", px(base / 3f)),
            BrandToken("--sessions-radius-sm", px(base * 2f / 3f)),
            BrandToken("--sessions-radius-base", px(base)),
            BrandToken("--sessions-radius-lg", px(base * 4f / 3f)),
            BrandToken("--sessions-radius-xl", px(base * 2f)),
        )
    }

    /** The host's Material shape scale as corner tokens: `small`, `medium`, `large`, `extraLarge`. */
    private fun appRadiusTokens(shapes: Shapes, density: Density): List<BrandToken> {
        fun radius(shape: CornerBasedShape): Dp? = runCatching {
            // An absolute corner ignores the size; a percentage one reads at a 48 dp control.
            val size = with(density) { Size(48.dp.toPx(), 48.dp.toPx()) }
            with(density) { shape.topStart.toPx(size, density).toDp() }
        }.getOrNull()
        val medium = radius(shapes.medium) ?: return emptyList()
        fun px(dp: Dp?) = dp?.let { "${trim(it.value)}px" }
        return listOfNotNull(
            px(radius(shapes.extraSmall))?.let { BrandToken("--sessions-radius-xs", it) },
            px(radius(shapes.small))?.let { BrandToken("--sessions-radius-sm", it) },
            BrandToken("--sessions-radius-base", px(medium)!!),
            px(radius(shapes.large))?.let { BrandToken("--sessions-radius-lg", it) },
            px(radius(shapes.extraLarge))?.let { BrandToken("--sessions-radius-xl", it) },
        )
    }

    private fun trim(value: Float): String =
        if (abs(value - value.toInt()) < 0.001f) value.toInt().toString() else "%.2f".format(java.util.Locale.ROOT, value)

    /** Hue (0…360), saturation and lightness (0…1). */
    private fun hsl(color: Color): Triple<Float, Float, Float> {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) / 2f
        if (maxC == minC) return Triple(0f, 0f, l)
        val d = maxC - minC
        val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        val h = when (maxC) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f))
            g -> ((b - r) / d + 2f)
            else -> ((r - g) / d + 4f)
        } * 60f
        return Triple(h, s, l)
    }
}
