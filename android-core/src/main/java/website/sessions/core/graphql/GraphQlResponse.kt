package website.sessions.core.graphql

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/** `{ "data": ..., "errors": [...] }` envelope. */
@Serializable
data class GraphQlResponse<D>(
    val data: D? = null,
    val errors: List<GraphQlError>? = null,
)

/** Shared `{ field, message }` shape returned by every mutation payload. */
@Serializable
data class OperationError(
    /** The path's segments, without the `$` root: `$.items[0].quantity` → `[items, 0, quantity]`. */
    @Serializable(with = JsonPathSerializer::class)
    val field: List<String>? = null,
    val message: String,
    /**
     * [message] with an inline Markdown link to the way out, when the server has one to offer.
     * Only documents that select it carry it.
     */
    val formattedMessage: String? = null,
) {
    /**
     * A league division turned the entry away — full, closed, or not taking this kind of entry —
     * and the server found another of the league's divisions that could still take it: its
     * formatted message links to the league's division list
     * ("[Pick a different one](sessions://activity/…?view=divisions)").
     */
    val offersOtherDivisions: Boolean
        get() = formattedMessage?.let { "sessions://activity/" in it && "view=divisions" in it } == true
}

/**
 * The schema's `field: JSONPath` is a string — `"$.token"`, or a bare
 * `"smsPhone"` from older resolvers — read here as its segments so callers can
 * match on the first or last one. An array of segments is accepted as is.
 */
object JsonPathSerializer : KSerializer<List<String>?> {
    private val list = ListSerializer(String.serializer())

    override val descriptor: SerialDescriptor = list.descriptor.nullable

    override fun deserialize(decoder: Decoder): List<String>? {
        if (decoder !is JsonDecoder) return list.deserialize(decoder)
        return when (val element = decoder.decodeJsonElement()) {
            is JsonNull -> null
            is JsonArray -> element.map { it.jsonPrimitive.content }
            is JsonPrimitive -> segments(element.content)
            else -> throw IllegalArgumentException("Expected a JSON path, but had $element")
        }
    }

    override fun serialize(encoder: Encoder, value: List<String>?) {
        if (value == null) encoder.encodeNull() else list.serialize(encoder, value)
    }

    /** `$.formData[0].value` → `[formData, 0, value]`; `$` → `[]`. */
    fun segments(path: String): List<String> =
        path.removePrefix("$")
            .split('.', '[', ']')
            .filter { it.isNotEmpty() }
}
