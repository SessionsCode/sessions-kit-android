package website.sessions.buyer.ui

import androidx.compose.runtime.compositionLocalOf
import website.sessions.buyer.data.BusinessChrome

/**
 * The business the screens below are about. The white label provides its one
 * pinned business at the root; Sessions Go provides each business it opens
 * around that business's page and the screens pushed from it, and nothing
 * around its cross-business tabs (My Sessions, Settings), where [handle] is
 * null and account screens list every business.
 */
data class BusinessScope(
    val handle: String?,
    /** Name, brand, currency, time zone and vocabulary, once loaded. */
    val chrome: BusinessChrome?,
) {
    /** The business a business-only screen (its schedule, a session) is about. */
    val requireHandle: String
        get() = checkNotNull(handle) { "A business screen was shown outside a business" }
}

val LocalBusiness = compositionLocalOf { BusinessScope(handle = null, chrome = null) }

/**
 * Opens a business's own page from a screen about it — "More from <business>" on a session. Sessions
 * Go provides it (it pushes business pages); the white label, pinned to its one business, doesn't,
 * and its screens go to the business's schedule instead.
 */
val LocalOpenBusinessPage = compositionLocalOf<((handle: String) -> Unit)?> { null }
