package website.sessions.core.graphql

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** A single GraphQL error entry, mirroring `SessionsGraphQL.GraphQLError`. */
@Serializable
data class GraphQlError(
    val message: String,
    val path: List<JsonElement>? = null,
    val extensions: Map<String, JsonElement>? = null,
)

/**
 * Failure modes the client surfaces. Callers typically only care about
 * [Unauthorized] (token expired → drop to anonymous) and [GraphQlErrors]
 * (show the first message); everything else is treated as a transport/decoding
 * failure.
 */
sealed class GraphQlException(message: String) : Exception(message) {
    class Transport(cause: Throwable) :
        GraphQlException(cause.message ?: "Network error")

    class HttpStatus(val code: Int, val body: String) :
        GraphQlException("HTTP $code")

    class GraphQlErrors(val errors: List<GraphQlError>) :
        GraphQlException(errors.firstOrNull()?.message ?: "GraphQL error")

    class Decoding(detail: String) : GraphQlException(detail)

    data object Unauthorized : GraphQlException("Unauthorized")

    data object MissingData : GraphQlException("Response contained no data")
}
