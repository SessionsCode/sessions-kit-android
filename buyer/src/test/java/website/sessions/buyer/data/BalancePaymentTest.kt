package website.sessions.buyer.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.graphql.OperationError
import website.sessions.core.model.Id

/** The same cases as `BalancePaymentTests.swift`: never collect (and charge) twice, nor what the buyer didn't see. */
class BalancePaymentTest {
    private val purchase = Id("gid://Sessions/Purchase/1")

    private class FakeSteps(
        var completions: MutableList<() -> CompletePayloadDto> = mutableListOf(),
        var collection: () -> BalanceCollectionDto? = {
            BalanceCollectionDto(businessName = "Pulse", status = "due", stripePublishableKey = "pk_test", amountCents = 5000)
        },
        var collected: (String?) -> CollectPayloadDto = {
            CollectPayloadDto(checkoutSession = CollectPayloadDto.Session("pi_secret", "acct_1"))
        },
    ) : BalancePayment.Steps {
        var collects = 0
        var presents = 0
        var completes = 0
        val codes = mutableListOf<String?>()
        val testCards = mutableListOf<TestCard>()

        override suspend fun collection(purchaseId: Id) = collection.invoke()

        override suspend fun collect(purchaseId: Id, giftCardCode: String?): CollectPayloadDto {
            collects++
            codes += giftCardCode
            return collected(giftCardCode)
        }

        override suspend fun present(clientSecret: String, publishableKey: String, stripeAccountId: String?, testCard: TestCard): BalancePayment.PaymentSheetResult {
            presents++
            testCards += testCard
            return BalancePayment.PaymentSheetResult.Completed
        }

        override suspend fun complete(purchaseId: Id): CompletePayloadDto {
            completes++
            return completions.removeAt(0)()
        }
    }

    private fun payment(steps: FakeSteps, store: BalancePayment.ConfirmedStore = BalancePayment.InMemoryConfirmedStore()) =
        BalancePayment(steps, store)

    @Test
    fun theChosenTestCardReachesTheConfirm() = runBlocking {
        val steps = FakeSteps(mutableListOf({ CompletePayloadDto() }))
        payment(steps).pay(purchase, null, testCard = TestCard.InsufficientFunds)
        assertEquals(listOf(TestCard.InsufficientFunds), steps.testCards)
    }

    @Test
    fun aCompleteThatThrowsAfterStripeConfirmsOnlyRetriesTheComplete() = runBlocking {
        val steps = FakeSteps(mutableListOf({ error("offline") }, { CompletePayloadDto() }))
        val payment = payment(steps)

        assertEquals(BalancePayment.Outcome.Confirming, payment.pay(purchase, null))
        assertTrue(payment.isAwaitingConfirmation(purchase))

        assertEquals(BalancePayment.Outcome.Settled(""), payment.pay(purchase, null))
        assertEquals(1, steps.collects)
        assertEquals(1, steps.presents)
        assertEquals(2, steps.completes)
        assertFalse(payment.isAwaitingConfirmation(purchase))
    }

    @Test
    fun aNullRefusalWithErrorsAndNoPurchaseMayHavePaid() = runBlocking {
        val steps = FakeSteps(mutableListOf({ CompletePayloadDto(refusal = null, errors = listOf(OperationError(message = "Stripe unreachable"))) }))
        val payment = payment(steps)

        assertEquals(BalancePayment.Outcome.Confirming, payment.pay(purchase, null))
        assertTrue(payment.isAwaitingConfirmation(purchase))
    }

    @Test
    fun aNullRefusalWithErrorsAndAPurchaseIsFinalAndForgets() = runBlocking {
        // The card was charged, but the gift card no longer covered its share.
        val steps = FakeSteps(
            mutableListOf({
                CompletePayloadDto(
                    refusal = null,
                    errors = listOf(OperationError(message = "Your gift card no longer covers its share")),
                    purchase = CollectPayloadDto.Purchase(balanceDue = 2000),
                )
            }),
        )
        val payment = payment(steps)

        assertEquals(BalancePayment.Outcome.Refused("Your gift card no longer covers its share"), payment.pay(purchase, null, giftCardCode = "GIFT-1234"))
        assertFalse(payment.isAwaitingConfirmation(purchase))
    }

    @Test
    fun aDefiniteRefusalForgetsThePurchase() = runBlocking {
        val steps = FakeSteps(mutableListOf({ CompletePayloadDto(refusal = "fulfillmentRefused", errors = listOf(OperationError(message = "Session full"))) }))
        val payment = payment(steps)

        assertEquals(BalancePayment.Outcome.Refused("Session full"), payment.pay(purchase, null))
        assertFalse(payment.isAwaitingConfirmation(purchase))
    }

    @Test
    fun aCleanCompleteSettlesWithTheBusinessName() = runBlocking {
        val steps = FakeSteps(mutableListOf({ CompletePayloadDto() }))

        assertEquals(BalancePayment.Outcome.Settled("Pulse"), payment(steps).pay(purchase, null))
    }

    @Test
    fun aFailedCollectionReadDoesNotCollect() = runBlocking {
        val steps = FakeSteps(collection = { error("offline") })

        assertEquals(BalancePayment.Outcome.Failed(null), payment(steps).pay(purchase, "pk_test", expectedCents = 5000))
        assertEquals(0, steps.collects)
        assertEquals(0, steps.presents)
    }

    @Test
    fun aChangedAmountDoesNotCollect() = runBlocking {
        val steps = FakeSteps()

        assertEquals(BalancePayment.Outcome.AmountChanged(5000, "cad"), payment(steps).pay(purchase, null, expectedCents = 4000))
        assertEquals(0, steps.collects)
    }

    @Test
    fun aBalanceNoLongerDueDoesNotCollect() = runBlocking {
        val steps = FakeSteps(collection = { BalanceCollectionDto(businessName = "Pulse", status = "paid", amountCents = 0) })

        assertEquals(BalancePayment.Outcome.Settled("Pulse", alreadySettled = true), payment(steps).pay(purchase, null, expectedCents = 5000))
        assertEquals(0, steps.collects)
    }

    @Test
    fun aGiftCardCoveringItAllSettlesWithoutStripe() = runBlocking {
        val steps = FakeSteps(collected = { CollectPayloadDto(checkoutSession = null, purchase = CollectPayloadDto.Purchase(balanceDue = 0)) })
        val payment = payment(steps)

        assertEquals(BalancePayment.Outcome.Settled("Pulse"), payment.pay(purchase, null, expectedCents = 5000, giftCardCode = " GIFT-1234 "))
        assertEquals(listOf<String?>("GIFT-1234"), steps.codes)
        assertEquals(0, steps.presents)
        assertEquals(0, steps.completes)
        assertFalse(payment.isAwaitingConfirmation(purchase))
    }

    @Test
    fun aGiftCardErrorFromCollectNamesTheField() = runBlocking {
        val steps = FakeSteps(collected = {
            throw OperationException(listOf(OperationError(field = listOf("$", "giftCardCode"), message = "That gift card is empty")))
        })

        assertEquals(
            BalancePayment.Outcome.Failed("That gift card is empty", field = "giftCardCode"),
            payment(steps).pay(purchase, null, expectedCents = 5000, giftCardCode = "EMPTY"),
        )
        assertEquals(0, steps.presents)
    }

    @Test
    fun anIntentForADifferentChargeIsNeverPresented() = runBlocking {
        // The buyer saw $30 due after a $20 gift card; the intent was minted for $50.
        val steps = FakeSteps(collected = {
            CollectPayloadDto(checkoutSession = CollectPayloadDto.Session("pi_secret", "acct_1", amount = 5000))
        })
        val payment = payment(steps)

        assertEquals(
            BalancePayment.Outcome.AmountChanged(5000, "cad"),
            payment.pay(purchase, null, expectedCents = 5000, giftCardCode = "GIFT-1234", expectedChargeCents = 3000),
        )
        assertEquals(1, steps.collects)
        assertEquals(0, steps.presents)
        assertFalse(payment.isAwaitingConfirmation(purchase))
    }

    @Test
    fun anIntentForTheShownChargeIsPresented() = runBlocking {
        val steps = FakeSteps(
            mutableListOf({ CompletePayloadDto() }),
            collected = { CollectPayloadDto(checkoutSession = CollectPayloadDto.Session("pi_secret", "acct_1", amount = 3000)) },
        )

        assertEquals(
            BalancePayment.Outcome.Settled("Pulse"),
            payment(steps).pay(purchase, null, expectedCents = 5000, giftCardCode = "GIFT-1234", expectedChargeCents = 3000),
        )
        assertEquals(1, steps.presents)
    }

    @Test
    fun theConfirmedSetSurvivesANewInstance() = runBlocking {
        val store = BalancePayment.InMemoryConfirmedStore()
        val first = FakeSteps(mutableListOf({ error("offline") }))
        assertEquals(BalancePayment.Outcome.Confirming, payment(first, store).pay(purchase, null))

        // A new screen (or a restarted app) reads the same store: it only confirms.
        val second = FakeSteps(mutableListOf({ CompletePayloadDto() }))
        val again = payment(second, store)
        assertTrue(again.isAwaitingConfirmation(purchase))
        assertEquals(BalancePayment.Outcome.Settled(""), again.pay(purchase, null))
        assertEquals(0, second.collects)
        assertEquals(0, second.presents)
        assertEquals(1, second.completes)
        assertTrue(store.load().isEmpty())
    }
}
