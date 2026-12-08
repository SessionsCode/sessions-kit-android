package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import website.sessions.core.model.Id
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * A product's purchase-page block — a contract, a drawn signature, an
 * acknowledgement, a form field, or display-only rich text — as the product
 * query returns it. The Kotlin twin of the shared web `PurchaseBlocksModel`.
 *
 * Default blocks store a translation key (`markdownKey` / `labelKey`) so the
 * seeded copy renders in the buyer's locale; business-edited blocks store
 * literal `markdown` / `label`. Keys are resolved with [resolve].
 */
data class PurchaseBlockConfig(
    val id: Id,
    val kind: PurchaseBlockKind,
    val order: Int,
    val required: Boolean,
    val markdown: String? = null,
    val markdownKey: String? = null,
    val label: String? = null,
    val labelKey: String? = null,
    val options: List<PurchaseBlockOption> = emptyList(),
    /** What an `emailMarketing` opt-in says the business sends ("Monthly class news"). */
    val descriptor: String? = null,
) {
    /** The block with its copy in the buyer's language; an unknown key reads as empty. */
    fun resolve(translate: (String) -> String?): PurchaseBlock = PurchaseBlock(
        id = id,
        kind = kind,
        required = required,
        body = markdownKey?.let { translate(it) } ?: markdown.orEmpty(),
        label = labelKey?.let { translate(it) } ?: label.orEmpty(),
        options = options,
        labelKey = labelKey,
        descriptor = descriptor?.trim().orEmpty(),
    )
}

enum class PurchaseBlockKind(val wire: String) {
    RichText("richText"),
    Contract("contract"),
    Signature("signature"),
    Acknowledgement("acknowledgement"),
    FormField("formField"),
    RecurringSummary("recurringSummary"),
    EmailMarketing("emailMarketing"),
    Unknown("unknown"),
    ;

    companion object {
        fun from(wire: String?): PurchaseBlockKind = entries.firstOrNull { it.wire == wire } ?: Unknown
    }
}

/** Translation keys the server's default membership blocks store instead of literal copy. */
const val MEMBERSHIP_CONTRACT_KEY = "pages.businessPublic.products.modal.blocks.membershipContractDefault"
const val MEMBERSHIP_BILLING_CONSENT_KEY = "pages.businessPublic.products.modal.blocks.membershipBillingConsentDefault"

data class PurchaseBlockOption(val value: String, val label: String)

/** A [PurchaseBlockConfig] with its copy resolved, ready to render. */
data class PurchaseBlock(
    val id: Id,
    val kind: PurchaseBlockKind,
    val required: Boolean,
    /** Markdown body for `richText` / `contract`. */
    val body: String,
    /** Single-line label for `acknowledgement` / `formField` / `signature`; empty when none. */
    val label: String,
    /** A `formField` with choices is a dropdown; without them it takes free text. */
    val options: List<PurchaseBlockOption> = emptyList(),
    /** The translation key the label came from, for a server-seeded default block. */
    val labelKey: String? = null,
    /** An `emailMarketing` opt-in's line of what is sent; empty when none. */
    val descriptor: String = "",
) {
    /**
     * The membership's seeded billing-consent acknowledgement — the one block
     * that is the buyer's yes to renewals. A business-authored acknowledgement
     * ("I have read the studio rules") is not.
     */
    val isDefaultBillingConsent: Boolean
        get() = kind == PurchaseBlockKind.Acknowledgement && labelKey == MEMBERSHIP_BILLING_CONSENT_KEY

    /**
     * Whether the sheet renders it. `recurringSummary` folded into the pay
     * button's disclosure on the web. The `emailMarketing` opt-in renders, as
     * on iPhone and the web: "Email me news and offers from {business}".
     */
    val isRendered: Boolean
        get() = kind != PurchaseBlockKind.RecurringSummary &&
            kind != PurchaseBlockKind.Unknown
}

/**
 * The buyer's answers to a product's blocks. [allRequiredSatisfied] gates the
 * pay button; [formData] is what the checkout sends, keyed and encoded exactly
 * as the web's `PublicPurchaseModel#formDataInput`, so the server reads one
 * shape whichever client sold the product.
 */
data class PurchaseBlockAnswers(
    val blocks: List<PurchaseBlock>,
    val checked: Map<Id, Boolean> = emptyMap(),
    val text: Map<Id, String> = emptyMap(),
    /** `data:image/png;base64,…` per signature block. */
    val signatures: Map<Id, String> = emptyMap(),
) {
    val rendered: List<PurchaseBlock> get() = blocks.filter { it.isRendered }

    fun isChecked(block: PurchaseBlock) = checked[block.id] == true
    fun text(block: PurchaseBlock) = text[block.id].orEmpty()
    fun signature(block: PurchaseBlock) = signatures[block.id]

    fun withChecked(block: PurchaseBlock, value: Boolean) = copy(checked = checked + (block.id to value))
    fun withText(block: PurchaseBlock, value: String) = copy(text = text + (block.id to value))
    fun withSignature(block: PurchaseBlock, dataUrl: String?) =
        copy(signatures = if (dataUrl == null) signatures - block.id else signatures + (block.id to dataUrl))

    /**
     * These answers without the blocks that only speak to renewals — the
     * renewal summary and the default billing consent. A membership bought as
     * a gift is one prepaid period with nothing to renew, as on the web.
     */
    fun withoutRenewalTerms() = copy(
        blocks = blocks.filter { it.kind != PurchaseBlockKind.RecurringSummary && !it.isDefaultBillingConsent },
    )

    fun isSatisfied(block: PurchaseBlock): Boolean = when (block.kind) {
        PurchaseBlockKind.Contract, PurchaseBlockKind.Acknowledgement -> isChecked(block)
        PurchaseBlockKind.Signature -> signature(block) != null
        PurchaseBlockKind.FormField -> text(block).isNotBlank()
        // Display-only blocks are always satisfied.
        else -> true
    }

    val allRequiredSatisfied: Boolean get() = blocks.all { !it.required || isSatisfied(it) }

    /**
     * The membership's default billing-consent acknowledgement is required
     * here, so the sheet's own recurring-charges switch steps aside and the
     * blocks answer for it. Any other required acknowledgement leaves the
     * switch in place.
     */
    val carriesRecurringConsent: Boolean
        get() = blocks.any { it.required && it.isDefaultBillingConsent }

    /**
     * Whether the buy button can go: every required block answered, and the
     * sheet's own recurring-charges switch on when it is shown ([needsConsent]
     * and no block [carriesRecurringConsent]).
     */
    fun readyToBuy(needsConsent: Boolean, nativeConsent: Boolean): Boolean =
        allRequiredSatisfied && (!needsConsent || carriesRecurringConsent || nativeConsent)

    /**
     * The checkout's `recurringConsentAccepted`: the blocks' answer for a
     * membership whose blocks carry the consent, as the web sends it; the
     * sheet's switch for a recurring product without one; null otherwise.
     */
    fun recurringConsentAccepted(isMembership: Boolean, needsConsent: Boolean, nativeConsent: Boolean): Boolean? = when {
        isMembership && carriesRecurringConsent -> allRequiredSatisfied
        needsConsent -> nativeConsent
        else -> null
    }

    /** One entry per answered block, or null when nothing was answered. */
    fun formData(now: Instant = Instant.now()): List<Pair<String, String>>? {
        val at = ISO_MILLIS.format(now)
        val entries = blocks.mapNotNull { block ->
            val payload: JsonObject = when (block.kind) {
                PurchaseBlockKind.Contract -> if (!isChecked(block)) return@mapNotNull null else buildJsonObject {
                    put("acceptedText", block.body)
                    put("acceptedAt", at)
                }
                PurchaseBlockKind.Acknowledgement -> if (!isChecked(block)) return@mapNotNull null else buildJsonObject {
                    put("acknowledged", true)
                    put("acknowledgedAt", at)
                    // The exact wording the buyer saw, since the config may hold only a key.
                    if (block.label.isNotEmpty()) put("label", block.label)
                }
                PurchaseBlockKind.Signature -> {
                    val dataUrl = signature(block) ?: return@mapNotNull null
                    buildJsonObject {
                        put("signatureDataUrl", dataUrl)
                        put("signedAt", at)
                    }
                }
                PurchaseBlockKind.FormField -> {
                    val value = text(block)
                    if (value.isBlank()) return@mapNotNull null
                    buildJsonObject { put("value", value) }
                }
                else -> return@mapNotNull null
            }
            formDataKey(block) to payload.toString()
        }
        // The opt-in rides on the order as its own flag, as iPhone and the web's
        // `PublicPurchaseModel` send it.
        val marketing = if (emailMarketingConsent) listOf(EMAIL_MARKETING_CONSENT_KEY to "true") else emptyList()
        return (entries + marketing).ifEmpty { null }
    }

    /** Whether the buyer ticked an `emailMarketing` opt-in. */
    val emailMarketingConsent: Boolean
        get() = blocks.any { it.kind == PurchaseBlockKind.EmailMarketing && isChecked(it) }

    companion object {
        /** `Date#toISOString()`: UTC, always three fractional digits. */
        private val ISO_MILLIS: DateTimeFormatter =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

        const val EMAIL_MARKETING_CONSENT_KEY = "website.sessions.emailMarketingConsent"

        fun formDataKey(block: PurchaseBlock) = "website.sessions.purchaseBlock.${block.kind.wire}.${block.id.raw}"

        fun of(configs: List<PurchaseBlockConfig>, translate: (String) -> String?) =
            PurchaseBlockAnswers(configs.sortedBy { it.order }.map { it.resolve(translate) })
    }
}

private val configJson = Json { ignoreUnknownKeys = true; isLenient = true }

/**
 * `config` is a JSON string on the wire; an object is accepted too. A config
 * that doesn't parse reads as empty, as the web's does.
 */
internal fun PurchaseBlockDto.toConfig(): PurchaseBlockConfig {
    val obj: JsonObject = when (val raw = config) {
        is JsonObject -> raw
        is JsonPrimitive -> raw.contentOrNull?.takeIf { it.isNotBlank() }?.let {
            runCatching { configJson.parseToJsonElement(it) as? JsonObject }.getOrNull()
        }
        else -> null
    } ?: JsonObject(emptyMap())
    fun string(key: String) = (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    return PurchaseBlockConfig(
        id = id,
        kind = PurchaseBlockKind.from(kind),
        order = order ?: 0,
        required = required,
        markdown = string("markdown"),
        markdownKey = string("markdownKey"),
        label = string("label"),
        labelKey = string("labelKey"),
        options = (obj["options"] as? JsonArray).orEmpty().mapNotNull(::optionFrom),
        descriptor = string("descriptor"),
    )
}

/** A choice missing its value or label is skipped, as the web's `optionsFromConfig` does. */
private fun optionFrom(element: JsonElement): PurchaseBlockOption? {
    val obj = element as? JsonObject ?: return null
    val value = (obj["value"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    val label = (obj["label"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    if (label.isBlank()) return null
    return PurchaseBlockOption(value, label)
}
