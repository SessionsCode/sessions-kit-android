package website.sessions.core.design

/**
 * The scroll a pinch on a spot map asks for, one axis at a time — the iPhone's `SpotMapPinch` is
 * the same maths.
 *
 * The map is drawn [ratio] times larger and the scroller keeps the map point that was under the
 * fingers ([from], in the box) under where the fingers are now ([to]); the two differ when the
 * fingers drift while they pinch. The answer is cut to the room the *larger* map has to scroll,
 * worked out here rather than read from the scroller: the scroller only learns the new size once
 * the map has laid out, and a scroll asked for sooner was cut to the smaller map's edge, so a
 * pinch toward the right or the bottom slid the map away from the fingers.
 */
object SpotMapPinch {
    /** One axis of the scroller: how far it is scrolled, and how long its content is. */
    data class Axis(val scroll: Float, val length: Float)

    /**
     * The axis once the map is drawn [ratio] times larger. [lead] and [trail] are the parts of the
     * content before and after the map that don't grow with it (the padding the map scrolls to at
     * its ends, the strip under it for the − and + buttons), and [viewport] is the box's length.
     */
    fun zoom(axis: Axis, from: Float, to: Float, ratio: Float, lead: Float, trail: Float, viewport: Float): Axis {
        val length = (axis.length - lead - trail) * ratio + lead + trail
        val room = (length - viewport).coerceAtLeast(0f)
        // The map point under the fingers, measured from the map's own start, grows by the ratio.
        val point = (axis.scroll + from - lead) * ratio + lead
        return Axis((point - to).coerceIn(0f, room), length)
    }
}
