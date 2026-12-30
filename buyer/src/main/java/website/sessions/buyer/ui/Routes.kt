package website.sessions.buyer.ui

/**
 * The buyer screens' routes, shared by the white label and Sessions Go. Each
 * app's nav host registers the destinations it has: the white label's tabs
 * (home, schedule, products, account) or Go's business page, which hosts the
 * same screens for one business at a time.
 */
object Routes {
    const val HOME = "home"
    const val SCHEDULE = "schedule"
    /** The viewer's own bookings at one business — Go's account Schedule (Blueprint's tab has My bookings). */
    const val MY_SCHEDULE = "my_schedule"
    const val PRODUCTS = "products"
    const val ACCOUNT = "account"
    const val SETTINGS = "settings"
    /**
     * `book=true` opens the booking flow over the page once it loads (an agent's startBooking).
     * `title`, when the opener knows it, fills the top bar before the session loads.
     */
    const val SESSION = "session/{id}?book={book}&title={title}"
    const val ACCOUNT_SETTINGS = "account_settings"
    /** A studio's move to Sessions (`/@handle/keep-your-membership`): the member's Keep your membership step, inside that business. */
    const val KEEP_YOUR_MEMBERSHIP = "keep_your_membership"
    const val CHALLENGE = "challenge/{id}"
    /** A list's sessions as pages to swipe through, opened on one (`SessionPagesScreen`). */
    const val SESSION_PAGES = "session_pages/{id}"

    /** A session's page by id — global ids carry slashes, so the segment is encoded, as [challenge]'s is. */
    fun session(id: String, openBooking: Boolean = false, title: String? = null): String {
        val query = listOfNotNull(
            "book=true".takeIf { openBooking },
            title?.takeIf { it.isNotBlank() }?.let { "title=${android.net.Uri.encode(it)}" },
        )
        return "session/${android.net.Uri.encode(id)}" + if (query.isEmpty()) "" else query.joinToString("&", prefix = "?")
    }
    /** [ids]' pages, opened on [id]; the list is handed over in memory (`SessionPages.handOff`). */
    fun sessionPages(id: String) = "session_pages/${android.net.Uri.encode(id)}"
    /** A challenge's page by id — global ids carry slashes, so the segment is encoded. */
    fun challenge(id: String) = "challenge/${android.net.Uri.encode(id)}"
}
