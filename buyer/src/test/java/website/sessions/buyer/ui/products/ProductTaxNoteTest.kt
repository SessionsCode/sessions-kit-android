package website.sessions.buyer.ui.products

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import website.sessions.buyer.data.Product
import website.sessions.buyer.data.ProductKind

/** "+ tax" after a product's list price — the web's `detailPriceTaxNote`. */
class ProductTaxNoteTest {
    private fun product(kind: ProductKind, price: Int) = Product(
        id = Id("p"),
        kind = kind,
        name = "Unlimited Monthly",
        description = null,
        imageUrl = null,
        stripePublishableKey = null,
        priceSubunits = price,
        effectivePriceSubunits = price,
        sessionCount = null,
        billingInterval = if (kind == ProductKind.Membership) "months" else null,
        billingCount = if (kind == ProductKind.Membership) 1 else null,
        sessionsAccumulate = false,
        soldOut = false,
        expiresAfterValue = null,
        expiresAfterUnit = null,
        fulfillmentInstructions = null,
        requiresRecurringConsent = false,
    )

    @Test fun saysPlusTaxWhereCheckoutAddsIt() {
        assertTrue(productShowsTaxNote(product(ProductKind.Membership, 15000), taxAddedAtCheckout = true))
        assertTrue(productShowsTaxNote(product(ProductKind.Pass, 2500), taxAddedAtCheckout = true))
    }

    @Test fun saysNothingWhenThePriceIsAllIn() {
        assertFalse(productShowsTaxNote(product(ProductKind.Membership, 15000), taxAddedAtCheckout = false))
    }

    @Test fun neverOnAGiftCardOrAFreeProduct() {
        assertFalse(productShowsTaxNote(product(ProductKind.GiftCard, 5000), taxAddedAtCheckout = true))
        assertFalse(productShowsTaxNote(product(ProductKind.Pass, 0), taxAddedAtCheckout = true))
    }
}
