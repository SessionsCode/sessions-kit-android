package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.execute
import website.sessions.core.model.Id
import website.sessions.core.util.rethrowIfCancellation

/**
 * A gift card the signed-in buyer holds at a business — claimed from a gift email or redeemed by
 * code — that can pay for a checkout there. Checkout settles gift cards by code, so [code] is kept
 * to send as `giftCardCode`; a screen only ever shows its last four. The web's `HeldGiftCard`
 * (`packages/ui-compositions/payment/heldGiftCards.ts`) and iPhone's.
 */
data class HeldGiftCard(
    val id: Id,
    val code: String,
    val balance: Int,
    val createdAt: String,
) {
    /** "32J4": what a row shows of its code (the trailing group of `TL3F-73JH-R4N2-32J4`). */
    val last4: String get() = code.trim().split('-').lastOrNull { it.isNotEmpty() }?.takeLast(4) ?: code.takeLast(4)

    /** What this card pays of [total], and what it leaves for a card: it draws up to its balance. */
    fun split(total: Int): HeldGiftCardSplit {
        val whole = total.coerceAtLeast(0)
        val covered = minOf(balance, whole)
        return HeldGiftCardSplit(covered = covered, remainder = whole - covered)
    }

    companion object {
        /**
         * The one held gift card a checkout offers — an order takes a single `giftCardCode`: the
         * oldest that covers the whole [total], as the session checkout picks, else the one with the
         * most left, so the card is charged as little as it can be.
         */
        fun preferred(cards: List<HeldGiftCard>, total: Int): HeldGiftCard? =
            cards.firstOrNull { it.balance >= total } ?: cards.maxByOrNull { it.balance }
    }
}

data class HeldGiftCardSplit(val covered: Int, val remainder: Int)

internal object HeldGiftCardsDocuments {
    const val NAME = "HeldGiftCards"

    /**
     * The viewer's live entitlements, for the gift cards among them a checkout can pay with —
     * filtered to one business on the device, as Blueprint's account reads `Me.entitlements`.
     * The same document iPhone sends.
     */
    const val DOCUMENT = """
    query HeldGiftCards {
      me {
        entitlements {
          id
          kind
          status
          balanceRemaining
          giftCardCode
          createdAt
          owner { business { id } }
        }
      }
    }
    """
}

@Serializable internal data class HeldGiftCardsData(val me: HeldGiftCardsMe? = null)
@Serializable internal data class HeldGiftCardsMe(val entitlements: List<HeldGiftCardEntitlement> = emptyList())
@Serializable internal data class HeldGiftCardEntitlement(
    val id: Id,
    val kind: String,
    val status: String,
    val balanceRemaining: Int? = null,
    val giftCardCode: String? = null,
    val createdAt: String,
    val owner: HeldGiftCardOwner,
)
@Serializable internal data class HeldGiftCardOwner(val business: HeldGiftCardBusiness)
@Serializable internal data class HeldGiftCardBusiness(val id: Id)

/**
 * The gift cards held at [business] that can still pay: live, with a code and a balance, oldest
 * first. Null [business] keeps every business's, for a screen that doesn't know whose order it is.
 */
internal fun HeldGiftCardsData.heldAt(business: Id?): List<HeldGiftCard> =
    (me?.entitlements ?: emptyList())
        .filter { business == null || it.owner.business.id == business }
        .mapNotNull { entitlement ->
            val code = entitlement.giftCardCode?.trim().orEmpty()
            val balance = entitlement.balanceRemaining ?: 0
            if (!entitlement.kind.equals("giftCard", ignoreCase = true)) return@mapNotNull null
            if (!entitlement.status.equals("active", ignoreCase = true)) return@mapNotNull null
            if (code.isEmpty() || balance <= 0) return@mapNotNull null
            HeldGiftCard(entitlement.id, code, balance, entitlement.createdAt)
        }
        .sortedWith(compareBy({ it.createdAt }, { it.id.raw }))

/** The `__typename` of a held gift card in a session's payment options. */
internal const val GIFT_CARD_PAYMENT_OPTION = "GiftCardPaymentOption"

/**
 * The gift card a session's payment options offer (`GiftCardPaymentOption`): the server lists at
 * most one, its holder's oldest that covers one place. Null without one, or one with no code or
 * nothing left, which checkout couldn't settle.
 */
internal fun heldGiftCardOption(options: List<CreditOptionDto>): HeldGiftCard? {
    val entitlement = options.firstOrNull { it.typename == GIFT_CARD_PAYMENT_OPTION }?.entitlement ?: return null
    val code = entitlement.giftCardCode?.trim().orEmpty()
    val balance = entitlement.balanceRemaining ?: 0
    if (code.isEmpty() || balance <= 0) return null
    return HeldGiftCard(entitlement.id, code, balance, createdAt = "")
}

@Serializable private class HeldGiftCardsVars

/**
 * The gift cards the signed-in viewer holds at [business] (any business's when null) that can
 * still pay, oldest first. Empty signed out, or when the read fails: the card stays the way to pay.
 */
internal suspend fun GraphQlClient.heldGiftCards(business: Id?): List<HeldGiftCard> = try {
    execute<HeldGiftCardsVars, HeldGiftCardsData>(HeldGiftCardsDocuments.NAME, HeldGiftCardsDocuments.DOCUMENT, HeldGiftCardsVars())
        .heldAt(business)
} catch (error: Exception) {
    error.rethrowIfCancellation()
    emptyList()
}
