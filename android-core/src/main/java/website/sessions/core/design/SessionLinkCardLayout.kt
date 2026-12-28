package website.sessions.core.design

import java.text.Collator
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The link-preview card a shared session unfurls as, worked out the way the
 * og-image worker works it out: a port of `packages/core/link-preview-card.ts`
 * (`sessionCardData`, `renderSessionCard`'s arithmetic, `fitHeadingSize`,
 * `fitPoster`), so the Share sheet's bubble shows the card a message will
 * carry, at the same sizes. Pure Kotlin, no Android: [SessionLinkCard] draws
 * what this decides.
 *
 * Every number is in the card's own 1200 × 630 space, as the web's are.
 */
object SessionLinkCardLayout {
    const val CARD_WIDTH = 1200
    const val CARD_HEIGHT = 630
    const val CARD_PADDING = 80
    const val CONTENT_WIDTH = CARD_WIDTH - 2 * CARD_PADDING
    const val HEADING_LINE_HEIGHT = 1.1

    private const val FOOTER_HEIGHT = 52
    const val SESSION_HEADER_HEIGHT = 72
    const val SESSION_LEDE_PADDING_TOP = 24
    const val SESSION_LEDE_PADDING_BOTTOM = 24
    const val SESSION_TITLE_META_GAP = 28
    const val SESSION_INSTRUCTOR_HEIGHT = 64
    const val SESSION_INSTRUCTOR_GAP = 36
    const val POSTER_MAX_HEIGHT = CARD_HEIGHT - 2 * CARD_PADDING
    const val POSTER_MAX_WIDTH = 300
    const val POSTER_GAP = 56
    const val LEDE_HEIGHT = CARD_HEIGHT - 2 * CARD_PADDING - FOOTER_HEIGHT
    const val MAX_INSTRUCTOR_AVATARS = 3
    private const val BADGE_WIDTH = 150

    /** Whether an image can carry a full-bleed cover: only a landscape one. */
    fun canBleed(image: SessionLinkCardImage?): Boolean = image != null && image.width > image.height

    /**
     * Portrait key art fitted into the poster box without cropping it, or
     * null for a landscape (or sizeless) image, which belongs in the cover slot.
     */
    fun fitPoster(width: Int, height: Int): CardSize? {
        if (width <= 0 || height <= 0) return null
        if (width >= height) return null
        val scale = min(POSTER_MAX_WIDTH.toDouble() / width, POSTER_MAX_HEIGHT.toDouble() / height)
        return CardSize(jsRound(width * scale), jsRound(height * scale))
    }

    /**
     * Which artwork the card wears: the poster whole when the activity has
     * portrait key art, else a landscape cover that bleeds, else none.
     */
    fun art(poster: SessionLinkCardImage?, cover: SessionLinkCardImage?): SessionLinkCardArt? {
        poster?.let { image -> fitPoster(image.width, image.height)?.let { return SessionLinkCardArt.Poster(image.url, it) } }
        if (canBleed(cover)) return SessionLinkCardArt.Cover(cover!!.url)
        return null
    }

    /**
     * Per-character advance as a fraction of the font size, for the face the
     * worker draws the card in (DejaVu Sans Bold); a full-width CJK glyph is a
     * whole em.
     */
    internal fun advanceRatio(code: Int): Double {
        if (
            code in 0x1100..0x11ff ||
            code in 0x2e80..0xa4cf ||
            code in 0xac00..0xd7a3 ||
            code in 0xf900..0xfaff ||
            code in 0xfe30..0xfe4f ||
            code in 0xff00..0xff60 ||
            code in 0xffe0..0xffe6
        ) {
            return 1.0
        }
        val character = String(Character.toChars(code))
        if (character == " ") return 0.35
        if (character.length == 1 && "ilj|!.,;:'’`".contains(character)) return 0.38
        if (character.length == 1 && "frt()[]{}/-".contains(character)) return 0.49
        if (character.length == 1 && "mwMW—–".contains(character)) return 0.93
        if (code in 'A'.code..'Z'.code) return 0.73
        if (code in '0'.code..'9'.code) return 0.7
        return 0.67
    }

    private fun textAdvance(text: String): Double {
        var total = 0.0
        var index = 0
        while (index < text.length) {
            val code = text.codePointAt(index)
            total += advanceRatio(code)
            index += Character.charCount(code)
        }
        return total
    }

    /** JavaScript's `\s`, which Java's `\s` is narrower than. */
    private val WHITESPACE = Regex("[\\s\\u00a0\\u1680\\u2000-\\u200a\\u2028\\u2029\\u202f\\u205f\\u3000\\ufeff]+")

    /** How many lines [text] takes at [size] in a [width] column, breaking greedily as a browser does. */
    internal fun lineCount(text: String, size: Int, width: Int): Int {
        if (text.isEmpty()) return 0
        val measure = width.toDouble() / size
        val words = text.split(WHITESPACE).filter { it.isNotEmpty() }
        if (words.size <= 1) return max(1, ceil(textAdvance(text) / measure).toInt())

        val space = advanceRatio(' '.code)
        var lines = 1
        var used = 0.0
        for (word in words) {
            val wordWidth = textAdvance(word)
            if (used == 0.0) {
                used = wordWidth
            } else if (used + space + wordWidth <= measure) {
                used += space + wordWidth
            } else {
                lines += 1
                used = wordWidth
            }
            // A single word wider than the measure breaks inside itself.
            while (used > measure) {
                lines += 1
                used -= measure
            }
        }
        return lines
    }

    /** The largest size in `[min, max]` at which [text] fits [maxLines] lines of [width] and [heightBudget]. */
    fun fitHeadingSize(
        text: String,
        width: Int,
        maxLines: Int,
        max: Int,
        min: Int,
        heightBudget: Double = Double.POSITIVE_INFINITY,
        lineHeight: Double = HEADING_LINE_HEIGHT,
    ): Int {
        if (text.isEmpty()) return max
        var size = max
        while (size > min) {
            val lines = lineCount(text, size, width)
            if (lines <= maxLines && lines * size * lineHeight <= heightBudget) return size
            size -= 1
        }
        return min
    }

    /** The public URL the footer shows: `go.sessions.website/@handle`. */
    fun footerUrl(handle: String?): String? = handle?.takeIf { it.isNotEmpty() }?.let { "go.sessions.website/@$it" }

    /** Footer width left for the URL once the Sessions badge has taken its share. */
    fun footerUrlWidth(contentWidth: Int): Int = contentWidth - BADGE_WIDTH - 24

    /** Card copy's language: the business's default locale folded to en, fr or es. */
    fun language(locale: String?): String = when ((locale ?: "en").replace('_', '-').substringBefore('-').lowercase()) {
        "fr" -> "fr"
        "es" -> "es"
        else -> "en"
    }

    /** "with A, B, and 2 more", in the card's language, cut at the avatar row's three. */
    fun instructorNames(names: List<String>, locale: String?): String {
        if (names.isEmpty()) return ""
        val language = language(locale)
        val shown = names.take(MAX_INSTRUCTOR_AVATARS)
        val overflow = names.size - shown.size
        val more = when (language) {
            "fr" -> "$overflow autres"
            "es" -> "$overflow más"
            else -> "$overflow more"
        }
        val parts = if (overflow > 0) shown + more else shown
        val list = conjunction(parts, language)
        return when (language) {
            "fr" -> "avec $list"
            "es" -> "con $list"
            else -> "with $list"
        }
    }

    /** `Intl.ListFormat(locale, {style: 'long', type: 'conjunction'})` for en, fr and es. */
    internal fun conjunction(parts: List<String>, language: String): String {
        if (parts.size <= 1) return parts.firstOrNull().orEmpty()
        val last = parts.last()
        val word = when (language) {
            "fr" -> "et"
            // Spanish says "e" before an /i/ sound: Ignacio, Hilda, but not Hielo.
            "es" -> {
                val lower = last.lowercase()
                if (lower.startsWith("i") || (lower.startsWith("hi") && !lower.startsWith("hia") && !lower.startsWith("hie"))) "e" else "y"
            }
            else -> "and"
        }
        val head = parts.dropLast(1).joinToString(", ")
        // English's serial comma, as ICU's `en` list pattern has it.
        val comma = if (language == "en" && parts.size > 2) "," else ""
        return "$head$comma $word $last"
    }

    /** "Friday, November 27": long weekday, month and day, on the business's clock and in its language. */
    fun dateLine(startAt: Instant?, timeZone: String?, locale: String?): String {
        if (startAt == null) return ""
        val (pattern, javaLocale) = when (language(locale)) {
            "fr" -> "EEEE d MMMM" to Locale.FRENCH
            "es" -> "EEEE, d 'de' MMMM" to Locale("es")
            else -> "EEEE, MMMM d" to Locale.US
        }
        return DateTimeFormatter.ofPattern(pattern, javaLocale).format(startAt.atZone(zone(timeZone)))
    }

    /** "10:00 PM – 6:00 AM" ("22 h 00 – 6 h 00" in French, "22:00 – 6:00" in Spanish, the hour never padded); the start alone with no end. */
    fun timeRange(startAt: Instant?, endAt: Instant?, timeZone: String?, locale: String?): String {
        if (startAt == null) return ""
        val formatter = when (language(locale)) {
            "fr" -> DateTimeFormatter.ofPattern("H 'h' mm", Locale.FRENCH)
            "es" -> DateTimeFormatter.ofPattern("H:mm", Locale("es"))
            else -> DateTimeFormatter.ofPattern("h:mm a", Locale.US)
        }
        val zone = zone(timeZone)
        val start = formatter.format(startAt.atZone(zone))
        return if (endAt == null) start else "$start – ${formatter.format(endAt.atZone(zone))}"
    }

    /** "Studio · Ottawa, ON": the venue, then its city and region. */
    fun locationLine(name: String?, city: String?, region: String?): String {
        val place = listOf(city, region).filter { !it.isNullOrEmpty() }.joinToString(", ")
        return listOf(name, place).filter { !it.isNullOrEmpty() }.joinToString(" · ")
    }

    /** The letter a logo or avatar falls back to. */
    fun initial(name: String): String = name.trim().firstOrNull()?.uppercase() ?: "·"

    /** The business's zone; with none (or one Java doesn't know), the device's own, as iPhone does. */
    private fun zone(timeZone: String?): ZoneId =
        timeZone?.takeIf { it.isNotBlank() }?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()

    /** JavaScript's `Math.round`: half toward +∞. */
    private fun jsRound(value: Double): Int = floor(value + 0.5).toInt()
}

/** An activity picture the card may draw, with its pixel size. */
data class SessionLinkCardImage(val url: String, val width: Int, val height: Int)

/** A size in the card's 1200 × 630 space. */
data class CardSize(val width: Int, val height: Int)

/** The artwork a card wears: a cover that bleeds, or a poster shown whole at [size]. */
sealed interface SessionLinkCardArt {
    val url: String

    data class Cover(override val url: String) : SessionLinkCardArt
    data class Poster(override val url: String, val size: CardSize) : SessionLinkCardArt
}

/** Someone leading the session, as the card shows them. */
data class SessionLinkCardInstructor(val name: String, val avatarUrl: String?) {
    val initial: String get() = SessionLinkCardLayout.initial(name)
}

/**
 * A session's link-preview card, resolved the way the worker resolves it
 * (`sessionCardData`): the artwork it wears, its date, time and venue lines in
 * the business's language and on its clock, and its staff in name order.
 */
data class SessionLinkCardData(
    val businessName: String,
    val handle: String?,
    val iconUrl: String?,
    val title: String,
    val dateLine: String,
    val timeLine: String,
    val locationLine: String,
    val instructors: List<SessionLinkCardInstructor>,
    val locale: String,
    val art: SessionLinkCardArt?,
    /**
     * The business's own `--sessions-*` tokens, so the card wears its brand
     * wherever the session was opened from; empty falls back to the screen's.
     */
    val brandTokens: List<BrandToken> = emptyList(),
    /** Whether [brandTokens] are a dark scheme's. */
    val brandDark: Boolean = false,
) {
    val initial: String get() = SessionLinkCardLayout.initial(businessName)

    /** Every picture the card draws, to fetch before it does. */
    val images: List<String>
        get() = listOfNotNull(iconUrl, art?.url) +
            instructors.take(SessionLinkCardLayout.MAX_INSTRUCTOR_AVATARS).mapNotNull { it.avatarUrl }

    companion object {
        fun of(
            businessName: String,
            handle: String?,
            iconUrl: String?,
            title: String,
            startAt: Instant?,
            endAt: Instant?,
            timeZone: String?,
            locale: String?,
            locationName: String?,
            locationCity: String?,
            locationRegion: String?,
            instructors: List<SessionLinkCardInstructor>,
            poster: SessionLinkCardImage?,
            cover: SessionLinkCardImage?,
            brandTokens: List<BrandToken> = emptyList(),
            brandDark: Boolean = false,
        ): SessionLinkCardData {
            val language = SessionLinkCardLayout.language(locale)
            val collator = Collator.getInstance(Locale(language))
            return SessionLinkCardData(
                businessName = businessName,
                handle = handle,
                iconUrl = iconUrl?.takeIf { it.isNotEmpty() },
                title = title,
                dateLine = SessionLinkCardLayout.dateLine(startAt, timeZone, language),
                timeLine = SessionLinkCardLayout.timeRange(startAt, endAt, timeZone, language),
                locationLine = SessionLinkCardLayout.locationLine(locationName, locationCity, locationRegion),
                instructors = instructors.sortedWith { a, b -> collator.compare(a.name, b.name) },
                locale = language,
                art = SessionLinkCardLayout.art(poster, cover),
                brandTokens = brandTokens,
                brandDark = brandDark,
            )
        }
    }
}

/**
 * The sizes `renderSessionCard` computes for a card: the copy column's width
 * beside any poster, and each fitted line's size.
 */
data class SessionLinkCardMetrics(
    val contentWidth: Int,
    val whenLine: String,
    val whenSize: Int,
    val titleSize: Int,
    val titleHeightBudget: Double,
    val shownInstructors: Int,
    val instructorOverflow: Int,
    val instructorNames: String,
    val instructorNamesSize: Int,
    val footerUrl: String?,
    val footerUrlSize: Int,
) {
    companion object {
        fun of(card: SessionLinkCardData): SessionLinkCardMetrics {
            val l = SessionLinkCardLayout
            val poster = (card.art as? SessionLinkCardArt.Poster)?.size
            val contentWidth = if (poster == null) l.CONTENT_WIDTH else l.CONTENT_WIDTH - poster.width - l.POSTER_GAP
            val whenLine = listOf(card.dateLine, card.timeLine).filter { it.isNotEmpty() }.joinToString(" · ")
            val whenSize = l.fitHeadingSize(whenLine, contentWidth, maxLines = 1, max = 34, min = 22)
            val shown = min(card.instructors.size, l.MAX_INSTRUCTOR_AVATARS)
            val overflow = card.instructors.size - shown
            val names = l.instructorNames(card.instructors.map { it.name }, card.locale)
            val namesWidth = contentWidth - (shown + if (overflow > 0) 1 else 0) * 48 - 20
            val namesSize = l.fitHeadingSize(names, namesWidth, maxLines = 1, max = 30, min = 20)
            val metaHeight = (if (whenLine.isNotEmpty()) 44 else 0) +
                (if (card.locationLine.isNotEmpty()) 40 else 0) +
                (if (whenLine.isNotEmpty() && card.locationLine.isNotEmpty()) 8 else 0)
            val budget = (
                l.LEDE_HEIGHT - l.SESSION_HEADER_HEIGHT - l.SESSION_LEDE_PADDING_TOP - l.SESSION_LEDE_PADDING_BOTTOM -
                    metaHeight - l.SESSION_TITLE_META_GAP -
                    (if (card.instructors.isNotEmpty()) l.SESSION_INSTRUCTOR_HEIGHT + l.SESSION_INSTRUCTOR_GAP else 0)
                ).toDouble()
            val titleSize = l.fitHeadingSize(card.title, contentWidth, maxLines = 3, max = 92, min = 34, heightBudget = budget)
            val url = l.footerUrl(card.handle)
            val urlSize = l.fitHeadingSize(url.orEmpty(), l.footerUrlWidth(contentWidth), maxLines = 1, max = 24, min = 15)
            return SessionLinkCardMetrics(
                contentWidth = contentWidth,
                whenLine = whenLine,
                whenSize = whenSize,
                titleSize = titleSize,
                titleHeightBudget = budget,
                shownInstructors = shown,
                instructorOverflow = overflow,
                instructorNames = names,
                instructorNamesSize = namesSize,
                footerUrl = url,
                footerUrlSize = urlSize,
            )
        }
    }
}
