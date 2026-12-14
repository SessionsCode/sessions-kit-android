package website.sessions.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Access the active per-business brand colors anywhere in the tree. */
val LocalBrandTheme = staticCompositionLocalOf { BrandTheme.Neutral }

/**
 * Typography scale mapped from the iOS `SessionsTypography` tokens (point sizes
 * → sp). Used directly by the design-system components; Material defaults cover
 * everything else.
 *
 * The headings are set in [LocalSessionsHeadingFontFamily] when one is
 * provided (a business's heading webfont). Every role is set in
 * [LocalSessionsFontFamily] when one is provided
 * (Sessions Kit's theme font: the host app's, or one it names), and in the
 * system's otherwise. The roles that pick a face of their own (the condensed
 * board heading, the monospaced kiosk code) keep it.
 */
object SessionsType {
    /**
     * [this] set in [family] — unless the role picks a face of its own (the
     * condensed board heading, the monospaced kiosk code), which it keeps.
     */
    fun TextStyle.inFamily(family: FontFamily?): TextStyle =
        if (family == null || this.fontFamily != null) this else copy(fontFamily = family)

    val pageTitle: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.pageTitle.inFamily(LocalSessionsHeadingFontFamily.current ?: LocalSessionsFontFamily.current)
    val sectionTitle: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.sectionTitle.inFamily(LocalSessionsHeadingFontFamily.current ?: LocalSessionsFontFamily.current)
    val heroTitle: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.heroTitle.inFamily(LocalSessionsHeadingFontFamily.current ?: LocalSessionsFontFamily.current)
    val coverTitle: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.coverTitle.inFamily(LocalSessionsHeadingFontFamily.current ?: LocalSessionsFontFamily.current)
    val rowTitle: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.rowTitle.inFamily(LocalSessionsFontFamily.current)
    val rowTitleStrong: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.rowTitleStrong.inFamily(LocalSessionsFontFamily.current)
    val rowSubtitle: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.rowSubtitle.inFamily(LocalSessionsFontFamily.current)
    val caption: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.caption.inFamily(LocalSessionsFontFamily.current)
    val captionStrong: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.captionStrong.inFamily(LocalSessionsFontFamily.current)
    val numberLarge: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.numberLarge.inFamily(LocalSessionsFontFamily.current)
    val signInTitle: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.signInTitle.inFamily(LocalSessionsFontFamily.current)
    val codeDigit: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.codeDigit.inFamily(LocalSessionsFontFamily.current)
    val numberMedium: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.numberMedium.inFamily(LocalSessionsFontFamily.current)
    val marker: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.marker.inFamily(LocalSessionsFontFamily.current)
    val micro: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.micro.inFamily(LocalSessionsFontFamily.current)
    val badgeLabel: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.badgeLabel.inFamily(LocalSessionsFontFamily.current)
    val numberMediumRegular: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.numberMediumRegular.inFamily(LocalSessionsFontFamily.current)
    /**
     * The board's display heading in the brand's heading webfont when it has
     * one (TREMBLE's Archivo at 800, as the web and iPhone draw it), else the
     * system's condensed face. The webfont keeps its own width: the web's
     * `font-stretch: 75%` and iPhone's `wdth` only narrow a face with a width
     * axis, and the catalogue's faces (Archivo's included) ship weight only.
     */
    val boardHeading: TextStyle
        @Composable @ReadOnlyComposable get() = LocalSessionsHeadingFontFamily.current
            ?.let { SessionsTypeBase.boardHeading.copy(fontFamily = it) }
            ?: SessionsTypeBase.boardHeading
    /** A board price in the heading face, as the web's `.Price` sets it. */
    val boardPrice: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.boardPrice.inFamily(LocalSessionsHeadingFontFamily.current ?: LocalSessionsFontFamily.current)
    val kioskDisplay: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.kioskDisplay.inFamily(LocalSessionsFontFamily.current)
    val kioskTitle: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.kioskTitle.inFamily(LocalSessionsFontFamily.current)
    val kioskBody: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.kioskBody.inFamily(LocalSessionsFontFamily.current)
    val kioskCaption: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.kioskCaption.inFamily(LocalSessionsFontFamily.current)
    val kioskCode: TextStyle
        @Composable @ReadOnlyComposable get() = SessionsTypeBase.kioskCode.inFamily(LocalSessionsFontFamily.current)
}

/**
 * The family the [SessionsType] roles are set in below here; null (the
 * default) for the system's. Sessions Kit provides its theme's font (the host
 * app's, or one it names), so an element's font covers that element and the
 * sheets it opens, and nothing else.
 */
val LocalSessionsFontFamily = staticCompositionLocalOf<FontFamily?> { null }

/**
 * The family the heading roles ([SessionsType.pageTitle], `sectionTitle`,
 * `heroTitle`, `coverTitle`) are set in below here: the business's own heading
 * webfont once loaded (The Rig's Archivo Black, as its web pages draw them),
 * else null, and they follow [LocalSessionsFontFamily].
 */
val LocalSessionsHeadingFontFamily = staticCompositionLocalOf<FontFamily?> { null }

private object SessionsTypeBase {
    val pageTitle = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold)
    val sectionTitle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    /** A session, business or person named at the head of its own page (iOS `heroTitle`). */
    val heroTitle = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
    /** A title set over a full-bleed photo (a session's cover), a size up from [heroTitle] (iOS `coverTitle`). */
    val coverTitle = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
    val rowTitle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium)
    val rowTitleStrong = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    val rowSubtitle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal)
    val caption = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal)
    /** A caption that leads: a chip's title, a set winner's score. */
    val captionStrong = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    val numberLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)
    /** The headline of a sign-in step, which has only the one thing to say. */
    val signInTitle = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
    /** A digit in a sign-in code's box. */
    val codeDigit = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val numberMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    /** A small solid glyph about the x-height of a [numberMedium] digit: a winner's ◀. */
    val marker = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal)
    /** The smallest role: a label that only orders things, like a set chip's "S1". */
    val micro = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium)
    /** A team badge's abbreviation, heavy so three letters read on a small round mark. */
    val badgeLabel = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
    /** [numberMedium] beside a stronger one: the losing side's score. */
    val numberMediumRegular = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Normal)

    // ── Shop price board ────────────────────────────────────────────────────

    /**
     * A shop section heading, set uppercase by the caller: condensed and
     * heavy, like a studio's price board ("CLASS PACKS"). The system's
     * condensed face, the web's `font-stretch: 75%`; [SessionsType.boardHeading]
     * swaps in the brand's heading webfont when there is one.
     */
    val boardHeading = TextStyle(
        fontSize = 26.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.ExtraBold,
        fontFamily = CondensedFamily,
        letterSpacing = 0.25.sp,
    )

    /** A price on the board: heavy, with figures that line up down a column. */
    val boardPrice = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")

    // ── Self check-in kiosk: read from a step away ──────────────────────────
    // Tablet sizes; the kiosk scales its whole density down on a phone. The
    // twins of Swift's kiosk roles. Kiosk screens use these and nothing else.

    /** A kiosk screen's title and the celebration's headline: "Check in", "You're checked in, Sam". */
    val kioskDisplay = TextStyle(fontSize = 60.sp, lineHeight = 66.sp, fontWeight = FontWeight.Bold)

    /** A kiosk's big tap targets, a session's start time, a seat label: "Scan your code". */
    val kioskTitle = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold)

    /** A kiosk's running text: help lines, a session's name, the details card. */
    val kioskBody = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Normal)

    /** A kiosk's secondary line: "Starts in 12 min", the date and time. */
    val kioskCaption = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)

    /** The pairing code a kiosk shows staff, spaced so each character reads. */
    val kioskCode = TextStyle(
        fontSize = 72.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
        letterSpacing = 6.sp,
    )
}

/** The device's condensed sans (Roboto Condensed on stock Android), for [SessionsType.boardHeading]. */
private val CondensedFamily = FontFamily(
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Normal),
    Font(DeviceFontFamilyName("sans-serif-condensed"), FontWeight.Bold),
)

private val sessionsTypography = Typography()

/**
 * Wraps content in a Material3 theme whose color scheme is derived from [brand],
 * and publishes the raw [BrandTheme] via [LocalBrandTheme]. A dark-brand
 * business renders against dark chrome, matching the iOS `preferredColorScheme`.
 *
 * Material's `primary` is the accent as *ink* ([BrandTheme.accentText]), not the
 * raw accent: here it colours `TextButton` labels and the checked state of
 * switches, checkboxes and radios, all painted straight onto the page, and the
 * apps draw their filled buttons themselves (`SessionsButton`). `onPrimary` is
 * picked against that ink so a checkbox tick or switch thumb still reads.
 */
@Composable
fun SessionsTheme(
    brand: BrandTheme,
    /** Material's type scale; Sessions Kit passes the host app's. Null for Material's own. */
    typography: Typography? = null,
    /** Material's shapes; Sessions Kit passes the host app's. Null for Material's own. */
    shapes: androidx.compose.material3.Shapes? = null,
    content: @Composable () -> Unit,
) {
    val scheme = if (brand.colorScheme == BrandColorScheme.Dark) {
        darkColorScheme(
            primary = brand.accentText,
            onPrimary = brand.accentTextOn,
            secondary = brand.accent,
            background = brand.surfaceSecondaryBackground,
            onBackground = brand.surfacePrimaryText,
            surface = brand.surfacePrimaryBackground,
            onSurface = brand.surfacePrimaryText,
            surfaceVariant = brand.surfaceTertiaryBackground,
            onSurfaceVariant = brand.surfacePrimaryTextSubdued,
            outline = brand.surfacePrimaryBorder,
            error = brand.critical,
        )
    } else {
        lightColorScheme(
            primary = brand.accentText,
            onPrimary = brand.accentTextOn,
            secondary = brand.accent,
            background = brand.surfaceSecondaryBackground,
            onBackground = brand.surfacePrimaryText,
            surface = brand.surfacePrimaryBackground,
            onSurface = brand.surfacePrimaryText,
            surfaceVariant = brand.surfaceTertiaryBackground,
            onSurfaceVariant = brand.surfacePrimaryTextSubdued,
            outline = brand.surfacePrimaryBorder,
            error = brand.critical,
        )
    }

    CompositionLocalProvider(LocalBrandTheme provides brand) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography ?: sessionsTypography,
            shapes = shapes ?: MaterialTheme.shapes,
            content = content,
        )
    }
}
