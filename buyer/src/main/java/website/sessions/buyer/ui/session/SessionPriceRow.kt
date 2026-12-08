package website.sessions.buyer.ui.session

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import website.sessions.buyer.R
import website.sessions.core.util.Money
import website.sessions.buyer.data.PriceFacts

/** What the price row says: the amount, and whether to add "plus tax". */
internal data class SessionPriceLabel(val text: String, val plusTax: Boolean)

/**
 * The web's `sessionPriceRow`: the cheapest single ticket type on sale ("From $25"
 * when the types differ, "$37 each in a group of 5" when only sets are on sale), else the current early-bird tier, else the list
 * price; "Included" when the viewer's pass or membership covers it. Null for a
 * free or unpriced session, which has no price row at all.
 */
@Composable
internal fun sessionPriceLabel(facts: PriceFacts, covered: Boolean): SessionPriceLabel? {
    if (covered) return SessionPriceLabel(stringResource(R.string.session_price_included), plusTax = false)
    val quote = facts.ticketQuote
    if (quote != null) {
        val amount = Money.format(quote.min, facts.currency)
        val text = when {
            quote.setSize != null -> stringResource(R.string.session_price_each_in_group, amount, quote.setSize)
            quote.max == quote.min -> amount
            else -> stringResource(R.string.session_price_from, amount)
        }
        return SessionPriceLabel(text, facts.taxAddedAtCheckout)
    }
    val cents = facts.tierPrice ?: facts.listPrice
    if (cents == null || cents <= 0) return null
    return SessionPriceLabel(Money.format(cents, facts.currency), facts.taxAddedAtCheckout)
}
