package website.sessions.kit

import java.net.URI

/** The links [SessionsKit.handle] reads that the buyer screens' own parsers don't: a session's. */
internal object KitLinks {
    /**
     * The session a link to one of [business]'s sessions names —
     * `https://go.sessions.website/@<business>/schedule/<id>`, as the web's
     * session sheet links itself (iOS's `KitLink.sessionID`) — as a global
     * id. Null for anything else: another host, another business, another page.
     */
    fun sessionId(url: String, host: String, business: String): String? {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return null
        if (!uri.host.equals(host, ignoreCase = true)) return null
        val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
        if (segments.size != 3) return null
        if (!segments[0].equals("@$business", ignoreCase = true) || segments[1] != "schedule") return null
        return globalId("Session", segments[2])
    }

    /** A raw id as its global `gid://Sessions/<type>/<id>`; a global one is kept. */
    fun globalId(type: String, raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("gid://")) trimmed else "gid://Sessions/$type/$trimmed"
    }
}
