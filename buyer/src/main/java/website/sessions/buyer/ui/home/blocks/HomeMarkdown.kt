package website.sessions.buyer.ui.home.blocks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing

// The basic markdown the FAQ answers and rich-text bodies are written in:
// paragraphs, **bold** / *italic*, [links](https://…), `-`/`*` bullet lists,
// `1.` numbered lists, and `#` headings (read as a bold line). Parsing is pure
// so the JVM tests cover it; rendering builds one `AnnotatedString` per block.

/** One run of inline text. [url] makes it a link. */
internal data class MdSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val url: String? = null,
)

internal sealed interface MdBlock {
    data class Paragraph(val spans: List<MdSpan>) : MdBlock
    data class Heading(val spans: List<MdSpan>) : MdBlock
    data class Bullets(val items: List<List<MdSpan>>, val ordered: Boolean) : MdBlock
}

private val bulletPattern = Regex("""^\s{0,3}[-*+]\s+(.*)$""")
private val orderedPattern = Regex("""^\s{0,3}\d{1,3}[.)]\s+(.*)$""")
private val headingPattern = Regex("""^\s{0,3}#{1,6}\s+(.*?)\s*#*\s*$""")

/** Splits [source] into paragraphs, headings and lists. */
internal fun parseMarkdown(source: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = mutableListOf<String>()
    val items = mutableListOf<String>()
    var ordered = false

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += MdBlock.Paragraph(parseInline(paragraph.joinToString(" ") { it.trim() }))
            paragraph.clear()
        }
    }
    fun flushList() {
        if (items.isNotEmpty()) {
            blocks += MdBlock.Bullets(items.map { parseInline(it.trim()) }, ordered)
            items.clear()
        }
    }

    source.replace("\r\n", "\n").lines().forEach { line ->
        val bullet = bulletPattern.matchEntire(line)
        val number = orderedPattern.matchEntire(line)
        val heading = headingPattern.matchEntire(line)
        when {
            line.isBlank() -> {
                flushParagraph()
                flushList()
            }
            heading != null -> {
                flushParagraph()
                flushList()
                blocks += MdBlock.Heading(parseInline(heading.groupValues[1]))
            }
            bullet != null || number != null -> {
                flushParagraph()
                val isOrdered = number != null
                if (items.isNotEmpty() && ordered != isOrdered) flushList()
                ordered = isOrdered
                items += (bullet ?: number)!!.groupValues[1]
            }
            items.isNotEmpty() && line.startsWith(" ") -> {
                // A wrapped list item continues on an indented line.
                items[items.lastIndex] = items.last() + " " + line.trim()
            }
            else -> {
                flushList()
                paragraph += line
            }
        }
    }
    flushParagraph()
    flushList()
    return blocks
}

/** Inline emphasis and links. An unmatched `*` / `_` stays literal. */
internal fun parseInline(text: String): List<MdSpan> {
    val spans = mutableListOf<MdSpan>()
    val buffer = StringBuilder()
    var bold = false
    var italic = false

    fun flush() {
        if (buffer.isNotEmpty()) {
            spans += MdSpan(buffer.toString(), bold, italic)
            buffer.clear()
        }
    }

    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c == '\\' && i + 1 < text.length -> {
                buffer.append(text[i + 1])
                i += 2
            }
            c == '[' -> {
                val close = text.indexOf("](", i + 1)
                val end = if (close > i) text.indexOf(')', close + 2) else -1
                if (close > i && end > close) {
                    flush()
                    val label = text.substring(i + 1, close)
                    val url = text.substring(close + 2, end).trim()
                    spans += MdSpan(label, bold, italic, url = url)
                    i = end + 1
                } else {
                    buffer.append(c)
                    i++
                }
            }
            (c == '*' || c == '_') && text.startsWith("$c$c", i) -> {
                val marker = "$c$c"
                if (bold || text.indexOf(marker, i + 2) > i + 2) {
                    flush()
                    bold = !bold
                } else {
                    buffer.append(marker)
                }
                i += 2
            }
            c == '*' || c == '_' -> {
                // `_` only emphasizes at a word edge, so snake_case stays literal.
                val atEdge = c == '*' ||
                    (if (italic) i + 1 >= text.length || !text[i + 1].isLetterOrDigit() else i == 0 || !text[i - 1].isLetterOrDigit())
                val closes = italic || text.indexOf(c, i + 1) > i + 1
                if (atEdge && closes) {
                    flush()
                    italic = !italic
                } else {
                    buffer.append(c)
                }
                i++
            }
            else -> {
                buffer.append(c)
                i++
            }
        }
    }
    flush()
    return spans
}

private fun List<MdSpan>.toAnnotated(linkColor: Color): AnnotatedString = buildAnnotatedString {
    forEach { span ->
        val style = SpanStyle(
            fontWeight = if (span.bold) FontWeight.SemiBold else null,
            fontStyle = if (span.italic) FontStyle.Italic else null,
        )
        withStyle(style) {
            val url = span.url
            if (url != null && (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("mailto:") || url.startsWith("tel:"))) {
                withLink(
                    LinkAnnotation.Url(
                        url,
                        TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                    ),
                ) { append(span.text) }
            } else {
                append(span.text)
            }
        }
    }
}

/** Renders [source] as markdown in the body style. */
@Composable
internal fun MarkdownText(source: String, modifier: Modifier = Modifier, style: TextStyle = SessionsType.rowSubtitle) {
    val brand = LocalBrandTheme.current
    val blocks = remember(source) { parseMarkdown(source) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Paragraph -> Text(
                    block.spans.toAnnotated(brand.accent),
                    style = style,
                    color = brand.surfacePrimaryText,
                )
                is MdBlock.Heading -> Text(
                    block.spans.toAnnotated(brand.accent),
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.semantics { heading() },
                )
                is MdBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    block.items.forEachIndexed { index, item ->
                        Row {
                            Text(
                                if (block.ordered) "${index + 1}." else "•",
                                style = style,
                                color = brand.surfacePrimaryTextSubdued,
                                modifier = Modifier.width(Spacing.xl).padding(start = Spacing.xs),
                            )
                            Text(item.toAnnotated(brand.accent), style = style, color = brand.surfacePrimaryText)
                        }
                    }
                }
            }
        }
    }
}
