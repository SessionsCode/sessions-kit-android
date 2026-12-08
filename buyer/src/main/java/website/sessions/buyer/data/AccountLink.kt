package website.sessions.buyer.data

import java.net.URI

/**
 * An account page on the Sessions Go host that Sessions Go has a screen for:
 * the account home, what's booked, purchases, account settings, reviews and
 * alerts, and a business's own account, schedule and purchases
 * (`/@handle/account…`). These are the paths Go's verified intent filter claims
 * (the server's `ACCOUNT_LINK_COMPONENTS`);
 * every port reads the same shared test cases. Every other account
 * page stays on the web. The iOS twin is `AccountLink` in SessionsVerticals.
 */
enum class AccountLink(val segment: String?) {
    /** `/account`: the account tab. */
    Home(null),
    /** `/account/schedule`: My sessions. */
    Schedule("schedule"),
    /** `/account/purchases`: passes and purchases. */
    Purchases("purchases"),
    /** `/account/settings`: account settings. */
    Settings("settings"),
    /** `/account/reviews`: the person's reviews. */
    Reviews("reviews"),
    /** `/account/alerts`: the person's alerts. */
    Alerts("alerts");

    /** The fixture's name for it, as iPhone's raw value spells it. */
    val wire: String get() = name.replaceFirstChar { it.lowercase() }

    companion object {
        /** The account screen [url] opens, when it's one on one of [hosts]. */
        fun parse(url: String, hosts: List<String>): AccountLink? = target(url, hosts)?.first

        /**
         * The business whose own account [url] is (`/@handle/account…`), when it is one Go opens:
         * that business's account, not the Sessions-wide one.
         */
        fun businessHandle(url: String, hosts: List<String>): String? = target(url, hosts)?.second

        private fun target(url: String, hosts: List<String>): Pair<AccountLink, String?>? {
            val uri = runCatching { URI(url) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase()
            if (scheme != "https" && scheme != "http") return null
            val host = uri.host?.lowercase() ?: return null
            if (hosts.none { it.lowercase() == host }) return null
            var segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
            // A business's own account (`/@handle/account…`, what its emails and site link to):
            // the same screens, for its home, schedule and purchases. Its leagues stay on the web.
            val business = segments.firstOrNull()?.takeIf { it.startsWith("@") && it.length > 1 }?.drop(1)
            if (business != null) segments = segments.drop(1)
            if (segments.firstOrNull() != "account") return null
            val link = when (segments.size) {
                1 -> Home
                2 -> entries.firstOrNull { it.segment != null && it.segment == segments[1] }
                else -> null
            } ?: return null
            if (business != null && link !in BUSINESS_SCOPED) return null
            return link to business
        }

        /** The pages a business's own account has (`/@handle/account/<page>`). */
        private val BUSINESS_SCOPED = setOf(Home, Schedule, Purchases)
    }
}
