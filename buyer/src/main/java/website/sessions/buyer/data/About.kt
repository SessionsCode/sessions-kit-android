package website.sessions.buyer.data

import androidx.annotation.StringRes
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.execute
import website.sessions.core.model.Id
import java.time.Instant

/**
 * The business's policy documents, transcribed from the iOS `SessionsVerticals`
 * module's `AboutOperations.swift` so both platforms read the same fields.
 * What the retired About page showed (highlights, amenities, locations, social
 * links and the policy links) is now on Home: see [HomeBlocksDocuments].
 */
internal object AboutDocuments {
    const val BUSINESS_POLICY_NAME = "BusinessPolicy"
    val BUSINESS_POLICY = """
        query BusinessPolicy(${'$'}handle: String!) {
          business(handle: ${'$'}handle) {
            id
            name
            policies {
              blocks {
                id
                builtInKind
                customLabel
                slug
                mode
                visible
                url
                contentMarkdown
                contentUpdatedAt
              }
            }
          }
        }
    """
}

/** The built-in `BusinessPolicyKind`s, whose labels the app translates. */
enum class PolicyKind { Privacy, Terms, CancellationRefund, CaliforniaPrivacy, ConsumerHealthData;

    companion object {
        fun of(wire: String?): PolicyKind? = when (wire) {
            "privacy" -> Privacy
            "terms" -> Terms
            "cancellationRefund" -> CancellationRefund
            "californiaPrivacy" -> CaliforniaPrivacy
            "consumerHealthData" -> ConsumerHealthData
            else -> null
        }
    }
}

/**
 * One policy link in Home's footer. [customLabel] wins over the
 * [kind]'s translated name (the web's `policyBlockLabel`). A hosted policy
 * opens natively by [slug]; one with an [externalUrl] opens in the browser.
 */
data class PolicyLink(
    val id: Id,
    val kind: PolicyKind?,
    val customLabel: String?,
    val slug: String,
    val externalUrl: String?,
)

/** An amenity or highlight: the web's emoji and translated label (a string resource). */
data class AboutTag(val value: String, val emoji: String, @StringRes val label: Int)

/** A hosted policy, ready to read. */
data class PolicyDocument(
    val kind: PolicyKind?,
    val customLabel: String?,
    /** The document's own leading `# Title`, split off like the web does. */
    val title: String?,
    val blocks: List<MarkdownBlock>,
    val updatedAt: Instant?,
) {
    /** The `h2`s the web lists as "On this page". */
    val contents: List<IndexedValue<MarkdownBlock.Heading>>
        get() = blocks.withIndex()
            .filter { (it.value as? MarkdownBlock.Heading)?.level == 2 }
            .map { IndexedValue(it.index, it.value as MarkdownBlock.Heading) }

    companion object {
        /** Below this many sections a policy is short enough to scroll (the web's `CONTENTS_MINIMUM_SECTIONS`). */
        const val CONTENTS_MINIMUM_SECTIONS = 5
    }
}

sealed interface PolicyResult {
    data class Found(val document: PolicyDocument) : PolicyResult

    /** No hosted policy at this slug — unpublished, hidden or external. */
    data class NotFound(val businessName: String?) : PolicyResult
}

// region DTOs

@Serializable internal data class PolicyBlockDto(
    val id: Id,
    val builtInKind: String? = null,
    val customLabel: String? = null,
    val slug: String = "",
    val mode: String = "default",
    val visible: Boolean = false,
    val url: String? = null,
    val contentMarkdown: String? = null,
    @Contextual val contentUpdatedAt: Instant? = null,
)

@Serializable internal data class PoliciesDto(val blocks: List<PolicyBlockDto> = emptyList())
@Serializable internal data class BusinessPolicyDto(
    val id: Id,
    val name: String = "",
    val policies: PoliciesDto = PoliciesDto(),
)

@Serializable internal data class BusinessPolicyData(val business: BusinessPolicyDto? = null)

@Serializable private data class AboutHandleVars(val handle: String)

// endregion

internal object AboutMapping {
    /** Known values only, in the business's order — an unknown value from a newer server has no label. */
    fun tags(values: List<String>, catalog: Map<String, Pair<String, Int>>): List<AboutTag> =
        values.mapNotNull { value -> catalog[value]?.let { (emoji, label) -> AboutTag(value, emoji, label) } }

    /** The visible blocks, in the business's order, as the web footer lists them. */
    fun links(blocks: List<PolicyBlockDto>): List<PolicyLink> = blocks.mapNotNull { block ->
        if (!block.visible) return@mapNotNull null
        val kind = PolicyKind.of(block.builtInKind)
        val custom = block.customLabel?.takeIf { it.isNotBlank() }
        if (kind == null && custom == null) return@mapNotNull null
        if (block.mode == "externalUrl") {
            val url = block.url?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            PolicyLink(block.id, kind, custom, block.slug, url)
        } else {
            PolicyLink(block.id, kind, custom, block.slug, null)
        }
    }

    fun document(blocks: List<PolicyBlockDto>, slug: String): PolicyDocument? {
        val block = blocks.firstOrNull { it.slug == slug } ?: return null
        if (block.mode == "externalUrl") return null
        val markdown = block.contentMarkdown?.takeIf { it.isNotBlank() } ?: return null
        val (title, body) = Markdown.splitLeadingTitle(markdown)
        return PolicyDocument(
            kind = PolicyKind.of(block.builtInKind),
            customLabel = block.customLabel?.takeIf { it.isNotBlank() },
            title = title,
            blocks = Markdown.parse(body),
            updatedAt = block.contentUpdatedAt,
        )
    }
}

/** The business's hosted policies, beside [SessionsRepository]. */
class AboutRepository(private val client: GraphQlClient) {

    suspend fun policy(handle: String, slug: String): PolicyResult {
        val data: BusinessPolicyData =
            client.execute(AboutDocuments.BUSINESS_POLICY_NAME, AboutDocuments.BUSINESS_POLICY, AboutHandleVars(handle))
        val b = data.business ?: return PolicyResult.NotFound(null)
        return AboutMapping.document(b.policies.blocks, slug)?.let { PolicyResult.Found(it) }
            ?: PolicyResult.NotFound(b.name)
    }
}

// region Markdown

/** One block of a Markdown document; inline emphasis and links stay in the text. */
sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class Bullets(val items: List<String>) : MarkdownBlock
    data class Numbered(val start: Int, val items: List<String>) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data object Rule : MarkdownBlock
}

/** The block grammar policies use — the same one as the iOS `PolicyMarkdown`. */
object Markdown {
    private val HEADING = Regex("^(#{1,6})[ \\t]+(.*?)(?:[ \\t]+#+)?[ \\t]*$")
    private val BULLET = Regex("^[-*+][ \\t]+(.*)$")
    private val NUMBERED = Regex("^(\\d{1,9})[.)][ \\t]+(.*)$")
    private val RULE = Regex("^([-*_])(?:[ \\t]*\\1){2,}[ \\t]*$")
    private val TITLE = Regex("^#[ \\t]+(.+?)\\n+([\\s\\S]*)$")

    /** The web's `splitLeadingTitle`. */
    fun splitLeadingTitle(source: String): Pair<String?, String> {
        val text = source.trimStart()
        val match = TITLE.find(text) ?: return null to text
        return match.groupValues[1].trim() to match.groupValues[2]
    }

    fun parse(source: String): List<MarkdownBlock> {
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraph = mutableListOf<String>()
        val quote = mutableListOf<String>()
        var listOrdered: Boolean? = null
        var listStart = 1
        val items = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                blocks += MarkdownBlock.Paragraph(paragraph.joinToString(" "))
                paragraph.clear()
            }
        }
        fun flushQuote() {
            if (quote.isNotEmpty()) {
                blocks += MarkdownBlock.Quote(quote.joinToString(" "))
                quote.clear()
            }
        }
        fun flushList() {
            when (listOrdered) {
                true -> blocks += MarkdownBlock.Numbered(listStart, items.toList())
                false -> blocks += MarkdownBlock.Bullets(items.toList())
                null -> Unit
            }
            listOrdered = null
            items.clear()
        }
        fun flushAll() {
            flushParagraph()
            flushQuote()
            flushList()
        }

        for (raw in source.replace("\r\n", "\n").split("\n")) {
            val line = raw.trim()
            if (line.isEmpty()) {
                flushParagraph()
                flushQuote()
                continue
            }
            val heading = HEADING.find(line)
            if (heading != null) {
                flushAll()
                blocks += MarkdownBlock.Heading(heading.groupValues[1].length, heading.groupValues[2].trim())
                continue
            }
            if (RULE.matches(line)) {
                flushAll()
                blocks += MarkdownBlock.Rule
                continue
            }
            val bullet = BULLET.find(line)
            if (bullet != null) {
                flushParagraph()
                flushQuote()
                if (listOrdered != false) {
                    flushList()
                    listOrdered = false
                }
                items += bullet.groupValues[1].trim()
                continue
            }
            val numbered = NUMBERED.find(line)
            if (numbered != null) {
                flushParagraph()
                flushQuote()
                if (listOrdered != true) {
                    flushList()
                    listOrdered = true
                    listStart = numbered.groupValues[1].toInt()
                }
                items += numbered.groupValues[2].trim()
                continue
            }
            if (line.startsWith(">")) {
                flushParagraph()
                flushList()
                quote += line.removePrefix(">").trim()
                continue
            }
            // A lazy continuation of the last list item.
            if (listOrdered != null && paragraph.isEmpty() && raw.firstOrNull()?.isWhitespace() == true && items.isNotEmpty()) {
                items[items.lastIndex] = items.last() + " " + line
                continue
            }
            flushList()
            flushQuote()
            paragraph += line
        }
        flushAll()
        return blocks
    }
}

// endregion
