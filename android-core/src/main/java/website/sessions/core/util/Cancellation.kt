package website.sessions.core.util

import kotlin.coroutines.cancellation.CancellationException

/**
 * A cancelled load is not a failure. When a screen leaves composition (or its
 * view model is cleared) the coroutine running its load is cancelled, and the
 * suspended request throws [CancellationException]. A `catch (e: Exception)`
 * would turn that into an error state the screen then sticks on — the twin
 * of the iPhone's `URLError.cancelled` trap (see `Error.isCancellation` in
 * SessionsGraphQL). Call this first in any broad catch:
 *
 * ```kotlin
 * } catch (e: Exception) {
 *     e.rethrowIfCancellation()
 *     _status.value = LoadStatus.Failed(…)
 * }
 * ```
 */
fun Throwable.rethrowIfCancellation() {
    if (this is CancellationException) throw this
}

/**
 * [runCatching] for suspending work: the same [Result], except that a
 * [CancellationException] is rethrown rather than captured, so cancellation
 * keeps propagating instead of becoming a failure.
 */
inline fun <T> suspendRunCatching(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: Throwable) {
        e.rethrowIfCancellation()
        Result.failure(e)
    }
