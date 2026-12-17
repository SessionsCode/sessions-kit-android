package website.sessions.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import website.sessions.core.R
import kotlin.math.roundToInt

/** How far a spot map can be drawn in. */
const val SPOT_MAP_MAX_ZOOM = 4f

/** How far into the map the fade at an edge with more past it reaches. */
private val SPOT_MAP_EDGE_FADE = 20.dp

/** How far one − or + steps. */
private const val SPOT_MAP_ZOOM_STEP = 1.5f

/**
 * The scroller a spot map draws in, with zoom — the iPhone's `SpotMapZoomScroll`. Two fingers draw
 * the map up to [SPOT_MAP_MAX_ZOOM] times larger around the point between them, and − and + in its
 * corner step it in and out around the middle — the web map's own zoom cluster, and the way in for a
 * thumb that can't pinch or a TalkBack user. Zoomed, the map scrolls both ways inside the box it had
 * at its fitted size ([fittedHeight]), so the sheet around it never grows; a drag the map has no more
 * room for scrolls the sheet.
 *
 * The map draws itself at [zoom], so its seats stay sharp and a tap lands on the seat drawn there;
 * this only owns the gesture and the scroll. One finger is left alone: it taps a seat or scrolls.
 *
 * [bleed] is the padding of the card the map sits in: the scroller reaches out over it so a zoomed
 * map runs to the card's edges, and keeps it as room at either end of the scroll, so the map rests
 * where it did and never stops flush against an edge. Wherever more of the map lies past an edge,
 * that edge fades.
 */
@Composable
fun SpotMapZoomScroll(
    fittedHeight: Dp,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    bleed: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val density = LocalDensity.current
    val bleedPx = with(density) { bleed.toPx() }
    val fadePx = with(density) { SPOT_MAP_EDGE_FADE.toPx() }
    val horizontal = rememberScrollState()
    val vertical = rememberScrollState()
    val scope = rememberCoroutineScope()
    val currentZoom by rememberUpdatedState(zoom)
    val onZoom by rememberUpdatedState(onZoomChange)
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    // A strip under the map for the − and + buttons, so they never sit over a row's letter or its
    // last seat.
    val controlsRoom = 40.dp + 16.dp
    val controlsRoomPx = with(density) { controlsRoom.toPx() }
    var scrolling by remember { mutableStateOf<Job?>(null) }

    /** The scroller as it is now: how far it is scrolled, and how long its content is. */
    fun axes() = SpotMapPinch.Axis(horizontal.value.toFloat(), (horizontal.maxValue + viewport.width).toFloat()) to
        SpotMapPinch.Axis(vertical.value.toFloat(), (vertical.maxValue + viewport.height).toFloat())

    /**
     * Draws the map at [next] (from [from]), keeping the map point under [from] in the box under
     * [to]. [axes] are the scroll the map is at, or is about to be at. Returns where it scrolls.
     */
    fun zoomTo(
        next: Float,
        from: Float,
        focusFrom: Offset,
        focusTo: Offset,
        axes: Pair<SpotMapPinch.Axis, SpotMapPinch.Axis>,
    ): Pair<SpotMapPinch.Axis, SpotMapPinch.Axis> {
        val ratio = next / from
        val x = SpotMapPinch.zoom(axes.first, focusFrom.x, focusTo.x, ratio, bleedPx, bleedPx, viewport.width.toFloat())
        val y = SpotMapPinch.zoom(axes.second, focusFrom.y, focusTo.y, ratio, 0f, controlsRoomPx, viewport.height.toFloat())
        if (next != currentZoom) onZoom(next)
        val targetX = x.scroll.roundToInt()
        val targetY = y.scroll.roundToInt()
        scrolling?.cancel()
        scrolling = scope.launch {
            // Once the larger map has laid out, so there is room to scroll to: scrolled sooner,
            // the scroller cuts the scroll to the smaller map's edge and the map slides away from
            // the fingers. The target already fits the larger map, so it lands whole.
            withTimeoutOrNull(250) {
                // A few pixels' grace: the target comes from a prediction in
                // floats and the layout rounds each part of the map to whole
                // pixels, so a target cut to the larger map's edge can sit a
                // pixel or two past the room the layout gives it, and the
                // wait would last until the timeout on every step of a pinch
                // held against the right or bottom edge. `scrollTo` cuts the
                // last pixel or two.
                snapshotFlow { horizontal.maxValue >= targetX - 3 && vertical.maxValue >= targetY - 3 }.first { it }
            }
            horizontal.scrollTo(targetX)
            vertical.scrollTo(targetY)
        }
        return x to y
    }

    fun step(factor: Float) {
        val next = (currentZoom * factor).coerceIn(1f, SPOT_MAP_MAX_ZOOM)
        if (next == currentZoom) return
        val middle = Offset(viewport.width / 2f, viewport.height / 2f)
        zoomTo(next, currentZoom, middle, middle, axes())
    }

    Box(
        modifier
            // Out over the card's padding, both sides.
            .layout { measurable, constraints ->
                val out = (bleedPx * 2).roundToInt()
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = constraints.minWidth + out,
                        maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + out else constraints.maxWidth,
                    ),
                )
                layout(placeable.width - out, placeable.height) { placeable.place(-out / 2, 0) }
            }
            .fillMaxWidth()
            .height(fittedHeight + controlsRoom)
            .onSizeChanged { viewport = it },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(fittedHeight + controlsRoom)
                // Ahead of the scrollers, on the initial pass: a pinch is the map's, never a drag.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var level = currentZoom
                        // Where this pinch has asked the map to scroll, ahead of the frame that
                        // scrolls it: each step builds on it, not on a scroll that hasn't landed.
                        var axes = axes()
                        var pinching = false
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } >= 2) {
                                // From wherever a one-finger scroll left the map when the
                                // second finger came down, not from the first touch.
                                if (!pinching) {
                                    pinching = true
                                    level = currentZoom
                                    axes = axes()
                                }
                                val next = (level * event.calculateZoom()).coerceIn(1f, SPOT_MAP_MAX_ZOOM)
                                // The point between the fingers, then and now: the map point that
                                // was under them follows them as they pinch and as they drift.
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val previous = centroid - event.calculatePan()
                                if (next != level || previous != centroid) {
                                    axes = zoomTo(next, level, previous, centroid, axes)
                                    level = next
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                // A light fade at each edge with more of the map past it. The padding at the map's
                // sides and the strip under it are not more map: scrolled into them, the map's own
                // edge is in view and its last column or row draws whole.
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    val fade = fadePx.coerceAtMost(size.minDimension / 4)
                    val clear = Color.Transparent
                    val solid = Color.Black
                    if (horizontal.value > bleedPx) {
                        drawRect(Brush.horizontalGradient(listOf(clear, solid), 0f, fade), Offset.Zero, Size(fade, size.height), blendMode = BlendMode.DstIn)
                    }
                    if (horizontal.value < horizontal.maxValue - bleedPx) {
                        drawRect(Brush.horizontalGradient(listOf(solid, clear), size.width - fade, size.width), Offset(size.width - fade, 0f), Size(fade, size.height), blendMode = BlendMode.DstIn)
                    }
                    if (vertical.value > 0) {
                        drawRect(Brush.verticalGradient(listOf(clear, solid), 0f, fade), Offset.Zero, Size(size.width, fade), blendMode = BlendMode.DstIn)
                    }
                    if (vertical.value < vertical.maxValue - controlsRoomPx) {
                        drawRect(Brush.verticalGradient(listOf(solid, clear), size.height - fade, size.height), Offset(0f, size.height - fade), Size(size.width, fade), blendMode = BlendMode.DstIn)
                    }
                }
                .horizontalScroll(horizontal)
                .verticalScroll(vertical),
        ) { Box(Modifier.padding(start = bleed, end = bleed, bottom = controlsRoom)) { content() } }
        // Side by side, the strip's own height, as a map app's zoom.
        Row(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = bleed)
                .padding(8.dp)
                .clip(brand.radii.roundShape)
                .background(brand.surfacePrimaryBackground.copy(alpha = 0.92f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZoomButton(Icons.Filled.Remove, stringResource(R.string.spot_map_zoom_out), zoom > 1f) { step(1 / SPOT_MAP_ZOOM_STEP) }
            androidx.compose.material3.VerticalDivider(Modifier.height(20.dp), color = brand.surfacePrimaryBorder)
            ZoomButton(Icons.Filled.Add, stringResource(R.string.spot_map_zoom_in), zoom < SPOT_MAP_MAX_ZOOM) { step(SPOT_MAP_ZOOM_STEP) }
        }
    }
}

@Composable
private fun ZoomButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(40.dp),
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = brand.surfacePrimaryText,
            disabledContentColor = brand.surfacePrimaryText.copy(alpha = 0.35f),
        ),
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
    }
}
