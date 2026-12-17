package website.sessions.buyer.ui.account

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A gift card link (`/@handle/redeem/gift-card/<CODE>`) the app was opened with: the business's
 * account opens its Redeem a gift card sheet with the code filled in, once — never applied until
 * the person confirms. Held here, not in a route, so Sessions Go, Blueprint and Sessions Kit can
 * each set it before showing that business's account; the account whose business [Target.handle]
 * names takes it.
 */
object PendingGiftCardRedeem {
    /** The business it was for and the code ("" when the link carried none, or one that isn't). */
    data class Target(val handle: String, val code: String)

    val target = MutableStateFlow<Target?>(null)

    /** Takes the pending code when it is for [handle]; null otherwise, leaving it for its own account. */
    fun take(handle: String): String? {
        val pending = target.value ?: return null
        if (!pending.handle.equals(handle, ignoreCase = true)) return null
        target.value = null
        return pending.code
    }
}
