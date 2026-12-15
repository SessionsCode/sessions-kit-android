package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Whether a business lets a signed-out buyer check out, and the bot-challenge
 * site key their checkout has to pass — `business.guestCheckoutEnabled` and
 * `services.botChallenge.siteKey`. The Kotlin twin of the iOS
 * `GuestCheckoutPolicy`.
 */
data class GuestCheckoutPolicy(val enabled: Boolean, val siteKey: String?) {
    companion object {
        val Disabled = GuestCheckoutPolicy(enabled = false, siteKey = null)
    }
}

/**
 * How a viewer buys from the product sheet. The sheet opens for anyone — the
 * price and terms are for reading before deciding — and only Buy asks a
 * signed-out viewer who needs an account to sign in, the web's detail-sheet
 * gate. The Kotlin twin of the iOS `ProductCheckoutGate`.
 */
enum class ProductCheckoutGate {
    /** Signed in: the full checkout. */
    Account,
    /** Signed out, and the product and business take guests: name and email. */
    Guest,
    /** Signed out, and a pass or membership (or guests are off): Buy signs in. */
    SignIn;

    companion object {
        fun resolve(isSignedIn: Boolean, guestCheckout: GuestCheckoutPolicy): ProductCheckoutGate = when {
            isSignedIn -> Account
            guestCheckout.enabled -> Guest
            else -> SignIn
        }

        /**
         * Whether this kind of product can be bought as a guest: a gift card or
         * physical product at a business that takes guests. A pass or membership
         * always attaches to an account, and the server refuses it for a guest.
         */
        fun guestCheckout(kind: ProductKind, business: GuestCheckoutPolicy): GuestCheckoutPolicy =
            if (kind == ProductKind.GiftCard || kind == ProductKind.Physical) business else GuestCheckoutPolicy.Disabled
    }
}

/** `BuyerInput`: who a guest checkout is for, and the challenge token proving a person asked. */
@Serializable
data class BuyerInput(
    val email: String,
    val name: String? = null,
    /** Ignored by the server: the confirmation offers a guest their account instead. Still part of `BuyerInput`, so older apps keep working. */
    val createAccount: Boolean? = true,
    val botChallengeToken: String? = null,
)

/**
 * A signed-out buyer's details at a business that takes guests: name, email,
 * and the token the bot challenge hands back. Immutable, updated by copying,
 * like [RegistrationFormState]. Same semantics as the iOS `GuestBuyer`.
 */
data class GuestBuyer(
    val siteKey: String?,
    val name: String = "",
    val email: String = "",
    /** The current challenge token — single use; see [resetChallenge]. */
    val challengeToken: String? = null,
    /** Bumped to reload the challenge after its token was spent. */
    val challengeGeneration: Int = 0,
) {
    /** Enough to check out: an email, and a token when a challenge is armed. */
    val isComplete: Boolean
        get() = email.trim().contains("@") && (siteKey.isNullOrEmpty() || challengeToken != null)

    fun receiveToken(token: String?) = copy(challengeToken = token)

    /** Asks the challenge for a new token — after one was spent on a checkout that didn't complete. */
    fun resetChallenge() = copy(challengeToken = null, challengeGeneration = challengeGeneration + 1)

    /** The checkout's `buyer`, with the challenge token. */
    val input: BuyerInput
        get() = BuyerInput(
            email = email.trim(),
            name = name.trim().ifEmpty { null },
            botChallengeToken = challengeToken,
        )

    /**
     * Just the email, for a preview: prices a returning guest as checkout will,
     * without spending the single-use token on it.
     */
    val previewInput: BuyerInput?
        get() = email.trim().takeIf { it.contains("@") }?.let { BuyerInput(email = it, createAccount = null) }

    companion object {
        fun from(policy: GuestCheckoutPolicy): GuestBuyer? =
            if (policy.enabled) GuestBuyer(siteKey = policy.siteKey?.takeIf { it.isNotEmpty() }) else null
    }
}

/**
 * A message from the go host's `/native/bot-challenge` page, which posts JSON to the
 * web view's `SessionsBotChallenge` bridge: `{type: 'token', token}` or
 * `{type: 'size', height}`.
 */
sealed interface BotChallengeMessage {
    data class Token(val token: String?) : BotChallengeMessage
    data class Size(val height: Int) : BotChallengeMessage

    companion object {
        fun parse(json: String): BotChallengeMessage? {
            val obj: JsonObject = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull() ?: return null
            return when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                "token" -> Token(obj["token"]?.takeUnless { it is JsonNull }?.jsonPrimitive?.contentOrNull)
                "size" -> Size(obj["height"]?.jsonPrimitive?.intOrNull ?: 0)
                else -> null
            }
        }
    }
}

/** `services { botChallenge { siteKey } }`, selected by the booking and chrome queries. */
@Serializable internal data class BotChallengeServicesDto(
    val botChallenge: BotChallengeDto? = null,
    /** The platform Mapbox token, where a query asks for it (the session booking's check-in map). */
    val mapBox: HomeMapBoxDto? = null,
)
@Serializable internal data class BotChallengeDto(val siteKey: String? = null)
