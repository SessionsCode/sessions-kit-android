package website.sessions.buyer.data

import android.text.format.DateFormat
import website.sessions.core.util.Money
import website.sessions.core.util.localePattern
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One label/value line of a product's terms on the product sheet, with an optional smaller line under the value. */
data class TermRow(val label: String, val value: String, val detail: String? = null)

/**
 * The copy [productTermsRows] writes, so the rules stay plain Kotlin (and
 * unit-testable) while the sheet passes its localized strings — see
 * `ui/products/ProductTermsStrings.kt`. [English] is the test default.
 */
interface ProductTermsStrings {
    val challenge: String
    /** "Included. Attend 5 sessions by Oct 31 to complete it." */
    fun challengeDetail(sessions: Int, endsOn: String): String
    val expiry: String
    val saleEnds: String
    val goodFor: String
    val guests: String
    val guestsValue: String
    fun afterPurchase(duration: String): String
    fun afterFirstSession(duration: String): String
    fun duration(value: Int, unit: String?): String
    fun amountOff(amount: String): String
    fun percentOff(percent: Int): String
    fun joinAnd(items: List<String>): String

    object English : ProductTermsStrings {
        override val challenge = "Challenge"
        override fun challengeDetail(sessions: Int, endsOn: String): String {
            val count = if (sessions == 1) "1 session" else "$sessions sessions"
            return "Included. Attend $count by $endsOn to complete it."
        }
        override val expiry = "Expiry"
        override val saleEnds = "Sign-up closes"
        override val goodFor = "Good for"
        override val guests = "Guests"
        override val guestsValue = "Credits can book a guest too"
        override fun afterPurchase(duration: String) = "$duration after purchase"
        override fun afterFirstSession(duration: String) = "$duration after your first class"
        override fun duration(value: Int, unit: String?): String {
            val noun = when (unit) {
                "months" -> "month"
                "weeks" -> "week"
                else -> "day"
            }
            return if (value == 1) "1 $noun" else "$value ${noun}s"
        }
        override fun amountOff(amount: String) = "$amount off"
        override fun percentOff(percent: Int) = "$percent% off"
        override fun joinAnd(items: List<String>): String = when (items.size) {
            1 -> items[0]
            2 -> "${items[0]} and ${items[1]}"
            else -> items.dropLast(1).joinToString(", ") + ", and " + items.last()
        }
    }
}

/**
 * The terms a buyer weighs before paying: the challenge it comes with, expiry, when sign-up closes, which
 * activities the credits cover, guest use, and a row per member price. Mirrors
 * the iOS `ProductTerms` and the web sheet's `productTermsRows`.
 */
fun productTermsRows(
    product: Product,
    zone: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
    strings: ProductTermsStrings = ProductTermsStrings.English,
    /** The business's currency, for member prices. */
    currencyCode: String = "CAD",
    locale: Locale = Locale.getDefault(),
    /** `DateFormat.getBestDateTimePattern`; the JVM tests hand in the patterns Android gives. */
    bestPattern: (Locale, String) -> String = DateFormat::getBestDateTimePattern,
): List<TermRow> {
    fun termDate(instant: Instant, zone: ZoneId, now: Instant, bestPattern: (Locale, String) -> String) =
        termDate(instant, zone, now, locale, bestPattern)
    val rows = mutableListOf<TermRow>()

    // The challenges it comes with lead: buying it signs the buyer up.
    for (challenge in product.challenges) {
        rows += TermRow(
            strings.challenge,
            challenge.name,
            strings.challengeDetail(challenge.sessionCount, termDate(challenge.endsAt, zone, now, bestPattern)),
        )
    }

    val expiresAt = product.expiresAt
    val afterValue = product.expiresAfterValue
    if (expiresAt != null) {
        rows += TermRow(strings.expiry, termDate(expiresAt, zone, now, bestPattern))
    } else if (product.kind == ProductKind.Pass && afterValue != null) {
        val duration = strings.duration(afterValue, product.expiresAfterUnit)
        rows += TermRow(
            strings.expiry,
            if (product.expiryCountsFromFirstSession) strings.afterFirstSession(duration) else strings.afterPurchase(duration),
        )
    }

    product.saleEndsAt?.takeIf { it.isAfter(now) }?.let {
        rows += TermRow(strings.saleEnds, termDate(it, zone, now, bestPattern))
    }

    product.coveredActivities?.takeIf { it.isNotEmpty() }?.let {
        rows += TermRow(strings.goodFor, strings.joinAnd(it))
    }

    // A pass's credits pay for any seat the holder books, a friend's included;
    // a membership's guest allowance is its own counter.
    if (product.kind == ProductKind.Pass && (product.sessionCount ?: 0) > 1) {
        rows += TermRow(strings.guests, strings.guestsValue)
    }

    // A row per tier so none wraps in half; fixed prices dearest first, so the
    // tiers read up the membership ladder.
    val fixed = product.memberPrices.filter { it.mode == MemberPriceMode.Fixed }.sortedByDescending { it.amount }
    val adjustments = product.memberPrices.filter { it.mode != MemberPriceMode.Fixed }
    for (price in fixed + adjustments) {
        val value = when (price.mode) {
            MemberPriceMode.Fixed -> Money.format(price.amount, currencyCode)
            MemberPriceMode.AmountOff -> strings.amountOff(Money.format(price.amount, currencyCode))
            MemberPriceMode.PercentOff -> strings.percentOff(price.amount)
        }
        rows += TermRow(price.name, value)
    }

    return rows
}

/** "October 31" ("31 octobre"), with the year only when it isn't this one, in the locale's order. */
internal fun termDate(
    instant: Instant,
    zone: ZoneId,
    now: Instant,
    locale: Locale = Locale.getDefault(),
    bestPattern: (Locale, String) -> String = DateFormat::getBestDateTimePattern,
): String {
    val date = instant.atZone(zone)
    val skeleton = if (date.year == now.atZone(zone).year) "MMMMd" else "yMMMMd"
    return DateTimeFormatter.ofPattern(localePattern(locale, skeleton, bestPattern), locale).format(date)
}
