package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.core.model.Id

class AboutTest {
    private fun block(
        slug: String,
        kind: String? = null,
        label: String? = null,
        mode: String = "default",
        visible: Boolean = true,
        url: String? = null,
        markdown: String? = null,
    ) = PolicyBlockDto(Id(slug), kind, label, slug, mode, visible, url, markdown)

    @Test fun linksKeepOrderAndDropHiddenAndUrlLessExternalBlocks() {
        val links = AboutMapping.links(
            listOf(
                block("privacy", kind = "privacy"),
                block("terms", kind = "terms", visible = false),
                block("waiver", label = "Waiver", mode = "externalUrl", url = "https://example.com/waiver"),
                block("broken", label = "Broken", mode = "externalUrl"),
                block("cancellation", kind = "cancellationRefund", label = "Our refunds"),
            ),
        )
        assertEquals(listOf("privacy", "waiver", "cancellation"), links.map { it.slug })
        assertEquals("https://example.com/waiver", links[1].externalUrl)
        assertEquals("Our refunds", links[2].customLabel)
        assertEquals(PolicyKind.CancellationRefund, links[2].kind)
    }

    @Test fun documentSplitsTheTitleAndRefusesExternalOrEmptyBlocks() {
        val doc = AboutMapping.document(
            listOf(block("terms", kind = "terms", markdown = "# Acme terms\n\nIntro **bold**.\n\n## One\n\n- a\n- b\n\n1. x\n2. y")),
            "terms",
        )!!
        assertEquals("Acme terms", doc.title)
        assertEquals(
            listOf(
                MarkdownBlock.Paragraph("Intro **bold**."),
                MarkdownBlock.Heading(2, "One"),
                MarkdownBlock.Bullets(listOf("a", "b")),
                MarkdownBlock.Numbered(1, listOf("x", "y")),
            ),
            doc.blocks,
        )
        assertEquals(1, doc.contents.size)
        assertNull(AboutMapping.document(listOf(block("w", mode = "externalUrl", url = "https://x")), "w"))
        assertNull(AboutMapping.document(listOf(block("e", kind = "terms", markdown = "  ")), "e"))
        assertNull(AboutMapping.document(emptyList(), "missing"))
    }

    @Test fun parserHandlesRulesQuotesAndContinuations() {
        val blocks = Markdown.parse("line one\nline two\n\n---\n\n> quoted\n> more\n\n- item\n  continued")
        assertEquals(
            listOf(
                MarkdownBlock.Paragraph("line one line two"),
                MarkdownBlock.Rule,
                MarkdownBlock.Quote("quoted more"),
                MarkdownBlock.Bullets(listOf("item continued")),
            ),
            blocks,
        )
    }

    @Test fun untitledDocumentKeepsItsWholeBody() {
        val (title, body) = Markdown.splitLeadingTitle("## Section\n\nText")
        assertNull(title)
        assertEquals("## Section\n\nText", body)
    }
}
