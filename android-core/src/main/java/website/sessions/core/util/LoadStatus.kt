package website.sessions.core.util

/** Generic async state, mirroring the iOS `LoadStatus<T>` enum. */
sealed interface LoadStatus<out T> {
    data object Idle : LoadStatus<Nothing>
    data object Loading : LoadStatus<Nothing>
    data class Loaded<T>(val value: T) : LoadStatus<T>
    data class Failed(val message: String) : LoadStatus<Nothing>

    @Suppress("UNCHECKED_CAST")
    val valueOrNull: T? get() = (this as? Loaded<T>)?.value
}
