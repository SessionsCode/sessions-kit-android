package website.sessions.buyer.data

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * What a scanned QR code (or pasted text) puts in a gift card code field: the code from a gift
 * card link (`/@handle/redeem/gift-card/<CODE>`, on any host), or a bare code; null for anything
 * else, which the field refuses as not a gift card. The link sits beside a redemption offer's
 * `/@handle/redeem/offer/<CODE>`, which isn't a gift card. The TypeScript twin is
 * `giftCardCodeFromScan` in `packages/core/gift-card-link.ts`; every port reads the shared
 * `gift-card-scan-cases.json`.
 */
data class GiftCardScan(val code: String, val business: String?) {
    /** A gift card link's business handle and code (null when it has none, or one that isn't a code). */
    data class Link(val business: String, val code: String?)

    companion object {
        /** The redeem links' segments: `/@handle/redeem/gift-card/<code>`. */
        const val REDEEM_SEGMENT = "redeem"
        const val GIFT_CARD_SEGMENT = "gift-card"

        private const val MAX_CODE_LENGTH = 40
        private val CODE = Regex("^[A-Z0-9]+(?:-[A-Z0-9]+)*$")
        private val URL_START = Regex("^https?://", RegexOption.IGNORE_CASE)

        /** The scan's code (and the business a link names), or null when it isn't a gift card. */
        fun parse(text: String): GiftCardScan? {
            val trimmed = text.trim()
            if (URL_START.containsMatchIn(trimmed)) {
                val link = link(trimmed) ?: return null
                return link.code?.let { GiftCardScan(it, link.business) }
            }
            return normalize(trimmed)?.let { GiftCardScan(it, null) }
        }

        /**
         * A code as a person or a scan hands it over (`" tl3f-73jh "`), in the shape the field
         * shows (`"TL3F-73JH"`), or null when it isn't one: letters and digits in dash-separated
         * groups, 3–40 characters.
         */
        fun normalize(text: String): String? {
            val code = text.trim().uppercase()
            if (code.length < 3 || code.length > MAX_CODE_LENGTH) return null
            return code.takeIf { CODE.matches(it) }
        }

        /**
         * The link for a gift card at [businessHandle] on [host]: what its QR code encodes.
         */
        fun link(host: String, businessHandle: String, code: String): String {
            val handle = encode(businessHandle)
            val value = encode(normalize(code) ?: code)
            return "https://$host/@$handle/$REDEEM_SEGMENT/$GIFT_CARD_SEGMENT/$value"
        }

        /**
         * The business handle and (normalized) code of a gift card link
         * (`/@handle/redeem/gift-card/<code>`, a trailing slash allowed) on any http(s) host, or on
         * one of [hosts] when given; null for any other URL.
         */
        fun link(url: String, hosts: List<String>? = null): Link? {
            val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase()
            if (scheme != "https" && scheme != "http") return null
            if (hosts != null) {
                val host = uri.host?.lowercase() ?: return null
                if (hosts.none { it.equals(host, ignoreCase = true) }) return null
            }
            val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
            if (segments.size !in 3..4) return null
            val first = segments[0]
            if (!first.startsWith("@") || first.length < 2) return null
            if (segments[1] != REDEEM_SEGMENT || segments[2] != GIFT_CARD_SEGMENT) return null
            return Link(
                business = decode(first.drop(1)),
                code = segments.getOrNull(3)?.let { normalize(decode(it)) },
            )
        }

        private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

        // A path segment: `+` is a plus there, not a space, so it is kept before decoding.
        private fun decode(value: String): String =
            runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }.getOrDefault(value)
    }
}
