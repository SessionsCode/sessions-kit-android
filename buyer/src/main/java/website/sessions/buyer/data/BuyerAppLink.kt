package website.sessions.buyer.data

import java.net.URI
import java.net.URLDecoder

/**
 * A link to the Sessions Go host that opens a native screen: a team invite or
 * a family invite. These are the shapes the verified intent filter in
 * `AndroidManifest.xml` claims and the generated `assetlinks.json` grants
 * (the server's native app list); every port reads the same shared test
 * cases. A claimed link that
 * parses to null is one no screen can read, and `MainActivity` opens it in the
 * browser. The iOS twin is `BuyerAppLink` in SessionsVerticals.
 */
sealed interface BuyerAppLink {
    /** `/teams/invite/<token>` or `/@handle/teams/invite/<token>`. */
    data class TeamInvite(val token: String) : BuyerAppLink

    /** `/account/family/accept?invite=<token>`. */
    data class FamilyInvite(val token: String) : BuyerAppLink

    companion object {
        /** The native screen [url] opens, when it's a link on one of [hosts]. */
        fun parse(url: String, hosts: List<String>): BuyerAppLink? {
            TeamInviteLink.token(url, hosts)?.let { return TeamInvite(it) }
            FamilyInviteLink.token(url, hosts)?.let { return FamilyInvite(it) }
            return null
        }
    }
}

/**
 * Reads a family invite out of the accept page's link,
 * `/account/family/accept?invite=<token>`: where the co-guardian invite
 * email's sign-in link lands, and what a forwarded copy of it points at.
 */
object FamilyInviteLink {
    private const val PATH = "/account/family/accept"

    fun token(url: String, hosts: List<String>): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return null
        val host = uri.host?.lowercase() ?: return null
        if (hosts.none { it.lowercase() == host }) return null
        if (uri.path != PATH && uri.path != "$PATH/") return null
        return uri.rawQuery.orEmpty().split('&')
            .firstNotNullOfOrNull { pair ->
                val name = pair.substringBefore('=')
                if (name != "invite" || '=' !in pair) return@firstNotNullOfOrNull null
                runCatching { URLDecoder.decode(pair.substringAfter('='), "UTF-8") }.getOrNull()
            }
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }
}
