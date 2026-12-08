package website.sessions.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The corner radii a business's brand resolves to, the Kotlin counterpart to
 * `SessionsDesignSystem.BrandRadii`. Read from the `--sessions-radius-*` scale
 * and the per-component `--sessions-{button,card,sheet,field}-border-radius`
 * tokens in `BusinessBrand.theming`.
 *
 * Each step keeps its native default and scales by how far the brand has moved
 * that step from the web default, so a brand on the default scale renders as it
 * always has, a brand that squares its corners takes every step to zero, and a
 * brand that doubles its scale doubles them. Read it through
 * `LocalBrandTheme.current.radii` rather than holding on to literals.
 */
data class BrandRadii(
    val xs: Dp,
    val sm: Dp,
    /** The base step — `--sessions-radius-base` on the web. */
    val md: Dp,
    val lg: Dp,
    val xl: Dp,
    /** The brand's fully-round value; round shapes use [round] instead. */
    val full: Dp,
    val button: Dp = md,
    val card: Dp = lg,
    val sheet: Dp = xl,
    val field: Dp = lg,
) {
    /**
     * The radius for shapes that are round by default — badges, pills, dots,
     * circular avatars. Mirrors the web's `min(full, base × 8)`: fully round on
     * the default scale, square on a brand that squares its corners. Compose
     * clamps a corner to half the shorter side, so at full size [roundShape]
     * draws exactly what `CircleShape` did.
     */
    val round: Dp get() = minOf(full, md * 8)

    /**
     * The same scale with every value capped at its default, for elements that
     * sit inside another rounded surface — the web's
     * `min(var(--sessions-radius-*, X), X)`. They follow a brand that squares
     * its corners but never out-round their container.
     */
    val nested: BrandRadii
        get() = BrandRadii(
            xs = minOf(xs, Standard.xs),
            sm = minOf(sm, Standard.sm),
            md = minOf(md, Standard.md),
            lg = minOf(lg, Standard.lg),
            xl = minOf(xl, Standard.xl),
            full = minOf(full, Standard.full),
            button = minOf(button, Standard.button),
            card = minOf(card, Standard.card),
            sheet = minOf(sheet, Standard.sheet),
            // `this.field`: inside a getter, a bare `field` is the backing field.
            field = minOf(this.field, Standard.field),
        )

    /**
     * The top corners for a `ModalBottomSheet`, or null while the brand leaves
     * its sheet radius at the default — Material's own sheet shape stays until
     * a brand asks for something else.
     */
    val sheetShape: RoundedCornerShape?
        get() = if (sheet == Standard.sheet) null else RoundedCornerShape(topStart = sheet, topEnd = sheet)

    /**
     * The corners for a Material text field, or null while the brand leaves its
     * field radius at the default — the same rule as [sheetShape].
     */
    val fieldShape: RoundedCornerShape?
        get() = if (this.field == Standard.field) null else RoundedCornerShape(this.field)

    val cardShape get() = RoundedCornerShape(card)
    val buttonShape get() = RoundedCornerShape(button)
    val roundShape get() = RoundedCornerShape(round)
    val xsShape get() = RoundedCornerShape(xs)
    val smShape get() = RoundedCornerShape(sm)
    val mdShape get() = RoundedCornerShape(md)

    companion object {
        /** Today's native values, used before a brand loads and for any missing token. */
        val Standard = BrandRadii(xs = 6.dp, sm = 10.dp, md = 14.dp, lg = 18.dp, xl = 24.dp, full = 999.dp)

        // The web defaults each native step is measured against
        // (the web's `DEFAULT_RADII`).
        private const val WEB_XS = 4f
        private const val WEB_SM = 8f
        private const val WEB_BASE = 12f
        private const val WEB_LG = 16f
        private const val WEB_XL = 24f

        /** Resolves the radii from a brand's theming tokens, keyed by token name. */
        fun fromTokens(tokens: Map<String, String>): BrandRadii {
            fun step(name: String, native: Dp, web: Float): Dp {
                val px = pixels(tokens["--sessions-radius-$name"]) ?: return native
                return native * (px / web)
            }
            val md = step("base", Standard.md, WEB_BASE)
            val lg = step("lg", Standard.lg, WEB_LG)
            val xl = step("xl", Standard.xl, WEB_XL)
            val fullPx = pixels(tokens["--sessions-radius-full"])
            val full = minOf(fullPx?.dp ?: Standard.full, Standard.full)

            // A component token is a resolved length, not the step the brand
            // picked, so scale it against the web value of the component's
            // default step. One set to the brand's `full` step is round outright.
            fun component(name: String, native: Dp, web: Float, fallback: Dp): Dp {
                val px = pixels(tokens["--sessions-$name-border-radius"]) ?: return fallback
                if (px > 0f && px == fullPx) return full
                return minOf(native * (px / web), full)
            }

            return BrandRadii(
                xs = step("xs", Standard.xs, WEB_XS),
                sm = step("sm", Standard.sm, WEB_SM),
                md = md,
                lg = lg,
                xl = xl,
                full = full,
                button = component("button", Standard.button, WEB_BASE, md),
                card = component("card", Standard.card, WEB_BASE, lg),
                sheet = component("sheet", Standard.sheet, WEB_LG, xl),
                field = component("field", Standard.field, WEB_BASE, lg),
            )
        }

        /**
         * Parses a server-emitted length (`"12px"`, `"0"`). Anything else reads
         * as unset so the default applies.
         */
        fun pixels(value: String?): Float? {
            val text = value?.trim()?.removeSuffix("px") ?: return null
            val number = text.toFloatOrNull() ?: return null
            return if (number.isFinite() && number >= 0f) number else null
        }
    }
}
