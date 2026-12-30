package website.sessions.core.design

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.isSpecified

/**
 * One line of [style] that scales down (to [minScale]) until it fits its
 * width — SwiftUI's `minimumScaleFactor`. The foundation in this Compose BOM
 * has no `TextAutoSize`, so it measures: each overflowing layout steps the
 * size down and redraws only once it fits.
 *
 * It fits against the width each layout ran at rather than reading it from
 * `BoxWithConstraints`: that is a SubcomposeLayout, which can't answer
 * intrinsic measurements, and the Reports tiles sit in a
 * `Row(Modifier.height(IntrinsicSize.Min))` — asking it crashed the Reports
 * tab on launch.
 */
@Composable
fun AutoShrinkText(
    text: String,
    style: TextStyle,
    color: Color = Color.Unspecified,
    minScale: Float = 0.6f,
    textAlign: TextAlign? = null,
) {
    var scale by remember(text) { mutableFloatStateOf(1f) }
    var fits by remember(text) { mutableStateOf(false) }
    // The width [scale] was chosen for; not state, as only onTextLayout reads it.
    val fittedWidth = remember(text) { intArrayOf(-1) }
    Text(
        text,
        // A unit-less (Unspecified) size can't be multiplied — the tokens leave
        // lineHeight unset — so only a specified one is scaled.
        style = style.copy(
            fontSize = if (style.fontSize.isSpecified) style.fontSize * scale else style.fontSize,
            lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * scale else style.lineHeight,
        ),
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        textAlign = textAlign,
        modifier = Modifier.fillMaxWidth().drawWithContent { if (fits) drawContent() },
        onTextLayout = { layout ->
            // Every branch that hides the text also changes [scale], so another layout always follows.
            val width = layout.layoutInput.constraints.maxWidth
            if (width != fittedWidth[0] && scale != 1f) {
                // A new width (rotation, split screen) starts the fit over at full size.
                fittedWidth[0] = width
                fits = false
                scale = 1f
            } else {
                fittedWidth[0] = width
                if (layout.hasVisualOverflow && scale > minScale) {
                    fits = false
                    scale = maxOf(minScale, scale * 0.9f)
                } else {
                    fits = true
                }
            }
        },
    )
}
