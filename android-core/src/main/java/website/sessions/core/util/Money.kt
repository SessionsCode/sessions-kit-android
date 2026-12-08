package website.sessions.core.util

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * The one way the Android apps turn a subunit amount (cents) into a price
 * label, matching the web's `formatFromSubunits`: the currency's narrow symbol
 * and, by default, two decimal places — the Kotlin twin of SessionsModels' `Money.format(_:currencyCode:precision:)`
 * on iPhone. There is no default currency: every caller passes the business's
 * (or the purchase's) own, so a missing one is a compile error rather than a
 * silent "CA$".
 */
object Money {
    enum class Precision {
        /** `$25` for a whole amount, `$25.50` otherwise. Opt-in; the Business apps show full cents like the web. */
        Trimmed,
        /** Always two places: `$25.00` — the web's `formatFromSubunits`, and every buyer-facing price. */
        Cents,
        /** Rounded to whole units, `$12` for 1234 — chart bars and axes. */
        WholeUnits,
    }

    /**
     * Formats [subunits] in [currencyCode] (any case) for the device locale.
     * Android's labels have always shown cents, so [Precision.Cents] stays the
     * default here.
     */
    fun format(
        subunits: Int,
        currencyCode: String,
        precision: Precision = Precision.Cents,
        locale: Locale = Locale.getDefault(),
    ): String {
        val formatter = NumberFormat.getCurrencyInstance(locale).apply {
            runCatching {
                val code = Currency.getInstance(currencyCode.uppercase())
                currency = code
                // The narrow symbol, as the web formats money: "$220.00" for a
                // CAD business on an en-US device, not "CA$220.00". Android's
                // own narrow names arrive only in API 30, so drop the region
                // letters from the locale's symbol ("CA$", "US$" → "$"); a
                // symbol that is all letters ("CHF") is kept.
                if (this is DecimalFormat) {
                    val symbol = code.getSymbol(locale)
                    val narrow = symbol.filterNot { it.isLetter() }.ifEmpty { symbol }
                    decimalFormatSymbols = decimalFormatSymbols.apply { currencySymbol = narrow }
                }
            }
            when (precision) {
                Precision.Cents -> Unit
                Precision.Trimmed -> {
                    val whole = subunits % 100 == 0
                    minimumFractionDigits = if (whole) 0 else 2
                    maximumFractionDigits = if (whole) 0 else 2
                }
                Precision.WholeUnits -> {
                    minimumFractionDigits = 0
                    maximumFractionDigits = 0
                }
            }
        }
        return formatter.format(BigDecimal(subunits).movePointLeft(2))
    }

    /** [format], or [freeLabel] for a zero amount. */
    fun formatOrFree(
        subunits: Int,
        freeLabel: String,
        currencyCode: String,
        precision: Precision = Precision.Cents,
    ): String = if (subunits == 0) freeLabel else format(subunits, currencyCode, precision)

    /**
     * An amount a buyer typed ("25", "5.50", "5,50", "1,000", "1 000,50 $") as subunits, or null.
     * The last `.` or `,` is the decimal mark when one or two digits follow it and nothing else
     * does; every other `.`, `,` and space is grouping — so "5,50" is five-fifty, as a French
     * buyer means it. The web (`@sessions-internal/core/money-input`) and iOS read it the same way.
     */
    fun parseTyped(text: String): Int? {
        val cleaned = text.filter { it.isDigit() || it == '.' || it == ',' }
        if (cleaned.none { it.isDigit() }) return null
        val decimal = Regex("[.,](\\d{1,2})$").find(cleaned)
        val whole = (if (decimal == null) cleaned else cleaned.substring(0, decimal.range.first)).filter { it.isDigit() }
        val fraction = decimal?.groupValues?.get(1)?.padEnd(2, '0') ?: "00"
        val cents = (whole.ifEmpty { "0" }.toLongOrNull() ?: return null) * 100 + fraction.toLong()
        return if (cents > Int.MAX_VALUE) null else cents.toInt()
    }
}
