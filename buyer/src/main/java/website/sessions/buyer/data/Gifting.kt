package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import java.time.Instant

/** `ProductPurchaseRules.gifting`: whether a product can be bought for someone else. */
enum class Gifting {
    Disabled, Optional, Required;

    companion object {
        fun from(wire: String?) = when (wire) {
            "optional" -> Optional
            "required" -> Required
            else -> Disabled
        }
    }
}

/**
 * A gifted product's recipient (`ProductPurchaseGiftInput`). [scheduledSendAt]
 * is when the gift email goes out; null sends it as soon as the order completes.
 */
data class GiftRecipient(
    val name: String,
    val email: String,
    val message: String?,
    val scheduledSendAt: Instant? = null,
)

/**
 * `ProductPurchaseGiftInput` on the wire. A gift sent now leaves
 * `scheduledSendAt` out (the client's `explicitNulls = false`), as the web's
 * does; a scheduled one sends the instant in UTC (`2026-10-21T13:00:00Z`).
 */
@Serializable internal data class ProductGiftInput(
    val recipientName: String,
    val recipientEmail: String,
    val message: String? = null,
    val scheduledSendAt: String? = null,
)

internal fun GiftRecipient.toInput() = ProductGiftInput(
    recipientName = name.trim(),
    recipientEmail = email.trim(),
    message = message?.ifBlank { null },
    scheduledSendAt = scheduledSendAt?.toString(),
)
