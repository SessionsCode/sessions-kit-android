package website.sessions.core.graphql

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import website.sessions.core.util.rethrowIfCancellation
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * How [GraphQlClient.execute] treats the response cache inside a block — set
 * with [cachingResponses] or [fromResponseCache], so a repository's reads
 * become cacheable without each of them taking a flag: the same repository
 * call that loads a screen also reads its last answer back.
 */
internal class GraphQlCacheMode(
    val readOnly: Boolean,
    /** Reads answered from the cache, inside [fromResponseCache]. */
    val hits: java.util.concurrent.atomic.AtomicInteger? = null,
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<GraphQlCacheMode>
}

/** Nothing kept for this read (or it belonged to someone else, or aged out). */
internal class ResponseCacheMiss : Exception("Not in the response cache")

/**
 * Runs [block] keeping every complete answer its session-credentialed reads
 * get, for [fromResponseCache] to draw next time — `execute(cacheResponse =
 * true)` for each read inside it. Mutations pass through untouched; only a
 * read's answer is ever drawn back. Paged lists should wrap their first page
 * only, so a cache never holds a half-scrolled list.
 */
suspend fun <T> cachingResponses(block: suspend () -> T): T =
    // Inside `fromResponseCache` it stays cache-only: a read that wraps its
    // own fetch in this can be seeded from the cache with the same code.
    if (currentCoroutineContext()[GraphQlCacheMode]?.readOnly == true) {
        block()
    } else {
        withContext(GraphQlCacheMode(readOnly = false)) { block() }
    }

/**
 * Runs [block] against the response cache alone — no network, no waiting —
 * and returns what it builds from the answers kept for this viewer, or
 * `null` when any read inside it has nothing kept — or when nothing inside it
 * was read from the cache at all (a fake or in-memory service), so only work
 * built from kept answers ever counts as kept. For seeding a screen's
 * first frame with what [cachingResponses] stored last time.
 *
 * Safe on the main thread: every read is answered (or missed) from memory or
 * a small file without suspending.
 */
fun <T> fromResponseCache(maxAgeMillis: Long = GraphQlResponseCache.DEFAULT_MAX_AGE_MILLIS, block: suspend () -> T): T? =
    try {
        val hits = java.util.concurrent.atomic.AtomicInteger()
        runBlocking(GraphQlCacheMode(readOnly = true, hits) + MaxAge(maxAgeMillis)) { block() }
            .takeIf { hits.get() > 0 }
    } catch (e: Exception) {
        e.rethrowIfCancellation()
        null
    }

internal class MaxAge(val millis: Long) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<MaxAge>
}
