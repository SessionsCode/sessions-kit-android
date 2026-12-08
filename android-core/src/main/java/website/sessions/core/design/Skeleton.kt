package website.sessions.core.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.core.R

/**
 * The colour a skeleton is drawn in, when a themed surface needs other than
 * the brand's text colour — white on the brand gradient of a hero, the
 * accent's own "on" colour on an accent fill — so a placeholder is always a
 * tint of what it sits on, never a neutral grey laid over a colour. `null`
 * (the default) is the page's text colour, right for any of the brand's own
 * surfaces.
 */
val LocalSkeletonTint = staticCompositionLocalOf<Color?> { null }

/** What skeletons are drawn in here: [LocalSkeletonTint], else the brand's text colour. */
@Composable
@ReadOnlyComposable
fun skeletonTint(): Color = LocalSkeletonTint.current ?: LocalBrandTheme.current.surfacePrimaryText

/**
 * The moving highlight skeletons use, the Android form of the Swift
 * `skeletonShimmer()`. A soft band sweeps across the content every 1.2 s;
 * under reduced motion (animator duration scale 0) nothing moves and the
 * placeholder holds a steady fill.
 */
fun Modifier.skeletonShimmer(): Modifier = composed {
    if (rememberReduceMotion()) return@composed this
    val highlight = skeletonTint().copy(alpha = 0.07f)
    val transition = rememberInfiniteTransition(label = "skeleton")
    val phase by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer",
    )
    drawWithContent {
        drawContent()
        val band = maxOf(size.width * 0.6f, 80.dp.toPx())
        val start = phase * size.width
        drawRect(
            Brush.horizontalGradient(
                colors = listOf(Color.Transparent, highlight, Color.Transparent),
                startX = start,
                endX = start + band,
            ),
        )
    }
}

/**
 * A shimmering placeholder block. Size it from the thing it stands in for —
 * [SkeletonText] for a line of copy, the real image's size for a thumbnail —
 * never from a hand-picked height. [shape] defaults to the brand's nested
 * small radius (a line of text or a block inside a card).
 */
@Composable
fun SkeletonView(
    modifier: Modifier = Modifier,
    shape: Shape = LocalBrandTheme.current.radii.nested.smShape,
) {
    Box(
        modifier
            .clip(shape)
            .background(skeletonTint().copy(alpha = SKELETON_FILL_ALPHA))
            .skeletonShimmer()
            .clearAndSetSemantics { },
    )
}

/**
 * A placeholder for a line (or paragraph) of text, sized by the text's own
 * line box: it lays out an invisible run of [characters] "0" glyphs in
 * [style], so its height is exactly the line height the real `Text` takes and
 * its width follows the font scale. The visible bar is inset vertically so it
 * reads as a line, not a box. For a paragraph the last line runs two-thirds.
 */
@Composable
fun SkeletonText(
    characters: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
    lines: Int = 1,
) {
    val count = characters.coerceAtLeast(1)
    val lineCount = lines.coerceAtLeast(1)
    Column(modifier.clearAndSetSemantics { }) {
        repeat(lineCount) { index ->
            val length = if (lineCount > 1 && index == lineCount - 1) count * 2 / 3 else count
            Box {
                Text(
                    "0".repeat(length.coerceAtLeast(1)),
                    style = style,
                    color = Color.Transparent,
                    maxLines = 1,
                    softWrap = false,
                )
                SkeletonView(Modifier.matchParentSize().padding(vertical = 3.dp))
            }
        }
    }
}

/**
 * A representative loading row: a thumbnail-sized block plus two text lines
 * in a [SessionsCard]'s own padding and the row title/subtitle styles. Prefer
 * a screen-specific skeleton built from the real row's layout; this is the
 * fallback for lists whose row has no more specific shape.
 */
@Composable
fun SkeletonRow(modifier: Modifier = Modifier, thumbnail: Dp? = 52.dp) {
    SessionsCard(modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            if (thumbnail != null) {
                SkeletonView(Modifier.size(thumbnail), LocalBrandTheme.current.radii.nested.mdShape)
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SkeletonText(20, SessionsType.rowTitle)
                SkeletonText(14, SessionsType.rowSubtitle)
            }
        }
    }
}

/** [count] skeleton rows spaced like the cards in a loaded list. */
@Composable
fun SkeletonList(modifier: Modifier = Modifier, count: Int = 4, thumbnail: Dp? = 52.dp) {
    Column(
        modifier.fillMaxWidth().padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        repeat(count) { SkeletonRow(thumbnail = thumbnail) }
    }
}

/**
 * Wraps a screen's skeleton: fills the content's footprint, top-aligned,
 * stops scrolling and touches from reaching the placeholders, and reads as
 * one "Loading" element to TalkBack.
 */
@Composable
fun SkeletonScreen(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val label = stringResource(R.string.design_loading)
    Box(
        modifier
            .fillMaxSize()
            .clearAndSetSemantics { contentDescription = label },
        contentAlignment = Alignment.TopStart,
    ) { content() }
}


/**
 * How strongly a skeleton block tints its surface: enough to read on the
 * brand's lightest and darkest pages, and on a hero's gradient, without
 * becoming a shape of its own.
 */
private const val SKELETON_FILL_ALPHA = 0.08f
