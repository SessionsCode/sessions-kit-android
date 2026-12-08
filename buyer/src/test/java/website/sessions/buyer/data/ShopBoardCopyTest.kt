package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.vocabulary.Vocabulary
import website.sessions.core.vocabulary.VocabularyTerm
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The board's wording rules over plain English strings (the resources only supply the words). */
class ShopBoardCopyTest {
    private object English : ShopBoardCopy {
        override fun sessionCount(count: Int) = if (count == 1) "1 class" else "$count classes"
        override val unlimitedSessions = "Unlimited classes"
        override fun sessionsPerPeriod(count: Int, period: String) = "${sessionCount(count)} per $period"
        override fun creditsPerCycle(count: Int) = "$count credits per cycle"
        override fun perSessionPrice(price: String) = "$price/class"
        override fun periodOne(unit: BillingIntervalUnit) = unit.wire.removeSuffix("s")
        override fun periodMany(unit: BillingIntervalUnit, count: Int) = "$count ${unit.wire}"
        override fun cadence(period: String) = "/$period"
        override fun perPeriod(period: String) = "per $period"
        override fun billedOnce(unit: BillingIntervalUnit) = "Billed ${unit.wire.removeSuffix("s")}ly"
        override fun billedEvery(unit: BillingIntervalUnit, count: Int) = "Billed every $count ${unit.wire}"
        override fun noMinimum(unit: BillingIntervalUnit) = unit.wire.removeSuffix("s").replaceFirstChar { it.uppercase() }.let { "$it to ${it.lowercase()}" }
        override fun minimumTerm(term: String) = "Minimum $term"
        override fun duration(value: Int, unit: BillingIntervalUnit?) = "$value ${unit?.wire ?: "days"}"
        override fun validFor(duration: String) = "Use within $duration"
        override fun validUntil(date: String) = "Use by $date"
        override fun date(at: Instant, zone: ZoneId, withYear: Boolean): String =
            DateTimeFormatter.ofPattern(if (withYear) "MMM d, yyyy" else "MMM d", Locale.ENGLISH).withZone(zone).format(at)
        override fun was(price: String) = "was $price"
        override val unlimited = "Unlimited"
        override val buy = "Buy"
        override val soldOut = "Sold out"
        override val firstTimeOnly = "For first-time visitors"
        override val free = "Free"
        override fun termName(term: VocabularyTerm, plural: Boolean) = term.name + if (plural) "es" else ""
        override fun termInSentence(term: VocabularyTerm, plural: Boolean) = termName(term, plural).lowercase()
        override fun passes(noun: String, nouns: String) = "$noun passes"
    }

    private val money: (Int) -> String = { "$" + "%.2f".format(Locale.ENGLISH, it / 100.0) }
    private val toronto = ZoneId.of("America/Toronto")
    private val now = Instant.parse("2026-11-23T17:00:00Z")
    private val monthly = BillingCycleConfig(BillingIntervalUnit.Months, 1)

    private fun pass(count: Int, cents: Int, validity: ShopValidity? = null, effective: Int? = null) =
        ShopItem("p", "Pack", HomeProductKind.Pass, cents, effectivePriceCents = effective, sessionCount = count, validity = validity)

    private fun plan(count: Int?, cents: Int, term: Int? = null, cycle: BillingCycleConfig = monthly) =
        ShopItem("m", "Plan", HomeProductKind.Membership, cents, sessionCount = count, billingCycle = cycle, minimumBillingIntervals = term)

    private fun meta(item: ShopItem) = shopRowMeta(item, English, money, toronto, now)

    // region Prices and headings

    @Test fun aBoardPriceDropsTheCentsFromAWholeAmount() {
        assertEquals("$30", shopPrice(3000, "CAD", English.free, Locale.CANADA))
    }

    @Test fun aBoardPriceKeepsTheCentsOtherwise() {
        assertEquals("$33.80", shopPrice(3380, "CAD", English.free, Locale.CANADA))
    }

    @Test fun aBoardPriceReadsNothingAsFree() {
        assertEquals("Free", shopPrice(0, "CAD", English.free, Locale.CANADA))
    }

    @Test fun thePassesHeadingNamesTheBusinessSessionNoun() {
        assertEquals("Class passes", shopPassesHeading(Vocabulary.resolve(listOf("class"), emptyList()), English))
    }

    @Test fun thePassesHeadingSaysSessionsForABusinessThatDeclaresNoStructure() {
        assertEquals("Session passes", shopPassesHeading(Vocabulary.resolve(emptyList(), emptyList()), English))
    }

    // endregion

    // region Row meta

    @Test fun aPackSaysItsCountValidityAndPerClassPrice() {
        assertEquals(
            "5 classes · Use within 3 months · $33.80/class",
            meta(pass(5, 16900, ShopValidity(afterValue = 3, afterUnit = "months"))),
        )
    }

    @Test fun thePerClassPriceIsFromWhatTheViewerPays() {
        assertEquals("10 classes · $10.00/class", meta(pass(10, 15000, effective = 10000)))
    }

    @Test fun anIntroOfferTheViewerHasOutgrownLeadsWithFirstTimeVisitors() {
        val intro = pass(1, 1000).copy(introOffer = true, firstTimeOnly = true)
        assertEquals("For first-time visitors · 1 class", meta(intro))
        assertEquals("1 class", meta(intro.copy(firstTimeOnly = false)))
        // The row draws the cue as its own line: the facts leave it out.
        assertEquals(listOf("1 class"), shopRowFacts(intro, English, money, toronto, now))
    }

    @Test fun aBoardPriceSaysPlusTaxWhereCheckoutAddsIt() {
        assertTrue(shopShowsTaxNote(plan(8, 14900), taxAddedAtCheckout = true))
        assertFalse(shopShowsTaxNote(plan(8, 14900), taxAddedAtCheckout = false))
        assertFalse(shopShowsTaxNote(pass(1, 0), taxAddedAtCheckout = true))
        assertFalse(shopShowsTaxNote(ShopItem("g", "Gift card", HomeProductKind.GiftCard, 5000), taxAddedAtCheckout = true))
    }

    @Test fun aRowLabelSaysTaxAndWhyAnIntroOfferIsNotTheirs() {
        val plan = plan(8, 14900).copy(name = "Monthly")
        assertEquals("Monthly, 8 classes per month, $149.00 per month + tax", shopRowAccessibilityLabel(plan, meta(plan), English, money, taxNote = "+ tax"))
        val intro = pass(1, 1000).copy(name = "First class", introOffer = true, firstTimeOnly = true)
        assertEquals(
            "First class, For first-time visitors · 1 class, $10.00, You've bought here before",
            shopRowAccessibilityLabel(intro, meta(intro), English, money, reason = "You've bought here before"),
        )
    }

    @Test fun aSingleOrFreePassHasNoPerClassPrice() {
        assertEquals("1 class", meta(pass(1, 2500)))
        assertEquals("5 classes", meta(pass(5, 0)))
    }

    @Test fun anUnlimitedPassKeepsItsTimeLimit() {
        val unlimited = ShopItem(
            "u", "2 weeks unlimited", HomeProductKind.Pass, 4900,
            sessionCount = null, validity = ShopValidity(afterValue = 2, afterUnit = "weeks"),
        )
        assertEquals("Unlimited classes · Use within 2 weeks", meta(unlimited))
    }

    @Test fun aFixedDateNamesTheYearOnlyWhenItIsNotThisYear() {
        // 03:00 UTC on Jan 1 is still Dec 31 in Toronto: the business's day, not UTC's.
        assertEquals("1 class · Use by Dec 31", meta(pass(1, 2500, ShopValidity(at = Instant.parse("2027-01-01T03:00:00Z")))))
        assertEquals("1 class · Use by Mar 1, 2027", meta(pass(1, 2500, ShopValidity(at = Instant.parse("2027-03-01T17:00:00Z")))))
        assertEquals("1 class · Use by Dec 20", meta(pass(1, 2500, ShopValidity(at = Instant.parse("2026-12-20T17:00:00Z")))))
    }

    @Test fun validityInYearsDaysAndClockUnits() {
        val copy = English
        assertEquals("Use within 2 years", shopValidityLabel(ShopValidity(2, "years"), copy, toronto, now))
        assertEquals("Use within 30 days", shopValidityLabel(ShopValidity(30, "days"), copy, toronto, now))
        assertEquals("Use within 6 weeks", shopValidityLabel(ShopValidity(6, "weeks"), copy, toronto, now))
        assertNull(shopValidityLabel(ShopValidity(12, "hours"), copy, toronto, now))
        assertNull(shopValidityLabel(ShopValidity(90, "minutes"), copy, toronto, now))
        assertNull(shopValidityLabel(null, copy, toronto, now))
    }

    @Test fun aMembershipSaysItsAllowanceAndCommitment() {
        assertEquals("8 classes per month", meta(plan(8, 9900)))
        assertEquals("Unlimited classes · Minimum 6 months", meta(plan(null, 9900, term = 6)))
        // A one-interval minimum is no commitment.
        assertEquals("4 classes per month", meta(plan(4, 9900, term = 1)))
        assertEquals("4 credits per cycle · Minimum 6 months", meta(plan(4, 9900, term = 3, cycle = BillingCycleConfig(BillingIntervalUnit.Months, 2))))
    }

    @Test fun giftCardsAndGoodsHaveNoMeta() {
        assertEquals("", meta(ShopItem("g", "Gift", HomeProductKind.GiftCard, 5000)))
        assertEquals("", meta(ShopItem("t", "Tote", HomeProductKind.PhysicalProduct, 2000)))
    }

    // endregion

    // region Notes and labels

    @Test fun theBilledNoteFollowsTheCycle() {
        assertEquals("Billed monthly", shopBilledNote(monthly, English))
        assertEquals("Billed weekly", shopBilledNote(BillingCycleConfig(BillingIntervalUnit.Weeks, 1), English))
        assertEquals("Billed every 2 weeks", shopBilledNote(BillingCycleConfig(BillingIntervalUnit.Weeks, 2), English))
        assertEquals("Billed yearly", shopBilledNote(BillingCycleConfig(BillingIntervalUnit.Years, 1), English))
        // An unknown unit words as months.
        assertEquals("Billed every 3 months", shopBilledNote(BillingCycleConfig(BillingIntervalUnit.Unknown, 3), English))
    }

    @Test fun aTermColumnIsMonthToMonthOrTheTermInTheCyclesUnit() {
        assertEquals("Month to month", shopTermLabel(0, monthly, English))
        assertEquals("Week to week", shopTermLabel(0, BillingCycleConfig(BillingIntervalUnit.Weeks, 1), English))
        assertEquals("6 months", shopTermLabel(6, monthly, English))
        assertEquals("12 weeks", shopTermLabel(6, BillingCycleConfig(BillingIntervalUnit.Weeks, 2), English))
    }

    @Test fun aCommitmentIsTheMinimumTermOrNoneAtAll() {
        assertEquals("4 months", shopCommitmentTerm(4, monthly, English))
        assertEquals(null, shopCommitmentTerm(1, monthly, English))
        assertEquals(null, shopCommitmentTerm(null, monthly, English))
        assertEquals(null, shopCommitmentTerm(4, null, English))
    }

    @Test fun aRowLabelSpeaksThePriceSaleAndAction() {
        val sale = plan(8, 12000).copy(name = "Monthly", effectivePriceCents = 9900)
        assertEquals(
            "Monthly, 8 classes per month, $99.00 per month, was $120.00",
            shopRowAccessibilityLabel(sale, meta(sale), English, money),
        )
        val tote = ShopItem("t", "Tote", HomeProductKind.PhysicalProduct, 2000)
        assertEquals("Tote, $20.00, Buy", shopRowAccessibilityLabel(tote, "", English, money))
        assertEquals("Tote, $20.00, Sold out", shopRowAccessibilityLabel(tote.copy(soldOut = true), "", English, money))
    }

    @Test fun aCellLabelSaysItsRowColumnAndPrice() {
        val item = plan(8, 19900, term = 6)
        assertEquals("8 classes, 6 months, $199.00 per month", shopCellAccessibilityLabel(item, "8 classes", "6 months", English, money))
        assertEquals("$99.00", effectivePrice(9900, null, money).effective)
        assertEquals("/month", shopCadence(item, English))
        assertNull(shopCadence(pass(5, 100), English))
    }

    @Test fun aCommittedCellFillsOnlyWhenItSaves() {
        fun row(base: Int?, committed: Int?) = ShopMembershipRow(
            4,
            listOf(base?.let { plan(4, it) }, committed?.let { plan(4, it, term = 6) }),
        )
        val cheaper = row(12000, 9900)
        val same = row(9900, 9900)
        val noBase = row(null, 9900)
        val table = ShopMembershipTable(monthly, listOf(0, 6), listOf(cheaper, same, noBase))
        assertFalse(shopCellFilled(table, cheaper, 0))
        assertTrue(shopCellFilled(table, cheaper, 1))
        assertFalse(shopCellFilled(table, same, 1))
        assertFalse(shopCellFilled(table, noBase, 1))
        // No no-commitment column at all: every cell is outlined.
        val committedOnly = ShopMembershipTable(monthly, listOf(3, 6), listOf(row(9900, 8000)))
        assertFalse(shopCellFilled(committedOnly, committedOnly.rows[0], 1))
    }

    // endregion

    @Test fun aPassToBuyAtCheckoutSaysWhatItHoldsAndAnUnlimitedOneHowLongItLasts() {
        fun buyable(count: Int?, validity: ShopValidity? = null) =
            BuyablePass(website.sessions.core.model.Id("p"), "Pass", 2500, 2500, sessionCount = count, validity = validity)
        // Counted in the business's words, as "Unlimited classes" is.
        assertEquals("10 classes", buyablePassHolds(buyable(10), English, toronto, now))
        assertEquals("1 class", buyablePassHolds(buyable(1), English, toronto, now))
        assertEquals(
            "Unlimited classes · Use within 30 days",
            buyablePassHolds(buyable(null, ShopValidity(30, "days")), English, toronto, now),
        )
        assertEquals(
            "Unlimited classes · Use by Dec 31",
            buyablePassHolds(buyable(null, ShopValidity(at = Instant.parse("2027-01-01T03:00:00Z"))), English, toronto, now),
        )
        assertEquals("Unlimited classes", buyablePassHolds(buyable(null), English, toronto, now))
    }
}
