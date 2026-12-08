package website.sessions.core.design

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints

/**
 * Facts set one after another with " · " between them — "5 classes · Use
 * within 3 months · $33.80/class" — that wrap only between facts, and never
 * leave a line ending (or starting) on its "·": the separator is drawn only
 * between two facts on the same line. A fact wider than the whole line wraps
 * inside itself, alone on its lines. Read aloud as the facts joined by commas.
 */
@Composable
fun FactsLine(
    facts: List<String>,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    separator: String = " · ",
) {
    if (facts.isEmpty()) return
    Layout(
        content = {
            facts.forEach { Text(it, style = style, color = color) }
            repeat(facts.size - 1) { Text(separator, style = style, color = color, softWrap = false) }
        },
        modifier = modifier.clearAndSetSemantics {
            contentDescription = facts.joinToString(", ")
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val factPlaceables = measurables.take(facts.size).map { it.measure(loose) }
        val separators = measurables.drop(facts.size).map { it.measure(loose) }
        val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity

        // Lay out line by line: (placeable, x) pairs per line.
        val lines = mutableListOf<MutableList<Pair<Placeable, Int>>>(mutableListOf())
        var x = 0
        factPlaceables.forEachIndexed { index, fact ->
            if (index == 0) {
                lines.last() += fact to 0
                x = fact.width
                return@forEachIndexed
            }
            val separator = separators[index - 1]
            if (x + separator.width + fact.width <= maxWidth) {
                lines.last() += separator to x
                lines.last() += fact to (x + separator.width)
                x += separator.width + fact.width
            } else {
                lines += mutableListOf(fact to 0)
                x = fact.width
            }
        }
        val heights = lines.map { line -> line.maxOf { it.first.height } }
        val width = lines.maxOf { line -> line.maxOf { (placeable, at) -> at + placeable.width } }
            .coerceIn(constraints.minWidth, if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE)
        val height = heights.sum().coerceAtLeast(constraints.minHeight)
        layout(width, height) {
            var y = 0
            lines.forEachIndexed { index, line ->
                line.forEach { (placeable, at) -> placeable.placeRelative(at, y) }
                y += heights[index]
            }
        }
    }
}
