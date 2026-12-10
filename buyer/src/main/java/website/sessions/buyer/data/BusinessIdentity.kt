package website.sessions.buyer.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.BrandToken
import java.io.File

/**
 * What a business looks like before anything about it has loaded: its name,
 * its mark and its brand (colour scheme and theme tokens). Kept on the
 * device by handle ([BusinessIdentities]), so both buyer apps open a
 * business they have seen before in its own colours, name and mark from the
 * first frame — never Sessions' neutral theme first, then the brand flashing
 * in once the network answers. iOS's `BusinessIdentity`.
 *
 * Unlike the response cache it is the same whoever is signed in (a sign-in
 * changes the viewer, and with it every cached response), and it doesn't
 * expire: a business's brand rarely changes, and the next load refreshes it.
 *
 * The JSON shape is iOS's, so the white-label build's baked identity
 * (`scripts/white-label/build.ts`) decodes on both platforms.
 */
@Serializable
data class BusinessIdentity(
    val handle: String,
    val name: String,
    /** Root-relative or absolute, as the API serves it. */
    @SerialName("iconURL") val iconUrl: String? = null,
    @SerialName("iconThumbHash") val iconThumbHash: String? = null,
    /** `light` or `dark`, as the API names it. */
    val colorScheme: String = "light",
    val tokens: List<BrandToken> = emptyList(),
) {
    /** The business's brand, made again from its kept tokens. */
    val brand: BrandTheme
        get() = BrandTheme(if (colorScheme == "dark") BrandColorScheme.Dark else BrandColorScheme.Light, tokens)

    companion object {
        /** [chrome]'s identity, keyed by its handle in lower case. */
        fun of(chrome: BusinessChrome) = BusinessIdentity(
            handle = chrome.handle.lowercase(),
            name = chrome.name,
            iconUrl = chrome.iconUrl,
            colorScheme = if (chrome.brand.colorScheme == BrandColorScheme.Dark) "dark" else "light",
            tokens = chrome.brand.tokenValues.map { (name, value) -> BrandToken(name, value) }.sortedBy { it.name },
        )
    }
}

/**
 * The last [BusinessIdentity] seen for each business, on disk under the
 * app's files (kept, unlike the cache, until the app is deleted). A
 * white-label build also carries its own business's identity, baked in by
 * `scripts/white-label/build.ts` (base64 JSON, the Blueprint build's
 * `BAKED_BUSINESS_IDENTITY`), so even its very first launch opens in the
 * business's colours. Reads are small and synchronous, for a first frame.
 */
class BusinessIdentities(
    private val directory: File?,
    /** The build's baked identity, base64 JSON; null or blank for none. */
    baked: String? = null,
) {
    private val memory = mutableMapOf<String, BusinessIdentity>()
    private val missing = mutableSetOf<String>()
    private val baked: BusinessIdentity? = decodeBaked(baked)

    /** The business's identity as last seen here, else as the build baked it. */
    fun load(handle: String?): BusinessIdentity? {
        val key = handle?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        synchronized(memory) {
            memory[key]?.let { return it }
            if (key !in missing) {
                val read = file(key)?.takeIf { it.isFile }?.let { file ->
                    runCatching { JSON.decodeFromString(BusinessIdentity.serializer(), file.readText()) }.getOrNull()
                }
                if (read != null) {
                    memory[key] = read
                    return read
                }
                missing += key
            }
        }
        return baked?.takeIf { it.handle.equals(key, ignoreCase = true) }
    }

    /** Keeps [identity] for its business; the same identity again is a no-op. */
    fun save(identity: BusinessIdentity) {
        val key = identity.handle.lowercase().takeIf { it.isNotBlank() } ?: return
        synchronized(memory) {
            if (memory[key] == identity) return
            memory[key] = identity
            missing -= key
        }
        val file = file(key) ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(JSON.encodeToString(BusinessIdentity.serializer(), identity))
            if (!temp.renameTo(file)) {
                file.delete()
                temp.renameTo(file)
            }
        }
    }

    private fun file(key: String): File? {
        val safe = safeFileName(key) ?: return null
        return directory?.let { File(it, "$safe.json") }
    }

    companion object {
        internal val JSON = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            coerceInputValues = true
        }

        /** A base64 JSON identity (the white-label build's), or null when there is none or it doesn't parse. */
        fun decodeBaked(encoded: String?): BusinessIdentity? {
            if (encoded.isNullOrBlank()) return null
            return runCatching {
                val bytes = java.util.Base64.getDecoder().decode(encoded.trim())
                JSON.decodeFromString(BusinessIdentity.serializer(), String(bytes, Charsets.UTF_8))
            }.getOrNull()?.let { it.copy(handle = it.handle.lowercase()) }
        }
    }
}

/** A handle as a file name: letters, digits, `-` and `_` only; null when nothing is left. */
internal fun safeFileName(handle: String): String? =
    handle.lowercase().filter { it.isLetterOrDigit() || it == '-' || it == '_' }.takeIf { it.isNotEmpty() }
