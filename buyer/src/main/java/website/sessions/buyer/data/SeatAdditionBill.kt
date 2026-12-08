package website.sessions.buyer.data

import website.sessions.core.model.SeatAdditionBill

/**
 * The buyer's Update booking sheet reads its quote through
 * `PublicSeatAdditionPreview`; the bill itself is shared with the Business app
 * in android-core.
 */
fun SeatAdditionBill.Companion.of(
    quote: SeatAdditionQuote,
    labels: SeatAdditionBill.Labels,
    money: (Int) -> String,
    rate: (Int) -> String?,
): SeatAdditionBill? = SeatAdditionBill.of(
    lines = quote.lines.map {
        SeatAdditionBill.Line(it.name, it.quantity, it.amount, it.unitAmount, it.feeAmount, it.feeName)
    },
    tax = quote.tax,
    amount = quote.amount,
    taxBreakdown = quote.taxBreakdown.map {
        SeatAdditionBill.TaxLine(it.jurisdiction, it.amount, it.ratePartsPerMillion)
    },
    labels = labels,
    money = money,
    rate = rate,
)
