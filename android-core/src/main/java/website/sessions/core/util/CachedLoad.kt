package website.sessions.core.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import website.sessions.core.graphql.cachingResponses
import website.sessions.core.graphql.fromResponseCache

/**
 * Loads a screen the way the apps' key screens load: what [fetch] built from
 * the answers kept last time draws at once (only a first visit shows the
 * skeleton), the fresh answer replaces it in place — and is not assigned at
 * all when nothing changed, so nothing redraws — and a failed refresh keeps
 * what's on screen. Content already loaded is never dropped back to the
 * skeleton.
 *
 * [fetch] is the repository call the screen already makes; its reads are
 * kept and read back through [cachingResponses] and [fromResponseCache].
 * [key] names what is loaded (a handle, an id): a new key starts over from
 * the cache rather than showing the last key's content while it loads.
 */
fun <T> MutableStateFlow<LoadStatus<T>>.loadCachedThenFresh(
    scope: CoroutineScope,
    key: Any? = null,
    failure: (Exception) -> String = { it.message.orEmpty() },
    fetch: suspend () -> T,
): Job {
    val changed = synchronized(loadKeys) { (loadKeys.put(this, key ?: NoKey) ?: NoKey) != (key ?: NoKey) }
    if (value !is LoadStatus.Loaded || changed) {
        value = fromResponseCache { fetch() }?.let { LoadStatus.Loaded(it) } ?: LoadStatus.Loading
    }
    return scope.launch {
        try {
            val fresh = cachingResponses { fetch() }
            if (value.valueOrNull != fresh || value !is LoadStatus.Loaded) value = LoadStatus.Loaded(fresh)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            if (value !is LoadStatus.Loaded) value = LoadStatus.Failed(failure(e))
        }
    }
}

/** The key each state last loaded, so a new one restarts it. Weak: a cleared ViewModel's state goes. */
private val loadKeys = java.util.WeakHashMap<MutableStateFlow<*>, Any>()
private object NoKey
