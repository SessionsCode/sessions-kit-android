package website.sessions.buyer.data

import website.sessions.buyer.R
import website.sessions.core.util.UiText

/**
 * What a booked buyer paid, for the session page's money row in place of the list price: the
 * web booking page's "Paid $54.62" (its `paid` timeline line), with what is still owed and what a
 * pass or membership covered. Read off the booking's orders, `purchase` and every
 * `laterPurchases`, the way the web's ledger reads them. The same rules as the iOS
 * `BookingPayment`.
 */
data class BookingPayment(
    /** Money paid, every order together. A write-off and a cancellation's release are not money. */
    val paid: Int,
    /** What every order still owes. */
    val balanceDue: Int,
    /** What has come back already (a party that gave up some places). */
    val refunded: Int,
    val credit: Credit?,
    /** No order and no line stand behind it (a comp), or the order cost nothing: the web's `FreePayment`. */
    val isFree: Boolean,
    /** The booking's order receipt, host-relative as `Purchase.receipt.url` names it; null while pending. */
    val receiptUrl: String? = null,
) {
    /** One order behind the booking. */
    data class Order(
        val total: Int,
        val balanceDue: Int,
        /** Each funding as (source, amount): `payment`, `giftCard`, `external`, `waived`, `released`. */
        val fundings: List<Pair<String, Int>>,
        val refunded: Int = 0,
    )

    /** The pass or membership one of the booking's lines was settled with. */
    data class Credit(val kind: Kind, val name: String?) {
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

    companion object {
        fun of(orders: List<Order>, credit: Credit?, hasItems: Boolean, receiptUrl: String? = null): BookingPayment {
            val money = orders.flatMap { it.fundings }.filter { (source, _) -> source != "waived" && source != "released" }
            return BookingPayment(
                paid = money.sumOf { it.second },
                balanceDue = orders.sumOf { it.balanceDue.coerceAtLeast(0) },
                refunded = orders.sumOf { it.refunded },
                credit = credit,
                isFree = credit == null && (
                    (orders.isEmpty() && !hasItems) ||
                        (orders.isNotEmpty() && orders.all { it.total == 0 && it.balanceDue <= 0 && it.fundings.isEmpty() })
                    ),
                receiptUrl = receiptUrl,
            )
        }
    }
}
