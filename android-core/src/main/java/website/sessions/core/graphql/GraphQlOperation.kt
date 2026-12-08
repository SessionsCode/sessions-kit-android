package website.sessions.core.graphql

import kotlinx.serialization.Serializable

/** Variable payload for operations that take no arguments — serializes to `{}`. */
@Serializable
class EmptyVariables

/** Relay-style connection that only needs its nodes. */
@Serializable
data class GraphQlConnection<T>(val nodes: List<T> = emptyList())

@Serializable
data class GraphQlPageInfo(
    val endCursor: String? = null,
    val hasNextPage: Boolean = false,
)

/** Relay-style connection with pagination cursors. */
@Serializable
data class GraphQlPageConnection<T>(
    val nodes: List<T> = emptyList(),
    val pageInfo: GraphQlPageInfo = GraphQlPageInfo(),
)
