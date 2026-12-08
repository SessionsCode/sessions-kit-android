package website.sessions.buyer.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import website.sessions.core.graphql.OperationError
import website.sessions.core.model.Id

/** The double-charge guard: a paid purchase only ever completes again. */
class ProductCheckoutTest {
    private class FakeApi : ProductCheckoutApi {
        var mints = 0
        var completes = 0
        var failNextComplete = false

        override suspend fun purchase(request: ProductPurchaseRequest): CheckoutResult {
            mints++
            return CheckoutResult.NeedsPayment("secret", Id("purchase-$mints"), "acct")
        }

        override suspend fun complete(purchaseId: Id): CheckoutResult {
            completes++
            if (failNextComplete) {
                failNextComplete = false
                throw OperationException(listOf(OperationError(message = "Try again")))
            }
            return CheckoutResult.Purchased(purchaseId)
        }

        override suspend fun preview(request: ProductPurchaseRequest) = error("unused")
    }

    private val request = ProductPurchaseRequest(productId = Id("p1"))

    @Test fun aRetryAfterAFailedCompletionCompletesWithoutMintingAgain() = runBlocking {
        val api = FakeApi()
        val flow = ProductCheckout(api)

        val minted = flow.start(request) as CheckoutResult.NeedsPayment
        assertEquals(1, api.mints)

        // Stripe confirmed the card, then fulfilment failed.
        api.failNextComplete = true
        try {
            flow.completeAfterPayment(minted.purchaseId)
            fail("expected the completion to fail")
        } catch (_: OperationException) {}
        assertEquals(minted.purchaseId, flow.paidPurchaseId)

        // Buy again: completes the charged purchase, mints nothing.
        val retried = flow.start(request)
        assertEquals(1, api.mints)
        assertEquals(2, api.completes)
        assertEquals(CheckoutResult.Purchased(minted.purchaseId), retried)
        assertNull(flow.paidPurchaseId)

        // With nothing paid outstanding, the next Buy is a fresh order.
        flow.start(request)
        assertEquals(2, api.mints)
    }

    @Test fun thePreviewChargesTheTotalLessTheGiftCard() {
        val result = PreviewProductDto(
            subtotal = 5000, discountTotal = 500, taxTotal = 585, total = 5085, taxCalculationId = "tax_1",
            applied = listOf(AppliedCreditDto("discountCode", 500), AppliedCreditDto("giftCard", 2000)),
            errors = listOf(OperationError(field = listOf("giftCardCode"), message = "Partly used")),
        ).toResult()
        assertEquals(3085, result.preview.amountDue)
        assertTrue(result.preview.discountApplied)
        assertEquals("Partly used", result.message("giftCardCode"))
    }
}
