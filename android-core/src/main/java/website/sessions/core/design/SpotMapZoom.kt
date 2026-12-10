package website.sessions.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import website.sessions.core.R
import kotlin.math.roundToInt

/** How far a spot map can be drawn in. */
const val SPOT_MAP_MAX_ZOOM = 4f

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
 */
@Composable
fun SpotMapZoomScroll(
    fittedHeight: Dp,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val horizontal = rememberScrollState()
    val vertical = rememberScrollState()
    val scope = rememberCoroutineScope()
    val currentZoom by rememberUpdatedState(zoom)
    val onZoom by rememberUpdatedState(onZoomChange)
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    /**
     * Draws the map at [next] (from [from]), keeping the map point under [focus] (in the box) where
     * it is. [baseX] and [baseY] are the scroll the map is at, or is about to be at.
     */
    fun zoomTo(next: Float, from: Float, focus: Offset, baseX: Float, baseY: Float): Pair<Float, Float> {
        val ratio = next / from
        val x = ((baseX + focus.x) * ratio - focus.x).coerceAtLeast(0f)
        val y = ((baseY + focus.y) * ratio - focus.y).coerceAtLeast(0f)
        onZoom(next)
        scope.launch {
            // Once the larger map has laid out, so there is room to scroll to.
            withFrameNanos { }
            horizontal.scrollTo(x.roundToInt())
            vertical.scrollTo(y.roundToInt())
        }
        return x to y
    }

    fun step(factor: Float) {
        val next = (currentZoom * factor).coerceIn(1f, SPOT_MAP_MAX_ZOOM)
        if (next == currentZoom) return
        val middle = Offset(viewport.width / 2f, viewport.height / 2f)
        zoomTo(next, currentZoom, middle, horizontal.value.toFloat(), vertical.value.toFloat())
    }

    // A strip under the map for the − and + buttons, so they never sit over a row's letter or its
    // last seat.
    val controlsRoom = 40.dp + 16.dp
    Box(modifier.fillMaxWidth().height(fittedHeight + controlsRoom).onSizeChanged { viewport = it }) {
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
                        var baseX = horizontal.value.toFloat()
                        var baseY = vertical.value.toFloat()
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } >= 2) {
                                val next = (level * event.calculateZoom()).coerceIn(1f, SPOT_MAP_MAX_ZOOM)
                                if (next != level) {
                                    val (x, y) = zoomTo(next, level, event.calculateCentroid(useCurrent = true), baseX, baseY)
                                    baseX = x
                                    baseY = y
                                    level = next
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .horizontalScroll(horizontal)
                .verticalScroll(vertical),
        ) { Box(Modifier.padding(bottom = controlsRoom)) { content() } }
        // Side by side, the strip's own height, as a map app's zoom.
        Row(
            Modifier
                .align(Alignment.BottomEnd)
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
