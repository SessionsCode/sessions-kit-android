package website.sessions.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The TalkBack targets a spot map lays over its drawing, one per spot, and the tap that picks
 * the spot nearest a finger. A seat's target is its own box on the map and nothing more, so
 * the bounds an accessibility service reads for "H14" centre on H14, and a tap there (which the
 * map's canvas takes) picks H14.
 */
object SpotMapTargets {
    /** The box a target covers, [half] either side of [center], in whole pixels. */
    fun box(center: Offset, half: Float): IntRect {
        val left = (center.x - half).roundToInt()
        val top = (center.y - half).roundToInt()
        val side = (half * 2).roundToInt().coerceAtLeast(1)
        return IntRect(left, top, left + side, top + side)
    }

    /**
     * The one of [items] a tap at [at] picks: the one whose target ([box] of its [center] and
     * [half]) the tap is on — anywhere on it, so the centre of whatever part of a node is left
     * uncovered still picks its own spot, never a staggered neighbour whose centre is nearer —
     * and otherwise the nearest within its [reach]. Null when none is in reach.
     */
    fun <T> pick(items: List<T>, at: Offset, center: (T) -> Offset, half: (T) -> Float, reach: (T) -> Float): T? {
        val measured = items.map { it to center(it) }
        fun distance(c: Offset) = hypot(c.x - at.x, c.y - at.y)
        measured
            .filter { (item, c) -> box(c, half(item)).contains(at) }
            .minByOrNull { distance(it.second) }
            ?.let { return it.first }
        return measured
            .map { (item, c) -> item to distance(c) }
            .filter { (item, d) -> d <= reach(item) }
            .minByOrNull { it.second }
            ?.first
    }

    private fun IntRect.contains(at: Offset) = at.x >= left && at.x < right && at.y >= top && at.y < bottom
}

/**
 * Lays the spot targets in [content] out at their own size. A node with a click action reports
 * its bounds padded out to the 48dp minimum touch target, and a seat is a fraction of that:
 * every seat's padded box ran over its neighbours, the later ones cut into it, and what was left
 * of "H14" centred on G15 — so a tap on the bounds TalkBack and UiAutomator read for H14 picked
 * G15. The targets carry no pointer input of their own; the canvas under them takes the tap.
 */
@Composable
fun SpotMapTargetLayer(content: @Composable () -> Unit) {
    val current = LocalViewConfiguration.current
    val exact = remember(current) {
        object : ViewConfiguration by current {
            override val minimumTouchTargetSize: DpSize get() = DpSize(0.dp, 0.dp)
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides exact, content = content)
}
