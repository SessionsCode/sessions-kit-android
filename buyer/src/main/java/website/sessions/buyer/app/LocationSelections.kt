package website.sessions.buyer.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The location the buyer picked in each business's location switcher
 * (per-location pages), keyed by handle; null is "All locations", the
 * default. One store so the white label's Home and Schedule tabs, and Sessions
 * Go's business page and the schedule pushed from it, follow the same pick.
 * It lives for the process, like the web's `/locations/<slug>` lives in the tab.
 */
class LocationSelections {
    private val flows = mutableMapOf<String, MutableStateFlow<String?>>()

    private fun mutable(handle: String): MutableStateFlow<String?> =
        synchronized(flows) { flows.getOrPut(handle.lowercase()) { MutableStateFlow(null) } }

    /** The selected location id for [handle]; null for all locations. */
    fun flow(handle: String): StateFlow<String?> = mutable(handle)

    /** Selects [locationId] at [handle], or all locations when null. */
    fun select(handle: String, locationId: String?) {
        mutable(handle).value = locationId
    }
}
