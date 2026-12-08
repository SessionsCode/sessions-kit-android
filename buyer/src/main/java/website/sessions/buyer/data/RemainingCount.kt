package website.sessions.buyer.data

import kotlin.math.ceil

/**
 * Whether a buyer-facing surface may say how many places are left — the mirror of
 * the web's `showsRemainingCount`, with the same cases pinned
 * in `RemainingCountTest`.
 *
 * Only a small, meaningful count is shown: at most [THRESHOLD], and when the room's size is
 * known, no more than its "a few left" share (three, or a fifth of the room) — so a class of
 * twelve says "3 left" but not "8 left", and a 120-place show never says "118 more can join".
 * Zero is false too: sold out and "no room for more" are their own copy, which every surface
 * keeps. Staff screens show their own numbers and never ask.
 */
object RemainingCount {
    /** The most places a buyer line ever counts out loud. */
    const val THRESHOLD = 10

    /** The "a few left" share of a room: three, or a fifth of it. */
    fun fewSpotsThreshold(capacity: Int): Int = maxOf(3, ceil(capacity * 0.2).toInt())

    fun isShown(remaining: Int?, capacity: Int? = null): Boolean {
        if (remaining == null || remaining <= 0) return false
        val limit = if (capacity == null || capacity <= 0) THRESHOLD else minOf(THRESHOLD, fewSpotsThreshold(capacity))
        return remaining <= limit
    }
}
