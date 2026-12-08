package website.sessions.buyer.core.env

/**
 * The Sessions Go host — serves the public GraphQL API, the public web pages,
 * and the Digital Asset Links document consumed by passkey sign-in. One host
 * across the board, mirroring the iOS `AppEnvironment`.
 */
data class AppEnvironment(
    val host: String,
    /**
     * A PR preview's `?debug=` token, which routes every API request to that
     * branch's preview worker. Only a debug build sets one; see [website.sessions.core.env.DebugLaunch].
     */
    val previewToken: String? = null,
) {
    /** Domain that must match the assetlinks.json served at [host]. */
    val webcredentialsDomain: String get() = host

    /**
     * Public customer-facing GraphQL endpoint. Carries `?debug=` on the URL
     * itself when [previewToken] is set, so the branch is re-asserted per
     * request — the app sends no cookie to hold it.
     */
    val rootGraphQlEndpoint: String get() = "https://$host/api/graphql" +
        (previewToken?.let { "?debug=${java.net.URLEncoder.encode(it, "UTF-8")}" } ?: "")

    /**
     * The bot challenge a guest checkout loads in a web view: the provider only
     * validates on Sessions' own hosts. See `NativeBotChallengePage` (web).
     */
    fun botChallengeUrl(siteKey: String): String =
        "https://$host/native/bot-challenge?siteKey=${java.net.URLEncoder.encode(siteKey, "UTF-8")}"

    /** Canonical public page for a business handle. */
    fun businessUrl(handle: String): String = "https://$host/$handle"

    companion object {
        val Production = AppEnvironment("go.sessions.website")
        val Development = AppEnvironment("go.sessions.dev")
    }
}
