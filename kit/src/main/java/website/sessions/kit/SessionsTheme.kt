package website.sessions.kit

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp

/**
 * Where Sessions Kit takes its colours, corners and type from. Pass one to
 * [SessionsProvider] (`theme = SessionsTheme.App`) or to any element.
 *
 * Every source becomes the same Sessions brand tokens the Sessions apps and
 * web embeds draw with, so every Sessions screen follows it — the schedule,
 * the session sheet, checkout, sign-in and the account. Text on the accent is
 * always worked out for 4.5:1 contrast.
 */
@Immutable
public sealed class SessionsTheme {
    /**
     * The business's own Sessions brand — its accent, surfaces, corners and
     * light or dark scheme, exactly as its Sessions page and the Sessions
     * apps draw it. The default.
     */
    public data object Business : SessionsTheme()

    /**
     * Your app's own Material theme: `MaterialTheme.colorScheme` (Material You
     * dynamic colour included, light and dark), `typography` and `shapes`, read
     * where the Sessions content is drawn. `primary` becomes the accent,
     * `surface` the page and `surfaceContainerLow` the cards and sheets.
     */
    public data object App : SessionsTheme()

    /**
     * Your own values; anything left null follows the system's light or dark
     * appearance. Made with [SessionsTheme.custom].
     */
    public class Custom internal constructor(
        /** The colour of buttons, selection and links. */
        public val accent: Color,
        /** The page behind everything; null for the system's grouped background. */
        public val background: Color?,
        /** Cards and sheets; null for the system's. */
        public val surface: Color?,
        /** Body text; null for black or white, whichever reads on [surface]. */
        public val text: Color?,
        /** How round corners are. */
        public val corners: SessionsCorners,
        /** The type family. */
        public val font: SessionsFont,
    ) : SessionsTheme() {
        override fun equals(other: Any?): Boolean = other is Custom &&
            accent == other.accent && background == other.background && surface == other.surface &&
            text == other.text && corners == other.corners && font == other.font

        override fun hashCode(): Int = listOf(accent, background, surface, text, corners, font).hashCode()
    }

    /** Builds a [Custom] theme. */
    public companion object {
        /**
         * A theme of your own values: [accent] (required) and, optionally, the
         * [background] page, the [surface] of cards and sheets, [text],
         * [corners] and [font]. A dark [background] makes the whole theme dark.
         */
        public fun custom(
            accent: Color,
            background: Color? = null,
            surface: Color? = null,
            text: Color? = null,
            corners: SessionsCorners = SessionsCorners.Rounded,
            font: SessionsFont = SessionsFont.System,
        ): SessionsTheme = Custom(accent, background, surface, text, corners, font)
    }
}

/** How round Sessions Kit draws its corners: buttons, cards, fields and sheets. */
@Immutable
public sealed class SessionsCorners {
    /** Square corners everywhere. */
    public data object Square : SessionsCorners()

    /** Sessions' own rounded corners. The default. */
    public data object Rounded : SessionsCorners()

    /** Rounded cards and sheets, fully round buttons and fields. */
    public data object Pill : SessionsCorners()

    /** A base radius of your own; smaller and larger corners scale from it. */
    public data class Radius(
        /** The base corner, as a medium card or button draws it. */
        public val base: Dp,
    ) : SessionsCorners()
}

/**
 * The type family Sessions Kit sets its text in. Android has no system
 * rounded face, so a rounded look is a [Family] your app bundles.
 */
@Immutable
public sealed class SessionsFont {
    /** The system's sans (Roboto, or the device maker's). The default. */
    public data object System : SessionsFont()

    /** The system's serif. */
    public data object Serif : SessionsFont()

    /** A family of your own: one from `res/font`, a downloadable font, or a device family. */
    public data class Family(
        /** The family every text role is set in. */
        public val fontFamily: FontFamily,
    ) : SessionsFont()
}
