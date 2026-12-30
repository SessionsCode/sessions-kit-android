package website.sessions.buyer.data

import website.sessions.buyer.R
import website.sessions.core.design.cardBrandArt
import website.sessions.core.design.cardBrandLabel
import website.sessions.core.design.walletHasMark
import website.sessions.core.model.BookingBill
import website.sessions.core.model.Id
import website.sessions.core.util.UiText

/**
 * What a booked buyer paid, for the session page's money row in place of the list price: the
 * web booking page's "Paid $54.62" (its `paid` timeline line), with what is still owed and what a
 * pass or membership covered. Read off the booking's orders, `purchase` and every
 * `laterPurchases`, the way the web's ledger reads them. The same rules as the iOS
 * `BookingPayment`.
 */
data class BookingPayment(
    /**
     * Money paid for the booking, every order together — its own lines' share on a basket of classes
     * (`Booking.paidAmount`). A write-off and a cancellation's release are not money.
     */
    val paid: Int,
    /** What every order still owes. */
    val balanceDue: Int,
    /** What has come back for it already (a party that gave up some places); another class's refund isn't. */
    val refunded: Int,
    val credit: Credit?,
    /** No order and no line stand behind it (a comp), or the order cost nothing: the web's `FreePayment`. */
    val isFree: Boolean,
    /** The booking's order receipt, host-relative as `Purchase.receipt.url` names it; null while pending. */
    val receiptUrl: String? = null,
    /** The cards that paid (`Purchase.cards`), the same card on several orders as one. */
    val cards: List<PaidCard> = emptyList(),
    /** What the orders were made of, for the Payment details sheet's bill ([BookingBill]). */
    val billOrders: List<BookingBill.Order> = emptyList(),
    /** The booked session, so an order that also bought other dates draws no bill here. */
    val sessionId: String? = null,
) {
    /** One order behind the booking. */
    data class Order(
        val total: Int,
        val balanceDue: Int,
        /** Each funding as (source, amount): `payment`, `giftCard`, `external`, `waived`, `released`. */
        val fundings: List<Pair<String, Int>>,
        val refunded: Int = 0,
        /** The cards that paid toward it (`Purchase.cards`), oldest first. */
        val cards: List<PaidCard> = emptyList(),
    )

    /** The pass or membership one of the booking's lines was settled with. */
    data class Credit(val kind: Kind, val name: String?, val artUrl: String? = null, val entitlementId: Id? = null) {
        enum class Kind { Pass, Membership }
    }

    /**
     * Whether the buyer handed over anything for the place, so cancelling it has something to
     * return. What is still owed isn't: a pay-later booking that has paid nothing has no refund to
     * rule out.
     */
    val paidSomething: Boolean get() = paid > 0 || credit != null

    /** "Paid $54.62", "Paid with 10-class pass", "Balance due · $40.00" or "Free"; null when nothing reads as a payment. */
    fun title(money: (Int) -> String): UiText? = when {
        paid > 0 -> UiText.Res(R.string.session_booking_paid, money(paid))
        credit != null -> credit.name?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { UiText.Res(R.string.session_booking_paid_with, it) }
            ?: UiText.Res(
                if (credit.kind == Credit.Kind.Membership) R.string.session_booking_paid_with_membership else R.string.session_booking_paid_with_pass,
            )
        balanceDue > 0 -> UiText.Res(R.string.session_booking_balance_due, money(balanceDue))
        isFree -> UiText.Res(R.string.session_booking_free)
        else -> null
    }

    /** Under the title, joined with " · ": what is still owed after a payment, and what came back. */
    fun subtitle(money: (Int) -> String): List<UiText> = buildList {
        if ((paid > 0 || credit != null) && balanceDue > 0) add(UiText.Res(R.string.session_booking_balance_due, money(balanceDue)))
        if (refunded > 0) add(UiText.Res(R.string.session_booking_refunded, money(refunded)))
    }

    /**
     * The payment card's lines, as the web's `bookedPaymentLinesFromBooking` draws them: the pass or
     * membership that paid, then the money — what was paid less what came back, with what is still
     * owed and what was refunded under it — or, with nothing paid, what is owed later.
     */
    fun chipLines(money: (Int) -> String): List<BookedPaymentChipLine> = buildList {
        val name = credit?.name?.trim().orEmpty()
        if (credit != null && name.isNotEmpty()) {
            add(
                BookedPaymentChipLine(
                    id = "credit",
                    method = if (credit.kind == Credit.Kind.Membership) BookedPaymentChipLine.Method.Membership else BookedPaymentChipLine.Method.Pass,
                    label = UiText.Raw(name),
                    // Its own card, as the wallet draws it: the artwork when it has one.
                    artUrl = credit.artUrl,
                    // Opens its purchase sheet, which lists every booking made with it.
                    target = credit.entitlementId?.let { BookedPaymentChipLine.Target.Entitlement(it) },
                ),
            )
        }
        val back = minOf(refunded, paid)
        if (paid > 0) {
            val detail = buildList {
                if (balanceDue > 0) add(UiText.Res(R.string.session_booking_still_due, money(balanceDue)))
                if (back > 0) add(UiText.Res(R.string.session_booking_refunded_amount, money(back)))
            }
            // Each card that paid as its own line, its brand the tile and "Visa •••• 4242" the title;
            // money that came some other way (a gift card, the desk) as a "Paid" line.
            val lines = cards.map { card -> card.chipLine(money(card.amount)) }.toMutableList()
            val byCard = minOf(cards.sumOf { it.amount }, paid)
            if (paid - byCard > 0) {
                lines += BookedPaymentChipLine(
                    id = "paid",
                    method = null,
                    label = UiText.Res(R.string.session_booking_paid_label),
                    amount = money(paid - byCard),
                )
            }
            // One way the money came: what the buyer is still out, a refund taken off what they paid.
            if (lines.size == 1) lines[0] = lines[0].copy(amount = money(paid - back))
            // What is still owed and what came back, under the last line.
            lines[lines.lastIndex] = lines.last().copy(detail = detail)
            addAll(lines)
        } else if (balanceDue > 0) {
            add(
                BookedPaymentChipLine(
                    id = "later",
                    method = BookedPaymentChipLine.Method.Later,
                    label = UiText.Res(R.string.session_booking_pay_later),
                    amount = money(balanceDue),
                ),
            )
        }
    }

    companion object {
        /**
         * [paid] and [refunded], when given, are the booking's own (`Booking.paidAmount`,
         * `refundedAmount`) and win over the orders' totals: on a basket of three $35 classes with
         * one refunded, the orders' read "$70.00" with another class's "$35.00 refunded".
         */
        fun of(
            orders: List<Order>,
            credit: Credit?,
            hasItems: Boolean,
            receiptUrl: String? = null,
            billOrders: List<BookingBill.Order> = emptyList(),
            sessionId: String? = null,
            paid: Int? = null,
            refunded: Int? = null,
        ): BookingPayment {
            val money = orders.flatMap { it.fundings }.filter { (source, _) -> source != "waived" && source != "released" }
            return BookingPayment(
                paid = paid ?: money.sumOf { it.second },
                balanceDue = orders.sumOf { it.balanceDue.coerceAtLeast(0) },
                refunded = refunded ?: orders.sumOf { it.refunded },
                credit = credit,
                isFree = credit == null && (
                    (orders.isEmpty() && !hasItems) ||
                        (orders.isNotEmpty() && orders.all { it.total == 0 && it.balanceDue <= 0 && it.fundings.isEmpty() })
                    ),
                receiptUrl = receiptUrl,
                billOrders = billOrders,
                sessionId = sessionId,
                cards = orders.flatMap { it.cards }.fold(mutableListOf<PaidCard>()) { merged, card ->
                    val same = merged.indexOfFirst { it.brand == card.brand && it.last4 == card.last4 && it.wallet == card.wallet }
                    if (same < 0) merged += card.copy(amount = card.amount.coerceAtLeast(0))
                    else merged[same] = merged[same].copy(amount = merged[same].amount + card.amount.coerceAtLeast(0))
                    merged
                },
            )
        }
    }
}

/**
 * A card that paid toward an order (`Purchase.cards`): its Stripe brand, last four, the wallet it
 * was paid from (`applePay`, `googlePay`, `samsungPay`, `link`, `other`; null when typed in or on
 * file) and what it paid, in subunits.
 */
data class PaidCard(val brand: String, val last4: String, val wallet: String? = null, val amount: Int) {
    /** This card as a line of the payment card, paying [amount]. */
    fun chipLine(amount: String?) = BookedPaymentChipLine(
        id = "card:$brand:$last4:${wallet.orEmpty()}",
        method = BookedPaymentChipLine.Method.Card,
        label = cardChipLabel(brand, last4, wallet),
        amount = amount,
        cardBrand = brand,
        cardWallet = wallet,
        spokenLabel = cardChipSpokenLabel(brand, last4, wallet),
        // A card opens the order's receipt.
        target = BookedPaymentChipLine.Target.Receipt,
    )
}

/**
 * The card a line was paid with, as its title. Where the tile already draws the method's own mark —
 * Google Pay's, Apple Pay's, or a known brand's — the title is the last four alone, "•••• 4242",
 * rather than the mark again in words. Otherwise the method is named: a wallet with no mark of its
 * own, "Link •••• 4242" (the tile is the card's brand); a brand with no art, "Interac •••• 4242";
 * an unknown one, "Card •••• 4242". iPhone's `BookedPaymentChipLine.cardLabel` and the web's
 * `bookedCardLabel`.
 */
/** Wallets with no mark of their own, named in words beside the card's tile. */
private val TEXT_WALLETS = setOf("samsungPay", "link")

fun cardChipLabel(brand: String?, last4: String, wallet: String? = null): UiText {
    val name = when (wallet) {
        "applePay" -> "Apple Pay"
        "googlePay" -> "Google Pay"
        "samsungPay" -> "Samsung Pay"
        "link" -> "Link"
        else -> brand?.takeIf { it.isNotBlank() && it != "unknown" }?.let(::cardBrandLabel)
    } ?: return UiText.Res(R.string.session_booking_card_ending, last4)
    val tileNamesIt = walletHasMark(wallet) || (wallet !in TEXT_WALLETS && cardBrandArt(brand) != null)
    return UiText.Raw(if (tileNamesIt) "•••• $last4" else "$name •••• $last4")
}

/**
 * The same card as TalkBack should say it: "Visa ending in 4242", or with its wallet, "Google Pay,
 * Visa ending in 4242" — the brand the tile shows, which the bullets of "•••• 4242" don't say.
 */
fun cardChipSpokenLabel(brand: String?, last4: String, wallet: String? = null): UiText? {
    val brandName = brand?.takeIf { it.isNotBlank() && it != "unknown" }?.let(::cardBrandLabel) ?: return null
    val walletName = when (wallet) {
        "applePay" -> "Apple Pay"
        "googlePay" -> "Google Pay"
        "samsungPay" -> "Samsung Pay"
        "link" -> "Link"
        else -> null
    }
    return UiText.Res(R.string.checkout_test_card_spoken_card, walletName?.let { "$it, $brandName" } ?: brandName, last4)
}

/**
 * One line of the booked step's payment card: a method that paid, with its tile, what it has left
 * or what is owed, and the amount. The web's `BookedPaymentLine`; [detail] is joined with " · ".
 */
data class BookedPaymentChipLine(
    val id: String,
    val method: Method?,
    val label: UiText,
    val detail: List<UiText> = emptyList(),
    val amount: String? = null,
    /** A card line's Stripe brand, for its tile. */
    val cardBrand: String? = null,
    /** The wallet a card line was paid from: Apple Pay's or Google Pay's mark is its tile. */
    val cardWallet: String? = null,
    /** A pass or membership line's own artwork, for its mini card. */
    val artUrl: String? = null,
    /** What TalkBack says in place of [label] where it reads badly aloud: "Visa ending in 4242". */
    val spokenLabel: UiText? = null,
    /** What tapping the line opens; null where it has nothing of its own. */
    val target: Target? = null,
) {
    enum class Method { Pass, Membership, Card, Later }

    /** The pass or membership that paid (its purchase sheet), or the order's receipt for a card. */
    sealed interface Target {
        data class Entitlement(val id: Id) : Target
        data object Receipt : Target
    }
}
