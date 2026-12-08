package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.net.URI
import java.net.URLDecoder

/**
 * Marketing attribution — the Kotlin twin of the web's
 * attribution rules and swift-core's capture. Every link that
 * reaches the app (an app link, a push notification's URL, the debug
 * `-deepLink`) passes through [AttributionStore.capture]; a link that carries a
 * campaign (`utm_source` / `utm_medium` / `utm_campaign`) or an ad click ID is
 * kept as the buyer's first touch (once, 90 days) and last touch (always
 * replaced, 30 days). Each `checkout` sends both back as its `attribution`
 * variable; the server classifies them.
 */

/** `AttributionTouchInput`. Null fields are left out (the client's `explicitNulls = false`). */
@Serializable
data class AttributionTouch(
    val source: String? = null,
    val medium: String? = null,
    val campaign: String? = null,
    val term: String? = null,
    val content: String? = null,
    val referrerHost: String? = null,
    val landingPath: String? = null,
    val landingHost: String? = null,
    /** The ad click the landing URL carried, if any. */
    val click: AttributionClick? = null,
) {
    /** A campaign or an ad click: the only touches worth recording. */
    val isSourced: Boolean get() = source != null || medium != null || campaign != null || click != null
}

/** `AttributionClickInput`: which click ID parameter a link carried (`gclid`, `fbclid`…) and its value. */
@Serializable
data class AttributionClick(val parameter: String, val id: String)

/** `AttributionInput`, the `attribution` variable of every buyer checkout. */
@Serializable
data class AttributionInput(
    val firstTouch: AttributionTouch? = null,
    val lastTouch: AttributionTouch? = null,
)

object AttributionLinks {
    /**
     * Ad-network click IDs, in the order one is kept when a link carries
     * several. Keys match case-insensitively (Snapchat sends `ScCid`).
     */
    val CLICK_ID_PARAMETERS = listOf(
        "gclid", "gbraid", "wbraid", "dclid", "msclkid", "fbclid",
        "ttclid", "li_fat_id", "epik", "sccid", "twclid", "rdt_cid",
    )

    private val CLICK_ID_VALUE = Regex("^[A-Za-z0-9._~-]{1,512}$")

    /** The touch a link carries, or null when it carries no campaign or click ID. */
    fun touch(url: String): AttributionTouch? {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        val params = query(uri.rawQuery)
        val first = { key: String -> params.firstOrNull { it.first == key }?.second.nonEmpty() }
        val lowered = params.map { it.first.lowercase() to it.second }
        // The first value under each key, whatever its case (`URLSearchParams` order).
        val click = CLICK_ID_PARAMETERS.firstNotNullOfOrNull { parameter ->
            lowered.firstOrNull { it.first == parameter }?.second.nonEmpty()
                ?.takeIf { CLICK_ID_VALUE.matches(it) }
                ?.let { parameter to it }
        }
        val touch = AttributionTouch(
            source = first("utm_source"),
            medium = first("utm_medium"),
            campaign = first("utm_campaign"),
            term = first("utm_term"),
            content = first("utm_content"),
            landingPath = uri.path.nonEmpty(),
            landingHost = uri.host.nonEmpty(),
            click = click?.let { AttributionClick(parameter = it.first, id = it.second) },
        )
        return touch.takeIf { it.isSourced }
    }

    /** `key=value` pairs in order; the first of a repeated key wins, as `URLSearchParams.get` does. */
    private fun query(raw: String?): List<Pair<String, String>> = raw.orEmpty().split('&')
        .filter { it.isNotEmpty() }
        .map { part ->
            val eq = part.indexOf('=')
            if (eq < 0) decode(part) to "" else decode(part.substring(0, eq)) to decode(part.substring(eq + 1))
        }

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    private fun String?.nonEmpty(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * The app's one attribution store, over its preferences. [read], [write] and
 * [remove] are a key-value store (SharedPreferences in the app, a map in
 * tests); [now] is epoch milliseconds.
 */
class AttributionStore(
    private val read: (String) -> String?,
    private val write: (String, String) -> Unit,
    private val remove: (String) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
) {
    @Serializable private data class Stored(val touch: AttributionTouch, val at: Long)

    /** A touch stored before the click became one nested field (flat `clickIdParameter` + `clickId`). */
    @Serializable private data class LegacyStored(val touch: LegacyClick = LegacyClick()) {
        @Serializable data class LegacyClick(val clickIdParameter: String? = null, val clickId: String? = null)
    }

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    /** Records the touch [url] carries, if any. Safe to call on every link. */
    fun capture(url: String) {
        AttributionLinks.touch(url)?.let(::record)
    }

    /**
     * Sessions Go opened [handle]'s page from Discover — the web's discovery
     * hop (`captureDiscoveryTouch`). A touch whose referrer is the go [host]
     * itself, which the server classifies as Sessions discovery.
     */
    fun recordDiscovery(host: String, handle: String) {
        val goHost = host.trim().takeIf { it.isNotEmpty() } ?: return
        store(AttributionTouch(referrerHost = goHost, landingHost = goHost, landingPath = "/@$handle"))
    }

    /**
     * Records a sourced touch: the first touch once (until it expires), the
     * last touch always. An unsourced touch is ignored.
     */
    fun record(touch: AttributionTouch) {
        if (touch.isSourced) store(touch)
    }

    @Synchronized private fun store(touch: AttributionTouch) {
        val at = now()
        val encoded = json.encodeToString(Stored.serializer(), Stored(touch, at))
        if (stored(FIRST_KEY, FIRST_TTL_MS, at) == null) write(FIRST_KEY, encoded)
        write(LAST_KEY, encoded)
    }

    /** What the next checkout sends, or null when nothing (unexpired) is kept. */
    @Synchronized fun input(): AttributionInput? {
        val at = now()
        val first = stored(FIRST_KEY, FIRST_TTL_MS, at)
        val last = stored(LAST_KEY, LAST_TTL_MS, at)
        if (first == null && last == null) return null
        return AttributionInput(firstTouch = first?.touch, lastTouch = last?.touch)
    }

    private fun stored(key: String, ttl: Long, at: Long): Stored? {
        val raw = read(key) ?: return null
        val parsed = decode(raw)?.let { withLegacyClick(raw, it) }
        if (parsed == null || at - parsed.at > ttl) {
            remove(key)
            return null
        }
        return parsed
    }

    /**
     * The stored touch, or null when it can't be read. A partial `click`
     * (missing its parameter or id) is dropped and the rest of the touch kept,
     * since `AttributionClickInput` needs both.
     */
    private fun decode(raw: String): Stored? =
        runCatching { json.decodeFromString(Stored.serializer(), raw) }.getOrNull()
            ?: runCatching {
                val root = json.parseToJsonElement(raw).jsonObject
                val touch = root.getValue("touch").jsonObject
                val withoutClick = JsonObject(root + ("touch" to JsonObject(touch - "click")))
                json.decodeFromJsonElement(Stored.serializer(), withoutClick)
            }.getOrNull()

    /** Carries an older stored touch's flat click ID over into [AttributionTouch.click]. */
    private fun withLegacyClick(raw: String, stored: Stored): Stored {
        if (stored.touch.click != null) return stored
        val legacy = runCatching { json.decodeFromString(LegacyStored.serializer(), raw).touch }.getOrNull()
        val parameter = legacy?.clickIdParameter ?: return stored
        val id = legacy.clickId ?: return stored
        return stored.copy(touch = stored.touch.copy(click = AttributionClick(parameter, id)))
    }

    companion object {
        const val FIRST_KEY = "sessions.attribution.first"
        const val LAST_KEY = "sessions.attribution.last"
        const val FIRST_TTL_MS = 90L * 24 * 60 * 60 * 1000
        const val LAST_TTL_MS = 30L * 24 * 60 * 60 * 1000
    }
}
