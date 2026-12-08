package website.sessions.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * Opaque entity id, mirroring `SessionsModels.ID`. A value class so it costs
 * nothing at runtime but still type-checks distinctly from a raw String.
 */
@JvmInline
@Serializable
value class Id(val raw: String) {
    override fun toString(): String = raw
}

/**
 * GraphQL `EntityRef` input — serializes as `{ "id": "..." }`, matching the
 * `EntityRef!` argument shape used by the mutations.
 */
@Serializable
data class EntityRef(val id: Id)

/**
 * ISO-8601 timestamp scalar. The API emits values with or without fractional
 * seconds; [InstantIso8601Serializer] parses both and always serializes UTC.
 */
typealias DateTime = Instant

object InstantIso8601Serializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Instant {
        val text = decoder.decodeString()
        return runCatching { Instant.parse(text) }
            .getOrElse { DateTimeFormatter.ISO_DATE_TIME.parse(text, Instant::from) }
    }

    override fun serialize(encoder: Encoder, value: Instant) {
        encoder.encodeString(DateTimeFormatter.ISO_INSTANT.format(value))
    }
}
