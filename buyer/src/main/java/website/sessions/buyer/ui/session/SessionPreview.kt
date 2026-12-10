package website.sessions.buyer.ui.session

import website.sessions.buyer.data.AccountBooking
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.data.StaffRef
import website.sessions.core.design.SessionCoverImage
import website.sessions.core.util.DetailPreviews
import java.time.Instant

/**
 * A session as the row tapped to open it already knew it — the title, when,
 * where, who's teaching, and the viewer's own place when the row came from
 * their bookings — so the session screen's first frame draws all of that and
 * keeps skeletons for the rest (price, availability, the map, Book).
 *
 * The list hands it over with [handOff] just before it navigates; the
 * screen's view model takes it once (see [DetailPreviews]).
 */
data class SessionPreview(
    val title: String,
    val startAt: Instant,
    val endAt: Instant?,
    val locationName: String?,
    val locationAddress: String? = null,
    /**
     * Whether the row knew who teaches it and what it's about. Every list
     * query now selects both; false only for a row that didn't (those parts
     * stay skeletons).
     */
    val knowsDetails: Boolean = false,
    val instructors: List<StaffRef> = emptyList(),
    val description: String? = null,
    /** The viewer's place, when the row knew it (and it isn't a cancelled one). */
    val booking: Booking? = null,
    /**
     * The page will offer "All dates" (or "All performances"): the activity
     * repeats, or the schedule lists other dates of it. Its row is reserved.
     */
    val hasOtherDates: Boolean = false,
    /**
     * The activity's cover as the row drew it (its smaller copy and ThumbHash): the page's photo
     * band paints the whole ThumbHash, then this copy, then the full photo, with nothing moving.
     */
    val cover: SessionCoverImage? = null,
    /**
     * Whether the row knew if there is a cover. A row that did and had none opens on the title;
     * one that didn't (an id alone) holds the photo's band, since most sessions have one.
     */
    val knowsCover: Boolean = false,
) {
    /** [status] lowercased; [offered] when a waitlist spot is on offer, which adds Accept spot. */
    data class Booking(val status: String, val waitlistPosition: Int?, val offered: Boolean = false) {
        companion object {
            /** A row's booking status, or null when there's no place to show (none, or cancelled). */
            fun of(status: String?, waitlistPosition: Int?, offered: Boolean = false): Booking? =
                status?.lowercase()?.takeIf { it != "cancelled" }?.let { Booking(it, waitlistPosition, offered || it == "offered") }
        }
    }

    /** Hands this preview to the session screen [sessionId] is about to open. */
    fun handOff(sessionId: String) = DetailPreviews.put(key(sessionId), this)

    companion object {
        fun key(sessionId: String) = "session:$sessionId"

        /**
         * A Schedule row: everything but the price and availability. [schedule]
         * is the list it sits in, the fallback for "All dates" when the activity
         * doesn't say it repeats (a show's other performances).
         */
        fun of(row: ScheduleSession, schedule: List<ScheduleSession> = emptyList()) = SessionPreview(
            title = row.title,
            startAt = row.startAt,
            endAt = row.endAt,
            locationName = row.locationName,
            locationAddress = row.locationAddress,
            knowsDetails = true,
            instructors = row.instructors,
            description = row.description,
            booking = row.viewerBooking?.let { Booking.of(it.status, it.waitlistPosition, it.offered) },
            hasOtherDates = row.isRecurring ||
                (row.activityId != null && schedule.any { it.id != row.id && it.activityId == row.activityId }),
            cover = row.cover,
            knowsCover = true,
        )

        /** A My schedule row: the title, when and where, who teaches, About, and the viewer's place. */
        fun of(row: AccountBooking) = SessionPreview(
            title = row.title,
            startAt = row.startAt,
            endAt = row.endAt,
            locationName = row.locationName,
            locationAddress = row.locationAddress,
            knowsDetails = true,
            instructors = row.instructors,
            description = row.description,
            booking = Booking.of(row.status, row.waitlistPosition),
            hasOtherDates = row.isRecurring,
            cover = row.cover,
            knowsCover = true,
        )
    }
}
