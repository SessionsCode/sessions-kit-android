package website.sessions.buyer.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * What a business's Schedule should open filtered to, asked for by its home
 * page: an activity's card or a hero call to action opens the Schedule on that
 * activity, an instructor's card on that instructor, as the web's
 * `/schedule?activity=` and `?staff=` do. Keyed by handle and taken once, so
 * the white label's Schedule tab and Go's pushed Schedule both pick it up.
 */
class ScheduleRequests {
    /**
     * Open on these, by name as the filter sheet keeps them; with neither,
     * on today with nothing filtered out (a "Today" call to action).
     */
    data class Request(val activity: String? = null, val instructor: String? = null)

    private val flows = mutableMapOf<String, MutableStateFlow<Request?>>()

    private fun mutable(handle: String): MutableStateFlow<Request?> =
        synchronized(flows) { flows.getOrPut(handle.lowercase()) { MutableStateFlow(null) } }

    /** The request waiting at [handle], if any. */
    fun flow(handle: String): StateFlow<Request?> = mutable(handle)

    fun request(handle: String, request: Request) {
        mutable(handle).value = request
    }

    /** Marks [request] taken, unless a newer one has replaced it. */
    fun consume(handle: String, request: Request) {
        mutable(handle).compareAndSet(request, null)
    }
}
