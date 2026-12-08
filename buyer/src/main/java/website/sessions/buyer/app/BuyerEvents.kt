package website.sessions.buyer.app

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What the buyer screens tell their host as it happens: a place booked, a
 * product bought. Sessions Kit hands them to the business's app as
 * `onBooked` / `onPurchased`, as the web embeds fire their `sessions:*`
 * events; the apps listen through `AskForNotificationsAfterPurchase`, which
 * passes each event on to the listener above it.
 */
interface BuyerEvents {
    /**
     * A place landed at [sessionId] — booked, or on its waitlist
     * ([isWaitlisted]). [bookingId] when the screen knows it.
     */
    fun booked(sessionId: String, bookingId: String?, title: String, startsAt: java.time.Instant?, isWaitlisted: Boolean) {}

    /** A product checkout completed for [productId]. */
    fun purchased(productId: String, productName: String) {}

    /** Listens to nothing. */
    object None : BuyerEvents
}

/** The [BuyerEvents] below here. */
val LocalBuyerEvents = staticCompositionLocalOf<BuyerEvents> { BuyerEvents.None }
