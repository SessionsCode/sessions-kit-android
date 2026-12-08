package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import website.sessions.core.social.SocialLinks
import java.util.Locale

/** One stored `MetadataEntry` on the account: a key and its values. */
@Serializable data class MetadataEntry(val name: String, val values: List<String> = emptyList())

/**
 * `MetadataValueInput`, without translations (left out, so stored ones stay).
 * No defaults on purpose: the client never sends a defaulted field, and an
 * empty `values` is what deletes a key, so it has to go on the wire.
 */
@Serializable data class MetadataValueInput(val name: String, val values: List<String>)

/** What one `updateMe` sends; a null field is left out (unchanged). */
data class ProfileChanges(
    val name: String? = null,
    /** An empty string clears the override. */
    val firstName: String? = null,
    val lastName: String? = null,
    val pronouns: String? = null,
    val gender: String? = null,
    val phone: String? = null,
    val metadata: List<MetadataValueInput>? = null,
) {
    val isEmpty: Boolean
        get() = name == null && firstName == null && lastName == null && pronouns == null &&
            gender == null && phone == null && metadata.isNullOrEmpty()
}

/** The profile sheet's fields as typed. */
data class ProfileDraft(
    val name: String,
    val firstName: String,
    val lastName: String,
    val pronouns: String,
    val gender: String,
    val phone: String,
)

object ProfileEdits {
    /** Only the fields that differ from [current], trimmed — the web's `saveProfile`. */
    fun changes(current: AccountProfile, draft: ProfileDraft): ProfileChanges {
        fun changed(value: String, stored: String) = value.trim().takeIf { it != stored.trim() }
        return ProfileChanges(
            name = changed(draft.name, current.name),
            firstName = changed(draft.firstName, current.firstOverride),
            lastName = changed(draft.lastName, current.lastOverride),
            pronouns = changed(draft.pronouns, current.pronouns),
            gender = changed(draft.gender, current.gender),
            phone = changed(draft.phone, current.phone),
        )
    }

    /** The first and last name the server derives from a full name: the first word, then the rest. */
    fun derivedFirstLast(full: String): Pair<String, String> {
        val parts = full.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return parts.firstOrNull().orEmpty() to parts.drop(1).joinToString(" ")
    }
}

/** `NativeUpdateMe`'s variables: only what [changes] names, `metadata` with every `values` list explicit. */
internal fun updateMeVariables(changes: ProfileChanges, locale: String? = null, avatarId: String? = null): JsonObject =
    buildJsonObject {
        changes.name?.let { put("name", it) }
        changes.firstName?.let { put("firstName", it) }
        changes.lastName?.let { put("lastName", it) }
        changes.pronouns?.let { put("pronouns", it) }
        changes.gender?.let { put("gender", it) }
        locale?.let { put("locale", it) }
        changes.phone?.let { put("phone", it) }
        avatarId?.let { put("avatar", buildJsonObject { put("id", it) }) }
        changes.metadata?.takeIf { it.isNotEmpty() }?.let { writes ->
            put(
                "metadata",
                buildJsonArray {
                    writes.forEach { write ->
                        add(
                            buildJsonObject {
                                put("name", write.name)
                                put("values", buildJsonArray { write.values.forEach { add(JsonPrimitive(it)) } })
                            },
                        )
                    }
                },
            )
        }
    }

/**
 * The account's metadata editor: one row per stored key (its first value),
 * the well-known social fields, and the write that saves only what changed —
 * the web's `MetadataEditor` on the account page.
 */
object MetadataEdits {
    const val SOCIAL_PREFIX = "sessions.social."

    /** The well-known social fields, in the web catalog's order. */
    val SOCIAL_SLUGS = listOf(
        "instagram", "tiktok", "x", "facebook", "youtube", "mastodon", "bluesky", "threads", "website",
        "strava", "strava.club", "strava.route", "strava.segment", "strava.athlete", "strava.activity",
        "meetup", "discord", "whatsapp", "komoot", "komoot.tour", "alltrails", "alltrails.trail", "garmin",
    )

    /**
     * The links a person's account page offers, in catalog order: the social
     * profiles and the activity ones, never the music, group or single-route
     * fields (an artist's or business's), which their own editors keep.
     */
    val PERSON_SLUGS = listOf(
        "instagram", "tiktok", "x", "facebook", "youtube", "mastodon", "bluesky", "threads", "website",
        "strava", "komoot", "alltrails", "garmin",
    )

    /** The slug after `sessions.social.` when [key] is one of [PERSON_SLUGS]. */
    fun personSlug(key: String): String? {
        val normalized = normalizeKey(key)
        if (!normalized.startsWith(SOCIAL_PREFIX)) return null
        return normalized.removePrefix(SOCIAL_PREFIX).takeIf { it in PERSON_SLUGS }
    }

    /**
     * [stored] split for the account page's links editor: the rows it shows
     * (a person's links) and every other stored row (custom keys, music and
     * group links), which it never shows and saves back untouched.
     */
    fun personRows(stored: List<MetadataEntry>): Pair<List<Row>, List<Row>> =
        rows(stored).partition { personSlug(it.key) != null }

    /**
     * What the account page's Save writes: the [shown] rows as edited, with
     * every hidden row from [stored] alongside, so none of them is deleted.
     */
    fun accountRows(stored: List<MetadataEntry>, shown: List<Row>): List<Row> =
        shown + personRows(stored).second

    fun accountWrites(stored: List<MetadataEntry>, shown: List<Row>): List<MetadataValueInput> =
        writes(stored, accountRows(stored, shown))

    /** One editable row; [id] keeps a row's identity while its key changes. */
    data class Row(val id: Long, val key: String, val value: String)

    fun rows(stored: List<MetadataEntry>): List<Row> {
        val seen = mutableSetOf<String>()
        return stored.mapIndexedNotNull { index, entry ->
            val key = normalizeKey(entry.name)
            if (key.isEmpty() || !seen.add(key)) null else Row(index.toLong(), key, entry.values.firstOrNull().orEmpty())
        }
    }

    /** The slug after `sessions.social.` when [key] is a well-known social field. */
    fun socialSlug(key: String): String? {
        val normalized = normalizeKey(key)
        if (!normalized.startsWith(SOCIAL_PREFIX)) return null
        return normalized.removePrefix(SOCIAL_PREFIX).takeIf { it in SOCIAL_SLUGS }
    }

    /**
     * The web's `socialValuePlaceholder`: the platform's link for a sample
     * value, scheme left off. Null for a key that isn't a social field.
     */
    fun valuePlaceholder(key: String): String? {
        val slug = socialSlug(key) ?: return null
        val platform = slug.substringBefore('.')
        val sample = when (platform) {
            "instagram", "tiktok", "x", "facebook", "threads" -> "username"
            "youtube" -> "handle"
            "mastodon" -> "username@mastodon.social"
            "bluesky" -> "username.bsky.social"
            "website" -> "example.com"
            "strava" -> "athletes/12345"
            "meetup" -> "your-group"
            "discord", "whatsapp" -> "invite-code"
            "komoot" -> "user/12345"
            "alltrails" -> "members/username"
            "garmin" -> "profile/username"
            else -> return null
        }
        return SocialLinks.href(platform, sample)?.replace(Regex("^https?://"), "")
    }

    /** A value as it is stored: a social field's handle / origin / path, anything else trimmed. */
    fun normalizeValue(key: String, value: String): String {
        val slug = socialSlug(key) ?: return value.trim()
        return SocialLinks.normalize(slug.substringBefore('.'), value)
    }

    /**
     * The writes that save [rows] over [stored]: a row whose key and value
     * differ from what is stored replaces that key's first value, keeping any
     * further stored values as the web does (an emptied value deletes the
     * key), and a stored key no row carries any more is deleted. Empty when
     * nothing changed.
     */
    fun writes(stored: List<MetadataEntry>, rows: List<Row>): List<MetadataValueInput> {
        val before = linkedMapOf<String, String>()
        val rest = mutableMapOf<String, List<String>>()
        stored.forEach { entry ->
            val key = normalizeKey(entry.name)
            if (key.isNotEmpty() && key !in before) {
                before[key] = entry.values.firstOrNull().orEmpty()
                rest[key] = entry.values.drop(1)
            }
        }
        val writes = mutableListOf<MetadataValueInput>()
        val seen = mutableSetOf<String>()
        rows.forEach { row ->
            val key = normalizeKey(row.key)
            if (key.isEmpty() || !seen.add(key)) return@forEach
            val value = normalizeValue(key, row.value)
            val previous = before[key]
            when {
                previous != null && normalizeValue(key, previous) == value -> Unit
                value.isEmpty() -> if (previous != null) writes += MetadataValueInput(key, emptyList())
                else -> writes += MetadataValueInput(key, listOf(value) + rest[key].orEmpty())
            }
        }
        before.keys.filterNot { it in seen }.forEach { writes += MetadataValueInput(it, emptyList()) }
        return writes
    }

    /** The web's `normalizeMetadataKey`. */
    fun normalizeKey(name: String): String {
        var key = name.trim()
        if (key.startsWith("$.")) key = "sessions." + key.removePrefix("$.")
        return key.lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), ".")
            .replace(Regex("[^a-z0-9.-]+"), "-")
            .replace(Regex("[.-]*\\.[.-]*"), ".")
            .replace(Regex("-{2,}"), "-")
            .replace(Regex("^[.-]+|[.-]+$"), "")
    }
}
