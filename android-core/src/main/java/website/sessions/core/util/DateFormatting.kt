package website.sessions.core.util

import android.text.format.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Session date/time formatting in the business timezone. Falls back to the
 * device zone when the business hasn't published one.
 */
class DateFormatters(timezone: String?) {
    val zone: ZoneId = runCatching { ZoneId.of(timezone) }.getOrDefault(ZoneId.systemDefault())

    private val dayHeader = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())
    private val time = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    // "Dec 23, 2026" ("23 déc. 2026"): the abbreviated month, as iPhone's purchase cards write
    // Renews / Ends / Expires. Lazy, so building the formatters never asks the platform for a pattern.
    private val mediumDate by lazy { localizedFormatter("yMMMd", zone) }

    fun dayKey(instant: Instant): LocalDate = instant.atZone(zone).toLocalDate()

    fun dayHeader(instant: Instant): String = dayHeader.format(instant.atZone(zone))

    fun time(instant: Instant): String = time.format(instant.atZone(zone))

    /** "Dec 23, 2026", in the locale's own order. */
    fun mediumDate(instant: Instant): String = mediumDate.format(instant)

    /** "2:00 PM – 3:30 PM" (or just the start when no end). */
    fun timeRange(start: Instant, end: Instant?): String =
        if (end == null) time(start) else "${time(start)} – ${time(end)}"

    /** "Monday, January 15 · 2:00 PM – 3:30 PM" */
    fun longDateTime(start: Instant, end: Instant?): String =
        "${dayHeader(start)} · ${timeRange(start, end)}"

    /** "January 15 – February 28" for date-only ranges (challenges). */
    fun dateRange(start: Instant?, end: Instant?): String {
        val s = start?.let { DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault()).format(it.atZone(zone)) }
        val e = end?.let { DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault()).format(it.atZone(zone)) }
        return listOfNotNull(s, e).joinToString(" – ")
    }
}

/**
 * A formatter built from a CLDR skeleton ("MMMd" gives "Oct 19" in English,
 * "19 oct." in French) in the locale's own order, in [zone] — the business's
 * timezone where the date belongs to the business.
 */
fun localizedFormatter(skeleton: String, zone: ZoneId, locale: Locale = Locale.getDefault()): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).withZone(zone)

/** The business's zone, or the device's when it has none (or an unknown id). */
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
 * ("mar. 1 déc. · 16:30"). On [zone]'s clock. [bestPattern] is `DateFormat.getBestDateTimePattern`.
 */
fun formatShortDateTime(
    at: Instant,
    zone: ZoneId,
    locale: Locale = Locale.getDefault(),
    bestPattern: (Locale, String) -> String = DateFormat::getBestDateTimePattern,
): String {
    fun format(skeleton: String) = DateTimeFormatter.ofPattern(bestPattern(locale, skeleton), locale).withZone(zone).format(at)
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
    fun format(skeleton: String) = DateTimeFormatter.ofPattern(bestPattern(locale, skeleton), locale).withZone(zone).format(at)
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
