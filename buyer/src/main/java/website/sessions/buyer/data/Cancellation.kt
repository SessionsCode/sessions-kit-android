package website.sessions.buyer.data

import androidx.annotation.StringRes
import website.sessions.buyer.R
import website.sessions.core.util.UiText

/** `Booking.cancellationPreview`: what cancelling would do to the payment. */
data class CancellationPreview(
    val refundAmount: Int,
    val penaltyAmount: Int,
    val billedFeeAmount: Int,
    val forfeitedCredits: Int,
    val withinWindow: Boolean,
    val restoredCredits: Int,
    /** Some of the refund goes back onto a gift card. */
    val restoresGiftCard: Boolean,
    /** Where the money goes back to (`refundBreakdown` rows with an amount): `stripe`, `giftCard`, `external`. */
    val refundSources: List<String> = emptyList(),
) {
    internal enum class Decision { FullRefund, PartialRefund, NoRefund }

    companion object {
        /**
         * [refundSources] for a breakdown: one source per place the money goes back to, the web's
         * `mergeRefundDestinations`. A party bought in two charges to the same card comes back as
         * one share per charge, which to the buyer is one refund to that card, not a split.
         */
        fun refundSources(shares: List<RefundShare>): List<String> {
            val seen = mutableSetOf<String>()
            return shares.filter { it.amount > 0 }
                .filter { share -> refundDestinationKey(share)?.let(seen::add) ?: true }
                .map { it.source }
        }
    }

    /** The web's `refundDecisionFor`. */
    internal val decision: Decision
        get() = when {
            refundAmount <= 0 -> if (restoredCredits > 0) Decision.FullRefund else Decision.NoRefund
            withinWindow && penaltyAmount == 0 -> Decision.FullRefund
            else -> Decision.PartialRefund
        }
}

/**
 * The confirmation copy before a buyer cancels a booking or leaves a waitlist,
 * built line by line the way the web's session sheet builds it. The same cases
 * as the iOS `CancellationNotice`. Returns [UiText] so the screen resolves it
 * in the person's language.
 */
object CancellationNotice {
    /** "Cancel Spin 45"; "Leave waitlist" for someone on the waitlist, which is what happens. */
    fun title(sessionName: String, onWaitlist: Boolean = false): UiText =
        if (onWaitlist) UiText.Res(R.string.session_cancel_leave_waitlist) else UiText.Res(R.string.session_cancel_title, sessionName)

    /** "Cancel booking" / "Leave waitlist". */
    fun action(onWaitlist: Boolean): UiText =
        UiText.Res(if (onWaitlist) R.string.session_cancel_leave_waitlist else R.string.session_cancel_action)

    /** The toast after a confirmed cancel: "Cancelled Spin 45" / "Left the waitlist for Spin 45". */
    fun success(sessionName: String, onWaitlist: Boolean): UiText =
        UiText.Res(if (onWaitlist) R.string.session_cancel_success_waitlist else R.string.session_cancel_success, sessionName)

    /** The critical toast when the cancel didn't go through. */
    fun failure(sessionName: String, onWaitlist: Boolean): UiText =
        UiText.Res(if (onWaitlist) R.string.session_cancel_failure_waitlist else R.string.session_cancel_failure, sessionName)

    /**
     * What cancelling does to the payment, in one line under the booking menu's Cancel, before the
     * buyer opens the confirmation: "Past the refund cutoff — no refund", "We'll refund $54.62 to
     * your card", "We'll add the credit back to your pass". The web booking page's
     * `cancelCardSubtitle`, and the iOS `CancellationNotice.entryDetail`. Null on a waitlist
     * (nothing was charged) and for a free place, which has no refund to rule out.
     */
    fun entryDetail(
        onWaitlist: Boolean,
        preview: CancellationPreview?,
        paidSomething: Boolean,
        fundedByMembership: Boolean,
        fundedByPass: Boolean,
        money: (Int) -> String,
    ): UiText? {
        if (onWaitlist) return null
        val creditRestored = UiText.Res(
            if (fundedByMembership) R.string.session_cancel_entry_membership_restored else R.string.session_cancel_entry_pass_restored,
        )
        preview ?: return creditRestored.takeIf { fundedByMembership || fundedByPass }
        // An unlimited membership spends nothing on a place, so cancelling returns nothing and forfeits nothing.
        if (fundedByMembership && preview.refundAmount <= 0 && preview.restoredCredits == 0 && preview.forfeitedCredits == 0) {
            return UiText.Res(R.string.session_cancel_entry_membership_unaffected)
        }
        fun refund(): UiText = UiText.Res(
            when {
                preview.refundSources.size > 1 -> R.string.session_cancel_entry_refund_split
                preview.refundSources == listOf("giftCard") -> R.string.session_cancel_entry_refund_gift_card
                // Collected outside Sessions (a box-office sale): it goes back the way it came.
                preview.refundSources == listOf("external") -> R.string.session_cancel_entry_refund_external
                else -> R.string.session_cancel_entry_refund
            },
            money(preview.refundAmount),
        )
        return when (preview.decision) {
            CancellationPreview.Decision.FullRefund ->
                if (preview.refundAmount > 0) refund() else creditRestored.takeIf { preview.restoredCredits > 0 }
            CancellationPreview.Decision.PartialRefund -> refund()
            CancellationPreview.Decision.NoRefund ->
                UiText.Res(R.string.session_cancel_entry_no_refund).takeIf { paidSomething }
        }
    }

    /** The body's sentences, in order; the screen joins them with spaces. */
    fun message(
        sessionName: String,
        onWaitlist: Boolean,
        preview: CancellationPreview?,
        purchaseTotal: Int?,
        fundedByMembership: Boolean,
        hasReservedCard: Boolean = false,
        money: (Int) -> String,
    ): List<UiText> {
        if (onWaitlist) {
            return listOfNotNull(
                UiText.Res(R.string.session_cancel_waitlist, sessionName),
                UiText.Res(R.string.session_cancel_waitlist_card).takeIf { hasReservedCard },
            )
        }
        preview ?: return listOf(UiText.Res(R.string.session_cancel_generic, sessionName))
        val parts = mutableListOf<UiText>(UiText.Res(R.string.session_cancel_released, sessionName))
        when (preview.decision) {
            CancellationPreview.Decision.FullRefund ->
                if (preview.refundAmount > 0) parts += UiText.Res(R.string.session_cancel_refund, money(preview.refundAmount))
            CancellationPreview.Decision.PartialRefund -> parts +=
                if (preview.penaltyAmount > 0) {
                    UiText.Res(R.string.session_cancel_refund_fee, money(preview.penaltyAmount), money(preview.refundAmount))
                } else {
                    UiText.Res(R.string.session_cancel_refund, money(preview.refundAmount))
                }
            CancellationPreview.Decision.NoRefund ->
                if ((purchaseTotal ?: 0) > 0) parts += UiText.Res(R.string.session_cancel_no_refund)
        }
        if (preview.restoresGiftCard) parts += UiText.Res(R.string.session_cancel_gift_card)
        if (preview.restoredCredits > 0) {
            parts += UiText.Res(if (fundedByMembership) R.string.session_cancel_membership_restored else R.string.session_cancel_pass_restored)
        } else if (preview.forfeitedCredits > 0) {
            parts += UiText.Res(R.string.session_cancel_credit_forfeited)
        }
        if (preview.billedFeeAmount > 0) parts += UiText.Res(R.string.session_cancel_fee_billed, money(preview.billedFeeAmount))
        return parts
    }
}

/** "Few left" / "1 left" / "Sold out" / "Waitlist", as the web's session tags read. */
object AvailabilityLabels {
    @StringRes
    fun label(availability: String?, waitlistEnabled: Boolean, hasOwnPlace: Boolean): Int? = when (availability) {
        "soldOut" -> if (waitlistEnabled && !hasOwnPlace) R.string.session_tag_waitlist else R.string.session_tag_sold_out
        "lastSpot" -> R.string.session_tag_last_spot
        "fewLeft" -> R.string.session_tag_few_left
        else -> null
    }

    fun isStrong(availability: String?) = availability == "soldOut" || availability == "lastSpot"
}

/**
 * Which place a refund share goes back to, the web's `mergeRefundDestinations` key: shares with the
 * same key are one refund. The same card (brand and last four), the same gift card, or money handed
 * back outside Sessions; null for a share that doesn't name its card or gift card, which stays on
 * its own, because two unnamed cards are not one destination. Cancel's refund line and Update
 * booking's both read it.
 */
internal fun refundDestinationKey(share: RefundShare): String? = when {
    share.cardLast4 != null -> "${share.source}:card:${share.cardBrand.orEmpty()}:${share.cardLast4}"
    share.source == "giftCard" -> share.giftCardCode?.let { "giftCard:$it" }
    share.cardBrand != null || share.source == "stripe" -> null
    else -> share.source
}
