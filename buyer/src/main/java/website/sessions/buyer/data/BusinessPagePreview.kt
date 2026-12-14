package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import website.sessions.core.util.DetailPreviews
import java.io.File

/**
 * What a business's home page looks like at a glance — its name and mark, its
 * cover photo (with the ThumbHash whose colour paints at once) and the words
 * under it — so the page can draw a faithful skeleton before it loads: the
 * cover's band at its real height, the mark and name where they'll land, the
 * lines and buttons at their size. iOS's `BusinessPagePreview`.
 *
 * A list row that opens the business hands over what it knows ([handOff]:
 * Discover's card has the mark and cover); every page that loads saves the
 * whole of it to [BusinessPagePreviews], so a later open of the same
 * business — from a link or a cold launch with nothing to pass — paints its
 * real header straight away.
 */
@Serializable
data class BusinessPagePreview(
    val name: String,
    /** Root-relative or absolute, as the API serves it. */
    val iconUrl: String? = null,
    val iconThumbHash: String? = null,
    /** The cover's photo; null for the brand's gradient cover. */
    val cover: Cover? = null,
    /** The operator's headline, under the name. Null when unknown or none. */
    val tagline: String? = null,
    /** The secondary line (an operator's subheadline, else the place). */
    val subheadline: String? = null,
    /** The header's calls to action, in order. Empty when unknown or none. */
    val ctas: List<Cta> = emptyList(),
    /**
     * Whether the words are known (a saved page), or only the name, mark and
     * cover (a list row): unknown lines draw as skeleton bars.
     */
    val knowsText: Boolean = false,
) {
    @Serializable
    data class Cover(
        /** Root-relative (uploaded) or absolute; resolve against the site's origin. */
        val url: String,
        val thumbhash: String? = null,
    )

    /** A call to action under the header, as it draws. */
    @Serializable
    data class Cta(val label: String, val primary: Boolean)

    /** Hands this preview to the business page about to open for [handle]. */
    fun handOff(handle: String) = DetailPreviews.put(key(handle), this)

    companion object {
        fun key(handle: String) = "business:${handle.lowercase()}"

        /** The preview a list row handed over for [handle], if any; it's gone afterwards. */
        fun take(handle: String): BusinessPagePreview? = DetailPreviews.take(key(handle))

        /**
         * Everything a loaded page shows of its profile header, for the next
         * open's skeleton: its opening hero's cover (a video's poster),
         * headline (unless it only repeats the name), secondary line and
         * calls to action, with the business's mark.
         */
        fun page(page: HomePage, iconUrl: String?, iconThumbHash: String? = null): BusinessPagePreview {
            val hero = page.renderedBlocks.firstOrNull()?.takeIf { it.kind == HomeBlockKind.Hero }?.hero
            val image = when (hero?.background?.kind) {
                HeroBackgroundKind.Image -> hero?.background?.image
                HeroBackgroundKind.Video -> hero?.background?.video?.poster
                else -> null
            }
            return BusinessPagePreview(
                name = page.businessName,
                iconUrl = iconUrl,
                iconThumbHash = iconThumbHash,
                cover = image?.let { Cover(it.url, it.thumbhash) },
                tagline = profileTagline(hero?.headline, page.businessName),
                subheadline = hero?.subheadline?.takeIf { it.isNotEmpty() }
                    ?: page.heroLocationName?.takeUnless { repeatsName(it, page.businessName) },
                ctas = hero?.ctas.orEmpty().take(3).let { shown ->
                    val strong = shown.strongIndex()
                    shown.mapIndexed { index, cta -> Cta(cta.label, index == strong) }
                },
                knowsText = true,
            )
        }
    }
}

/**
 * With the name leading the profile header, the operator's own headline
 * reads as its tagline — unless it only repeats (part of) the name: "OTTAWA"
 * under "TREMBLE Ottawa" adds nothing ([repeatsName]).
 */
fun profileTagline(headline: String?, businessName: String): String? {
    val value = headline?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return value.takeUnless { repeatsName(it, businessName) }
}

/**
 * The last [BusinessPagePreview] seen for each business, kept on disk (the
 * app's cache) by handle, so it outlives the page's response cache and a
 * relaunch. Reads are small and synchronous, for a first frame.
 */
class BusinessPagePreviews(private val directory: File?) {
    private val memory = mutableMapOf<String, BusinessPagePreview>()
    private val missing = mutableSetOf<String>()

    fun load(handle: String?): BusinessPagePreview? {
        val key = handle?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        synchronized(memory) {
            memory[key]?.let { return it }
            if (key in missing) return null
            val read = file(key)?.takeIf { it.isFile }?.let { file ->
                runCatching { BusinessIdentities.JSON.decodeFromString(BusinessPagePreview.serializer(), file.readText()) }.getOrNull()
            }
            if (read == null) missing += key else memory[key] = read
            return read
        }
    }

    fun save(preview: BusinessPagePreview, handle: String) {
        val key = handle.lowercase().takeIf { it.isNotBlank() } ?: return
        synchronized(memory) {
            if (memory[key] == preview) return
            memory[key] = preview
            missing -= key
        }
        val file = file(key) ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(BusinessIdentities.JSON.encodeToString(BusinessPagePreview.serializer(), preview))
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
}
