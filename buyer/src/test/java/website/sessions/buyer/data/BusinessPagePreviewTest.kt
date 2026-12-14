package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class BusinessPagePreviewTest {
    private fun page(vararg blocks: HomePageBlock, location: String? = "Downtown") = HomePage(
        businessName = "Still Water Yoga",
        primaryLocationName = location,
        currencyCode = "CAD",
        blocks = blocks.toList(),
        staff = emptyList(),
        activities = emptyList(),
        reviews = emptyList(),
        reviewCount = 0,
        reviewAverage = null,
        socialLinks = emptyList(),
        emailMarketingCollecting = false,
        emailMarketingDescriptor = null,
    )

    private fun hero(config: HeroBlockConfig) = HomePageBlock(id = "hero", kind = HomeBlockKind.Hero, hero = config)

    @Test fun keepsTheOpeningHerosPhotoWordsAndCallsToAction() {
        val preview = BusinessPagePreview.page(
            page(
                hero(
                    HeroBlockConfig(
                        background = HeroBackground(HeroBackgroundKind.Image, image = HomeBlockImage("/cover.jpg", thumbhash = "abc")),
                        headline = "Breathe in",
                        subheadline = "Yoga by the water",
                        ctas = listOf(
                            HeroCta("Book", HeroCtaVariant.Primary),
                            HeroCta("Passes", HeroCtaVariant.Secondary),
                            // A second "primary" draws outlined: one filled button.
                            HeroCta("Gift", HeroCtaVariant.Primary),
                            HeroCta("Fourth", HeroCtaVariant.Secondary),
                        ),
                    ),
                ),
            ),
            iconUrl = "/icon.png",
        )
        assertEquals("Still Water Yoga", preview.name)
        assertEquals("/icon.png", preview.iconUrl)
        assertEquals(BusinessPagePreview.Cover("/cover.jpg", "abc"), preview.cover)
        assertEquals("Breathe in", preview.tagline)
        assertEquals("Yoga by the water", preview.subheadline)
        assertEquals(listOf("Book" to true, "Passes" to false, "Gift" to false), preview.ctas.map { it.label to it.primary })
        assertTrue(preview.knowsText)
    }

    @Test fun aVideosPosterIsTheCoverAndANameRepeatIsNoTagline() {
        val preview = BusinessPagePreview.page(
            page(
                hero(
                    HeroBlockConfig(
                        background = HeroBackground(
                            HeroBackgroundKind.Video,
                            video = HomeBlockVideo("/v.mp4", poster = HomeBlockImage("/poster.jpg")),
                        ),
                        headline = "  still water yoga ",
                    ),
                ),
            ),
            iconUrl = null,
        )
        assertEquals("/poster.jpg", preview.cover?.url)
        assertNull(preview.tagline)
        // No subheadline: the place names the line.
        assertEquals("Downtown", preview.subheadline)
    }

    @Test fun aPageWithoutALeadingHeroOpensOnTheBrandsGradient() {
        val preview = BusinessPagePreview.page(
            page(HomePageBlock(id = "faq", kind = HomeBlockKind.Faq), location = null),
            iconUrl = null,
        )
        assertNull(preview.cover)
        assertNull(preview.tagline)
        assertNull(preview.subheadline)
        assertTrue(preview.ctas.isEmpty())
    }

    @Test fun aListRowsPreviewDoesNotKnowTheWords() {
        assertFalse(BusinessPagePreview("Studio", "/i.png").knowsText)
    }

    @Test fun aRowHandsItsPreviewToThePageOnce() {
        val preview = BusinessPagePreview("Studio", cover = BusinessPagePreview.Cover("/c.jpg"))
        preview.handOff("Studio")
        assertEquals(preview, BusinessPagePreview.take("studio"))
        assertNull(BusinessPagePreview.take("studio"))
    }

    @Test fun keepsTheLastHeaderSeenPerBusiness() {
        val dir = Files.createTempDirectory("previews").toFile()
        val preview = BusinessPagePreview("Studio", tagline = "Hi", knowsText = true)
        BusinessPagePreviews(dir).save(preview, "Studio")
        assertEquals(preview, BusinessPagePreviews(dir).load("studio"))
        assertNull(BusinessPagePreviews(dir).load("other"))
    }

    @Test fun theTaglineIsTheHeadlineUnlessItRepeatsTheName() {
        assertEquals("Move more", profileTagline(" Move more ", "Studio"))
        assertNull(profileTagline("STUDIO", "Studio"))
        assertNull(profileTagline("  ", "Studio"))
        // Part of the name, as whole words, is still only the name.
        assertNull(profileTagline("OTTAWA", "TREMBLE Ottawa"))
        assertEquals("Ottawa east", profileTagline("Ottawa east", "TREMBLE Ottawa"))
        assertNull(profileTagline(null, "Studio"))
    }
}
