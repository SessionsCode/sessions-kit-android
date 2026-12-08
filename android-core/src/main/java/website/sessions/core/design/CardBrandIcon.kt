package website.sessions.core.design

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.core.R

/** How a [CardBrandIcon] is drawn. */
sealed interface CardBrandTone {
    /** The brand's own colours, on its rounded badge — a payment method's tile. */
    data object Brand : CardBrandTone

    /**
     * One colour, the card with its logo cut out — a mark set in a line of text (an order row's
     * "paid with"), drawn in that text's colour. The web's `mono` art.
     */
    data class Mono(val color: Color) : CardBrandTone
}

/**
 * A card brand's mark at text scale — the twin of web's `PaymentCardIcon`,
 * drawn from the same art: in the brand's colours ([CardBrandTone.Brand]) or in
 * one colour beside text of that colour ([CardBrandTone.Mono]). A brand
 * without licensed art in the repo — Interac among them — draws the generic
 * card, never a look-alike. Always decorative: the text beside it names the
 * brand ("on Interac •••• 1933", the tile labels), so a description would be
 * read twice.
 */
@Composable
fun CardBrandIcon(
    brand: String?,
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    tone: CardBrandTone = CardBrandTone.Brand,
) {
    when (tone) {
        CardBrandTone.Brand -> Image(
            painter = painterResource(cardBrandArt(brand) ?: R.drawable.ic_card_brand_generic),
            contentDescription = null,
            modifier = modifier.height(height),
        )
        is CardBrandTone.Mono -> Image(
            painter = painterResource(cardBrandMonoArt(brand)),
            contentDescription = null,
            colorFilter = ColorFilter.tint(tone.color),
            // The art's own proportions (780 × 500), so the mark keeps its width while it loads.
            modifier = modifier.height(height).width(height * CARD_ART_RATIO),
        )
    }
}

private const val CARD_ART_RATIO = 780f / 500f

/** Stripe's brand string, readable: "Visa", "Interac", "American Express". */
fun cardBrandLabel(brand: String): String = when (brand.lowercase().replace(' ', '_')) {
    "visa" -> "Visa"
    "mastercard" -> "Mastercard"
    "amex", "american_express" -> "American Express"
    "discover" -> "Discover"
    "interac", "interac_present" -> "Interac"
    "jcb" -> "JCB"
    "diners", "diners_club" -> "Diners Club"
    "unionpay", "union_pay" -> "UnionPay"
    else -> brand.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** Stripe's brand string (`visa`, `american_express`…) → its real mark, or null when the repo has none. */
@DrawableRes
fun cardBrandArt(brand: String?): Int? = when (brand?.lowercase()?.replace(' ', '_')) {
    "visa" -> R.drawable.ic_card_brand_visa
    "mastercard" -> R.drawable.ic_card_brand_mastercard
    "amex", "american_express" -> R.drawable.ic_card_brand_amex
    "discover" -> R.drawable.ic_card_brand_discover
    "jcb" -> R.drawable.ic_card_brand_jcb
    "diners", "diners_club" -> R.drawable.ic_card_brand_diners
    "unionpay", "union_pay" -> R.drawable.ic_card_brand_unionpay
    else -> null
}

/** Stripe's brand string → its one-colour mark; the generic card for a brand the repo has no art for. */
@DrawableRes
fun cardBrandMonoArt(brand: String?): Int = when (brand?.lowercase()?.replace(' ', '_')) {
    "visa" -> R.drawable.ic_card_brand_visa_mono
    "mastercard" -> R.drawable.ic_card_brand_mastercard_mono
    "amex", "american_express" -> R.drawable.ic_card_brand_amex_mono
    "discover" -> R.drawable.ic_card_brand_discover_mono
    "jcb" -> R.drawable.ic_card_brand_jcb_mono
    "diners", "diners_club" -> R.drawable.ic_card_brand_diners_mono
    "unionpay", "union_pay" -> R.drawable.ic_card_brand_unionpay_mono
    else -> R.drawable.ic_card_brand_generic_mono
}
