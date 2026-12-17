package website.sessions.buyer.data

import android.content.Context
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.model.Id
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Settles what an order still owes: `collectPurchaseBalance` mints the intent
 * (less any gift card's share), Stripe's sheet confirms it on the business's
 * account, and `completePurchase` records it. The Android twin of
 * `BalancePayment` in SessionsVerticals, and the web's pay page.
 *
 * Before every collect the balance is read again: a failed read collects
 * nothing, a balance no longer due is already settled, and one whose amount
 * moved since the buyer saw it is not charged (they check it and pay again).
 *
 * Once Stripe has confirmed a payment the purchase is remembered in
 * [ConfirmedStore] — on disk in the app, so a restart can't send the buyer
 * through Stripe again — until `completePurchase` gives a definite answer. A
 * retry then runs only `completePurchase`, never `collectPurchaseBalance`
 * again, which would mint a second intent and could charge twice. A failed
 * request, or a null refusal with errors and no purchase (the schema's "may
 * have paid"), keeps it remembered and reads as [Outcome.Confirming].
 */
class BalancePayment(private val steps: Steps, private val store: ConfirmedStore) {
    /** The four requests a payment makes, so a test can stand in for them. */
    interface Steps {
        /** Throws when the read fails. */
        suspend fun collection(purchaseId: Id): BalanceCollectionDto?
        suspend fun collect(purchaseId: Id, giftCardCode: String?): CollectPayloadDto
        /** [testCard] is what a test-mode business's intent is confirmed with, in place of a card form. */
        suspend fun present(clientSecret: String, publishableKey: String, stripeAccountId: String?, testCard: TestCard): PaymentSheetResult
        suspend fun complete(purchaseId: Id): CompletePayloadDto
    }

    /** The purchases Stripe confirmed and the server hasn't recorded, by id. */
    interface ConfirmedStore {
        fun load(): Set<String>
        fun save(ids: Set<String>)
    }

    class InMemoryConfirmedStore : ConfirmedStore {
        private var ids: Set<String> = emptySet()
        override fun load() = ids
        override fun save(ids: Set<String>) { this.ids = ids }
    }

    /** SharedPreferences `<storagePrefix>sessions.balance_payment`, key `confirmed`. */
    class PreferencesConfirmedStore(context: Context, storagePrefix: String = "") : ConfirmedStore {
        private val prefs = context.applicationContext.getSharedPreferences(storagePrefix + "sessions.balance_payment", Context.MODE_PRIVATE)
        override fun load(): Set<String> = prefs.getStringSet("confirmed", null)?.toSet().orEmpty()
        override fun save(ids: Set<String>) { prefs.edit().putStringSet("confirmed", ids).apply() }
    }

    /** What Stripe's sheet reported. */
    sealed interface PaymentSheetResult {
        data object Completed : PaymentSheetResult
        data object Canceled : PaymentSheetResult
        data class Failed(val message: String?) : PaymentSheetResult
    }

    sealed interface Outcome {
        /** Nothing is owed any more. */
        data class Settled(val businessName: String, val alreadySettled: Boolean = false) : Outcome
        /** Stripe confirmed, but the order isn't recorded yet; a retry only confirms. */
        data object Confirming : Outcome
        /** A definite no: refused, the payment didn't succeed, or part is still owed. Reload. */
        data class Refused(val message: String?) : Outcome
        /** Nothing was charged: an error before Stripe, or a failed sheet. [field] names a bad input. */
        data class Failed(val message: String?, val field: String? = null) : Outcome
        /** What's owed moved since the buyer saw it; nothing was charged. */
        data class AmountChanged(val amountCents: Int, val currency: String) : Outcome
        data object Canceled : Outcome
    }

    private val presenting = MutableStateFlow(false)

    /**
     * True while Stripe's own sheet stands over the pay sheet — never for a test-mode business,
     * whose test card confirms without one: the pay sheet's progress line steps aside meanwhile.
     */
    val isPresentingPayment: StateFlow<Boolean> = presenting.asStateFlow()

    /** Whether [purchaseId] was paid through Stripe and only needs confirming. */
    fun isAwaitingConfirmation(purchaseId: Id) = synchronized(lock) { purchaseId.raw in store.load() }

    /**
     * Pays [purchaseId]'s balance, [giftCardCode]'s share first. [expectedCents]
     * is the balance the buyer saw; a different balance isn't collected.
     * [expectedChargeCents] is what they saw the card would be charged (the
     * balance less the gift card's credit); an intent minted for any other
     * amount is never presented (it is left to expire).
     */
    suspend fun pay(
        purchaseId: Id,
        publishableKey: String?,
        expectedCents: Int? = null,
        giftCardCode: String? = null,
        expectedChargeCents: Int? = expectedCents,
        testCard: TestCard = TestCard.Success,
    ): Outcome {
        if (isAwaitingConfirmation(purchaseId)) return complete(purchaseId, businessName = "")
        val collection = try {
            steps.collection(purchaseId)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            null
        } ?: return Outcome.Failed(null)
        if (collection.status != "due") return Outcome.Settled(collection.businessName, alreadySettled = true)
        if (expectedCents != null && collection.amountCents != expectedCents) {
            return Outcome.AmountChanged(collection.amountCents, collection.currency)
        }
        val business = collection.businessName
        val collected = try {
            steps.collect(purchaseId, giftCardCode?.trim()?.ifEmpty { null })
        } catch (e: OperationException) {
            val error = e.errors.firstOrNull()
            return Outcome.Failed(error?.message, error?.field?.lastOrNull())
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            return Outcome.Failed(null)
        }
        val session = collected.checkoutSession
            ?: return if ((collected.purchase?.balanceDue ?: 0) <= 0) Outcome.Settled(business) else Outcome.Failed(null)
        val charge = session.amount
        if (charge != null && expectedChargeCents != null && charge != expectedChargeCents) {
            return Outcome.AmountChanged(charge, collection.currency)
        }
        val key = collection.stripePublishableKey ?: publishableKey ?: return Outcome.Failed(null)
        val showsSheet = !TestCard.isTestMode(key)
        if (showsSheet) presenting.value = true
        val presented = try {
            steps.present(session.clientSecret, key, session.stripeAccountId, testCard)
        } finally {
            if (showsSheet) presenting.value = false
        }
        when (val sheet = presented) {
            PaymentSheetResult.Completed -> remember(purchaseId)
            PaymentSheetResult.Canceled -> return Outcome.Canceled
            is PaymentSheetResult.Failed -> return Outcome.Failed(sheet.message)
        }
        return complete(purchaseId, business)
    }

    private suspend fun complete(purchaseId: Id, businessName: String): Outcome {
        val result = try {
            steps.complete(purchaseId)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            return Outcome.Confirming
        }
        return when {
            result.refusal == "fulfillmentRefused" || result.refusal == "paymentNotSucceeded" -> {
                forget(purchaseId)
                Outcome.Refused(result.errors.firstOrNull()?.message)
            }
            result.refusal == null && result.errors.isEmpty() -> {
                forget(purchaseId)
                Outcome.Settled(businessName)
            }
            // The card was charged and recorded, but the gift card no longer
            // covered its share: final, and that part is still owed.
            result.refusal == null && result.purchase != null -> {
                forget(purchaseId)
                Outcome.Refused(result.errors.firstOrNull()?.message)
            }
            else -> Outcome.Confirming
        }
    }

    private fun remember(purchaseId: Id) = synchronized(lock) { store.save(store.load() + purchaseId.raw) }

    private fun forget(purchaseId: Id) = synchronized(lock) { store.save(store.load() - purchaseId.raw) }

    private companion object {
        val lock = Any()
    }
}

/**
 * The held gift cards a balance tries, best first, when the buyer has applied none: the one a
 * checkout would offer for [balanceCents] ([HeldGiftCard.preferred]), then the rest, fullest first.
 * Each is tried once, the first the server takes stays applied — so one from another business,
 * which it refuses, never loops.
 */
fun heldGiftCardsToTry(cards: List<HeldGiftCard>, balanceCents: Int): List<HeldGiftCard> {
    if (balanceCents <= 0) return emptyList()
    val preferred = HeldGiftCard.preferred(cards, balanceCents) ?: return emptyList()
    return listOf(preferred) + cards.filter { it.id != preferred.id }.sortedByDescending { it.balance }
}

/**
 * How an applied gift card code reads: a held card's by its last four ("•••• 32J4"), never in
 * full; a code the buyer typed as they typed it.
 */
fun appliedGiftCardLabel(code: String, held: List<HeldGiftCard>): String =
    held.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }?.let { "•••• ${it.last4}" } ?: code
