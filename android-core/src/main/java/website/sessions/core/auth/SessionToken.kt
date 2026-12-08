package website.sessions.core.auth

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.util.Base64

/** Reads the one claim the app needs off its otherwise-opaque session token. */
internal object SessionToken {
    /**
     * When [token] stops being accepted, in epoch milliseconds — its JWT
     * `exp`. Unverified, which is fine: it only decides when to renew, and the
     * server still decides whether a token is good. `null` when it isn't a JWT
     * with an `exp`.
     */
    fun expiresAtMillis(token: String): Long? = runCatching {
        val payload = token.split('.').getOrNull(1) ?: return null
        val json = String(Base64.getUrlDecoder().decode(payload.trimEnd('=')))
        Json.parseToJsonElement(json).jsonObject["exp"]?.jsonPrimitive?.longOrNull?.times(1000)
    }.getOrNull()

    /** The token's `sub` claim — the user it signs in — or null when it isn't a JWT with one. */
    fun subject(token: String): String? = runCatching {
        val payload = token.split('.').getOrNull(1) ?: return null
        val json = String(Base64.getUrlDecoder().decode(payload.trimEnd('=')))
        Json.parseToJsonElement(json).jsonObject["sub"]?.jsonPrimitive?.content
    }.getOrNull()
}
