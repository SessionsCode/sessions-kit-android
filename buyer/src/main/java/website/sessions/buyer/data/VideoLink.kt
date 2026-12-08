package website.sessions.buyer.data

import java.net.URI

/**
 * What a video link can show of itself before anyone opens it: the web's `readVideoLink`, on the
 * same table of URLs. A still when the host has a predictable one (YouTube), and the host's name.
 */
data class VideoLink(
    val url: String,
    /** "YouTube", or the link's bare host ("vimeo.com"). */
    val source: String,
    /** A 16:9-croppable still; null when the host offers no predictable one. */
    val thumbnailUrl: String?,
) {
    companion object {
        private val youTubeHosts = setOf("youtube.com", "m.youtube.com", "music.youtube.com", "youtube-nocookie.com")
        private val youTubePathPrefixes = setOf("embed", "shorts", "live", "v")
        private val youTubeId = Regex("^[\\w-]{11}$")

        /** Null for anything but an http(s) link, so a stored `javascript:` is never opened. */
        fun parse(url: String): VideoLink? {
            val uri = uri(url) ?: return null
            if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
            val host = bareHost(uri) ?: return null
            val id = youTubeVideoId(url)
            return if (id == null) {
                VideoLink(url, host, null)
            } else {
                // `hqdefault` exists for every video; a 16:9 crop removes its bars.
                VideoLink(url, "YouTube", "https://i.ytimg.com/vi/$id/hqdefault.jpg")
            }
        }

        /** The `sessions.trailer` link among metadata entries, if it is a usable one. */
        fun trailer(entries: List<MetadataEntryDto>): VideoLink? =
            entries.firstOrNull { it.name == "sessions.trailer" }?.values?.firstOrNull()?.let(::parse)

        fun youTubeVideoId(url: String): String? {
            val uri = uri(url) ?: return null
            val host = bareHost(uri) ?: return null
            val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
            val id = when {
                host == "youtu.be" -> segments.firstOrNull()
                host !in youTubeHosts -> null
                segments.firstOrNull() == "watch" ->
                    uri.rawQuery.orEmpty().split('&').firstOrNull { it.startsWith("v=") }?.removePrefix("v=")
                segments.firstOrNull() in youTubePathPrefixes -> segments.getOrNull(1)
                else -> null
            }
            return id?.takeIf { youTubeId.matches(it) }
        }

        private fun uri(url: String): URI? = runCatching { URI(url.trim()) }.getOrNull()

        private fun bareHost(uri: URI): String? = uri.host?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotEmpty() }
    }
}
