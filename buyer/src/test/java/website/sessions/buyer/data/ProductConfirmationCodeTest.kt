package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id

/**
 * A bought product's confirmation code reaches its payment card: the mint and its completion ask
 * for it, and it is carried through to the result the sheet finishes with — as iPhone's
 * `ProductCheckoutMutation` does.
 */
class ProductConfirmationCodeTest {
    private val json = Json { explicitNulls = false; ignoreUnknownKeys = true }

    @Test fun theMintAndItsCompletionAskForTheCode() {
        assertTrue(GraphQlDocuments.PURCHASE.contains("confirmationCode"))
        assertTrue(GraphQlDocuments.COMPLETE.contains("confirmationCode"))
    }

    @Test fun aPaidMintCarriesTheCodeToStripeAndBack() {
        val data = json.decodeFromString<CheckoutData>(
            """{"checkout":{"purchase":{"id":"p1","status":"pending","confirmationCode":"KQ7M2X","bookings":[]},""" +
                """"checkoutSession":{"clientSecret":"secret","stripeAccountId":"acct"},"errors":[]}}""",
        )
        assertEquals(
            CheckoutResult.NeedsPayment("secret", Id("p1"), "acct", confirmationCode = "KQ7M2X"),
            data.checkout.toCheckoutResult(),
        )
    }

    @Test fun aCompletedPurchaseCarriesTheCode() {
        val data = json.decodeFromString<CompleteData>(
            """{"completePurchase":{"purchase":{"id":"p1","status":"completed","confirmationCode":"KQ7M2X","bookings":[]},"errors":[]}}""",
        )
        assertEquals(CheckoutResult.Purchased(Id("p1"), "KQ7M2X"), data.completePurchase.purchase?.toCompleted())
    }

    @Test fun aBlankCodeIsNone() {
        val purchase = PurchaseLite(id = Id("p1"), confirmationCode = "  ")
        assertEquals(CheckoutResult.Purchased(Id("p1"), null), purchase.toCompleted())
    }
}
