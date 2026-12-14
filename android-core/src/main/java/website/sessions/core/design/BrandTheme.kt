package website.sessions.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlinx.serialization.Serializable

enum class BrandColorScheme { Light, Dark }

/** A single `{ name, value }` token from `BusinessBrand.theming`. */
@Serializable
data class BrandToken(val name: String, val value: String)

/**
 * Decoded brand theme, the Kotlin counterpart to `SessionsDesignSystem.BrandTheme`.
 * Each token is a CSS-style `--sessions-*` custom property already resolved to
 * a hex color server-side, so we hand the string straight to [parseHex]. Colors
 * that the business hasn't published fall back to a neutral iOS-like palette
 * (light or dark per [colorScheme]).
 */
class BrandTheme(
    val colorScheme: BrandColorScheme,
    tokens: List<BrandToken>,
) {
    private val map: Map<String, String> = tokens.associate { it.name to it.value }

    /** The brand's corner radii; see [BrandRadii]. [Neutral] resolves to [BrandRadii.Standard]. */
    val radii: BrandRadii = BrandRadii.fromTokens(map)

    private val dark get() = colorScheme == BrandColorScheme.Dark

    fun value(name: String): String? = map[name]

    /** Every token, by name. */
    val tokenValues: Map<String, String> get() = map

    /**
     * This theme wearing [other]'s accent (its fill, its ink on the fill and its ink on a page),
     * keeping its own surfaces: a row of one business's on a list spanning businesses, its time in
     * that business's colour. This theme unchanged when [other] is null.
     */
    fun withAccentOf(other: BrandTheme?): BrandTheme {
        if (other == null) return this
        val keys = setOf("--sessions-color-accent", "--sessions-color-accent-on", "--sessions-color-accent-text")
        if (other.map.keys.none { it in keys }) return this
        val tokens = map.filterKeys { it !in keys } + other.map.filterKeys { it in keys }
        return BrandTheme(colorScheme, tokens.map { (name, value) -> BrandToken(name, value) })
    }

    /**
     * [withAccentOf], but only where [other]'s accent reads on this theme's page — 3:1 against
     * its primary surface, its accent or its text accent — so a list spanning businesses (Go's
     * Schedule) paints each row's time in its business's colour without one that disappears
     * (a near-black accent on a dark page). Otherwise this theme, unchanged.
     */
    fun withReadableAccentOf(other: BrandTheme?): BrandTheme {
        if (other == null) return this
        val page = surfacePrimaryBackground.toArgb()
        val readable = listOf(other.accent, other.accentText).any { AvatarPalette.contrast(it.toArgb(), page) >= 3.0 }
        return if (readable) withAccentOf(other) else this
    }

    /** This theme with some tokens replaced, keeping its scheme and the rest. */
    fun overriding(overrides: Map<String, String>): BrandTheme =
        BrandTheme(colorScheme, (map + overrides).map { (name, value) -> BrandToken(name, value) })

    private fun color(name: String, fallback: Color): Color =
        parseHex(map[name]) ?: fallback

    // region Surfaces
    val surfacePrimaryBackground get() = color(
        "--sessions-color-surface-primary-background",
        if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF),
    )
    val surfacePrimaryText get() = color(
        "--sessions-color-surface-primary-text",
        if (dark) Color(0xFFFFFFFF) else Color(0xFF000000),
    )
    val surfacePrimaryTextSubdued get() = color(
        "--sessions-color-surface-primary-text-subdued",
        if (dark) Color(0xFF98989F) else Color(0xFF8E8E93),
    )
    val surfacePrimaryBorder get() = color(
        "--sessions-color-surface-primary-border",
        if (dark) Color(0xFF38383A) else Color(0xFFC6C6C8),
    )
    val surfaceSecondaryBackground get() = color(
        "--sessions-color-surface-secondary-background",
        if (dark) Color(0xFF000000) else Color(0xFFF2F2F7),
    )
    val surfaceTertiaryBackground get() = color(
        "--sessions-color-surface-tertiary-background",
        if (dark) Color(0xFF2C2C2E) else Color(0xFFFFFFFF),
    )
    // endregion

    // region Actions
    val accent get() = color(
        "--sessions-color-accent",
        if (dark) Color(0xFF0A84FF) else Color(0xFF007AFF),
    )
    val accentOn get() = color("--sessions-color-accent-on", Color(0xFFFFFFFF))
    /**
     * The accent as ink on the page — labels, links and icons painted in the
     * accent straight onto a surface. Derived to WCAG AA on the brand's
     * surfaces (the web's `accent.text`), so a pale accent
     * still reads; the accent itself wherever that already does. Fills keep
     * [accent].
     */
    val accentText get() = parseHex(map["--sessions-color-accent-text"]) ?: accent

    /** White or black, whichever reads better on [accentText] (WCAG luminance). */
    val accentTextOn: Color
        get() {
            val luminance = accentText.luminance()
            return if (1.05f / (luminance + 0.05f) >= (luminance + 0.05f) / 0.05f) Color.White else Color.Black
        }
    /**
     * Error copy, destructive icons and sold-out notes. Tuned per scheme so
     * text clears 4.5:1 on the surfaces (the iOS system red does not in light
     * mode). Matches `Color.sessionsCriticalText`; the brand's token wins.
     */
    val critical get() = color(
        "--sessions-color-critical",
        if (dark) Color(0xFFFF6B6B) else Color(0xFFB42318),
    )

    /**
     * The fill behind white text on a destructive button: darker than
     * [critical] in dark mode so the label keeps 4.5:1. Matches
     * `Color.sessionsCriticalFill`; the brand's critical token wins.
     */
    val criticalFill get() = color(
        "--sessions-color-critical",
        if (dark) Color(0xFFC43228) else Color(0xFFB42318),
    )

    /** Text drawn on [criticalFill]. */
    val criticalOn get() = color("--sessions-color-critical-on", Color(0xFFFFFFFF))

    /** Success copy and positive pills. Matches `Color.sessionsPositiveText`. */
    val positive get() = color(
        "--sessions-color-positive",
        if (dark) Color(0xFF4CC38A) else Color(0xFF1A733A),
    )

    /**
     * Sessions' own green, whatever the brand's positive token says: the dot and label of a
     * positive status badge ("Booked", "Active"), as iOS draws `StatusBadge`'s `.positive` with
     * `Color.sessionsPositiveText`, so a status never reads in a red or blue brand colour.
     */
    val statusPositive get() = if (dark) Color(0xFF4CC38A) else Color(0xFF1A733A)

    /** "Few spots left", pending and attention states. Matches `Color.sessionsWarningText`. */
    val warning get() = color(
        "--sessions-color-warning",
        if (dark) Color(0xFFF5B04C) else Color(0xFF9A5500),
    )

    /**
     * Milestone badges (a person's 1st or 50th session). The web's
     * `--_qui-color-text-celebration`; matches `Color.sessionsCelebrationText`.
     */
    val celebration get() = if (dark) Color(0xFFD18BFF) else Color(0xFF6D28D9)

    /**
     * Text and icons drawn over a photo or the brand gradient: the one place a
     * view needs "white on anything". Matches `Color.sessionsOnMedia`.
     */
    val onMedia get() = Color(0xFFFFFFFF)
    // endregion

    // region Brand gradient
    val gradientFrom get() = parseHex(map["--sessions-brand-gradient-from"])
    val gradientTo get() = parseHex(map["--sessions-brand-gradient-to"])

    /** Where the gradient's midpoint sits, 0–100 (`--sessions-brand-gradient-balance`, e.g. `35%`). */
    val gradientBalance: Double? get() = BrandMonogram.parseLeadingNumber(map["--sessions-brand-gradient-balance"])

    /** The gradient's CSS angle in degrees (`--sessions-brand-gradient-angle`, e.g. `160deg`). */
    val gradientAngle: Double? get() = BrandMonogram.parseLeadingNumber(map["--sessions-brand-gradient-angle"])

    /**
     * The fill and ink for the business's default initials mark: its brand
     * gradient, made legible for the ink (see [BrandMonogram]). Null when the
     * brand publishes no gradient, so neutral themes keep their own fallback.
     */
    val monogram: BrandMonogram.Fill? by lazy {
        map["--sessions-brand-gradient-from"]?.let { from ->
            BrandMonogram.fill(from, map["--sessions-brand-gradient-to"], gradientBalance, gradientAngle)
        }
    }

    /**
     * The themed Sessions badge for this brand's sign-in sheet, or null to
     * keep the default (see [BrandMonogram.sessionsBadge]).
     */
    val sessionsBadge: BrandMonogram.Badge? by lazy {
        BrandMonogram.sessionsBadge(
            surface = map["--sessions-color-surface-primary-background"],
            from = map["--sessions-brand-gradient-from"],
            to = map["--sessions-brand-gradient-to"],
            balance = gradientBalance,
            angle = gradientAngle,
            accent = map["--sessions-color-accent"],
        )
    }

    /** Two-stop gradient with the same fallbacks as the iOS `BrandGradient`. */
    val gradientColors: List<Color>
        get() {
            val from = gradientFrom
            val to = gradientTo
            return when {
                from != null && to != null -> listOf(from, to)
                from != null -> listOf(from, from.copy(alpha = 0.6f))
                to != null -> listOf(to.copy(alpha = 0.6f), to)
                else -> listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.45f))
            }
        }
    // endregion

    companion object {
        /** Pre-load neutral fallback while a business's brand resolves. */
        val Neutral = BrandTheme(BrandColorScheme.Light, emptyList())

        /**
         * Parse `#RRGGBB` (with or without `#`). Returns null for null input,
         * non-6-digit strings, or invalid hex — exactly like the Swift
         * `Color(hex:)` initializer.
         */
        fun parseHex(hex: String?): Color? {
            if (hex == null) return null
            val cleaned = hex.filter { it.isLetterOrDigit() }
            if (cleaned.length != 6) return null
            val value = cleaned.toLongOrNull(16) ?: return null
            return Color(0xFF000000L or value)
        }
    }
}
