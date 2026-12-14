package website.sessions.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * The booked page's resource cards (what paid, where to check in, the check-in code) share one
 * quiet surface, so they read as one family under the timeline's steps: a faint wash of the text
 * colour, a hairline of it, and the brand's card corner, capped so a brand with pill corners
 * doesn't turn a two-line card into a stadium. Ink tints rather than a surface colour, so the card
 * holds on any brand background, light or dark. The web's `ResourceCard.module.css`, the iPhone's
 * `sessionsResourceCard()`.
 */
object ResourceCard {
    /** Above and below a card's lines. */
    val VerticalPadding = 8.dp

    /** Before a card's leading column. */
    val LeadingPadding = 12.dp

    /** One line of a card: the height its leading mark centres on (a one-line card is 40dp). */
    val LineHeight = 24.dp

    /** The column a card's leading mark sits in (a card tile, a pin, a receipt mark). */
    val LeadingColumn = 32.dp

    /** Between a card's lines, so a split payment reads as one group. */
    val LineSpacing = 4.dp

    /** The wash's and the hairline's strength. */
    const val FILL_ALPHA = 0.05f
    const val STROKE_ALPHA = 0.1f

    /** The corner's cap. */
    val MaxCornerRadius = 16.dp

    /** The card's shape for a brand. */
    fun shape(radii: BrandRadii) = RoundedCornerShape(minOf(radii.card, MaxCornerRadius))
}

/** Draws this on the booked page's resource-card surface ([ResourceCard]), clipped to its corner. */
@Composable
fun Modifier.resourceCard(): Modifier {
    val brand = LocalBrandTheme.current
    val shape = ResourceCard.shape(brand.radii)
    return this
        .clip(shape)
        .background(brand.surfacePrimaryText.copy(alpha = ResourceCard.FILL_ALPHA))
        .border(1.dp, brand.surfacePrimaryText.copy(alpha = ResourceCard.STROKE_ALPHA), shape)
}
