package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.core.model.Id

/** The storefront's order, as the web lists it: intro offers, then passes, then memberships. */
class StorefrontOrderTest {
    private fun product(name: String, kind: ProductKind, introOffer: Boolean = false) = Product(
        id = Id(name),
        kind = kind,
        name = name,
        description = null,
        imageUrl = null,
        stripePublishableKey = null,
        priceSubunits = 1000,
        effectivePriceSubunits = 1000,
        sessionCount = 1,
        billingInterval = null,
        billingCount = null,
        sessionsAccumulate = false,
        soldOut = false,
        expiresAfterValue = null,
        expiresAfterUnit = null,
        fulfillmentInstructions = null,
        requiresRecurringConsent = false,
        introOffer = introOffer,
    )

    @Test fun introOffersLeadInTheBusinessesOrder() {
        val products = listOf(
            product("10 Class Package", ProductKind.Pass),
            product("Drop-In Class", ProductKind.Pass),
            product("Intro to Yoga 5 Pack", ProductKind.Pass, introOffer = true),
            product("First Timer Class", ProductKind.Pass, introOffer = true),
        )
        assertEquals(
            listOf("Intro to Yoga 5 Pack", "First Timer Class", "10 Class Package", "Drop-In Class"),
            introOffersFirst(products).map { it.name },
        )
    }

    @Test fun aFlatListLeadsWithEveryIntroOfferAsIPhoneDoes() {
        val products = listOf(
            product("Monthly", ProductKind.Membership),
            product("Drop-In", ProductKind.Pass),
            product("Intro month", ProductKind.Membership, introOffer = true),
            product("Socks", ProductKind.Physical),
        )
        assertEquals(listOf("Intro month", "Drop-In", "Monthly", "Socks"), storefrontOrder(products).map { it.name })
    }

    @Test fun passesComeBeforeMembershipsAndTheShop() {
        val products = listOf(
            product("Socks", ProductKind.Physical),
            product("Monthly", ProductKind.Membership),
            product("Gift card", ProductKind.GiftCard),
            product("Drop-In", ProductKind.Pass),
            product("Intro month", ProductKind.Membership, introOffer = true),
        )
        assertEquals(
            listOf("Drop-In", "Intro month", "Monthly", "Gift card", "Socks"),
            introOffersFirst(products).sortedBy { storefrontRank(it.kind) }.map { it.name },
        )
    }
}
