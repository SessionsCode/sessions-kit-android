package website.sessions.buyer.ui.sessions

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.util.openCustomTab
import website.sessions.buyer.ui.home.blocks.MdSpan
import website.sessions.buyer.ui.home.blocks.parseInline

/**
 * A donation message as inline Markdown — **bold**, *italic*, [links](https://…) — with its
 * line breaks kept, like iOS's `inlineOnlyPreservingWhitespace`. A line break is a `"\n"` span.
 */
internal fun donationMessageSpans(markdown: String): List<MdSpan> =
    markdown.replace("\r\n", "\n").split('\n').flatMapIndexed { index, line ->
        val spans = parseInline(line)
        if (index == 0) spans else listOf(MdSpan("\n")) + spans
    }

/** Only a web link opens; any other kind of link reads as its text. */
internal fun MdSpan.webUrl(): String? = url?.takeIf {
    val scheme = it.substringBefore(':', "").lowercase()
    scheme == "http" || scheme == "https"
}

/**
 * The business's donation message under "Add a donation". A web link opens in a Custom Tab
 * over checkout, so the buyer never leaves the sheet they were paying in.
 */
@Composable
internal fun DonationMessageText(markdown: String, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val text = remember(markdown, brand.accent, context) {
        buildAnnotatedString {
            donationMessageSpans(markdown).forEach { span ->
                val style = SpanStyle(
                    fontWeight = if (span.bold) FontWeight.SemiBold else null,
                    fontStyle = if (span.italic) FontStyle.Italic else null,
                )
                withStyle(style) {
                    val url = span.webUrl()
                    if (url != null) {
                        withLink(
                            LinkAnnotation.Url(
                                url,
                                TextLinkStyles(SpanStyle(color = brand.accent, textDecoration = TextDecoration.Underline)),
                            ) { openCustomTab(context, url) },
                        ) { append(span.text) }
                    } else {
                        append(span.text)
                    }
                }
            }
        }
    }
    Text(text, modifier, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
}
