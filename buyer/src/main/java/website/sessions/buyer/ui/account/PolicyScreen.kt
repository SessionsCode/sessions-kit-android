package website.sessions.buyer.ui.account

import website.sessions.buyer.data.PolicyKind
import website.sessions.core.graphql.fromResponseCache
import website.sessions.core.graphql.cachingResponses
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.util.rethrowIfCancellation
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.MarkdownBlock
import website.sessions.buyer.data.PolicyDocument
import website.sessions.buyer.data.PolicyResult
import website.sessions.buyer.ui.ScreenScaffold
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

object AboutRoutes {
    /** `title` is the link's label, shown while the document loads. */
    const val POLICY = "policy/{slug}?title={title}"

    fun policy(slug: String, title: String) =
        "policy/${android.net.Uri.encode(slug)}?title=${android.net.Uri.encode(title)}"
}

private sealed interface PolicyState {
    data object Loading : PolicyState
    data class Loaded(val document: PolicyDocument) : PolicyState
    data class NotFound(val businessName: String?) : PolicyState
    data object Failed : PolicyState
}

/**
 * A business's hosted policy — the native counterpart of the web's
 * `/@handle/policies/:slug` page: the document's own title, an "On this page"
 * contents list once it has enough sections, the Markdown body, and the date
 * its content last changed. Mirrors the iOS `BusinessPolicyScreen`.
 */
@Composable
fun PolicyScreen(slug: String, label: String, navController: NavController) {
    val container = Deps.current
    val handle = LocalBusiness.current.requireHandle

    // The policy kept from the last visit draws at once and refreshes in place.
    fun shown(result: PolicyResult): PolicyState = when (result) {
        is PolicyResult.Found -> PolicyState.Loaded(result.document)
        is PolicyResult.NotFound -> PolicyState.NotFound(result.businessName)
    }
    var state by remember(handle, slug) {
        mutableStateOf(fromResponseCache { container.about.policy(handle, slug) }?.let(::shown) ?: PolicyState.Loading)
    }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(handle, slug, attempt) {
        if (state !is PolicyState.Loaded) state = PolicyState.Loading
        state = try {
            when (val result = cachingResponses { container.about.policy(handle, slug) }) {
                is PolicyResult.Found -> PolicyState.Loaded(result.document)
                is PolicyResult.NotFound -> PolicyState.NotFound(result.businessName)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            if (state is PolicyState.Loaded) state else PolicyState.Failed
        }
    }

    val title = (state as? PolicyState.Loaded)?.document?.let { policyLabel(it.kind, it.customLabel) } ?: label
    ScreenScaffold(title = title, onBack = { navController.popBackStack() }) { padding ->
        val contentPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = padding.calculateTopPadding() + Spacing.lg,
            bottom = padding.calculateBottomPadding() + Spacing.xl,
        )
        when (val current = state) {
            PolicyState.Loading -> PolicySkeleton(contentPadding)
            PolicyState.Failed -> AboutErrorState(onRetry = { attempt++ })
            is PolicyState.NotFound -> PolicyNotFoundState(current.businessName)
            is PolicyState.Loaded -> PolicyDocumentContent(current.document, contentPadding)
        }
    }
}

@Composable
private fun PolicyDocumentContent(document: PolicyDocument, contentPadding: PaddingValues) {
    val brand = LocalBrandTheme.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val contents = document.contents
    val showContents = contents.size >= PolicyDocument.CONTENTS_MINIMUM_SECTIONS
    // Items before the body: the title, then the contents card.
    val leading = (if (document.title != null) 1 else 0) + (if (showContents) 1 else 0)

    SelectionContainer {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            document.title?.let { title ->
                item(key = "title") {
                    Text(
                        inlineMarkdown(title, brand.accent),
                        style = SessionsType.pageTitle.copy(fontSize = 28.sp),
                        color = brand.surfacePrimaryText,
                        modifier = Modifier.semantics { heading() }.padding(bottom = Spacing.sm),
                    )
                }
            }
            if (showContents) {
                item(key = "contents") {
                    PolicyContents(
                        headings = contents.map { it.value.text },
                        onSelect = { position ->
                            scope.launch { listState.animateScrollToItem(leading + contents[position].index) }
                        },
                    )
                }
            }
            itemsIndexed(document.blocks, key = { index, _ -> "block-$index" }) { _, block ->
                MarkdownBlockView(block)
            }
            document.updatedAt?.let { updatedAt ->
                item(key = "updated") {
                    // Below the document: the effective date is what a customer
                    // checks after reading. An explicit long date, never "today".
                    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
                        .format(updatedAt.atZone(ZoneId.systemDefault()))
                    Text(
                        stringResource(R.string.about_policy_updated, date),
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryTextSubdued,
                        modifier = Modifier.padding(top = Spacing.md),
                    )
                }
            }
        }
    }
}

/** "On this page" — the document's sections, each scrolling to its heading. */
@Composable
private fun PolicyContents(headings: List<String>, onSelect: (Int) -> Unit) {
    val brand = LocalBrandTheme.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(brand.radii.cardShape)
            .background(brand.surfacePrimaryBackground)
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            stringResource(R.string.about_policy_contents),
            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = brand.surfacePrimaryTextSubdued,
            modifier = Modifier.semantics { heading() },
        )
        headings.forEachIndexed { index, text ->
            Text(
                inlineMarkdown(text, brand.accent).text,
                style = SessionsType.rowSubtitle,
                color = brand.accentText,
                modifier = Modifier.fillMaxWidth().clickable { onSelect(index) }.padding(vertical = Spacing.xs),
            )
        }
    }
}

@Composable
private fun MarkdownBlockView(block: MarkdownBlock) {
    val brand = LocalBrandTheme.current
    val body = SessionsType.rowSubtitle.copy(fontSize = 16.sp, lineHeight = 24.sp)
    when (block) {
        is MarkdownBlock.Heading -> Text(
            inlineMarkdown(block.text, brand.accent),
            style = when (block.level) {
                1 -> SessionsType.pageTitle.copy(fontSize = 28.sp)
                2 -> SessionsType.sectionTitle
                else -> SessionsType.rowTitleStrong
            },
            color = brand.surfacePrimaryText,
            modifier = Modifier
                .semantics { heading() }
                .padding(top = if (block.level <= 2) Spacing.md else Spacing.xs),
        )
        is MarkdownBlock.Paragraph -> Text(inlineMarkdown(block.text, brand.accent), style = body, color = brand.surfacePrimaryText)
        is MarkdownBlock.Bullets -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            block.items.forEach { ListItemRow("•", it, body) }
        }
        is MarkdownBlock.Numbered -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            block.items.forEachIndexed { index, item -> ListItemRow("${block.start + index}.", item, body) }
        }
        is MarkdownBlock.Quote -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(brand.surfacePrimaryBorder))
            Text(
                inlineMarkdown(block.text, brand.accent),
                style = body,
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.padding(start = Spacing.md),
            )
        }
        MarkdownBlock.Rule -> HorizontalDivider(color = brand.surfacePrimaryBorder)
    }
}

@Composable
private fun ListItemRow(marker: String, text: String, style: TextStyle) {
    val brand = LocalBrandTheme.current
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
        Text(marker, style = style, color = brand.surfacePrimaryTextSubdued)
        Text(inlineMarkdown(text, brand.accent), style = style, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
    }
}

/**
 * Inline Markdown — `**strong**`, `*em*`/`_em_`, `` `code` `` and
 * `[text](url)` links — as an [AnnotatedString] whose links open in the
 * browser. Anything else stays as written.
 */
internal fun inlineMarkdown(source: String, linkColor: androidx.compose.ui.graphics.Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    fun closing(token: String, from: Int): Int = source.indexOf(token, from).takeIf { it > from } ?: -1
    while (i < source.length) {
        val rest = source.substring(i)
        when {
            rest.startsWith("**") || rest.startsWith("__") -> {
                val token = rest.substring(0, 2)
                val end = closing(token, i + 2)
                if (end > 0) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(inlineMarkdown(source.substring(i + 2, end), linkColor))
                    }
                    i = end + 2
                } else {
                    append(token)
                    i += 2
                }
            }
            rest.startsWith("*") || rest.startsWith("_") -> {
                val token = rest.substring(0, 1)
                val end = closing(token, i + 1)
                // `_` inside a word (snake_case, an email) isn't emphasis.
                val wordInterior = token == "_" && i > 0 && source[i - 1].isLetterOrDigit()
                if (end > 0 && !wordInterior) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(inlineMarkdown(source.substring(i + 1, end), linkColor))
                    }
                    i = end + 1
                } else {
                    append(token)
                    i += 1
                }
            }
            rest.startsWith("`") -> {
                val end = closing("`", i + 1)
                if (end > 0) {
                    withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(source.substring(i + 1, end)) }
                    i = end + 1
                } else {
                    append("`")
                    i += 1
                }
            }
            rest.startsWith("[") -> {
                val labelEnd = source.indexOf("](", i + 1)
                val urlEnd = if (labelEnd > 0) source.indexOf(")", labelEnd + 2) else -1
                if (labelEnd > 0 && urlEnd > 0) {
                    val url = source.substring(labelEnd + 2, urlEnd).trim()
                    val link = LinkAnnotation.Url(
                        url,
                        TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                    )
                    withLink(link) { append(inlineMarkdown(source.substring(i + 1, labelEnd), linkColor)) }
                    i = urlEnd + 1
                } else {
                    append("[")
                    i += 1
                }
            }
            else -> {
                append(source[i])
                i += 1
            }
        }
    }
}

/** The web's `policyBlockLabel`: the business's own label, else the kind's name. */
@Composable
internal fun policyLabel(kind: PolicyKind?, customLabel: String?): String {
    if (customLabel != null) return customLabel
    return when (kind) {
        PolicyKind.Privacy -> stringResource(R.string.about_policy_privacy)
        PolicyKind.Terms -> stringResource(R.string.about_policy_terms)
        PolicyKind.CancellationRefund -> stringResource(R.string.about_policy_cancellation_refund)
        PolicyKind.CaliforniaPrivacy -> stringResource(R.string.about_policy_california_privacy)
        PolicyKind.ConsumerHealthData -> stringResource(R.string.about_policy_consumer_health_data)
        null -> ""
    }
}
