package website.sessions.buyer.data

import website.sessions.core.util.Money
import website.sessions.core.vocabulary.Vocabulary
import website.sessions.core.vocabulary.VocabularyTerm
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The price board's words, kept free of Android so `ShopBoardCopyTest` pins
 * every rule: which string a line takes, what joins what, and what an
 * accessibility label says. [ShopBoardCopy] is only the strings themselves
 * (the app's resources in `ui/products/ShopBoard.kt`); the decisions are here.
 */
interface ShopBoardCopy {
    /** "5 classes". */
    fun sessionCount(count: Int): String

    /** "Unlimited classes". */
    val unlimitedSessions: String

    /** "8 classes per month"; [period] is already worded ("month"). */
    fun sessionsPerPeriod(count: Int, period: String): String

    /** "4 credits per cycle", for a cycle longer than one interval. */
    fun creditsPerCycle(count: Int): String

    /** "$33.80/class". */
    fun perSessionPrice(price: String): String

    /** The bare period word for one interval: "week" / "month" / "year". */
    fun periodOne(unit: BillingIntervalUnit): String

    /** "6 months" / "2 weeks" / "2 years". */
    fun periodMany(unit: BillingIntervalUnit, count: Int): String

    /** "/month" after a price. */
    fun cadence(period: String): String

    /** "per month", the spoken cadence. */
    fun perPeriod(period: String): String

    /** "Billed monthly". */
    fun billedOnce(unit: BillingIntervalUnit): String

    /** "Billed every 2 weeks". */
    fun billedEvery(unit: BillingIntervalUnit, count: Int): String

    /** "Month to month". */
    fun noMinimum(unit: BillingIntervalUnit): String

    /** "Minimum 4 months". */
    fun minimumTerm(term: String): String

    /** "3 weeks" / "3 months" / "2 years"; a null [unit] is days ("3 days"). */
    fun duration(value: Int, unit: BillingIntervalUnit?): String

    /** "Use within 3 months". */
    fun validFor(duration: String): String

    /** "Use by Mar 1". */
    fun validUntil(date: String): String

    /** "Mar 1" or, with [withYear], "Mar 1, 2027" — already in the business's zone. */
    fun date(at: Instant, zone: ZoneId, withYear: Boolean): String

    /** "was $120", spoken after a sale price. */
    fun was(price: String): String

    /** The table's row label for no cap: "Unlimited". */
    val unlimited: String
    val buy: String
    val soldOut: String

    /** "For first-time visitors": an intro offer the viewer has outgrown, leading its meta line. */
    val firstTimeOnly: String

    /** A price of nothing: "Free". */
    val free: String

    /** A vocabulary term as a heading word: "Class" / "Classes". */
    fun termName(term: VocabularyTerm, plural: Boolean): String

    /** The same term mid-sentence: "classes". */
    fun termInSentence(term: VocabularyTerm, plural: Boolean): String

    /** "Class passes" from the singular and the in-sentence plural (Spanish and French name it by the plural). */
    fun passes(noun: String, nouns: String): String
}

/** "Class passes" — the pay-once section, named by the business's session noun. */
fun shopPassesHeading(vocabulary: Vocabulary, copy: ShopBoardCopy): String {
    val term = vocabulary.session.term
    return copy.passes(copy.termName(term, plural = false), copy.termInSentence(term, plural = true))
}

/**
 * A price on a product surface (the board, the product sheet): "$30" for a
 * whole amount, "$33.80" otherwise, and [free] for nothing — the web's
 * `shopPrice` and Swift's `ShopWording.money`. Checkout totals keep their cents.
 */
fun shopPrice(cents: Int, currency: String, free: String, locale: Locale = Locale.getDefault()): String =
    if (cents == 0) free else Money.format(cents, currency, Money.Precision.Trimmed, locale)

/**
 * Whether a board price says "+ tax": the business adds tax at checkout and
 * the product costs something. Never a gift card, which is taxed when it's
 * spent — the product sheet's `productShowsTaxNote`.
 */
fun shopShowsTaxNote(item: ShopItem, taxAddedAtCheckout: Boolean): Boolean =
    taxAddedAtCheckout && (item.effectivePriceCents ?: item.priceCents) > 0 && item.kind != HomeProductKind.GiftCard

/** Weeks and years as themselves; anything else (months, an unknown unit) words as months. */
fun shopWordingUnit(unit: BillingIntervalUnit): BillingIntervalUnit =
    if (unit == BillingIntervalUnit.Weeks || unit == BillingIntervalUnit.Years) unit else BillingIntervalUnit.Months

/** "month" / "6 months" — a billing cycle's period. */
fun shopPeriod(cycle: BillingCycleConfig, copy: ShopBoardCopy): String {
    val unit = shopWordingUnit(cycle.interval)
    return if (cycle.count <= 1) copy.periodOne(unit) else copy.periodMany(unit, cycle.count)
}

/** "/month" for a membership; null for anything else. */
fun shopCadence(item: ShopItem, copy: ShopBoardCopy): String? =
    item.billingCycle?.takeIf { item.kind == HomeProductKind.Membership }?.let { copy.cadence(shopPeriod(it, copy)) }

/** "Billed monthly" / "Billed every 2 weeks" under the memberships heading. */
fun shopBilledNote(cycle: BillingCycleConfig, copy: ShopBoardCopy): String {
    val unit = shopWordingUnit(cycle.interval)
    return if (cycle.count <= 1) copy.billedOnce(unit) else copy.billedEvery(unit, cycle.count)
}

/** A table column: "Month to month" for no commitment, else the term in the cycle's unit ("6 months"). */
fun shopTermLabel(term: Int, cycle: BillingCycleConfig, copy: ShopBoardCopy): String =
    if (term <= 1) copy.noMinimum(shopWordingUnit(cycle.interval)) else shopPeriod(BillingCycleConfig(cycle.interval, term * cycle.count), copy)

/**
 * A membership's minimum commitment in its cycle's unit ("4 months"), or null
 * when it has none — what the default agreement names in place of "cancel
 * anytime". The web's `shopCommitmentTerm`.
 */
fun shopCommitmentTerm(minimumBillingIntervals: Int?, cycle: BillingCycleConfig?, copy: ShopBoardCopy): String? {
    val minimum = minimumBillingIntervals ?: return null
    if (minimum <= 1 || cycle == null) return null
    return shopTermLabel(minimum, cycle, copy)
}

/** A table row: "4 classes" / "Unlimited". */
fun shopTableRowLabel(sessionCount: Int?, copy: ShopBoardCopy): String =
    sessionCount?.let(copy::sessionCount) ?: copy.unlimited

/** "8 classes per month" / "Unlimited classes" / "4 credits per cycle". */
fun shopAllowance(sessionCount: Int?, cycle: BillingCycleConfig, copy: ShopBoardCopy): String = when {
    sessionCount == null -> copy.unlimitedSessions
    cycle.count != 1 -> copy.creditsPerCycle(sessionCount)
    else -> copy.sessionsPerPeriod(sessionCount, shopPeriod(cycle, copy))
}

/**
 * "Use within 3 months" / "Use by Mar 1" (the year only when it isn't this
 * year, both in the business's [zone]); null when the pass never expires or
 * lasts only hours or minutes.
 */
fun shopValidityLabel(validity: ShopValidity?, copy: ShopBoardCopy, zone: ZoneId, now: Instant): String? {
    validity ?: return null
    validity.at?.let { at ->
        val withYear = at.atZone(zone).year != now.atZone(zone).year
        return copy.validUntil(copy.date(at, zone, withYear))
    }
    val value = validity.afterValue ?: return null
    val unit = when (validity.afterUnit) {
        "days" -> null
        "weeks" -> BillingIntervalUnit.Weeks
        "months" -> BillingIntervalUnit.Months
        "years" -> BillingIntervalUnit.Years
        else -> return null
    }
    return copy.validFor(copy.duration(value, unit))
}

/**
 * What a pass sold at a class's checkout holds, in the business's words: "10 classes", or
 * "Unlimited classes · Use within 30 days" — an unlimited pass is only as good as how long it lasts.
 */
fun buyablePassHolds(pass: BuyablePass, copy: ShopBoardCopy, zone: ZoneId, now: Instant): String {
    val count = pass.sessionCount ?: return listOfNotNull(
        copy.unlimitedSessions,
        shopValidityLabel(pass.validity, copy, zone, now),
    ).joinToString(" · ")
    return copy.sessionCount(count)
}

/**
 * The line under a row's name. A pass: "5 classes · Use within 3 months"
 * (its per-visit price is [shopUnitPrice], under the row's price). A membership: its
 * allowance, plus "Minimum 4 months" when it commits. Only what the business
 * sells — never an inferred frequency like "twice a week".
 */
fun shopRowMeta(item: ShopItem, copy: ShopBoardCopy, money: (Int) -> String, zone: ZoneId, now: Instant): String =
    // An intro offer the viewer has bought past says so first: still listed, not theirs to buy.
    // The pack's per-visit price closes it, as a reader meets it under the price.
    (listOfNotNull(copy.firstTimeOnly.takeIf { item.firstTimeOnly }) + shopRowFacts(item, copy, money, zone, now) + listOfNotNull(shopUnitPrice(item, copy, money))).joinToString(" · ")

/**
 * [shopRowMeta]'s facts one by one, as the row draws them (`FactsLine`), so
 * a narrow row wraps between facts. The "For first-time visitors" cue is the
 * row's own line, not one of these.
 */
fun shopRowFacts(item: ShopItem, copy: ShopBoardCopy, money: (Int) -> String, zone: ZoneId, now: Instant): List<String> {
    val parts = mutableListOf<String>()
    val cycle = item.billingCycle
    val count = item.sessionCount
    if (item.kind == HomeProductKind.Membership && cycle != null) {
        parts += shopAllowance(count, cycle, copy)
        val term = shopMembershipTerm(item)
        if (term > 0) parts += copy.minimumTerm(shopTermLabel(term, cycle, copy))
    } else if (item.kind == HomeProductKind.Pass) {
        // An unlimited pass still says so, and keeps its time limit.
        parts += count?.let(copy::sessionCount) ?: copy.unlimitedSessions
        shopValidityLabel(item.validity, copy, zone, now)?.let(parts::add)
    }
    return parts
}

/**
 * A multi-visit pack's per-visit price, "$33.80/class", from the price the
 * viewer pays (never for a free one). It sits under the row's price, as on
 * the web's board, not in the facts.
 */
fun shopUnitPrice(item: ShopItem, copy: ShopBoardCopy, money: (Int) -> String): String? {
    if (item.kind != HomeProductKind.Pass) return null
    val count = item.sessionCount ?: return null
    val effective = item.effectivePriceCents ?: item.priceCents
    if (count <= 1 || effective <= 0) return null
    return copy.perSessionPrice(money((effective.toDouble() / count).roundToInt()))
}

/** "$80 per month + tax" — a price as it is spoken. */
private fun spokenPrice(item: ShopItem, copy: ShopBoardCopy, money: (Int) -> String, taxNote: String?): List<String> {
    val price = effectivePrice(item.priceCents, item.effectivePriceCents, money)
    val period = item.billingCycle?.takeIf { item.kind == HomeProductKind.Membership }?.let { shopPeriod(it, copy) }
    return listOfNotNull(
        listOfNotNull(price.effective, period?.let(copy::perPeriod), taxNote).joinToString(" "),
        price.strikethrough?.let(copy::was),
    )
}

/**
 * A row's accessibility label: "Monthly, 8 classes per month, $80 per month
 * + tax, was $100" — then "Buy" / "Sold out" for merchandise ("Sold out" for
 * anything sold out), or, for an intro offer the viewer can't buy, [reason]:
 * why not.
 */
fun shopRowAccessibilityLabel(
    item: ShopItem,
    meta: String,
    copy: ShopBoardCopy,
    money: (Int) -> String,
    taxNote: String? = null,
    reason: String? = null,
): String {
    val action = when {
        item.soldOut -> copy.soldOut
        item.firstTimeOnly -> reason
        item.kind == HomeProductKind.PhysicalProduct -> copy.buy
        else -> null
    }
    return (listOfNotNull(item.name, meta.takeIf { it.isNotEmpty() }) + spokenPrice(item, copy, money, taxNote) + listOfNotNull(action))
        .joinToString(", ")
}

/** A table cell's label: "8 classes, 6 months, $199 per month" (and "Sold out" when it is). */
fun shopCellAccessibilityLabel(
    item: ShopItem,
    rowLabel: String,
    termLabel: String,
    copy: ShopBoardCopy,
    money: (Int) -> String,
    taxNote: String? = null,
): String =
    (listOf(rowLabel, termLabel) + spokenPrice(item, copy, money, taxNote) + listOfNotNull(copy.soldOut.takeIf { item.soldOut }))
        .joinToString(", ")

/**
 * Whether a committed cell is filled with the accent: only when it costs less
 * than the same row's no-commitment plan, so the fill always means "save by
 * committing". A row with no no-commitment cell stays outlined throughout.
 */
fun shopCellFilled(table: ShopMembershipTable<ShopItem>, row: ShopMembershipRow<ShopItem>, index: Int): Boolean {
    if (table.terms.getOrNull(index) == 0) return false
    val cell = row.cells.getOrNull(index) ?: return false
    val base = table.terms.indexOf(0).takeIf { it >= 0 }?.let { row.cells[it] } ?: return false
    return (cell.effectivePriceCents ?: cell.priceCents) < (base.effectivePriceCents ?: base.priceCents)
}
