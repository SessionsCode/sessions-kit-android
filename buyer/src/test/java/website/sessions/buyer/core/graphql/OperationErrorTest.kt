package website.sessions.core.graphql

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** `OperationError.field` reads the schema's `JSONPath` string and the older array of segments alike. */
class OperationErrorTest {
    @Serializable private data class Payload(val token: String? = null, val errors: List<OperationError> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    private fun decode(errors: String): OperationError =
        json.decodeFromString<Payload>("""{"token":null,"errors":[$errors]}""").errors.single()

    @Test fun readsAJsonPathString() {
        // What `refreshSession` answers a swept session with.
        val error = decode("""{"field":"$.token","message":"Your session has ended. Sign in again."}""")
        assertEquals(listOf("token"), error.field)
        assertEquals("Your session has ended. Sign in again.", error.message)
    }

    @Test fun readsABarePathString() {
        assertEquals(listOf("smsPhone"), decode("""{"field":"smsPhone","message":"Add a mobile number."}""").field)
    }

    @Test fun splitsNestedPathsAndIndexes() {
        assertEquals(listOf("formData", "0", "value"), decode("""{"field":"$.formData[0].value","message":"m"}""").field)
        assertEquals(listOf("items", "0"), decode("""{"field":"items.0","message":"m"}""").field)
    }

    @Test fun readsTheRootAsNoSegments() {
        assertEquals(emptyList<String>(), decode("""{"field":"$","message":"m"}""").field)
    }

    @Test fun readsAnArrayOfSegments() {
        assertEquals(listOf("giftCardCode"), decode("""{"field":["giftCardCode"],"message":"m"}""").field)
    }

    @Test fun readsNullAndMissing() {
        assertNull(decode("""{"field":null,"message":"m"}""").field)
        assertNull(decode("""{"message":"m"}""").field)
    }
}
