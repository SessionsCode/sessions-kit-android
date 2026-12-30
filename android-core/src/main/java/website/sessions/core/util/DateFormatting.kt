package website.sessions.core.util

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Session date/time formatting. Times, rows, day headings and day grouping read in [zone], the
 * device's own, so they always agree (#4086); [businessZone] (the business's published zone, or
 * the device's when it has none) is for what the business's clock means: Renews / Ends /
 * Expires and hold dates ([mediumDate]), date windows ([dateRange]) and league nights. The
 * web's `AppTimezone` `viewer` and `business`.
 */
class DateFormatters(
    timezone: String?,
    private val locale: Locale = Locale.getDefault(),
    /** `DateFormat.getBestDateTimePattern`; the JVM tests hand in the patterns Android gives. */
    private val bestPattern: (Locale, String) -> String = DateFormat::getBestDateTimePattern,
) {
    /** The zone everything shown reads in: this device's. */
    val zone: ZoneId = ZoneId.systemDefault()

    /** The business's own zone, for windows, validity and league nights. */
    val businessZone: ZoneId = businessZone(timezone)

    // Every pattern is the locale's own skeleton, never a hand-written English one: "Friday,
    // December 18" and "6:30 PM" in English, "vendredi 18 décembre" and "6 h 30" in French — as
    // the session page writes them ([formatDayAndTime]). Lazy, so building the formatters never
    // asks the platform for a pattern.
    private val dayHeader by lazy { formatter("EEEEMMMMd") }
    private val shortDay by lazy { formatter("EEEMMMd") }
    private val time by lazy { formatter("jmm") }
    // "Dec 23, 2026" ("23 déc. 2026"): the abbreviated month, as iPhone's purchase cards write
    // Renews / Ends / Expires — a window on the business's clock.
    private val mediumDate by lazy { formatter("yMMMd", businessZone) }
    private val businessMonthDay by lazy { formatter("MMMMd", businessZone) }

    private fun formatter(skeleton: String, zone: ZoneId = this.zone): DateTimeFormatter =
        DateTimeFormatter.ofPattern(localePattern(locale, skeleton, bestPattern), locale).withZone(zone)

    fun dayKey(instant: Instant): LocalDate = instant.atZone(zone).toLocalDate()

    /** "Friday, December 18" ("vendredi 18 décembre"). */
    fun dayHeader(instant: Instant): String = dayHeader.format(instant)

    /** "Fri, Dec 18" ("ven. 18 déc."): the day on a line that has more to say. */
    fun shortDay(instant: Instant): String = shortDay.format(instant)

    /** "6:30 PM" ("18 h 30", "6 h 30"), on the locale's own clock with the hour never padded. */
    fun time(instant: Instant): String = time.format(instant)

    /** "Dec 23, 2026", in the locale's own order, on the business's clock. */
    fun mediumDate(instant: Instant): String = mediumDate.format(instant)

    /** "2:00 PM – 3:30 PM" ("14 h 00 – 15 h 30", "6 h 30 – 7 h 20"), or just the start when no end. */
    fun timeRange(start: Instant, end: Instant?): String =
        if (end == null) time(start) else "${time(start)} – ${time(end)}"

    /** "Monday, January 15 · 2:00 PM – 3:30 PM" ("lundi 15 janvier · 14 h 00 – 15 h 30"). */
    fun longDateTime(start: Instant, end: Instant?): String =
        "${dayHeader(start)} · ${timeRange(start, end)}"

    /** "Mon, Jan 15 · 2:00 PM – 3:30 PM" ("lun. 15 janv. · 14 h 00 – 15 h 30"): one card line. */
    fun shortDateTime(start: Instant, end: Instant?): String =
        "${shortDay(start)} · ${timeRange(start, end)}"

    /** "January 15 – February 28" for date-only windows (challenges), on the business's clock. */
    fun dateRange(start: Instant?, end: Instant?): String {
        val s = start?.let { businessMonthDay.format(it) }
        val e = end?.let { businessMonthDay.format(it) }
        return listOfNotNull(s, e).joinToString(" – ")
    }
}

/**
 * [DateFormatters] in the language the app's strings are drawn in ([stringsLocale]), with the
 * phone's region. A screen takes its formatters here, never from `Locale.getDefault()`: on a phone
 * set to a language the apps don't ship (German), that is the device's language, and English copy
 * would sit around "Donnerstag, 24. Dezember".
 */
@Composable
fun rememberDateFormatters(timezone: String?): DateFormatters {
    val locale = stringsLocale()
    return remember(timezone, locale) { DateFormatters(timezone, locale) }
}

/**
 * A formatter built from a CLDR skeleton ("MMMd" gives "Oct 19" in English,
 * "19 oct." in French) in the locale's own order, in [zone] — the business's
 * timezone where the date belongs to the business.
 */
fun localizedFormatter(skeleton: String, zone: ZoneId, locale: Locale = Locale.getDefault()): DateTimeFormatter =
    DateTimeFormatter.ofPattern(localePattern(locale, skeleton), locale).withZone(zone)

/**
 * [localizedFormatter] with no zone, for a calendar day, month or wall-clock time that is already
 * local (a `LocalDate`, `YearMonth`, `LocalTime`): "LLLLy" gives "December 2026" ("décembre 2026").
 */
fun localizedFormatter(skeleton: String, locale: Locale = Locale.getDefault()): DateTimeFormatter =
    DateTimeFormatter.ofPattern(localePattern(locale, skeleton), locale)

/**
 * The locale's own pattern for a CLDR [skeleton] (`DateFormat.getBestDateTimePattern`) with the
 * hour never padded. French Canadian's best clock is "HH 'h' mm" ("09 h 30"); every Sessions
 * client writes "9 h 30", "16 h 30", "6 h 30 – 7 h 20" in any French — a skeleton with a time in
 * it takes French Canadian's pattern for every French locale, since France's is "HH:mm", as the
 * web's `clockLocale` and iPhone's `SessionsDateFormat` do. Build every user-facing date or time
 * pattern here, or through [localizedFormatter], never by hand. [bestPattern] is
 * `DateFormat.getBestDateTimePattern`; the JVM tests hand in the patterns Android gives.
 */
fun localePattern(
    locale: Locale,
    skeleton: String,
    bestPattern: (Locale, String) -> String = DateFormat::getBestDateTimePattern,
): String = unpaddedHour(bestPattern(clockPatternLocale(locale, skeleton), skeleton))

/** [Locale.CANADA_FRENCH] for any French [skeleton] that writes an hour; [locale] otherwise. */
internal fun clockPatternLocale(locale: Locale, skeleton: String): Locale =
    if (locale.language == "fr" && skeleton.any { it in "jJCHhKk" }) Locale.CANADA_FRENCH else locale

/**
 * [pattern] with each padded hour field ("HH", "hh", "kk", "KK") cut to one letter, quoted
 * literals left alone: "HH 'h' mm" → "H 'h' mm", "HH:mm" → "H:mm", "h:mm a" unchanged.
 */
internal fun unpaddedHour(pattern: String): String = buildString {
    var quoted = false
    var i = 0
    while (i < pattern.length) {
        val c = pattern[i]
        append(c)
        if (c == '\'') quoted = !quoted
        if (!quoted && c in "HhKk") {
            while (i + 1 < pattern.length && pattern[i + 1] == c) i++
        }
        i++
    }
}

/**
 * The business's zone, or the device's when it has none (or an unknown id): for what the
 * business's clock means (windows, validity, league nights, text sent to others), never for
 * showing a session's time, which reads in the device's zone.
 */
fun businessZone(timezone: String?): ZoneId =
    timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()

/**
 * The short name of [zone] at [at] ("PST", "GMT+09:00") when its clock reads
 * differently from [viewer]'s at that instant, else null. Compares offsets,
 * not names: Toronto and New York show the same hours. The web's
 * `zoneLabelIfDifferent`.
 */
fun zoneLabelIfDifferent(
    at: Instant,
    zone: ZoneId,
    viewer: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String? {
    if (zone.rules.getOffset(at) == viewer.rules.getOffset(at)) return null
    return DateTimeFormatter.ofPattern("zzz", locale).withZone(zone).format(at).ifBlank { null }
}

/**
 * "November 16 · 6:30–7:30am PST" with the time and zone held on one line, so
 * a narrow row breaks after the date's "·" rather than inside the range. The
 * web's `keepTimeTogether`.
 */
fun keepTimeTogether(label: String): String {
    val split = label.lastIndexOf(" · ")
    if (split < 0) return label
    val time = label.substring(split + 3).replace(" ", "\u00A0").replace("–", "\u2060–\u2060")
    return label.substring(0, split + 3) + time
}

/**
 * A session's day and time the way the web's `formatSessionDateTime`
 * writes it: "April 20 · 8:00am",
 * or with an end "April 20 · 8:00–9:30am" / "April 20 · 11:30am–1:00pm".
 * The year joins the date only for a session in a year before [today]'s.
 * English keeps the web's compact lowercase `am`/`pm` with the period said
 * once when both ends share it; other locales use the locale's own time
 * format ("20 avril · 19 h 00–20 h 30"). Dates and times are on [zone]'s clock.
 */
fun formatSessionDateTime(
    start: Instant,
    end: Instant?,
    zone: ZoneId,
    today: Instant = Instant.now(),
    locale: Locale = Locale.getDefault(),
): String {
    val startAt = start.atZone(zone)
    val skeleton = if (startAt.year < today.atZone(zone).year) "yMMMMd" else "MMMMd"
    val date = localizedFormatter(skeleton, zone, locale).format(start)
    val endAt = end?.atZone(zone)
    val time = if (locale.language == "en") {
        englishTime(startAt.hour, startAt.minute, endAt?.hour, endAt?.minute)
    } else {
        val format = localizedFormatter("jmm", zone, locale)
        if (end == null) format.format(start) else "${format.format(start)}–${format.format(end)}"
    }
    return "$date · $time"
}

/**
 * "Tue, Dec 1 · 4:30 PM" — a dated moment in a row (a deadline, a check-in), short enough to sit
 * under a title: the web's `formatShortDateTime`. The day and the clock are the locale's own
 * skeletons (`EEEMMMd`, `jmm`), as the session header writes its time, so the two read alike
 * ("mar. 1 déc. · 16 h 30"). On [zone]'s clock. [bestPattern] is `DateFormat.getBestDateTimePattern`.
 */
fun formatShortDateTime(
    at: Instant,
    zone: ZoneId,
    locale: Locale = Locale.getDefault(),
    bestPattern: (Locale, String) -> String = DateFormat::getBestDateTimePattern,
): String {
    fun format(skeleton: String) = DateTimeFormatter.ofPattern(localePattern(locale, skeleton, bestPattern), locale).withZone(zone).format(at)
    return "${format("EEEMMMd")} · ${format("jmm")}"
}

/**
 * "Thursday, December 10 · 7:00 PM" — a session page's date line under its title: the whole
 * day and the start time, so the hour is in view beside Book however tall the photo. The day and
 * the clock are the locale's own skeletons (`EEEEMMMMd`, `jmm`): "jeudi 10 décembre · 19 h 00".
 * On [zone]'s clock (the business's). iPhone's `SessionDetailBody.dateLineText`.
 */
fun formatDayAndTime(
    at: Instant,
    zone: ZoneId,
    locale: Locale = Locale.getDefault(),
    bestPattern: (Locale, String) -> String = DateFormat::getBestDateTimePattern,
): String {
    fun format(skeleton: String) = DateTimeFormatter.ofPattern(localePattern(locale, skeleton, bestPattern), locale).withZone(zone).format(at)
    return "${format("EEEEMMMMd")} · ${format("jmm")}"
}

/**
 * "12:00–12:50 pm", "11:30 am–1:00 pm" or "8:00 am": a session's clock as a summary line writes
 * it, the period set apart by a space and said once when both ends share it — the web's
 * "12:00–12:50 pm". Another locale writes the locale's own clock (`jmm`): "12:00–12:50" in
 * French. On [zone]'s clock.
 */
fun formatClockRange(start: Instant, end: Instant?, zone: ZoneId, locale: Locale = Locale.getDefault()): String {
    if (locale.language != "en") {
        val format = localizedFormatter("jmm", zone, locale)
        return if (end == null) format.format(start) else "${format.format(start)}–${format.format(end)}"
    }
    return englishClockRange(start.atZone(zone).let { it.hour to it.minute }, end?.atZone(zone)?.let { it.hour to it.minute })
}

/** The English half of [formatClockRange], on plain hours and minutes so the JVM tests can run it. */
internal fun englishClockRange(start: Pair<Int, Int>, end: Pair<Int, Int>?): String {
    fun clock(time: Pair<Int, Int>) = "${if (time.first % 12 == 0) 12 else time.first % 12}:${time.second.toString().padStart(2, '0')}"
    fun period(time: Pair<Int, Int>) = if (time.first >= 12) "pm" else "am"
    if (end == null) return "${clock(start)} ${period(start)}"
    return if (period(start) == period(end)) {
        "${clock(start)}–${clock(end)} ${period(end)}"
    } else {
        "${clock(start)} ${period(start)}–${clock(end)} ${period(end)}"
    }
}

/** "8:00am", "8:00–9:00am" or "11:30am–1:00pm": the web's `formatShortTime(Range)`. */
private fun englishTime(startHour: Int, startMinute: Int, endHour: Int?, endMinute: Int?): String {
    fun clock(hour: Int, minute: Int) = "${if (hour % 12 == 0) 12 else hour % 12}:${minute.toString().padStart(2, '0')}"
    fun period(hour: Int) = if (hour >= 12) "pm" else "am"
    if (endHour == null || endMinute == null) return clock(startHour, startMinute) + period(startHour)
    return if (period(startHour) == period(endHour)) {
        "${clock(startHour, startMinute)}–${clock(endHour, endMinute)}${period(endHour)}"
    } else {
        "${clock(startHour, startMinute)}${period(startHour)}–${clock(endHour, endMinute)}${period(endHour)}"
    }
}
