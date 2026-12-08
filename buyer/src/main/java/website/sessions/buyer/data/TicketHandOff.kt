package website.sessions.buyer.data

import website.sessions.core.model.Id
import java.net.URI
import java.net.URLDecoder

/** How many of one admission band a hand-off quoted; [price] is the price's raw id. */
data class TicketQuantity(val price: String, val quantity: Int)

/**
 * `?tickets=<price>:<quantity>,…` on a session's link — the bands a hand-off that already knows the
 * party ("2 Adult, 1 Child") opens the booking with, as the web's `tickets-param.ts` reads them
 * (#5368). iOS's twin is `TicketHandOff.swift`.
 */
object TicketsParam {
    const val NAME = "tickets"

    /** Most of one band a link can ask for; the booking clamps to what is left. */
    private const val MAX_PER_BAND = 50

    /** The bands [value] names, skipping any entry that isn't `<id>:<positive integer>`. A band named twice adds up. */
    fun parse(value: String?): List<TicketQuantity> {
        if (value.isNullOrEmpty()) return emptyList()
        val totals = linkedMapOf<String, Int>()
        for (entry in value.split(',')) {
            val separator = entry.lastIndexOf(':')
            if (separator <= 0) continue
            val id = SpotIds.bare(entry.substring(0, separator).trim())
            val quantity = entry.substring(separator + 1).trim().toIntOrNull() ?: continue
            if (id.isEmpty() || quantity < 1) continue
            totals[id] = minOf((totals[id] ?: 0) + quantity, MAX_PER_BAND)
        }
        return totals.map { (price, quantity) -> TicketQuantity(price, quantity) }
    }

    /** The bands [url]'s `tickets` param names. */
    fun tickets(url: String): List<TicketQuantity> {
        val query = runCatching { URI(url.trim()).rawQuery }.getOrNull() ?: return emptyList()
        val value = query.split('&').firstNotNullOfOrNull { pair ->
            val name = pair.substringBefore('=')
            if (name == NAME) URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8") else null
        }
        return parse(value)
    }
}

/**
 * The bands a session link quoted, carried from where the link is read to the booking it opens —
 * the first place the app learns of the hand-off, whichever screen shows the session. The booking
 * takes them once, on its first load of that session.
 */
object TicketHandOff {
    private var pending: Pair<String, List<TicketQuantity>>? = null

    /** Quote [tickets] for the next booking of [session]; an empty quote drops any earlier one. */
    @Synchronized
    fun offer(tickets: List<TicketQuantity>, session: String) {
        pending = if (tickets.isEmpty()) null else SpotIds.bare(session) to tickets
    }

    /** Offers the bands [url] quotes for [session], when it quotes any. */
    fun offer(url: String, session: String) {
        val tickets = TicketsParam.tickets(url)
        if (tickets.isNotEmpty()) offer(tickets, session)
    }

    /** The bands quoted for [session], once: taken, they are gone. */
    @Synchronized
    fun take(session: String): List<TicketQuantity>? {
        val (quoted, tickets) = pending ?: return null
        if (quoted != SpotIds.bare(session)) return null
        pending = null
        return tickets
    }
}

/**
 * A quote's bands one per seat, in the quote's order: "2 Adult, 1 Student & senior" is
 * `[adult, adult, student]`. Only types a seat can be sold at (none in sets), and no more than
 * [limit] seats.
 */
fun TicketSelection.seatQuote(tickets: List<TicketQuantity>, limit: Int): List<Id> {
    val quote = mutableListOf<Id>()
    for (band in tickets) {
        val type = types.firstOrNull { SpotIds.bare(it.id.raw) == band.price && !it.soldInSets } ?: continue
        repeat(band.quantity) { if (quote.size < limit) quote += type.id }
    }
    return quote
}

/**
 * The tickets [seats] seats come to while a hand-off's quote stands: the first seats take the
 * quote's types in turn, any past it the first type a seat can be sold at — the web's
 * `quotedSeatTicketCounts`.
 */
fun TicketSelection.quotedForSeats(seats: Int, quote: List<Id>): TicketSelection {
    val single = types.filter { !it.soldInSets }
    val fallback = single.firstOrNull() ?: return this
    val counts = mutableMapOf<Id, Int>()
    for (seat in 0 until maxOf(0, seats)) {
        val type = quote.getOrNull(seat)?.let { id -> single.firstOrNull { it.id == id } } ?: fallback
        counts[type.id] = (counts[type.id] ?: 0) + 1
    }
    var next = copy(quantities = emptyMap())
    single.forEach { type -> next = next.withQuantity(type, counts[type.id] ?: 0) }
    return next
}

/** The bands a hand-off quoted, picked as taps on their steppers would pick them (clamped to what is left); a price not on sale is skipped. */
fun TicketSelection.applying(tickets: List<TicketQuantity>): TicketSelection {
    var next = copy(quantities = emptyMap())
    for (band in tickets) {
        val type = types.firstOrNull { SpotIds.bare(it.id.raw) == band.price } ?: continue
        next = next.withQuantity(type, next.quantity(type) + band.quantity)
    }
    return next
}
