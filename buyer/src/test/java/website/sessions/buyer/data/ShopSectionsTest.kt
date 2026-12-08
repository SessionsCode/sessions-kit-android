package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.core.model.Id

/** Mirrors the web's `shopSections` tests case for case, then the board's own helpers. */
class ShopSectionsTest {
    private data class Item(
        val name: String,
        override val kind: HomeProductKind,
        override val introOffer: Boolean,
        override val sessionCount: Int?,
        override val billingCycle: BillingCycleConfig?,
        override val minimumBillingIntervals: Int? = null,
    ) : ShopSectionItem

    private val monthly = BillingCycleConfig(BillingIntervalUnit.Months, 1)

    private fun pass(name: String, sessionCount: Int, introOffer: Boolean = false) =
        Item(name, HomeProductKind.Pass, introOffer, sessionCount, null)

    private fun membership(
        name: String,
        sessionCount: Int?,
        minimumBillingIntervals: Int?,
        billingCycle: BillingCycleConfig = monthly,
    ) = Item(name, HomeProductKind.Membership, false, sessionCount, billingCycle, minimumBillingIntervals)

    // Harbour Yoga Downtown's catalogue, in the server's display order.
    private val harbourYoga = listOf(
        pass("First Timer Class", 1, true),
        pass("Intro to Yoga 5 Pack", 5, true),
        pass("Drop-In Class", 1),
        pass("5 Class Pack", 5),
        pass("10 Class Package", 10),
        membership("4x · 6-Month", 4, 6),
        membership("4x · Month to Month", 4, null),
        membership("Student 8x", 8, 4),
        membership("8x · 6-Month", 8, 6),
        membership("8x · Month to Month", 8, null),
        membership("Unlimited · 6-Month", null, 6),
        membership("Unlimited · Month to Month", null, null),
    )

    private fun names(items: List<Item?>) = items.map { it?.name }

    @Test fun leadsWithIntroOffersAndKeepsTheRestOfThePassesAsPacks() {
        val sections = shopSections(harbourYoga)
        assertEquals(listOf("First Timer Class", "Intro to Yoga 5 Pack"), names(sections.start))
        assertEquals(listOf("Drop-In Class", "5 Class Pack", "10 Class Package"), names(sections.packs))
    }

    @Test fun tablesMembershipsByAllowanceAndTermLeavingTheOddOneAsARow() {
        val (table, rows) = shopSections(harbourYoga).memberships
        assertEquals(listOf(0, 6), table?.terms)
        assertEquals(listOf(4, 8, null), table?.rows?.map { it.sessionCount })
        assertEquals(
            listOf(
                listOf("4x · Month to Month", "4x · 6-Month"),
                listOf("8x · Month to Month", "8x · 6-Month"),
                listOf("Unlimited · Month to Month", "Unlimited · 6-Month"),
            ),
            table?.rows?.map { names(it.cells) },
        )
        assertEquals(listOf("Student 8x"), names(rows))
    }

    @Test fun treatsAOneIntervalMinimumAsNoCommitment() {
        val table = shopSections(
            listOf(
                membership("4 a", 4, 1),
                membership("4 b", 4, 12),
                membership("8 a", 8, null),
                membership("8 b", 8, 12),
            ),
        ).memberships.table
        assertEquals(listOf(0, 12), table?.terms)
    }

    @Test fun keepsAGapInTheTableWhenOneAllowanceLacksATerm() {
        val (table, rows) = shopSections(
            listOf(
                membership("4 m", 4, null),
                membership("4 six", 4, 6),
                membership("8 m", 8, null),
                membership("8 six", 8, 6),
                membership("U m", null, null),
                membership("U twelve", null, 12),
            ),
        ).memberships
        assertEquals(listOf(listOf("4 m", "4 six"), listOf("8 m", "8 six")), table?.rows?.map { names(it.cells) })
        assertEquals(listOf("U m", "U twelve"), names(rows))
    }

    @Test fun listsMembershipsAsRowsWhenTheyHaveNoFrequencyByTermShape() {
        val (table, rows) = shopSections(
            listOf(
                membership("Basic", 4, null),
                membership("Plus", 8, null),
                membership("Unlimited", null, null),
            ),
        ).memberships
        assertNull(table)
        assertEquals(listOf("Basic", "Plus", "Unlimited"), names(rows))
    }

    @Test fun buildsTheTableFromOneBillingCadenceOnly() {
        val yearly = BillingCycleConfig(BillingIntervalUnit.Years, 1)
        val (table, rows) = shopSections(
            listOf(
                membership("4 m", 4, null),
                membership("4 six", 4, 6),
                membership("8 m", 8, null),
                membership("8 six", 8, 6),
                membership("Annual", null, null, yearly),
            ),
        ).memberships
        assertEquals(monthly, table?.billingCycle)
        assertEquals(listOf("Annual"), names(rows))
    }

    @Test fun keepsADuplicatePlanForAFilledCellAsARow() {
        val (table, rows) = shopSections(
            listOf(
                membership("4 m", 4, null),
                membership("4 six", 4, 6),
                membership("8 m", 8, null),
                membership("8 six", 8, 6),
                membership("8 m again", 8, null),
            ),
        ).memberships
        assertEquals(2, table?.rows?.size)
        assertEquals(listOf("8 m again"), names(rows))
    }

    @Test fun putsGiftCardsAndGoodsInTheirOwnSections() {
        val sections = shopSections(
            listOf(
                Item("Socks", HomeProductKind.PhysicalProduct, false, null, null),
                Item("Gift", HomeProductKind.GiftCard, false, null, null),
            ),
        )
        assertEquals(listOf("Socks"), names(sections.goods))
        assertEquals(listOf("Gift"), names(sections.giftCards))
    }

    @Test fun noTableWhenTheColumnsSurviveButNoAllowanceKeepsTwoOfThem() {
        val plans = listOf(
            membership("4 m", 4, null),
            membership("4 three", 4, 3),
            membership("8 m", 8, null),
            membership("8 nine", 8, 9),
            membership("U six", null, 6),
            membership("U twelve", null, 12),
            membership("10 six", 10, 6),
            membership("10 two years", 10, 24),
        )
        val (table, rows) = shopSections(plans).memberships
        assertNull(table)
        assertEquals(names(plans), names(rows))
    }

    @Test fun aMembershipWithNoBillingCycleStaysARowAndTheTableBuildsFromTheRest() {
        val (table, rows) = shopSections(
            listOf(
                membership("4 m", 4, null),
                Item("Drop-in club", HomeProductKind.Membership, false, 4, null),
                membership("4 six", 4, 6),
                membership("8 m", 8, null),
                membership("8 six", 8, 6),
            ),
        ).memberships
        assertEquals(listOf(listOf("4 m", "4 six"), listOf("8 m", "8 six")), table?.rows?.map { names(it.cells) })
        assertEquals(listOf("Drop-in club"), names(rows))
    }

    @Test fun twoCadencesOfEqualSizeTheFirstOneInInputOrderBuildsTheTable() {
        val yearly = BillingCycleConfig(BillingIntervalUnit.Years, 1)
        val (table, rows) = shopSections(
            listOf(
                membership("4 m", 4, null),
                membership("4 six", 4, 6),
                membership("8 m", 8, null),
                membership("8 six", 8, 6),
                membership("4 y", 4, null, yearly),
                membership("4 y two", 4, 2, yearly),
                membership("8 y", 8, null, yearly),
                membership("8 y two", 8, 2, yearly),
            ),
        ).memberships
        assertEquals(monthly, table?.billingCycle)
        assertEquals(listOf("4 y", "4 y two", "8 y", "8 y two"), names(rows))
    }

    @Test fun anIntroOfferMembershipGoesToStartHereNeverTheTable() {
        val sections = shopSections(
            listOf(
                membership("4 m", 4, null),
                membership("4 six", 4, 6),
                membership("8 m", 8, null),
                membership("8 six", 8, 6),
                membership("First month", 4, null).copy(introOffer = true),
            ),
        )
        assertEquals(listOf("First month"), names(sections.start))
        assertEquals(listOf(listOf("4 m", "4 six"), listOf("8 m", "8 six")), sections.memberships.table?.rows?.map { names(it.cells) })
        assertEquals(emptyList<String>(), names(sections.memberships.rows))
    }

    @Test fun anUnknownKindIsDropped() {
        val sections = shopSections(
            listOf(
                pass("Drop-In", 1),
                Item("Mystery", HomeProductKind.Unknown, false, null, null),
                Item("Mystery intro", HomeProductKind.Unknown, true, null, null),
            ),
        )
        val all = sections.start + sections.packs + sections.memberships.rows + sections.giftCards + sections.goods
        assertEquals(listOf("Drop-In"), names(all))
    }

    @Test fun moreThanThreeTermsListsEveryMembershipAsARow() {
        val plans = listOf(null, 3, 6, 12).flatMap { term -> listOf(membership("4 $term", 4, term), membership("8 $term", 8, term)) }
        val (table, rows) = shopSections(plans).memberships
        assertNull(table)
        assertEquals(names(plans), names(rows))
    }

    // region Android's own

    @Test fun twoEqualPlansAreStillTwoPlans() {
        // Placement is by position: a value-equal duplicate stays a row.
        val (table, rows) = shopSections(
            listOf(
                membership("4 m", 4, null),
                membership("4 six", 4, 6),
                membership("8 m", 8, null),
                membership("8 six", 8, 6),
                membership("8 m", 8, null),
            ),
        ).memberships
        assertEquals(2, table?.rows?.size)
        assertEquals(listOf("8 m"), names(rows))
    }

    @Test fun theBoardListsOnlySectionsWithSomethingInThem() {
        val items = listOf(
            ShopItem("1", "Drop-in", HomeProductKind.Pass, 2500, sessionCount = 1),
            ShopItem("2", "Monthly", HomeProductKind.Membership, 9900, billingCycle = monthly),
            ShopItem("3", "Tote", HomeProductKind.PhysicalProduct, 2000),
        )
        val sections = shopBoardSections(items)
        assertEquals(listOf(ShopSectionKey.Packs, ShopSectionKey.Memberships, ShopSectionKey.Goods), sections.map { it.key })
        assertEquals(monthly, sections[1].billingCycle)
    }

    @Test fun aTableAloneKeepsTheMembershipsSection() {
        val plans = listOf(4 to null, 4 to 6, 8 to null, 8 to 6).mapIndexed { index, (count, term) ->
            ShopItem("$index", "Plan $index", HomeProductKind.Membership, 9900, sessionCount = count, billingCycle = monthly, minimumBillingIntervals = term)
        }
        val section = shopBoardSections(plans).single()
        assertEquals(ShopSectionKey.Memberships, section.key)
        assertEquals(emptyList<ShopItem>(), section.items)
        assertEquals(listOf(0, 6), section.table?.terms)
    }

    @Test fun photosOnlyWhenEverySectionHasOne() {
        assertEquals(listOf("a", "b"), shopSectionPhotos(listOf("a", "b"), 2))
        assertEquals(listOf("a", "b", "c"), shopSectionPhotos(listOf("a", "b", "c"), 2))
        assertNull(shopSectionPhotos(listOf("a"), 2))
        assertNull(shopSectionPhotos(emptyList<String>(), 0))
    }

    @Test fun theCatalogueLeadsWithIntroOffersThenPriceLowToHigh() {
        fun product(id: String, price: Int, intro: Boolean = false) = Product(
            id = Id(id), kind = ProductKind.Pass, name = id, description = null, imageUrl = null,
            stripePublishableKey = null, priceSubunits = price, effectivePriceSubunits = price, sessionCount = 1,
            billingInterval = null, billingCount = null, sessionsAccumulate = false, soldOut = false,
            expiresAfterValue = null, expiresAfterUnit = null, fulfillmentInstructions = null,
            requiresRecurringConsent = false, introOffer = intro,
        )
        val ordered = shopCatalogueOrder(listOf(product("b", 3000), product("a", 2000), product("intro", 5000, intro = true), product("c", 2000)))
        assertEquals(listOf("intro", "a", "c", "b"), ordered.map { it.id.raw })
    }

    @Test fun theMembershipsNoteNeedsOneCycleForEveryMembership() {
        val weekly = BillingCycleConfig(BillingIntervalUnit.Weeks, 1)
        fun plan(id: String, cycle: BillingCycleConfig?) =
            ShopItem(id, id, HomeProductKind.Membership, 9900, sessionCount = 4, billingCycle = cycle)
        assertEquals(monthly, shopBoardSections(listOf(plan("a", monthly), plan("b", monthly))).single().billingCycle)
        assertNull(shopBoardSections(listOf(plan("a", monthly), plan("b", weekly))).single().billingCycle)
        assertNull(shopBoardSections(listOf(plan("a", monthly), plan("b", null))).single().billingCycle)
    }

    @Test fun largeTextListsEveryMembershipAsARowInInputOrder() {
        val plans = listOf(4 to 6, 4 to null, 8 to null, 8 to 6).mapIndexed { index, (count, term) ->
            ShopItem("$index", "Plan $index", HomeProductKind.Membership, 9900, sessionCount = count, billingCycle = monthly, minimumBillingIntervals = term)
        }
        val section = shopBoardSections(plans, tables = false).single()
        assertNull(section.table)
        assertEquals(listOf("0", "1", "2", "3"), section.items.map { it.id })
        assertEquals(monthly, section.billingCycle)
    }

    @Test fun aCatalogueProductOfAnUnknownKindIsLeftOff() {
        val other = Product(
            id = Id("x"), kind = ProductKind.Other, name = "x", description = null, imageUrl = null,
            stripePublishableKey = null, priceSubunits = 100, effectivePriceSubunits = 100, sessionCount = null,
            billingInterval = null, billingCount = null, sessionsAccumulate = false, soldOut = false,
            expiresAfterValue = null, expiresAfterUnit = null, fulfillmentInstructions = null,
            requiresRecurringConsent = false,
        ).toShopItem()
        assertEquals(HomeProductKind.Unknown, other.kind)
        assertEquals(emptyList<ShopBoardSection>(), shopBoardSections(listOf(other)))
    }

    @Test fun anUnrecognisedBillingIntervalBillsAsMonths() {
        assertEquals(BillingCycleConfig(BillingIntervalUnit.Months, 1), billingCycleOf("fortnight", 1))
        assertEquals(BillingCycleConfig(BillingIntervalUnit.Months, 1), billingCycleOf("", null))
        assertEquals(BillingCycleConfig(BillingIntervalUnit.Weeks, 2), billingCycleOf("WEEK", 2))
        assertEquals(BillingCycleConfig(BillingIntervalUnit.Years, 1), billingCycleOf("years", 0))
        assertNull(billingCycleOf(null, 3))
    }

    @Test fun aSectionPhotoIsAskedForAtItsDrawnWidth() {
        assertEquals("https://x.test/a.jpg?w=1080&format=webp", shopResizedImage("https://x.test/a.jpg", 1080))
        assertEquals("https://x.test/a.jpg?width=600", shopResizedImage("https://x.test/a.jpg?width=600", 1080))
        assertEquals("data:image/svg+xml,<svg/>", shopResizedImage("data:image/svg+xml,<svg/>", 1080))
    }

    @Test fun aCatalogueMembershipKeepsItsCycleAndTerm() {
        val product = Product(
            id = Id("m"), kind = ProductKind.Membership, name = "6-month", description = null, imageUrl = "",
            stripePublishableKey = null, priceSubunits = 9900, effectivePriceSubunits = 9900, sessionCount = 8,
            billingInterval = "months", billingCount = 1, sessionsAccumulate = false, soldOut = false,
            expiresAfterValue = null, expiresAfterUnit = null, fulfillmentInstructions = null,
            requiresRecurringConsent = true, minimumBillingIntervals = 6,
        ).toShopItem()
        assertEquals(BillingCycleConfig(BillingIntervalUnit.Months, 1), product.billingCycle)
        assertEquals(6, shopMembershipTerm(product))
        assertNull(product.imageUrl)
    }

    // endregion
}
