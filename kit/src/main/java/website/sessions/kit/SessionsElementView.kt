package website.sessions.kit

import android.content.Context
import android.content.res.TypedArray
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.FrameLayout
import androidx.annotation.AttrRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp

/**
 * A Sessions element for an app built with Views: a [FrameLayout] over a
 * [ComposeView]. In XML:
 *
 * ```xml
 * <website.sessions.kit.SessionsElementView
 *     android:layout_width="match_parent"
 *     android:layout_height="match_parent"
 *     app:sessionsElement="schedule"
 *     app:sessionsThemeSource="app" />
 * ```
 *
 * The business comes from the manifest's `website.sessions.BUSINESS`.
 * `sessionsThemeSource="app"` draws it in your theme through the
 * `Theme.Sessions` attributes (your `colorPrimary`, background and text
 * colour unless you set them); the default is the business's own brand.
 * Its sheets open over your activity, as in Compose.
 */
public class SessionsElementView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    @AttrRes defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    /** The elements a [SessionsElementView] can show, as `app:sessionsElement` names them. */
    public enum class Element {
        /** [SessionsSchedule]. */
        Schedule,

        /** [SessionsAppointments]. */
        Appointments,

        /** [SessionsProducts]. */
        Products,

        /** [SessionsAccount]. */
        Account,

        /** [SessionsReservations]. */
        Reservations,

        /** [SessionsPasses]. */
        Passes,

        /** [SessionsMemberCard]. */
        MemberCard,
    }

    private var elementState by mutableStateOf(Element.Schedule)
    private var themeState by mutableStateOf<SessionsTheme>(SessionsTheme.Business)

    /** The element shown. */
    public var element: Element
        get() = elementState
        set(value) {
            elementState = value
        }

    /**
     * The look: [SessionsTheme.Business] (the default), or any other source.
     * `app:sessionsThemeSource="app"` sets one made from the `Theme.Sessions`
     * attributes ([themeFromAttributes]).
     */
    public var theme: SessionsTheme
        get() = themeState
        set(value) {
            themeState = value
        }

    private val compose = ComposeView(context)

    init {
        context.obtainStyledAttributes(attrs, R.styleable.SessionsElementView, defStyleAttr, 0).use { a ->
            elementState = Element.entries[a.getInt(R.styleable.SessionsElementView_sessionsElement, 0).coerceIn(0, Element.entries.lastIndex)]
            if (a.getInt(R.styleable.SessionsElementView_sessionsThemeSource, 0) == 1) themeState = themeFromAttributes(context)
        }
        addView(compose, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        compose.setContent {
            SessionsProvider {
                val theme = themeState
                when (elementState) {
                    Element.Schedule -> SessionsSchedule(modifier = Modifier, theme = theme)
                    Element.Appointments -> SessionsAppointments(theme = theme)
                    Element.Products -> SessionsProducts(theme = theme)
                    Element.Account -> SessionsAccount(theme = theme)
                    Element.Reservations -> SessionsReservations(theme = theme)
                    Element.Passes -> SessionsPasses(theme = theme)
                    Element.MemberCard -> SessionsMemberCard(theme = theme)
                }
            }
        }
    }

    /** Builds [SessionsTheme] values from a Views theme. */
    public companion object {
        /**
         * A theme from [context]'s `Theme.Sessions` attributes —
         * `sessionsAccentColor`, `sessionsBackgroundColor`,
         * `sessionsSurfaceColor`, `sessionsTextColor` and
         * `sessionsCornerRadius` — each falling back to the theme's own
         * `colorPrimary`, background and primary text colour where
         * `Theme.Sessions` isn't applied.
         */
        @JvmStatic
        public fun themeFromAttributes(context: Context): SessionsTheme {
            fun color(@AttrRes attr: Int, @AttrRes fallback: Int): Color? =
                (resolveColor(context, attr) ?: resolveColor(context, fallback))?.let { Color(it) }
            val accent = color(R.attr.sessionsAccentColor, android.R.attr.colorPrimary) ?: Color(0xFF6366F1)
            val radius = TypedValue().takeIf { context.theme.resolveAttribute(R.attr.sessionsCornerRadius, it, true) }
                ?.let { TypedValue.complexToFloat(it.data) }
            return SessionsTheme.custom(
                accent = accent,
                background = color(R.attr.sessionsBackgroundColor, android.R.attr.colorBackground),
                surface = color(R.attr.sessionsSurfaceColor, android.R.attr.colorBackground),
                text = color(R.attr.sessionsTextColor, android.R.attr.textColorPrimary),
                corners = radius?.let { SessionsCorners.Radius(it.dp) } ?: SessionsCorners.Rounded,
            )
        }

        private fun resolveColor(context: Context, @AttrRes attr: Int): Int? {
            val value = TypedValue()
            if (!context.theme.resolveAttribute(attr, value, true)) return null
            return when {
                value.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT -> value.data
                value.resourceId != 0 -> runCatching { context.getColorStateList(value.resourceId).defaultColor }.getOrNull()
                else -> null
            }
        }
    }
}

private inline fun <T> TypedArray.use(block: (TypedArray) -> T): T = try {
    block(this)
} finally {
    recycle()
}
