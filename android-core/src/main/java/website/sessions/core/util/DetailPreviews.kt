package website.sessions.core.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * What a list row already knew about the screen it opens — a session's title,
 * time and counts, a customer's name — handed from the list to that screen's
 * view model, so the screen's first frame draws it rather than a skeleton.
 *
 * Routes stay plain strings: a preview in the route would land in the saved
 * state, and it is far bigger than an id. So the list [put]s it here just
 * before it navigates, and the view model's factory [take]s it once, on the
 * entry's first composition. It lives for the process and keeps only the
 * last [CAPACITY]; after process death it's empty, which is fine — the kept
 * answer or the skeleton covers that open.
 *
 * Keys name the screen and its id: `"session:<id>"`, `"customer:<id>"`. A
 * preview is never the loaded state: it sits beside it (see
 * [previewUntilLoaded]), and what loads, kept or fresh, always wins.
 */
object DetailPreviews {
    const val CAPACITY = 32

    // Access order, so the oldest untouched preview goes first once full.
    private val entries = object : LinkedHashMap<String, Any>(CAPACITY, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Any>?) = size > CAPACITY
    }

    /** Hands [preview] to the screen [key] names; a later put for the same key replaces it. */
    fun put(key: String, preview: Any) {
        synchronized(entries) { entries[key] = preview }
    }

    /** The preview for [key], if there is one of type [P]; it's gone afterwards either way. */
    inline fun <reified P : Any> take(key: String): P? = removeAny(key) as? P

    /** The preview for [key], left in place. */
    inline fun <reified P : Any> peek(key: String): P? = peekAny(key) as? P

    @PublishedApi internal fun removeAny(key: String): Any? = synchronized(entries) { entries.remove(key) }

    @PublishedApi internal fun peekAny(key: String): Any? = synchronized(entries) { entries[key] }

    /** How many previews are kept; for tests. */
    val size: Int get() = synchronized(entries) { entries.size }

    /** Drops every preview; for tests. */
    fun clear() {
        synchronized(entries) { entries.clear() }
    }
}

/**
 * [preview] while [status] has nothing of its own to show, then null for good
 * once it has loaded or failed: the real content (kept or fresh) replaces the
 * preview, and a failure shows its error rather than half a screen.
 */
fun <P : Any> previewUntilLoaded(
    status: StateFlow<LoadStatus<*>>,
    preview: P?,
    scope: CoroutineScope,
): StateFlow<P?> {
    val settled: (LoadStatus<*>) -> Boolean = { it is LoadStatus.Loaded || it is LoadStatus.Failed }
    val initial = preview?.takeUnless { settled(status.value) }
    if (initial == null) return MutableStateFlow(null)
    return flow {
        status.first(settled)
        emit(null)
    }.stateIn(scope, SharingStarted.Eagerly, initial)
}

/**
 * The last non-null value [update] was given. The holder behind
 * [rememberPreviewWhileShown]; plain so it can be tested off-screen.
 */
class LastPreview<P : Any> {
    var value: P? = null
        private set

    fun update(next: P?): P? {
        if (next != null) value = next
        return value
    }
}

/**
 * [preview], held for as long as the skeleton branch drawing it is on screen.
 *
 * Call it inside the skeleton slot of `LoadStateContent` (or any crossfade
 * branch). When the content lands, the preview goes null in the same frame the
 * crossfade starts, but the outgoing skeleton branch keeps composing while it
 * fades: read directly, it would redraw as the bare skeleton for those frames,
 * a visible flash between the preview and the page. Remembered here, it fades
 * out with what it showed. A skeleton branch entered later (a retry) starts
 * empty, so the preview never comes back after the page has loaded.
 */
@Composable
fun <P : Any> rememberPreviewWhileShown(preview: P?): P? = remember { LastPreview<P>() }.update(preview)
