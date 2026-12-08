package website.sessions.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How a part of a [ConfirmIllustration] is painted (the shared JSON's `_about`). */
internal enum class ConfirmIllustrationRole { Card, Line, Gap, Accent, Soft, Dot, Badge }

/** One part of a drawing: SVG path data on the 112 × 84 grid, optionally rotated about a pivot. */
internal class ConfirmIllustrationPart(
    val role: ConfirmIllustrationRole,
    val pathData: String,
    val rotate: Float = 0f,
    val pivotX: Float = 0f,
    val pivotY: Float = 0f,
) {
    val path: Path by lazy { PathParser().parsePathString(pathData).toPath() }
}

private const val GRID_WIDTH = 112f
private const val GRID_HEIGHT = 84f
private const val STROKE = 2.2f

/**
 * The spot illustration for a short confirmation, drawn from the set every
 * platform shares (the web's `ConfirmIllustration`). Colours come
 * only from [ink] (the text colour), [accent] and the [surface] it sits on, so
 * it follows dark mode, the brand and sheet depth.
 */
@Composable
fun ConfirmIllustration(
    kind: ConfirmIllustrationKind,
    modifier: Modifier = Modifier,
    width: Dp = 112.dp,
    ink: Color = LocalBrandTheme.current.surfacePrimaryText,
    accent: Color = LocalBrandTheme.current.accent,
    surface: Color = LocalBrandTheme.current.surfacePrimaryBackground,
) {
    val parts = remember(kind) { CONFIRM_ILLUSTRATION_PARTS.getValue(kind) }
    Canvas(
        modifier
            .width(width)
            .aspectRatio(GRID_WIDTH / GRID_HEIGHT)
            .clearAndSetSemantics {},
    ) {
        val unit = size.width / GRID_WIDTH
        scale(unit, unit, pivot = Offset.Zero) {
            parts.forEach { part ->
                if (part.rotate != 0f) {
                    rotate(part.rotate, pivot = Offset(part.pivotX, part.pivotY)) { drawPart(part, ink, accent, surface) }
                } else {
                    drawPart(part, ink, accent, surface)
                }
            }
        }
    }
}

private fun DrawScope.drawPart(part: ConfirmIllustrationPart, ink: Color, accent: Color, surface: Color) {
    val stroke = Stroke(width = STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val path = part.path
    when (part.role) {
        ConfirmIllustrationRole.Card -> {
            drawPath(path, ink.copy(alpha = 0.06f).compositeOver(surface))
            drawPath(path, ink.copy(alpha = 0.55f), style = stroke)
        }
        ConfirmIllustrationRole.Line -> drawPath(path, ink.copy(alpha = 0.40f), style = stroke)
        ConfirmIllustrationRole.Gap -> drawPath(
            path,
            ink.copy(alpha = 0.45f),
            style = Stroke(
                width = 1.6f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.5f, 3.5f)),
            ),
        )
        ConfirmIllustrationRole.Accent -> drawPath(path, accent, style = stroke)
        ConfirmIllustrationRole.Soft -> {
            drawPath(path, accent.copy(alpha = 0.14f).compositeOver(surface))
            drawPath(path, accent, style = stroke)
        }
        ConfirmIllustrationRole.Dot -> drawPath(path, accent)
        ConfirmIllustrationRole.Badge -> drawPath(path, ink.copy(alpha = 0.22f).compositeOver(surface))
    }
}
