package website.sessions.buyer.data

import java.net.URI
import java.net.URLDecoder

/**
 * A studio's Keep your membership link (`/@<handle>/keep-your-membership`, a trailing slash
 * allowed): what its migration emails send a signed-in member, where they confirm the card that
 * pays for the membership moving to Sessions. Sessions Go opens its screen; the white label only
 * for its own business. The signed-out invite (`/auth/migration-invite/<token>`) signs in on the
 * web, so it isn't one. iPhone's `KeepYourMembershipLink`; both read the shared
 * `keep-your-membership-link-cases.json`.
 */
object KeepYourMembershipLink {
    /** The link's path segment after the business's handle. */
    const val SEGMENT = "keep-your-membership"

    /**
     * The (percent-decoded) handle of the business whose Keep your membership step [url] opens, on
     * one of [hosts]; null for any other URL.
     */
    fun parse(url: String, hosts: List<String>): String? {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return null
        val host = uri.host ?: return null
        if (hosts.none { it.equals(host, ignoreCase = true) }) return null
        val raw = uri.rawPath.orEmpty()
        // One trailing slash is the same page; anything deeper isn't.
        val path = raw.removeSuffix("/")
        val segments = path.split('/').drop(1)
        if (raw.isEmpty() || segments.size != 2 || segments.any { it.isEmpty() }) return null
        val (first, second) = segments
        if (!first.startsWith("@") || first.length < 2 || second != SEGMENT) return null
        // A path segment: `+` is a plus there, not a space.
        val handle = runCatching { URLDecoder.decode(first.drop(1).replace("+", "%2B"), "UTF-8") }.getOrNull()
        return handle?.takeIf { it.isNotBlank() }
    }
}
