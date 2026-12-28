package website.sessions.buyer.ui.session

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import website.sessions.buyer.R
import website.sessions.core.util.Money
import website.sessions.buyer.data.PaymentCredit
import website.sessions.buyer.data.PriceFacts
import website.sessions.buyer.data.PriceUnit

/**
 * What the price row says: the amount, or how to pay, over [subtitle] — what is left on the
 * viewer's pass, the drop-in price, or what the price is per. [credit] is the viewer's own pass
 * or membership that pays, whose tile the row leads with. [plusTax] is kept for the row's
 * drawing; the tax is said in [subtitle] now, so it is always false.
 */
internal data class SessionPriceLabel(
    val text: String,
    val plusTax: Boolean,
    val subtitle: String? = null,
    val credit: PaymentCredit? = null,
    /** "Passes available": the row leads with the business's pass card. */
    val passesForSale: Boolean = false,
    /** The part of [text] set apart in semibold: the viewer's own pass's name ("Use **Unlimited**"). */
    val emphasis: String? = null,
)

/**
 * The web's `sessionPriceRow`: the cheapest single ticket type on sale ("From $25"
 * when the types differ, "$37 each in a group of 5" when only sets are on sale), else the current
 * early-bird tier, else the list price, over what it is per ("Per person + tax", the web's
 * `sessionPriceUnitLabel`); "Included" when the viewer's pass or membership covers it. Null for a
 * free or unpriced session, which has no price row at all.
 *
 * Before the viewer books, a price a pass can pay leads with that instead (the web's
 * `sessionPaymentWaysRow`): their own [credit], led by its tile, over what it has left ("Use
 * **10-class pass**" over "4 left", "Unlimited", the name in semibold) — the price isn't theirs to pay, so it isn't said —
 * else "Passes available" over the drop-in price when [passesForSale].
 */
@Composable
internal fun sessionPriceLabel(
    facts: PriceFacts,
    covered: Boolean,
    credit: PaymentCredit? = null,
    passesForSale: Boolean = false,
): SessionPriceLabel? {
    if (covered && credit == null) return SessionPriceLabel(stringResource(R.string.session_price_included), plusTax = false)
    val quote = facts.ticketQuote
    if (quote != null) {
        val amount = Money.format(quote.min, facts.currency)
        val text = when {
            quote.setSize != null -> stringResource(R.string.session_price_each_in_group, amount, quote.setSize)
            quote.max == quote.min -> amount
            else -> stringResource(R.string.session_price_from, amount)
        }
        return SessionPriceLabel(text, plusTax = false, subtitle = perUnit(PriceUnit.Ticket, facts.taxAddedAtCheckout))
    }
    val cents = facts.tierPrice ?: facts.listPrice
    if (cents == null || cents <= 0) {
        return if (covered) SessionPriceLabel(stringResource(R.string.session_price_included), plusTax = false) else null
    }
    val amount = Money.format(cents, facts.currency)
    return when {
        credit != null -> SessionPriceLabel(
            stringResource(R.string.session_price_use, credit.name),
            plusTax = false,
            emphasis = credit.name,
            subtitle = credit.remaining?.let { pluralStringResource(R.plurals.session_price_credits_left, it, it) }
                ?: stringResource(R.string.session_price_unlimited),
            credit = credit,
        )
        passesForSale -> SessionPriceLabel(
            stringResource(R.string.session_price_passes_available),
            plusTax = false,
            subtitle = stringResource(
                if (facts.taxAddedAtCheckout) R.string.session_price_drop_in_plus_tax else R.string.session_price_drop_in,
                amount,
            ),
            passesForSale = true,
        )
        else -> SessionPriceLabel(amount, plusTax = false, subtitle = perUnit(facts.unit, facts.taxAddedAtCheckout))
    }
}

/** "Per person", "Per ticket + tax". */
@Composable
private fun perUnit(unit: PriceUnit, plusTax: Boolean): String = stringResource(
    when (unit) {
        PriceUnit.Person -> if (plusTax) R.string.session_price_per_person_plus_tax else R.string.session_price_per_person
        PriceUnit.Player -> if (plusTax) R.string.session_price_per_player_plus_tax else R.string.session_price_per_player
        PriceUnit.Ticket -> if (plusTax) R.string.session_price_per_ticket_plus_tax else R.string.session_price_per_ticket
    },
)
