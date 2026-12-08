package website.sessions.core.graphql

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.security.MessageDigest

/**
 * The last good answer to a query, kept so a screen can draw straight away
 * and refresh behind it — stale-while-revalidate. The Kotlin twin of
 * swift-core's `GraphQLResponseCache`.
 *
 * Only what a caller opts in is kept: [GraphQlClient.execute] with a
 * `cacheMaxAgeMillis`, sent with the session's own credential, answered with
 * no `errors`. Each entry is the whole response body, held in memory and in a
 * file under [directory], keyed by the endpoint, the viewer ([scope]), the
 * operation and its variables.
 *
 * [scope] is whose data this is — the signed-in user's id, or [SIGNED_OUT].
 * A read before the scope is known returns nothing, and a new scope empties
 * the cache, so one account's answers never draw for another. The scope is
 * kept on disk beside the entries, so a cold start reads at once; sign-out
 * ([clear]) forgets it with everything else.
 */
class GraphQlResponseCache(
    private val directory: File?,
    private val now: () -> Long = System::currentTimeMillis,
    private val memoryLimit: Int = 48,
) {
    private class Entry(val body: String, val storedAt: Long)

    private val lock = Any()

    /** Least recently used first, so the oldest goes when it's full. */
    private val memory = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?) = size > memoryLimit
    }

    private var knownScope: String? = null
    private var scopeLoaded = false

    /** Whose answers are kept, once known — see the class notes. */
    val scope: String?
        get() = synchronized(lock) { loadScopeLocked() }

    /**
     * Records whose data the next answers are. A different viewer than the
     * one the cache holds empties it first.
     */
    fun noteScope(scope: String) = synchronized(lock) {
        val current = loadScopeLocked()
        if (current == scope) return@synchronized
        if (current != null) clearLocked()
        knownScope = scope
        scopeFile()?.let { file -> runCatching { file.parentFile?.mkdirs(); file.writeText(scope) } }
    }

    /** The body stored under [key], if it is at most [maxAgeMillis] old. */
    fun read(key: String, maxAgeMillis: Long): String? = synchronized(lock) {
        val entry = memory[key] ?: diskRead(key)?.also { memory[key] = it }
        entry?.takeIf { now() - it.storedAt <= maxAgeMillis }?.body
    }

    /**
     * Keeps [body] under [key] — unless [scope], the viewer it was asked for,
     * is no longer the cache's: an answer still in flight when the account
     * signed out or switched is dropped rather than written back after the
     * wipe.
     */
    fun write(key: String, body: String, scope: String) = synchronized(lock) {
        if (loadScopeLocked() != scope) return@synchronized
        val entry = Entry(body, now())
        memory[key] = entry
        entryFile(key)?.let { file ->
            runCatching {
                file.parentFile?.mkdirs()
                // The first line is when it was stored; the body follows.
                file.writeText("${entry.storedAt}\n$body")
            }
        }
        Unit
    }

    /** Forgets every answer and the viewer they belonged to — sign-out. */
    fun clear() = synchronized(lock) {
        clearLocked()
        knownScope = null
        scopeLoaded = true
    }

    private fun clearLocked() {
        memory.clear()
        directory?.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun loadScopeLocked(): String? {
        if (!scopeLoaded) {
            knownScope = scopeFile()?.takeIf { it.exists() }?.let { runCatching { it.readText() }.getOrNull() }
                ?.takeIf { it.isNotBlank() }
            scopeLoaded = true
        }
        return knownScope
    }

    private fun diskRead(key: String): Entry? {
        val file = entryFile(key)?.takeIf { it.exists() } ?: return null
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        val newline = text.indexOf('\n').takeIf { it > 0 } ?: return null
        val storedAt = text.substring(0, newline).toLongOrNull() ?: return null
        return Entry(text.substring(newline + 1), storedAt)
    }

    private fun entryFile(key: String) = directory?.let { File(it, "$key.json") }
    private fun scopeFile() = directory?.let { File(it, SCOPE_FILE) }

    companion object {
        /** The scope of a viewer who isn't signed in. */
        const val SIGNED_OUT = "signed-out"

        /** How old an answer may be and still draw while the fresh one loads. */
        const val DEFAULT_MAX_AGE_MILLIS: Long = 24 * 60 * 60 * 1000L

        private const val SCOPE_FILE = "scope"

        /**
         * The entry's key: a SHA-256 of the endpoint, scope, operation and
         * variables, the variables with their keys sorted so equal inputs
         * always meet.
         */
        fun key(endpoint: String, scope: String, operationName: String, variables: JsonElement): String {
            val text = listOf(endpoint, scope, operationName, canonical(variables)).joinToString("\u0000")
            return MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }

        private fun canonical(element: JsonElement): String = when (element) {
            is JsonObject -> element.entries.sortedBy { it.key }
                .joinToString(",", "{", "}") { (k, v) -> "\"$k\":${canonical(v)}" }
            is JsonArray -> element.joinToString(",", "[", "]") { canonical(it) }
            else -> element.toString()
        }
    }
}
