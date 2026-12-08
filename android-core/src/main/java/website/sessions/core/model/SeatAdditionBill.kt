package website.sessions.core.model

import java.text.NumberFormat
import java.util.Locale

/**
 * What new places cost, row for row as the booking's bill draws an order —
 * the web's `additionBill` over `buildBookingBill`: each ticket type at its
 * price before its fee, a subtotal, the per-ticket fee by its name ("Booking
 * fee"), what a discount took off, then each tax by jurisdiction with its rate
 * ("GST (5%)", "QST (9.975%)"), to what is due now.
 *
 * Shared by the buyer's Update booking sheet (android-buyer) and the Business
 * app's, which each read `seatAdditionPreview` in their own document and hand
 * its lines here.
 */
data class SeatAdditionBill(
    val items: List<Row>,
    val subtotal: Row,
    val adjustments: List<Row>,
    val due: Row,
) {
    data class Row(
        val key: String,
        val label: String,
        /** Signed cents: a discount is negative. */
        val cents: Int,
        /** "2 × $34.00" under a row that counts more than one. */
        val detail: String? = null,
    )

    /** One line of the quote: a ticket type, or the session's one place. */
    data class Line(
        val name: String,
        val quantity: Int,
        /** After any automatic price and before tax. */
        val amount: Int,
        /** One place before a discount and tax, its fee included; null when the host didn't select it. */
        val unitAmount: Int?,
        /** The per-ticket fee in [unitAmount] ("Booking fee"). */
        val feeAmount: Int = 0,
        val feeName: String? = null,
    )

    /** One jurisdiction's part of the tax, with its rate: GST at 50,000 ppm. */
    data class TaxLine(val jurisdiction: String, val amount: Int, val ratePartsPerMillion: Int)

    /** The bill's words, resolved by the sheet. */
    data class Labels(
        val subtotal: String,
        /** The closing row: "Due now" for a buyer, "Added to the balance · 2 places" on staff's ledger. */
        val dueNow: String,
        val discount: String,
        /** A per-ticket fee the price names none for. */
        val fee: String,
        /** The one row for a tax with no split. */
        val tax: String,
        /** What a split leaves over beside its named rows. */
        val otherTax: String,
        /** "2 × $34.00". */
        val quantity: (quantity: Int, amount: String) -> String,
        /** "GST (5%)". */
        val taxWithRate: (name: String, rate: String) -> String,
    )

    companion object {
        /**
         * The bill, or null when the quote can't be drawn this way — a line
         * without its price, or lines and tax that don't add up to the amount
         * (places a pass settles part of) — and the sheet keeps a row per type.
         */
        fun of(
            lines: List<Line>,
            tax: Int,
            amount: Int,
            taxBreakdown: List<TaxLine>,
            labels: Labels,
            money: (Int) -> String,
            rate: (Int) -> String?,
        ): SeatAdditionBill? {
            if (lines.isEmpty() || lines.any { it.unitAmount == null }) return null
            if (lines.sumOf { it.amount } + tax != amount) return null

            val items = lines.mapIndexed { index, line ->
                val unit = line.unitAmount!! - line.feeAmount
                Row(
                    key = "line:$index",
                    label = line.name,
                    cents = unit * line.quantity,
                    detail = if (line.quantity > 1) labels.quantity(line.quantity, money(unit)) else null,
                )
            }
            val adjustments = mutableListOf<Row>()

            // One row per fee the tickets were sold under, by name and amount.
            data class Fee(val name: String, val unit: Int, var count: Int)
            val fees = mutableListOf<Fee>()
            for (line in lines) {
                if (line.feeAmount <= 0) continue
                val name = line.feeName?.trim()?.takeIf { it.isNotEmpty() } ?: labels.fee
                val fee = fees.firstOrNull { it.name == name && it.unit == line.feeAmount }
                if (fee != null) fee.count += line.quantity else fees += Fee(name, line.feeAmount, line.quantity)
            }
            fees.forEach { fee ->
                adjustments += Row(
                    key = "fee:${fee.name}:${fee.unit}",
                    label = fee.name,
                    cents = fee.unit * fee.count,
                    detail = if (fee.count > 1) labels.quantity(fee.count, money(fee.unit)) else null,
                )
            }

            val discount = lines.sumOf { maxOf(0, it.unitAmount!! * it.quantity - it.amount) }
            if (discount > 0) adjustments += Row("discount", labels.discount, -discount)

            // Each tax by jurisdiction and rate; what the split leaves of `tax`
            // is said once more, so the rows add up.
            data class Tax(val jurisdiction: String, val rate: Int, var amount: Int)
            val taxes = mutableListOf<Tax>()
            for (line in taxBreakdown) {
                if (line.amount <= 0) continue
                val tax = taxes.firstOrNull { it.jurisdiction == line.jurisdiction && it.rate == line.ratePartsPerMillion }
                if (tax != null) tax.amount += line.amount else taxes += Tax(line.jurisdiction, line.ratePartsPerMillion, line.amount)
            }
            taxes.forEach { tax ->
                adjustments += Row(
                    key = "tax:${tax.jurisdiction}:${tax.rate}",
                    label = rate(tax.rate)?.let { labels.taxWithRate(tax.jurisdiction, it) } ?: tax.jurisdiction,
                    cents = tax.amount,
                )
            }
            val unattributed = tax - taxes.sumOf { it.amount }
            if (unattributed > 0) {
                adjustments += Row("tax:other", if (taxes.isEmpty()) labels.tax else labels.otherTax, unattributed)
            }

            return SeatAdditionBill(
                items = items,
                subtotal = Row("subtotal", labels.subtotal, items.sumOf { it.cents }),
                adjustments = adjustments,
                due = Row("due", labels.dueNow, amount),
            )
        }

        /**
         * A rate in parts per million as a percentage in [locale] — 99,750 →
         * "9.975%" — or null for no rate. The web's `formatTaxRate`.
         */
        fun formatRate(ratePartsPerMillion: Int, locale: Locale = Locale.getDefault()): String? {
            if (ratePartsPerMillion <= 0) return null
            val format = NumberFormat.getPercentInstance(locale).apply {
                minimumFractionDigits = 0
                maximumFractionDigits = 3
            }
            return format.format(ratePartsPerMillion / 1_000_000.0)
        }
    }
}
