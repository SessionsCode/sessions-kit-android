package website.sessions.core.model

/**
 * What a booking's orders were made of, line for line as their receipt prints it — the web's
 * `buildBookingBill`: each line at its price before its fee, a subtotal, each per-ticket fee by its
 * name ("Booking fee"), what came off, the tax by jurisdiction with its rate ("GST (5%)", "QST
 * (9.975%)"), and the tip and donation, to the total.
 *
 * The booked session's Payment details sheet draws it above what paid, so the payments read as
 * what settled that total. The same rules as the iOS `BookingBill`.
 */
data class BookingBill(
    val items: List<SeatAdditionBill.Row>,
    val subtotal: SeatAdditionBill.Row,
    val adjustments: List<SeatAdditionBill.Row>,
    val total: SeatAdditionBill.Row,
) {
    /** Whether the subtotal row is drawn: only when something comes on or off it. */
    val showsSubtotal: Boolean get() = adjustments.isNotEmpty()

    /** One order behind the booking, as much of it as the bill needs. */
    data class Order(
        val total: Int,
        val discountTotal: Int = 0,
        val taxTotal: Int = 0,
        val tipTotal: Int = 0,
        val donationTotal: Int = 0,
        val taxBreakdown: List<SeatAdditionBill.TaxLine> = emptyList(),
        val items: List<Item>,
    ) {
        data class Item(
            val id: String,
            val name: String,
            val quantity: Int,
            /** One unit, its fee included. */
            val unitAmount: Int,
            /** The per-ticket fee in [unitAmount]. */
            val feeAmount: Int = 0,
            val feeName: String? = null,
            /** Credits a pass or membership settled the line with. */
            val entitlementCreditAmount: Int = 0,
            /** More than one for a rate sold in sets ("Table of 4"). */
            val quantityStep: Int = 1,
            /** The session the line is for; null for one that isn't. */
            val sessionId: String? = null,
        )
    }

    /** The bill's words, resolved by the sheet. */
    data class Labels(
        val subtotal: String,
        val total: String,
        val discount: String,
        /** A per-ticket fee the line names none for. */
        val fee: String,
        /** The one line for an order taxed with no split recorded. */
        val tax: String,
        /** What a split leaves over beside its named lines. */
        val otherTax: String,
        val tip: String,
        val donation: String,
        /** "2 × $45.00". */
        val quantity: (quantity: Int, amount: String) -> String,
        /** "4 tickets", under a rate sold in sets, whose name has a number. */
        val ticketCount: (count: Int) -> String,
        /** "GST (5%)". */
        val taxWithRate: (name: String, rate: String) -> String,
    )

    companion object {
        /**
         * The bill, or null when there is none worth drawing: no order, nothing on it, a line a pass
         * or membership settled (that booking is paid in credits, and a price list over it would read
         * as money the buyer never paid), or an order that also bought other dates (its receipt
         * carries the whole order), as on the web.
         */
        fun of(
            orders: List<Order>,
            sessionId: String?,
            labels: Labels,
            money: (Int) -> String,
            rate: (Int) -> String?,
        ): BookingBill? {
            val lines = orders.flatMap { it.items }
            if (lines.isEmpty() || lines.any { it.entitlementCreditAmount > 0 }) return null
            if (sessionId != null && lines.any { it.sessionId != null && it.sessionId != sessionId }) return null

            val items = lines.map { line ->
                val unit = line.unitAmount - line.feeAmount
                SeatAdditionBill.Row(
                    key = "line:${line.id}",
                    label = line.name,
                    cents = unit * line.quantity,
                    detail = when {
                        line.quantity <= 1 -> null
                        line.quantityStep > 1 -> labels.ticketCount(line.quantity)
                        else -> labels.quantity(line.quantity, money(unit))
                    },
                )
            }
            val adjustments = mutableListOf<SeatAdditionBill.Row>()

            // One row per fee the tickets were sold under, as the receipt adds them.
            data class Fee(val name: String, val unit: Int, var count: Int)
            val fees = mutableListOf<Fee>()
            for (line in lines) {
                if (line.feeAmount <= 0) continue
                val name = line.feeName?.trim()?.takeIf { it.isNotEmpty() } ?: labels.fee
                val fee = fees.firstOrNull { it.name == name && it.unit == line.feeAmount }
                if (fee != null) fee.count += line.quantity else fees += Fee(name, line.feeAmount, line.quantity)
            }
            fees.forEach { fee ->
                adjustments += SeatAdditionBill.Row(
                    key = "fee:${fee.name}:${fee.unit}",
                    label = fee.name,
                    cents = fee.unit * fee.count,
                    detail = if (fee.count > 1) labels.quantity(fee.count, money(fee.unit)) else null,
                )
            }

            val discount = orders.sumOf { it.discountTotal }
            if (discount > 0) adjustments += SeatAdditionBill.Row("discount", labels.discount, -discount)

            // The tax by jurisdiction and rate, across every order; whatever the named lines leave of
            // the orders' tax is said once more, so the rows add up.
            data class Tax(val jurisdiction: String, val rate: Int, var amount: Int)
            val taxes = mutableListOf<Tax>()
            for (line in orders.flatMap { it.taxBreakdown }) {
                if (line.amount <= 0) continue
                val tax = taxes.firstOrNull { it.jurisdiction == line.jurisdiction && it.rate == line.ratePartsPerMillion }
                if (tax != null) tax.amount += line.amount else taxes += Tax(line.jurisdiction, line.ratePartsPerMillion, line.amount)
            }
            taxes.forEach { tax ->
                adjustments += SeatAdditionBill.Row(
                    key = "tax:${tax.jurisdiction}:${tax.rate}",
                    label = rate(tax.rate)?.let { labels.taxWithRate(tax.jurisdiction, it) } ?: tax.jurisdiction,
                    cents = tax.amount,
                )
            }
            val unattributed = orders.sumOf { it.taxTotal } - taxes.sumOf { it.amount }
            if (unattributed > 0) {
                adjustments += SeatAdditionBill.Row("tax:other", if (taxes.isEmpty()) labels.tax else labels.otherTax, unattributed)
            }
            val tip = orders.sumOf { it.tipTotal }
            if (tip > 0) adjustments += SeatAdditionBill.Row("tip", labels.tip, tip)
            val donation = orders.sumOf { it.donationTotal }
            if (donation > 0) adjustments += SeatAdditionBill.Row("donation", labels.donation, donation)

            return BookingBill(
                items = items,
                subtotal = SeatAdditionBill.Row("subtotal", labels.subtotal, items.sumOf { it.cents }),
                adjustments = adjustments,
                total = SeatAdditionBill.Row("total", labels.total, orders.sumOf { it.total }),
            )
        }
    }
}
