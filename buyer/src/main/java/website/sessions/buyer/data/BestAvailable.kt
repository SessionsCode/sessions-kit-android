package website.sessions.buyer.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The best seats left for a party: what a box office picks when a buyer says
 * "four, wherever's good" — the web's `bestAvailable.ts`, ported line for line.
 *
 * "Good" is the house's own geometry: on the centre line, a few rows back from
 * the stage, and together. Every seat is scored by how far it sits from that
 * point (in seats sideways, rows deep), and a party is only seated in a *run*
 * of neighbours in one row: seats next to each other on the drawing, with no
 * taken seat, aisle, or wheelchair space between them. When no run is long
 * enough the party splits into the fewest, best runs that are.
 *
 * Ids in and out are bare ([Seat.bareId]), as the pick holds them.
 */
internal object BestAvailable {
    /**
     * How far back the ideal row sits, as a share of the house's depth: a third of the way back,
     * where a proscenium's sightlines settle.
     */
    private const val IDEAL_DEPTH = 0.35

    /** A row off the ideal costs more than a seat off centre: rows are further apart and the view changes more. */
    private const val DEPTH_WEIGHT = 1.5

    /** An obstructed seat is worth several seats of walking away from. */
    private const val OBSTRUCTED_COST = 4.0

    /**
     * A step-free seat goes to a party last, so it is still there for somebody who needs it — but
     * it isn't withheld: a nearly full house still sells it.
     */
    private const val ACCESSIBLE_COST = 100.0

    /** Leaving one lone seat at the end of a run makes a seat nobody books. */
    private const val ORPHAN_COST = 1.0

    /** How much a seat's distance from the party outweighs how good it is, when nothing beside the party is free. */
    private const val NEARNESS_WEIGHT = 2.0

    /** Neighbours further apart than this many pitches have an aisle between them. */
    private const val AISLE_GAP = 1.6

    private data class Placed(
        val seat: Seat,
        /** Distance off the centre line, in map units, signed. */
        val lateral: Double,
        /** Distance from the stage, in map units: its row's, once in a run. */
        val depth: Double,
    )

    /** The house laid out for scoring: its runs, its pitch and its ideal depth. */
    private class House(seats: List<Seat>, stage: SeatMapStage?) {
        val pitch = pitchOf(seats)
        val runs = runsOf(seats.map(frameOf(seats, stage)), pitch)
        val ideal: Double

        init {
            val depths = runs.flatMap { run -> run.map { it.depth } }
            val front = depths.min()
            val back = depths.max()
            ideal = front + (back - front) * IDEAL_DEPTH
        }
    }

    /**
     * The bare ids of the best [count] seats, in seat order. Fewer than [count] when the house
     * hasn't that many free; empty when it has none. Wheelchair and companion spaces are never
     * handed out, whatever [isFree] says: they are for the people who need them.
     */
    fun spots(seats: List<Seat>, count: Int, stage: SeatMapStage?, isFree: (Seat) -> Boolean): List<String> {
        if (count <= 0) return emptyList()
        val chairs = seats.filter { it.kind == Seat.KIND_SPOT }
        if (chairs.isEmpty()) return emptyList()
        val house = House(chairs, stage)

        val taken = mutableSetOf<String>()
        val free = { placed: Placed? -> placed != null && placed.seat.bareId !in taken && isFree(placed.seat) }

        val chosen = mutableListOf<Placed>()
        var left = count
        // The whole party together if anywhere can; otherwise the longest run that still exists,
        // then the rest the same way.
        var size = left
        while (left > 0 && size > 0) {
            val best = bestRun(house.runs, min(size, left), free) { run, start, length ->
                costOf(run, start, length, house.ideal, house.pitch, free)
            }
            if (best == null) {
                size -= 1
                continue
            }
            best.forEach { taken += it.seat.bareId }
            chosen += best
            left -= best.size
            size = min(size, left)
        }
        return chosen
            .sortedWith(compareBy<Placed>({ it.seat.sectionId }, { it.seat.rowIndex }, { it.lateral }))
            .map { it.seat.bareId }
    }

    /**
     * The one best seat to add to a party that already has [party], without moving any of them:
     * first a free seat that extends one of the party's runs along its row — the end nearer the
     * centre when both are free — and failing that, the free seat nearest the party, weighed
     * against how good a seat it is. Null when nothing is free. With no party yet, the best seat
     * anywhere.
     */
    fun beside(seats: List<Seat>, party: List<String>, stage: SeatMapStage?, isFree: (Seat) -> Boolean): String? {
        val members = party.toSet()
        val open = { seat: Seat -> seat.bareId !in members && isFree(seat) }
        if (members.isEmpty()) return spots(seats, 1, stage, open).firstOrNull()
        val chairs = seats.filter { it.kind == Seat.KIND_SPOT }
        if (chairs.isEmpty()) return null
        val house = House(chairs, stage)
        val free = { placed: Placed? -> placed != null && open(placed.seat) }
        fun cost(run: List<Placed>, index: Int) = costOf(run, index, 1, house.ideal, house.pitch, free)

        // Beside a member of the party, in the same run.
        var best: Pair<String, Double>? = null
        for (run in house.runs) {
            run.forEachIndexed { index, placed ->
                if (!free(placed)) return@forEachIndexed
                val touches = run.getOrNull(index - 1)?.seat?.bareId in members || run.getOrNull(index + 1)?.seat?.bareId in members
                if (!touches) return@forEachIndexed
                val total = cost(run, index)
                if (best == null || total < best!!.second - 1e-9) best = placed.seat.bareId to total
            }
        }
        best?.let { return it.first }

        // Nowhere along the party's rows: the nearest free seat, as a seat.
        val placedMembers = chairs.filter { it.bareId in members }
        for (run in house.runs) {
            run.forEachIndexed { index, placed ->
                if (!free(placed)) return@forEachIndexed
                val nearest = placedMembers.minOfOrNull { hypot(it.x - placed.seat.x, it.y - placed.seat.y) } ?: Double.POSITIVE_INFINITY
                val total = NEARNESS_WEIGHT * nearest / house.pitch + cost(run, index)
                if (best == null || total < best!!.second - 1e-9) best = placed.seat.bareId to total
            }
        }
        return best?.first
    }

    /** The cheapest window of [size] free neighbours in any run. */
    private fun bestRun(
        runs: List<List<Placed>>,
        size: Int,
        free: (Placed?) -> Boolean,
        cost: (run: List<Placed>, start: Int, size: Int) -> Double,
    ): List<Placed>? {
        var best: Pair<List<Placed>, Double>? = null
        for (run in runs) {
            // Slide a window along the run, restarting past every seat it can't use.
            var streak = 0
            for (index in run.indices) {
                streak = if (free(run[index])) streak + 1 else 0
                if (streak < size) continue
                val start = index - size + 1
                val total = cost(run, start, size)
                if (best == null || total < best.second - 1e-9) best = run.subList(start, index + 1) to total
            }
        }
        return best?.first
    }

    private fun costOf(run: List<Placed>, start: Int, size: Int, ideal: Double, pitch: Double, free: (Placed?) -> Boolean): Double {
        val window = run.subList(start, start + size)
        val lateral = window.sumOf { it.lateral } / window.size
        val depth = window.sumOf { it.depth } / window.size
        var cost = abs(lateral) / pitch + DEPTH_WEIGHT * abs(depth - ideal) / pitch
        for (placed in window) {
            if (placed.seat.obstructedView) cost += OBSTRUCTED_COST
            if (placed.seat.accessible) cost += ACCESSIBLE_COST
        }
        // A single free seat stranded between this party and the end of the run, or a taken seat,
        // on either side.
        val end = start + size
        if (free(run.getOrNull(start - 1)) && !free(run.getOrNull(start - 2))) cost += ORPHAN_COST
        if (free(run.getOrNull(end)) && !free(run.getOrNull(end + 1))) cost += ORPHAN_COST
        return cost
    }

    /** Where each seat sits relative to the stage: sideways off its centre line, and how far back. */
    private fun frameOf(seats: List<Seat>, stage: SeatMapStage?): (Seat) -> Placed {
        if (stage == null) {
            // A house with no stage drawn faces the top of the map.
            val centre = (seats.minOf { it.x } + seats.maxOf { it.x }) / 2
            val top = seats.minOf { it.y }
            return { seat -> Placed(seat, seat.x - centre, seat.y - top) }
        }
        // `rotation` is clockwise, and at 0 the stage faces +y.
        val angle = stage.rotation * PI / 180
        val facingX = -sin(angle)
        val facingY = cos(angle)
        val acrossX = cos(angle)
        val acrossY = sin(angle)
        return { seat ->
            val dx = seat.x - stage.x
            val dy = seat.y - stage.y
            val forward = dx * facingX + dy * facingY
            val sideways = dx * acrossX + dy * acrossY
            when (stage.form) {
                // Audience all the way round: every side is the front, so only the distance counts.
                SeatMapStage.Form.InTheRound -> Placed(seat, 0.0, hypot(dx, dy))
                // Two banks facing each other: either side of the stage is as good.
                SeatMapStage.Form.Traverse -> Placed(seat, sideways, abs(forward))
                SeatMapStage.Form.End -> Placed(seat, sideways, max(0.0, forward))
            }
        }
    }

    /** Each row as runs of neighbours in seat order, split wherever the gap to the next seat is an aisle. */
    private fun runsOf(placed: List<Placed>, pitch: Double): List<List<Placed>> {
        val runs = mutableListOf<List<Placed>>()
        placed.groupBy { it.seat.sectionId to it.seat.rowLabel }.values.forEach { seats ->
            // A row is one distance from the stage, whatever its curve does: rows wrapped round a
            // stage bring their ends forward, and scoring each seat's own depth would pull a party
            // off the middle toward them.
            val depths = seats.map { it.depth }.sorted()
            val depth = depths[depths.size / 2]
            val row = seats.map { it.copy(depth = depth) }.sortedBy { it.lateral }
            var run = mutableListOf<Placed>()
            for (seat in row) {
                val previous = run.lastOrNull()
                if (previous != null && hypot(seat.seat.x - previous.seat.x, seat.seat.y - previous.seat.y) > pitch * AISLE_GAP) {
                    runs += run
                    run = mutableListOf()
                }
                run += seat
            }
            if (run.isNotEmpty()) runs += run
        }
        return runs
    }

    /** The usual distance between neighbouring seats: the median nearest gap. */
    private fun pitchOf(seats: List<Seat>): Double {
        val gaps = mutableListOf<Double>()
        seats.groupBy { it.sectionId to it.rowLabel }.values.forEach { row ->
            val sorted = row.sortedWith(compareBy({ it.x }, { it.y }))
            sorted.zipWithNext().forEach { (a, b) -> gaps += hypot(b.x - a.x, b.y - a.y) }
        }
        if (gaps.isEmpty()) return 1.0
        gaps.sort()
        return gaps[gaps.size / 2].takeIf { it != 0.0 } ?: 1.0
    }
}
