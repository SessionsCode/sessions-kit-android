package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import website.sessions.core.vocabulary.Vocabulary

/** The showtimes home block's document, transcribed from the iOS `ShowtimeOperations.swift`. */
internal object ShowtimeDocuments {
    const val SHOWTIMES_NAME = "BusinessShowtimes"
    val SHOWTIMES = """
        query BusinessShowtimes(${'$'}handle: String!) {
          business(handle: ${'$'}handle) {
            id
            channels {
              public {
                homePageBlocks {
                  id
                  kind
                  visible
                  showtimes {
                    title
                    showComingSoon
                    nowPlaying { ...NativeShowtimesProduction }
                    comingSoon { ...NativeShowtimesProduction }
                  }
                  featuredSession { event { ...NativeShowtimesProduction } }
                  featuredActivity { event { ...NativeShowtimesProduction } }
                }
              }
            }
          }
        }

        fragment NativeShowtimesProduction on HomeBlockProduction {
          id
          name
          type
          synopsis
          poster { url thumbhash aspectRatio }
          # The production photo: behind the poster in the production page's band, or the band
          # itself when `poster` is this same photo (no key art).
          coverImage { url thumbhash }
          runStartDate
          runEndDate
          venueName
          metadata { name values }
          lineup { presentation sets { id headliner artists { id name image { url thumbhash } metadata { name values } } } }
          minPriceCents
          maxPriceCents
          minPriceSetSize
          upcomingShowtimeCount
          showtimes { id startAt endAt spotsRemaining availability soldOut sellsTickets metadata { name values } }
        }
    """
}

data class ShowtimeSummary(
    val id: Id,
    val startAt: Instant,
    val endAt: Instant?,
    val spotsRemaining: Int?,
    val soldOut: Boolean,
    val accessibility: List<String>,
    /** Booking it is a ticket order ("Get tickets") rather than a plain booking ("Book"). */
    val sellsTickets: Boolean = true,
    /** The server's `SessionAvailability` read (`fewLeft`, `lastSpot`, …); null from a selection that predates it. */
    val availability: String? = null,
) {
    sealed interface AvailabilityNote {
        data object SoldOut : AvailabilityNote
        data class SeatsLeft(val count: Int) : AvailabilityNote
        data object FewLeft : AvailabilityNote
    }

    /**
     * The web row's trailing label (`showtimeAvailabilityNote`): sold out; while the server says a few are
     * left, the count once few enough are left to say it ([RemainingCount]) and "Few left" before that;
     * nothing while there is plenty. A showtime with no [availability] falls back to the count alone.
     */
    val availabilityNote: AvailabilityNote?
        get() {
            if (soldOut || availability == "soldOut") return AvailabilityNote.SoldOut
            val countable = spotsRemaining != null && RemainingCount.isShown(spotsRemaining)
            val scarce = availability?.let { it == "fewLeft" || it == "lastSpot" } ?: countable
            return when {
                !scarce -> null
                countable -> AvailabilityNote.SeatsLeft(spotsRemaining!!)
                else -> AvailabilityNote.FewLeft
            }
        }
}

data class Production(
    val id: Id,
    val name: String,
    /** The activity type (`performance.theater`, `film.screening`, …). */
    val type: String? = null,
    val synopsis: String?,
    /** The key art, else the production photo ([coverImageUrl] exactly when there is no key art). */
    val posterUrl: String?,
    val runStartDate: LocalDate?,
    val runEndDate: LocalDate?,
    val venueName: String?,
    /** Runtime, rating and a distinguishing presentation format. */
    val chips: List<String>,
    val showtimes: List<ShowtimeSummary>,
    /** The same facts unformatted, for the UI's localized chips. */
    val runtimeMinutes: Int? = null,
    val contentRating: String? = null,
    /** A non-`live` presentation format key (`digital`, `imax`…). */
    val presentationFormat: String? = null,
    /** Who performs: the production's lineup or cast. */
    val lineup: Lineup? = null,
    /** The `sessions.trailer` link, as a tile. */
    val trailer: VideoLink? = null,
    /** Showtimes across the whole upcoming run, not only the listed [showtimes]. */
    val upcomingShowtimeCount: Int = showtimes.size,
    /** The lowest and highest public ticket prices, all-in, in the business currency's minor unit. */
    val minPriceCents: Int? = null,
    val maxPriceCents: Int? = null,
    /** When every ticket type is sold in sets, how many the cheapest set holds; [minPriceCents] is then each person's. */
    val minPriceSetSize: Int? = null,
    val posterThumbHash: String? = null,
    /** The landscape production photo; null when there is none, or from a surface that doesn't select it. */
    val coverImageUrl: String? = null,
    val coverThumbHash: String? = null,
) {
    /** A single night: the whole upcoming run is the one listed showtime, so it reads as an event, not a run. */
    val isOneOff: Boolean get() = upcomingShowtimeCount == 1 && showtimes.size == 1

    /**
     * "From $38.87", or just "$41.00" when every ticket costs the same, or "$37.00 each in a group of 5" when
     * every ticket is sold in sets; null when nothing is sold at a fixed price.
     */
    val price: EventPrice? get() = minPriceCents?.let {
        EventPrice(it, from = maxPriceCents != null && maxPriceCents != it, setSize = minPriceSetSize?.takeIf { size -> size > 1 })
    }

    /**
     * What a featured event card offers: the one showtime's own action, or "See dates" over the run.
     * [pinnedSession] is a `featuredSession` block, whose one showtime is the point whatever the run holds.
     * A night in [heldSessionIds] — the viewer holds a place on it — offers their tickets (or their
     * booking), not more of the same: the booked session page is where they get more.
     */
    fun eventPresentation(pinnedSession: Boolean = false, heldSessionIds: Set<Id> = emptySet()): EventPresentation {
        val next = showtimes.firstOrNull()
        if (next != null && (pinnedSession || isOneOff)) {
            val tickets = next.sellsTickets && Vocabulary.activitySaysTickets(type)
            val action = when {
                next.id in heldSessionIds -> if (tickets) EventAction.SHOW_TICKETS else EventAction.VIEW_BOOKING
                next.soldOut -> EventAction.VIEW_EVENT
                !next.sellsTickets || !Vocabulary.activitySaysTickets(type) -> EventAction.BOOK
                else -> EventAction.GET_TICKETS
            }
            return EventPresentation(next, action, moreDates = 0)
        }
        return EventPresentation(next, EventAction.SEE_DATES, moreDates = if (next == null) 0 else max(0, upcomingShowtimeCount - 1))
    }
}

data class EventPrice(val cents: Int, val from: Boolean, val setSize: Int? = null)

/** A featured event's primary action. Every action but [SEE_DATES] opens [EventPresentation.showtime]'s sheet. */
enum class EventAction { GET_TICKETS, BOOK, VIEW_EVENT, SEE_DATES, SHOW_TICKETS, VIEW_BOOKING }

data class EventPresentation(
    /** The showtime the date line describes: the only one, or the next of several. */
    val showtime: ShowtimeSummary?,
    val action: EventAction,
    /** How many more upcoming dates follow [showtime] ("+3 more dates"). */
    val moreDates: Int,
)

/**
 * An event's date line in the business's [zone]: `Fri, Nov 6 · 10 PM – 7 AM` (an overnight end keeps
 * to the time), `Fri, Nov 6 · 10 PM` without an end, and the full `Fri, Nov 6, 10 PM – Sun, Nov 8, 2 AM`
 * once the end is a day or more after the start. Minutes show only when they are not `:00`.
 */
object EventDateLine {
    /**
     * The line for a session of a one-off: a production (`performance.…`) with this one night. Null
     * for a class, or a night of a run, which keep the long form.
     */
    fun forOneOff(activityType: String?, showtimeCount: Int?, start: Instant, end: Instant?, zone: ZoneId): String? =
        if (activityType?.startsWith("performance.") == true && showtimeCount != null && showtimeCount <= 1) {
            format(start, end, zone)
        } else {
            null
        }

    fun format(start: Instant, end: Instant?, zone: ZoneId, locale: Locale = Locale.getDefault()): String {
        val from = start.atZone(zone)
        val day = DateTimeFormatter.ofPattern(dayPattern(locale), locale)
        val startDay = day.format(from)
        val startTime = clock(from.toLocalTime(), locale)
        if (end == null || !end.isAfter(start)) return "$startDay · $startTime"
        val to = end.atZone(zone)
        val endTime = clock(to.toLocalTime(), locale)
        return if (Duration.between(start, end) >= Duration.ofHours(24)) {
            "$startDay, $startTime – ${day.format(to)}, $endTime"
        } else {
            "$startDay · $startTime – $endTime"
        }
    }

    /** Weekday, month and day, short: "Fri, Nov 6" in English, "ven. 6 nov." in French, "vie, 6 nov" in Spanish. */
    private fun dayPattern(locale: Locale): String = when (locale.language) {
        "en" -> "EEE, MMM d"
        "fr" -> "EEE d MMM"
        else -> "EEE, d MMM"
    }

    /** Each end on its own: "10 PM" on the hour, "10:30 PM" otherwise; French "22 h" / "22 h 30"; any other 24-hour clock "22:00" / "7:30". */
    private fun clock(time: LocalTime, locale: Locale): String {
        val twelveHour = (java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, locale) as? java.text.SimpleDateFormat)
            ?.toPattern()?.contains('a') ?: true
        val pattern = when {
            twelveHour && time.minute == 0 -> "h a"
            twelveHour -> "h:mm a"
            locale.language == "fr" && time.minute == 0 -> "H 'h'"
            locale.language == "fr" -> "H 'h' mm"
            else -> "H:mm"
        }
        return DateTimeFormatter.ofPattern(pattern, locale).format(time)
    }
}

/** A blurb's or synopsis's first paragraph (up to its first blank line), as a featured event leads with it; null when blank. */
fun firstParagraph(text: String?): String? =
    text?.trim()?.split(Regex("""\n\s*\n"""), limit = 2)?.first()?.trim()?.takeIf { it.isNotEmpty() }

data class ShowtimesBlock(val id: Id, val title: String?, val nowPlaying: List<Production>, val comingSoon: List<Production>) {
    /** What the block lists, read off its productions: untitled, a theatre's block says "Performances". */
    val listTerm: PerformanceListTerm get() = PerformanceListTerm.resolve((nowPlaying + comingSoon).map { it.type })
}

/**
 * What a performing-arts heading calls its dated occurrences: a stage's are performances, a screen's showtimes.
 * Mirrors the web's `resolvePerformanceListTerm` (and the iOS `PerformanceListTerm`):
 * `PERFORMANCE` only when at least one production is live and none is a screening.
 */
enum class PerformanceListTerm(val heading: String) {
    SHOWTIME("Showtimes"),
    PERFORMANCE("Performances");

    companion object {
        fun resolve(activityTypes: List<String?>): PerformanceListTerm {
            var live = false
            for (type in activityTypes.filterNotNull()) {
                if (type == "film" || type.startsWith("film.")) return SHOWTIME
                if (type.startsWith("performance.") || type == "other.performance") live = true
            }
            return if (live) PERFORMANCE else SHOWTIME
        }
    }
}

/** The performance metafields a production card shows, read the way `performanceMetadata.ts` does. */
internal data class PerformanceFacts(
    val runtimeMinutes: Int?,
    val contentRating: String?,
    val presentationFormat: String?,
    val accessibility: List<String>,
) {
    companion object {
        private val formats = setOf("live", "digital", "film-35mm", "film-70mm", "3d", "imax")
        private val accessibilityOptions = listOf("asl-interpreted", "audio-described", "captioned", "relaxed")

        fun of(entries: List<MetadataEntryDto>): PerformanceFacts {
            val map = entries.filter { it.values.isNotEmpty() }.associate { it.name to it.values }
            fun scalar(key: String) = map[key]?.firstOrNull()?.takeIf { it.isNotBlank() }
            return PerformanceFacts(
                runtimeMinutes = scalar("sessions.runtime")?.toDoubleOrNull()?.takeIf { it.isFinite() }?.let { max(0, it.roundToInt()) },
                contentRating = scalar("sessions.content.rating"),
                presentationFormat = scalar("sessions.presentation.format")?.takeIf { it in formats },
                accessibility = map["sessions.accessibility"].orEmpty().filter { it in accessibilityOptions },
            )
        }

        /** "1h 32m", as `formatRuntime` writes it. */
        fun runtime(minutes: Int): String {
            val hours = minutes / 60
            val rest = minutes % 60
            return when {
                hours == 0 -> "${rest}m"
                rest == 0 -> "${hours}h"
                else -> "${hours}h ${rest}m"
            }
        }

        fun formatLabel(format: String): String = when (format) {
            "digital" -> "Digital"
            "film-35mm" -> "35mm"
            "film-70mm" -> "70mm"
            "3d" -> "3D"
            "imax" -> "IMAX"
            else -> format
        }

        /** Compact accessibility labels, as the web's showtime chips abbreviate them. */
        fun abbreviation(option: String): String = when (option) {
            "asl-interpreted" -> "ASL"
            "audio-described" -> "AD"
            "captioned" -> "CC"
            else -> "Relaxed"
        }
    }
}

@Serializable data class PosterDto(val url: String, val thumbhash: String? = null, val aspectRatio: Double? = null)

@Serializable data class ShowtimeDto(
    val id: Id,
    @Contextual val startAt: Instant,
    @Contextual val endAt: Instant? = null,
    val spotsRemaining: Int? = null,
    val availability: String? = null,
    val soldOut: Boolean = false,
    val sellsTickets: Boolean = true,
    val metadata: List<MetadataEntryDto> = emptyList(),
)

/** A `HomeBlockProduction`, as the showtimes block and the featured-event blocks select it. */
@Serializable data class ProductionDto(
    val id: Id,
    val name: String,
    val type: String? = null,
    val synopsis: String? = null,
    val poster: PosterDto? = null,
    /** The production photo; [poster] is this same image when the show has no key art. */
    val coverImage: PosterDto? = null,
    val runStartDate: String? = null,
    val runEndDate: String? = null,
    val venueName: String? = null,
    val metadata: List<MetadataEntryDto> = emptyList(),
    val lineup: BillingLineupDto? = null,
    val showtimes: List<ShowtimeDto> = emptyList(),
    val minPriceCents: Int? = null,
    val maxPriceCents: Int? = null,
    val minPriceSetSize: Int? = null,
    /** Null only from a server that predates it: then the listed showtimes are the whole run as far as anyone knows. */
    val upcomingShowtimeCount: Int? = null,
)

@Serializable internal data class ShowtimesConfigDto(
    val title: String? = null,
    val showComingSoon: Boolean = false,
    val nowPlaying: List<ProductionDto> = emptyList(),
    val comingSoon: List<ProductionDto> = emptyList(),
)

@Serializable internal data class FeaturedEventDto(val event: ProductionDto? = null)

@Serializable internal data class HomeBlockDto(
    val id: Id,
    val kind: String,
    val visible: Boolean = true,
    val showtimes: ShowtimesConfigDto? = null,
    val featuredSession: FeaturedEventDto? = null,
    val featuredActivity: FeaturedEventDto? = null,
)

@Serializable internal data class PublicChannelDto(val homePageBlocks: List<HomeBlockDto> = emptyList())

@Serializable internal data class ChannelsDto(val public: PublicChannelDto? = null)

@Serializable internal data class ShowtimesBusinessDto(val id: Id, val channels: ChannelsDto = ChannelsDto())

@Serializable internal data class ShowtimesData(val business: ShowtimesBusinessDto? = null)

@Serializable private data class ShowtimesHandleVars(val handle: String)

/** The showtimes home block, beside [SessionsRepository]. A showtime books through [SessionBookingRepository]. */
class ShowtimesRepository(private val client: GraphQlClient, private val webOrigin: String) {

    suspend fun showtimes(handle: String): ShowtimesPage {
        val data: ShowtimesData = client.execute(ShowtimeDocuments.SHOWTIMES_NAME, ShowtimeDocuments.SHOWTIMES, ShowtimesHandleVars(handle))
        val homeBlocks = data.business?.channels?.public?.homePageBlocks.orEmpty()
        val blocks = homeBlocks.mapNotNull { block ->
            val config = block.showtimes ?: return@mapNotNull null
            if (!block.visible) return@mapNotNull null
            ShowtimesBlock(
                id = block.id,
                title = config.title?.takeIf { it.isNotBlank() },
                nowPlaying = config.nowPlaying.map { it.toDomain().withAbsolutePoster() },
                comingSoon = if (config.showComingSoon) config.comingSoon.map { it.toDomain().withAbsolutePoster() } else emptyList(),
            ).takeIf { it.nowPlaying.isNotEmpty() || it.comingSoon.isNotEmpty() }
        }
        // A featured event's "See dates" opens the production page, which may be the only place it is listed.
        val featured = homeBlocks.filter { it.visible }
            .flatMap { listOfNotNull(it.featuredActivity?.event, it.featuredSession?.event) }
            .map { it.toDomain().withAbsolutePoster() }
        return ShowtimesPage(blocks, featured)
    }

    /** Uploaded posters come back host-relative (`/assets/images/…`); an image loader needs the site's origin. */
    private fun Production.withAbsolutePoster() = copy(
        posterUrl = HomeAssets.resolve(posterUrl, webOrigin),
        coverImageUrl = HomeAssets.resolve(coverImageUrl, webOrigin),
    )
}

/** The page's showtimes blocks, plus the productions its featured-event blocks pin. */
data class ShowtimesPage(val blocks: List<ShowtimesBlock>, val featured: List<Production> = emptyList()) {
    /** A production by its activity id: a showtimes block's copy first, then a featured event's. */
    fun production(id: String): Production? =
        (blocks.flatMap { it.nowPlaying + it.comingSoon } + featured).firstOrNull { it.id.raw == id }
}

fun ProductionDto.toDomain(): Production {
    val facts = PerformanceFacts.of(metadata)
    return Production(
        id = id,
        name = name,
        type = type,
        synopsis = synopsis?.takeIf { it.isNotBlank() },
        posterUrl = poster?.url,
        posterThumbHash = poster?.thumbhash,
        coverImageUrl = coverImage?.url,
        coverThumbHash = coverImage?.thumbhash,
        runStartDate = runStartDate?.let(::runDate),
        runEndDate = runEndDate?.let(::runDate),
        venueName = venueName,
        lineup = lineup?.toBillingLineup()?.takeIf { it.sets.isNotEmpty() },
        trailer = VideoLink.trailer(metadata),
        chips = buildList {
            facts.runtimeMinutes?.let { add(PerformanceFacts.runtime(it)) }
            facts.contentRating?.let { add("Rated $it") }
            facts.presentationFormat?.takeIf { it != "live" }?.let { add(PerformanceFacts.formatLabel(it)) }
        },
        showtimes = showtimes.map {
            ShowtimeSummary(it.id, it.startAt, it.endAt, it.spotsRemaining, it.soldOut, PerformanceFacts.of(it.metadata).accessibility, it.sellsTickets, it.availability)
        },
        runtimeMinutes = facts.runtimeMinutes,
        contentRating = facts.contentRating,
        presentationFormat = facts.presentationFormat?.takeIf { it != "live" },
        upcomingShowtimeCount = upcomingShowtimeCount ?: showtimes.size,
        minPriceCents = minPriceCents,
        maxPriceCents = maxPriceCents,
        minPriceSetSize = minPriceSetSize,
    )
}

/** A run date is a calendar day (`YYYY-MM-DD`), so it never shifts a day. */
internal fun runDate(raw: String): LocalDate? = runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()
