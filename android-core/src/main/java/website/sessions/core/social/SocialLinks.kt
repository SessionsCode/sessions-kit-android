package website.sessions.core.social

import androidx.annotation.DrawableRes
import website.sessions.core.R
import java.net.URI
import java.net.URLDecoder
import java.util.Locale

/**
 * One renderable `sessions.social.*` link — the web's `SocialLinkItem`.
 *
 * Metadata stores a social link as a handle (`instagram` → `sessions`), a bare
 * origin (`website` → `example.com`) or the path after the service's origin
 * (`strava.club` → `clubs/123`), never as a URL. [SocialLinks] turns those into
 * absolute URLs exactly the way the web's `socialLinkItemsFromEntries` /
 * `socialLinkHref` do.
 */
data class SocialLink(
    /** The full field key, e.g. `sessions.social.strava.route`. */
    val key: String,
    /** `instagram`, `website`, `strava`, … */
    val platform: String,
    /** The stored, normalized value (handle / origin / path). */
    val value: String,
    /** The canonical absolute URL. */
    val url: String,
    val displayKind: DisplayKind,
) {
    enum class DisplayKind { Handle, Domain, Label }

    /** "Instagram", "Strava Route" — the web's `defaultSocialLabel`. */
    val label: String get() = SocialLinks.defaultLabel(key)

    /** "@sessions", "example.com", or the label — the web's `socialLinkDisplayText`. */
    val displayText: String
        get() = when (displayKind) {
            DisplayKind.Handle -> if (value.startsWith("@")) value else "@$value"
            DisplayKind.Domain -> value
            DisplayKind.Label -> label
        }
}

/**
 * The social-link catalog and URL derivation, ported once from the web so every
 * Android surface (About, the home links grid, the staff sheet) links a stored
 * value the same way.
 */
object SocialLinks {
    private const val NAMESPACE = "sessions.social."

    /** Every well-known social field, in the web catalog's order, with the platform it links to. */
    private val FIELDS = listOf(
        "instagram" to "instagram", "tiktok" to "tiktok", "x" to "x", "facebook" to "facebook",
        "youtube" to "youtube", "mastodon" to "mastodon", "bluesky" to "bluesky", "threads" to "threads",
        "website" to "website",
        // Listening links — an artist's in a lineup.
        "spotify" to "spotify", "apple-music" to "apple-music", "soundcloud" to "soundcloud",
        "bandcamp" to "bandcamp", "beatport" to "beatport", "resident-advisor" to "resident-advisor",
        "strava" to "strava", "strava.club" to "strava", "strava.route" to "strava", "strava.segment" to "strava",
        "strava.athlete" to "strava", "strava.activity" to "strava",
        "meetup" to "meetup", "discord" to "discord", "whatsapp" to "whatsapp",
        "komoot" to "komoot", "komoot.tour" to "komoot", "alltrails" to "alltrails", "alltrails.trail" to "alltrails",
        "garmin" to "garmin",
    )

    /**
     * An owner's `metadata { name values }` as links, in catalog order, one per
     * stored value. Non-social and empty entries are ignored.
     */
    fun items(metadata: List<Pair<String, List<String>>>): List<SocialLink> {
        val byKey = mutableMapOf<String, MutableList<String>>()
        metadata.forEach { (name, values) -> byKey.getOrPut(normalizedKey(name)) { mutableListOf() } += values }
        return FIELDS.flatMap { (slug, platform) ->
            val key = NAMESPACE + slug
            byKey[key].orEmpty().mapNotNull { raw ->
                // Writes store the normalized form; normalizing again keeps rows
                // written before that (a pasted profile URL) linking right.
                val value = normalize(platform, raw).ifEmpty { return@mapNotNull null }
                val url = href(platform, value) ?: return@mapNotNull null
                SocialLink(key, platform, value, url, displayKind(platform))
            }
        }
    }

    /** The canonical absolute URL for a stored value — the web's `socialLinkHref`. */
    fun href(platform: String, value: String): String? = when (platform) {
        "instagram" -> "https://instagram.com/$value"
        "tiktok" -> "https://tiktok.com/@$value"
        "x" -> "https://x.com/$value"
        "facebook" -> "https://facebook.com/$value"
        "youtube" -> "https://youtube.com/@$value"
        "mastodon" -> {
            // Stored as `user@instance.tld`; mastodon.social when unqualified.
            val at = value.lastIndexOf('@')
            if (at > 0) "https://${value.substring(at + 1)}/@${value.substring(0, at)}" else "https://mastodon.social/@$value"
        }
        "bluesky" -> "https://bsky.app/profile/$value"
        "threads" -> "https://threads.net/@$value"
        "website" -> "https://$value"
        "strava" -> "https://www.strava.com/$value"
        "meetup" -> "https://www.meetup.com/$value"
        "discord" -> "https://discord.gg/$value"
        "whatsapp" -> "https://chat.whatsapp.com/$value"
        "komoot" -> "https://www.komoot.com/$value"
        "alltrails" -> "https://www.alltrails.com/$value"
        "garmin" -> "https://connect.garmin.com/$value"
        "spotify" -> "https://open.spotify.com/$value"
        "apple-music" -> "https://music.apple.com/$value"
        "soundcloud" -> "https://soundcloud.com/$value"
        // Stored as the artist's subdomain: `lunavale` → lunavale.bandcamp.com.
        "bandcamp" -> "https://$value.bandcamp.com"
        "beatport" -> "https://www.beatport.com/$value"
        "resident-advisor" -> "https://ra.co/$value"
        else -> null
    }

    /**
     * The brand glyph the web serves for a platform, or null for one with no
     * raster glyph (website, and the SVG-only ones, which Coil can't decode
     * without an SVG decoder) — show a generic glyph instead.
     */
    fun iconUrl(platform: String, origin: String, sizePx: Int = 96): String? {
        val ext = RASTER_ICONS[platform] ?: return null
        return "${origin.trimEnd('/')}/assets/static/icons/social/$platform.$ext?w=$sizePx"
    }

    /**
     * The music platforms' marks ship in this library as vector drawables
     * (`res/drawable/social_*.xml`, exported from the web's `brandGlyphs.ts`);
     * null for every other platform.
     */
    @DrawableRes
    fun bundledIcon(platform: String): Int? = BUNDLED_ICONS[platform]

    private val BUNDLED_ICONS = mapOf(
        "spotify" to R.drawable.social_spotify,
        "apple-music" to R.drawable.social_apple_music,
        "soundcloud" to R.drawable.social_soundcloud,
        "bandcamp" to R.drawable.social_bandcamp,
        "beatport" to R.drawable.social_beatport,
        "resident-advisor" to R.drawable.social_resident_advisor,
        "whatsapp" to R.drawable.social_whatsapp,
        "facebook" to R.drawable.social_facebook,
        "x" to R.drawable.social_x,
    )

    private val RASTER_ICONS = mapOf(
        "bluesky" to "png", "facebook" to "webp", "instagram" to "png", "mastodon" to "png",
        "threads" to "png", "tiktok" to "png", "x" to "png", "youtube" to "webp",
    )

    internal fun displayKind(platform: String): SocialLink.DisplayKind = when (platform) {
        "instagram", "tiktok", "x", "facebook", "youtube", "mastodon", "bluesky", "threads", "soundcloud" ->
            SocialLink.DisplayKind.Handle
        "website" -> SocialLink.DisplayKind.Domain
        else -> SocialLink.DisplayKind.Label
    }

    /** The web's `defaultSocialLabel`: the slug after `sessions.social.`, humanized. */
    fun defaultLabel(key: String): String {
        val normalized = normalizedKey(key)
        val slug = normalized.removePrefix(NAMESPACE)
        val special = mapOf("x" to "X", "tiktok" to "TikTok", "youtube" to "YouTube", "whatsapp" to "WhatsApp", "alltrails" to "AllTrails",
            "soundcloud" to "SoundCloud", "apple-music" to "Apple Music", "resident-advisor" to "Resident Advisor",
        )
        return slug.split('.').joinToString(" ") { part -> special[part] ?: part.replaceFirstChar { it.uppercase() } }
    }

    // region Normalization

    /** Platforms whose stored value is the path after the service's origin. */
    private val PATH_HOSTS = mapOf(
        "strava" to listOf("strava.com", "www.strava.com"),
        "meetup" to listOf("meetup.com", "www.meetup.com"),
        "discord" to listOf("discord.gg", "discord.com", "discordapp.com", "www.discord.com"),
        "whatsapp" to listOf("chat.whatsapp.com", "whatsapp.com"),
        "komoot" to listOf("komoot.com", "www.komoot.com", "komoot.de"),
        "alltrails" to listOf("alltrails.com", "www.alltrails.com"),
        "garmin" to listOf("connect.garmin.com", "www.garmin.com", "garmin.com"),
        "spotify" to listOf("open.spotify.com", "spotify.com", "www.spotify.com"),
        "apple-music" to listOf("music.apple.com"),
        "beatport" to listOf("beatport.com", "www.beatport.com"),
        "resident-advisor" to listOf("ra.co", "www.ra.co", "residentadvisor.net"),
    )

    /** Hosts a pasted profile URL for a handle platform can be on. */
    private val HANDLE_HOSTS = mapOf(
        "instagram" to listOf("instagram.com"),
        "tiktok" to listOf("tiktok.com"),
        "x" to listOf("x.com", "twitter.com"),
        "facebook" to listOf("facebook.com", "fb.com", "fb.me"),
        "youtube" to listOf("youtube.com", "youtu.be"),
        "mastodon" to listOf("mastodon.social"),
        "bluesky" to listOf("bsky.app"),
        "threads" to listOf("threads.net", "threads.com"),
        "soundcloud" to listOf("soundcloud.com", "on.soundcloud.com"),
    )

    private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)

    /** The web's `normalizeSocialValue`: a pasted URL becomes the handle / origin / path the platform stores. */
    fun normalize(platform: String, raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasScheme = SCHEME.containsMatchIn(trimmed)

        if (platform == "website") {
            val uri = parse(if (hasScheme) trimmed else "https://$trimmed") ?: return trimmed
            val host = uri.host?.lowercase(Locale.ROOT) ?: return trimmed
            return if (uri.port != -1) "$host:${uri.port}" else host
        }

        if (platform == "bandcamp") {
            // `https://lunavale.bandcamp.com/album/x`, `lunavale.bandcamp.com` or `lunavale`.
            val host = trimmed.replace(SCHEME, "").split('/', '?', '#').first().lowercase(Locale.ROOT)
            return Regex("^([a-z0-9-]+)\\.bandcamp\\.com$").find(host)?.groupValues?.get(1) ?: trimmed.removePrefix("@")
        }

        PATH_HOSTS[platform]?.let { hosts ->
            val lower = trimmed.lowercase(Locale.ROOT)
            var path = trimmed
            if (hasScheme || hosts.any { lower.startsWith(it) }) {
                path = parse(if (hasScheme) trimmed else "https://$trimmed")?.rawPath ?: trimmed
            }
            path = path.trimStart('/').trimEnd('/')
            if (platform == "discord") path = path.removePrefix("invite/")
            return path
        }

        val handle = handleFromProfileUrl(platform, trimmed, hasScheme) ?: trimmed
        return handle.removePrefix("@")
    }

    private fun handleFromProfileUrl(platform: String, input: String, hasScheme: Boolean): String? {
        val bare = input.replace(SCHEME, "").replace(Regex("^www\\.", RegexOption.IGNORE_CASE), "").lowercase(Locale.ROOT)
        val onKnownHost = HANDLE_HOSTS[platform].orEmpty().any { host ->
            bare.startsWith(host) && bare.substring(host.length).let { it.isEmpty() || it[0] in "/?#" }
        }
        val onMastodonInstance = platform == "mastodon" && Regex("^[^\\s/@]+\\.[^\\s/@]+/@").containsMatchIn(bare)
        if (!hasScheme && !onKnownHost && !onMastodonInstance) return null
        val uri = parse(if (hasScheme) input else "https://$input") ?: return null
        val segments = (uri.rawPath ?: "").split('/').filter { it.isNotEmpty() }.map { segment ->
            runCatching { URLDecoder.decode(segment, "UTF-8") }.getOrDefault(segment)
        }
        val first = segments.firstOrNull() ?: ""
        return when (platform) {
            "facebook" -> {
                // A numeric profile has no vanity handle: keep its id query.
                val id = uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("id=") }?.removePrefix("id=")
                if (first == "profile.php" && !id.isNullOrEmpty()) "profile.php?id=$id" else first
            }
            "bluesky" -> if (first == "profile") segments.getOrElse(1) { "" } else first
            "mastodon" -> {
                if (!first.startsWith("@")) return first
                val user = first.removePrefix("@")
                val host = (uri.host ?: "").lowercase(Locale.ROOT).removePrefix("www.")
                if ('@' in user) user else "$user@$host"
            }
            else -> first
        }
    }

    private fun parse(value: String): URI? = runCatching { URI(value) }.getOrNull()

    /** The web's `normalizeMetadataKey`, for the shapes social keys come in. */
    internal fun normalizedKey(name: String): String {
        var key = name.trim()
        if (key.startsWith("$.")) key = "sessions." + key.removePrefix("$.")
        return key.lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), ".")
            .replace(Regex("[^a-z0-9.-]+"), "-")
            .replace(Regex("[.-]*\\.[.-]*"), ".")
            .replace(Regex("-{2,}"), "-")
            .replace(Regex("^[.-]+|[.-]+$"), "")
    }

    // endregion
}
