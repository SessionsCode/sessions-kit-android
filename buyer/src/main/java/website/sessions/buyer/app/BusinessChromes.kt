package website.sessions.buyer.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import website.sessions.buyer.data.BusinessChrome
import website.sessions.buyer.data.SessionsRepository
import website.sessions.core.util.rethrowIfCancellation

/**
 * Sessions Go's per-business chrome — name, brand, currency, time zone,
 * vocabulary — read once per handle and kept for the process, so going back
 * to a business it already opened draws in its brand straight away. A
 * business opened on an earlier launch starts from the chrome kept then
 * (the response cache) and is refreshed once behind it.
 */
class BusinessChromes(private val repository: SessionsRepository) {
    private val flows = mutableMapOf<String, MutableStateFlow<BusinessChrome?>>()
    private val fresh = mutableSetOf<String>()
    private val mutex = Mutex()

    /** The chrome for [handle]: the kept one, else null until it has loaded (or if it can't). */
    fun flow(handle: String): StateFlow<BusinessChrome?> =
        synchronized(flows) {
            flows.getOrPut(handle.lowercase()) { MutableStateFlow(repository.cachedBusinessChrome(handle.lowercase())) }
        }

    /** Loads [handle]'s chrome once per process; a failure keeps what's there and retries next time. */
    suspend fun load(handle: String) {
        val key = handle.lowercase()
        val flow = flow(key) as MutableStateFlow
        if (synchronized(fresh) { key in fresh }) return
        mutex.withLock {
            if (synchronized(fresh) { key in fresh }) return
            try {
                flow.value = repository.businessChrome(key)
                synchronized(fresh) { fresh += key }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
            }
        }
    }
}
