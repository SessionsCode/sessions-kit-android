package website.sessions.buyer.data

import website.sessions.core.util.Money
import java.math.BigDecimal
import java.net.URI
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale

// Pure presentation helpers the home blocks share — kept free of Android and
// Compose so the JVM tests exercise them directly.

/** Resolves root-relative asset paths (`/assets/…`) against the app's host. */
object HomeAssets {
    fun resolve(raw: String?, base: String): String? {
        if (raw.isNullOrBlank()) return null
        if (runCatching { URI(raw).scheme }.getOrNull() != null) return raw
        return base.trimEnd('/') + "/" + raw.trimStart('/')
    }
}

/**
 * A carousel's cards: an empty config means every record in natural order; a
 * curated config yields the referenced records in config order (skipping ids
 * with no live record), each with its optional blurb override.
 */
fun <T> resolveCarousel(items: List<CarouselItem>, records: List<T>, id: (T) -> String): List<Pair<T, String?>> {
    if (items.isEmpty()) return records.map { it to null }
    val lookup = records.associateBy(id)
    return items.mapNotNull { item -> lookup[item.id]?.let { it to item.blurb?.takeIf { b -> b.isNotBlank() } } }
}

/** Days / hours / minutes / seconds left until a countdown's target. */
data class CountdownParts(val days: Long, val hours: Long, val minutes: Long, val seconds: Long)

/** The time left until [target], or null once it has passed (the countdown then hides). */
fun countdownParts(target: Instant, now: Instant): CountdownParts? {
    val remaining = Duration.between(now, target)
    if (remaining.isNegative || remaining.isZero) return null
    val seconds = remaining.seconds
    return CountdownParts(
        days = seconds / 86_400,
        hours = (seconds % 86_400) / 3_600,
        minutes = (seconds % 3_600) / 60,
        seconds = seconds % 60,
    )
}

/** Formats minor-unit amounts in the business currency, as the web's `formatPriceFromSubunits` and iOS home blocks do: narrow symbol, two places. */
object HomeMoney {
    fun format(cents: Int, currencyCode: String, locale: Locale = Locale.getDefault()): String =
        Money.format(cents, currencyCode, locale = locale)
}

/** The effective (viewer) price, with the list price struck through when a rule lowered it. */
data class EffectivePrice(val effective: String, val strikethrough: String?)

fun effectivePrice(base: Int, effective: Int?, format: (Int) -> String): EffectivePrice {
    val value = effective ?: base
    return if (value < base) EffectivePrice(format(value), format(base)) else EffectivePrice(format(base), null)
}

/** One display line of a location's weekly hours: `"Mon–Fri"` + `"6 AM–9 PM"`. */
data class WeeklyHoursLine(val days: String, val hours: String)

/**
 * Formats structured weekly hours the way the web `formatWeeklyHours` does:
 * consecutive days (Monday first) with identical hours collapse into one line,
 * several ranges in a day join with commas, and days closed between the first
 * and last open day read [closedLabel] — or, without one (the About page, as
 * on the web), are left out.
 */
fun formatWeeklyHours(days: List<WeeklyHoursDay>?, locale: Locale, closedLabel: String?): List<WeeklyHoursLine> {
    if (days.isNullOrEmpty()) return emptyList()
    val order = listOf(
        WeekDay.Monday, WeekDay.Tuesday, WeekDay.Wednesday, WeekDay.Thursday,
        WeekDay.Friday, WeekDay.Saturday, WeekDay.Sunday,
    )
    val byDay = days.filter { it.day != WeekDay.Unknown }.groupBy { it.day }
    val labels = order.map { day ->
        val ranges = byDay[day].orEmpty().flatMap { it.ranges }
            .mapNotNull { range -> parseTime(range.open)?.let { open -> parseTime(range.close)?.let { close -> open to close } } }
            .filter { (open, close) -> close > open }
            .sortedBy { it.first }
        if (ranges.isEmpty()) null else ranges.joinToString(", ") { (open, close) -> "${formatTime(open, locale)}–${formatTime(close, locale)}" }
    }
    val first = labels.indexOfFirst { it != null }
    if (first == -1) return emptyList()
    val last = labels.indexOfLast { it != null }

    fun dayName(index: Int) = DayOfWeek.of(index + 1).getDisplayName(TextStyle.SHORT, locale)
    val lines = mutableListOf<WeeklyHoursLine>()
    var start = first
    for (index in first + 1..last + 1) {
        if (index <= last && labels[index] == labels[start]) continue
        val end = index - 1
        val days = if (start == end) dayName(start) else "${dayName(start)}–${dayName(end)}"
        (labels[start] ?: closedLabel)?.let { lines += WeeklyHoursLine(days, it) }
        start = index
    }
    return lines
}

/**
 * Whether a block has anything to show — the web `BlockReveal hasContent`. A
 * block without content renders nothing (and takes no gap), so an operator's
 * half-configured block never leaves an empty heading on the page.
 * [showtimesBlockIds] are the `showtimes` blocks the showtimes query found
 * productions for.
 */
fun blockHasContent(
    block: HomePageBlock,
    page: HomePage,
    showtimesBlockIds: Set<String>,
    canWriteReview: Boolean = false,
): Boolean = when (block.kind) {
    HomeBlockKind.Hero, HomeBlockKind.Schedule, HomeBlockKind.Booking -> true
    // With no reviews yet, the block still shows its empty state when the
    // viewer may write the first one (as on web and iOS).
    HomeBlockKind.Reviews -> page.reviews.isNotEmpty() || canWriteReview
    HomeBlockKind.StaffCarousel ->
        block.staffCarousel?.let { resolveCarousel(it.items, page.staff) { s -> s.id }.isNotEmpty() } == true
    HomeBlockKind.ActivityCarousel ->
        block.activityCarousel?.let { resolveCarousel(it.items, page.activities) { a -> a.id }.isNotEmpty() } == true
    HomeBlockKind.MediaCarousel -> block.mediaCarousel?.items.orEmpty().any { it.image != null }
    HomeBlockKind.LinksGrid ->
        block.linksGrid?.let { it.items.isNotEmpty() || (it.showSocialLinks && page.socialLinks.isNotEmpty()) } == true
    HomeBlockKind.ProductsGrid -> block.productsGrid?.let { it.items.isNotEmpty() || it.introOffers.isNotEmpty() } == true
    HomeBlockKind.RichText -> !block.richText?.body.isNullOrEmpty()
    HomeBlockKind.CallToAction -> !block.callToAction?.heading.isNullOrEmpty()
    HomeBlockKind.Faq -> block.faq?.items.orEmpty().isNotEmpty()
    HomeBlockKind.Location -> block.location?.let { config ->
        config.location != null || !(config.blurb ?: config.location?.description).isNullOrBlank()
    } == true
    HomeBlockKind.LeadCapture -> page.emailMarketingCollecting
    HomeBlockKind.Video -> block.video?.let { it.video != null || !it.embedUrl.isNullOrBlank() } == true
    HomeBlockKind.Stats -> block.stats?.items.orEmpty().isNotEmpty()
    HomeBlockKind.Goal -> block.goal != null
    HomeBlockKind.LogoStrip -> block.logoStrip?.items.orEmpty().any { it.image != null }
    HomeBlockKind.FeaturedLeague -> block.featuredLeague?.league != null
    HomeBlockKind.ChallengeLeaderboard -> block.challengeLeaderboard?.challenge != null
    HomeBlockKind.ChallengesList -> block.challengesList?.items.orEmpty().isNotEmpty()
    HomeBlockKind.PricingTable -> block.pricingTable?.columns.orEmpty().isNotEmpty()
    HomeBlockKind.InstagramFeed -> block.instagramFeed?.items.orEmpty().isNotEmpty()
    HomeBlockKind.Showtimes -> block.id in showtimesBlockIds
    HomeBlockKind.FeaturedSession -> block.featuredSession?.event != null
    HomeBlockKind.FeaturedActivity -> block.featuredActivity?.event != null
    HomeBlockKind.Highlights -> page.highlights.isNotEmpty()
    HomeBlockKind.Amenities -> page.amenities.isNotEmpty()
    HomeBlockKind.Locations -> page.coveredLocations.isNotEmpty()
    HomeBlockKind.LocationFinder -> true
    HomeBlockKind.Unknown -> false
}

/** One row of the home page list: a block, or the host's strip beneath the hero. */
sealed interface HomeBlockEntry {
    val key: String

    data class Block(val block: HomePageBlock) : HomeBlockEntry {
        override val key: String get() = "block-${block.id}"
    }

    data object HeroAccessory : HomeBlockEntry {
        override val key: String get() = "hero-accessory"
    }

    /**
     * The brand cover a page that doesn't lead with a hero gets: the hero
     * drawn on the brand gradient with the business's name, compact, no CTAs.
     */
    data object Cover : HomeBlockEntry {
        override val key: String get() = "brand-cover"
    }
}

/**
 * The page's rows in order: every rendered block that has content, with the
 * hero accessory (personalization + entry points) right after the first hero —
 * or first of all on a page without one, so it never disappears.
 *
 * With [synthesizeCover], a page whose first block isn't a hero leads with a
 * [HomeBlockEntry.Cover] instead, and the accessory follows that cover.
 */
fun homeBlockEntries(
    page: HomePage,
    showtimesBlockIds: Set<String>,
    canWriteReview: Boolean = false,
    hasHeroAccessory: Boolean = true,
    synthesizeCover: Boolean = false,
): List<HomeBlockEntry> {
    val entries = mutableListOf<HomeBlockEntry>()
    // No accessory, no slot: an empty entry would still take a list gap.
    var accessoryPlaced = !hasHeroAccessory
    val blocks = page.renderedBlocks.filter { blockHasContent(it, page, showtimesBlockIds, canWriteReview) }
    if (synthesizeCover && blocks.firstOrNull()?.kind != HomeBlockKind.Hero) {
        entries += HomeBlockEntry.Cover
        if (!accessoryPlaced) {
            entries += HomeBlockEntry.HeroAccessory
            accessoryPlaced = true
        }
    }
    blocks.forEach { block ->
        entries += HomeBlockEntry.Block(block)
        if (block.kind == HomeBlockKind.Hero && !accessoryPlaced) {
            entries += HomeBlockEntry.HeroAccessory
            accessoryPlaced = true
        }
    }
    if (!accessoryPlaced) entries.add(0, HomeBlockEntry.HeroAccessory)
    return entries
}

/** The list index a `block` CTA scrolls to, or null for a stale target. */
fun homeBlockIndex(entries: List<HomeBlockEntry>, blockId: String?): Int? {
    if (blockId.isNullOrBlank()) return null
    return entries.indexOfFirst { it is HomeBlockEntry.Block && it.block.id == blockId }.takeIf { it >= 0 }
}

/** `"HH:mm"` → minutes after midnight (a `"24:00"` close is 1440). */
private fun parseTime(raw: String): Int? {
    val parts = raw.split(':')
    val hours = parts.getOrNull(0)?.toIntOrNull() ?: return null
    val minutes = parts.getOrNull(1)?.toIntOrNull() ?: 0
    if (hours !in 0..24 || minutes !in 0..59) return null
    return hours * 60 + minutes
}

/** "6 AM" for a whole hour, "6:30 AM" otherwise, in the locale's clock. */
private fun formatTime(minutes: Int, locale: Locale): String {
    val time = LocalTime.of((minutes / 60) % 24, minutes % 60)
    val twelveHour = (java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, locale) as? java.text.SimpleDateFormat)
        ?.toPattern()?.contains('a') ?: true
    val pattern = when {
        twelveHour && time.minute == 0 -> "h a"
        twelveHour -> "h:mm a"
        time.minute == 0 -> "H 'h'"
        else -> "H 'h' mm"
    }
    return DateTimeFormatter.ofPattern(pattern, locale).format(time)
}
