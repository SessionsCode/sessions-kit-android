package website.sessions.buyer.data

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.InstantIso8601Serializer
import website.sessions.buyer.ui.home.blocks.MdBlock
import website.sessions.buyer.ui.home.blocks.MdSpan
import website.sessions.buyer.ui.home.blocks.parseInline
import website.sessions.buyer.ui.home.blocks.parseMarkdown
import website.sessions.buyer.ui.home.blocks.featureTileColumns
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.util.Locale

/** The cases of the swift-core `HomePageBlockTests.swift`, plus the newer block kinds. */
class HomeBlocksTest {
    /** The app's own `Json` settings, from `AppContainer`. */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    private fun decode(raw: String): HomePageBlock = json.decodeFromString(HomePageBlock.serializer(), raw)

    // region Decoding

    @Test fun decodesAHeroWithCtasAndVideo() {
        val block = decode(
            """
            {
              "id": "hero", "kind": "hero", "visible": true, "staffIds": [],
              "hero": {
                "textTheme": "auto", "scrim": "medium", "textBackdrop": "panel",
                "align": { "x": "center", "y": "middle" },
                "headline": "Move better", "subheadline": null,
                "background": {
                  "kind": "video",
                  "image": null,
                  "video": {
                    "url": "/assets/videos/abc", "contentType": "video/mp4", "aspectRatio": 1.78,
                    "poster": { "url": "/assets/images/p", "thumbhash": "x", "aspectRatio": 1.78, "brightness": 0.8 }
                  }
                },
                "ctas": [
                  { "label": "Book", "variant": "primary", "targetKind": "schedule", "targetValue": null },
                  { "label": "Tonight", "variant": "secondary", "targetKind": "scheduleToday", "targetValue": null },
                  { "label": "FAQ", "variant": "secondary", "targetKind": "block", "targetValue": "faq-1" }
                ]
              }
            }
            """,
        )
        assertEquals(HomeBlockKind.Hero, block.kind)
        val hero = block.hero!!
        assertEquals(HeroBackgroundKind.Video, hero.background.kind)
        assertEquals(HeroAlignX.Center, hero.align.x)
        assertEquals(HeroAlignY.Middle, hero.align.y)
        assertEquals(HeroScrimLevel.Medium, hero.scrim)
        assertEquals(HeroTextBackdrop.Panel, hero.resolvedTextBackdrop)
        assertTrue(hero.resolvedTextIsDark)
        assertEquals(
            listOf(HeroCtaTargetKind.Schedule, HeroCtaTargetKind.ScheduleToday, HeroCtaTargetKind.Block),
            hero.ctas.map { it.targetKind },
        )
        assertEquals("faq-1", hero.ctas[2].targetValue)
    }

    @Test fun onlyTheFirstPrimaryCtaDrawsStrong() {
        val p = HeroCtaVariant.Primary
        val s = HeroCtaVariant.Secondary
        assertEquals(1, listOf(HeroCta("Pricing", s), HeroCta("Reserve", p), HeroCta("Intro", p)).strongIndex())
        assertEquals(0, listOf(HeroCta("Reserve", p), HeroCta("Intro", p)).strongIndex())
        // None marked primary, or a variant this build doesn't know: no filled button.
        assertEquals(-1, listOf(HeroCta("Pricing", s), HeroCta("Go", HeroCtaVariant.Unknown)).strongIndex())
        assertEquals(-1, emptyList<HeroCta>().strongIndex())
    }

    @Test fun anUnknownBlockKindFallsBackInsteadOfThrowing() {
        val block = decode("""{ "id": "x", "kind": "spinningGlobe", "visible": true, "staffIds": [] }""")
        assertEquals(HomeBlockKind.Unknown, block.kind)
    }

    @Test fun unknownEnumMembersFallBack() {
        val block = decode(
            """
            {
              "id": "hero", "kind": "hero", "visible": true, "staffIds": [],
              "hero": {
                "textTheme": "neon", "scrim": "blinding", "textBackdrop": "hologram",
                "align": { "x": "diagonal", "y": "sideways" },
                "headline": null, "subheadline": null,
                "background": { "kind": "lasers" },
                "ctas": [{ "label": "Go", "variant": "ghost", "targetKind": "teleport", "targetValue": null }]
              }
            }
            """,
        )
        val hero = block.hero!!
        assertEquals(HeroTextTheme.Unknown, hero.textTheme)
        assertEquals(HeroScrimLevel.Unknown, hero.scrim)
        assertEquals(HeroTextBackdrop.Unknown, hero.textBackdrop)
        assertEquals(HeroAlignX.Unknown, hero.align.x)
        assertEquals(HeroAlignY.Unknown, hero.align.y)
        assertEquals(HeroBackgroundKind.Unknown, hero.background.kind)
        assertEquals(HeroCtaVariant.Unknown, hero.ctas.single().variant)
        assertEquals(HeroCtaTargetKind.Unknown, hero.ctas.single().targetKind)
    }

    @Test fun aListWithAFutureBlockStillDecodesTheRest() {
        val blocks = json.decodeFromString(
            ListSerializer(HomePageBlock.serializer()),
            """
            [
              { "id": "a", "kind": "faq", "visible": true, "staffIds": [], "faq": { "title": null, "items": [{ "question": "Q", "answer": "A" }] } },
              { "id": "b", "kind": "arcade", "visible": true, "staffIds": [], "arcade": { "highScore": 9 } },
              { "id": "c", "kind": "stats", "visible": true, "staffIds": [], "stats": { "title": null, "items": [{ "value": "12", "label": "Years" }] } }
            ]
            """,
        )
        assertEquals(listOf(HomeBlockKind.Faq, HomeBlockKind.Unknown, HomeBlockKind.Stats), blocks.map { it.kind })
    }

    @Test fun decodesAGoalBlock() {
        val block = decode(
            """
            {
              "id": "g", "kind": "goal", "visible": true, "staffIds": [],
              "goal": { "heading": "Ride for the river", "subheading": null, "target": 60, "current": 42, "unitLabel": "riders", "showPercent": true }
            }
            """,
        )
        assertEquals(HomeBlockKind.Goal, block.kind)
        assertEquals(42, block.goal?.current)
        assertEquals(60, block.goal?.target)
        assertEquals("riders", block.goal?.unitLabel)
    }

    @Test fun decodesTheProductsGridWithKinds() {
        val block = decode(
            """
            {
              "id": "p", "kind": "productsGrid", "visible": true, "staffIds": [],
              "productsGrid": {
                "title": "Shop",
                "items": [
                  { "id": "1", "name": "10 pack", "kind": "pass", "priceCents": 15000, "effectivePriceCents": 12000, "introOffer": true, "sessionCount": 10, "billingCycle": null, "soldOut": false, "featuredImage": null },
                  { "id": "2", "name": "Monthly", "kind": "membership", "priceCents": 9900, "effectivePriceCents": 9900, "introOffer": false, "sessionCount": null, "billingCycle": { "interval": "months", "count": 1 }, "soldOut": false, "featuredImage": null },
                  { "id": "3", "name": "Mystery", "kind": "nft", "priceCents": 100 }
                ]
              }
            }
            """,
        )
        val items = block.productsGrid!!.items
        assertEquals(listOf(HomeProductKind.Pass, HomeProductKind.Membership, HomeProductKind.Unknown), items.map { it.kind })
        assertEquals(BillingIntervalUnit.Months, items[1].billingCycle?.interval)
        assertNull(items[2].effectivePriceCents)
    }

    @Test fun decodesTheProductsGridHeadingStyle() {
        fun style(field: String) = decode(
            """{ "id": "p", "kind": "productsGrid", "visible": true, "staffIds": [], "productsGrid": { "title": null, "items": [] $field } }""",
        ).productsGrid!!.headingStyle
        assertEquals(ProductsGridHeadingStyle.Display, style(""", "headingStyle": "display""""))
        assertEquals(ProductsGridHeadingStyle.Standard, style(""", "headingStyle": "standard""""))
        // Unknown to this build, or a selection that predates the field: the standard heading.
        assertEquals(ProductsGridHeadingStyle.Unknown, style(""", "headingStyle": "neon""""))
        assertEquals(ProductsGridHeadingStyle.Standard, style(""))
    }

    @Test fun decodesTheShopBoardFields() {
        val block = decode(
            """
            {
              "id": "p", "kind": "productsGrid", "visible": true, "staffIds": [],
              "productsGrid": {
                "title": null,
                "items": [
                  { "id": "1", "name": "5 pack", "kind": "pass", "priceCents": 10000, "effectivePriceCents": 10000, "introOffer": false, "sessionCount": 5, "billingCycle": null,
                    "minimumBillingIntervals": null, "expiration": { "after": { "value": 3, "unit": "months" }, "at": null }, "soldOut": false, "featuredImage": null },
                  { "id": "2", "name": "6-month", "kind": "membership", "priceCents": 9900, "effectivePriceCents": 9900, "introOffer": false, "sessionCount": 8,
                    "billingCycle": { "interval": "months", "count": 1 }, "minimumBillingIntervals": 6, "expiration": { "after": null, "at": "2027-03-01T05:00:00.000Z" }, "soldOut": false, "featuredImage": null }
                ],
                "sectionImages": [{ "url": "/uploads/a.jpg", "thumbhash": "x", "aspectRatio": 1.5 }]
              }
            }
            """,
        )
        val config = block.productsGrid!!
        assertEquals(ProductDurationConfig(3, "months"), config.items[0].expiration?.after)
        assertEquals(6, config.items[1].minimumBillingIntervals)
        assertEquals(java.time.Instant.parse("2027-03-01T05:00:00Z"), config.items[1].expiration?.at)
        assertEquals(listOf("/uploads/a.jpg"), config.sectionImages.map { it.url })
        val item = config.items[0].toShopItem { it }
        assertEquals(ShopValidity(3, "months"), item.validity)
    }

    @Test fun theScheduleViewDecodesUppercase() {
        val block = decode("""{ "id": "schedule", "kind": "schedule", "visible": true, "staffIds": [], "schedule": { "defaultView": "WEEK" } }""")
        assertEquals(ScheduleView.Week, block.schedule?.defaultView)
    }

    @Test fun decodesTheNewerBlockKinds() {
        val blocks = json.decodeFromString(
            ListSerializer(HomePageBlock.serializer()),
            """
            [
              { "id": "rt", "kind": "richText", "visible": true, "staffIds": [],
                "richText": { "title": "About", "body": "**Hi**", "imageSide": "start", "image": null,
                  "cta": { "label": "Shop", "variant": "primary", "targetKind": "products", "targetValue": null } } },
              { "id": "cta", "kind": "callToAction", "visible": true, "staffIds": [],
                "callToAction": { "heading": "Open house", "body": null, "countdownTo": "2030-01-01T00:00:00.000Z", "cta": null } },
              { "id": "loc", "kind": "location", "visible": true, "staffIds": [],
                "location": { "title": null, "blurb": null, "showMap": true,
                  "location": { "id": "L1", "name": "Studio", "address": "1 Main St", "latitude": 45.5, "longitude": -73.6, "description": null,
                    "hours": [{ "day": "monday", "ranges": [{ "open": "06:00", "close": "21:00" }] }, { "day": "funday", "ranges": [] }] } } },
              { "id": "lead", "kind": "leadCapture", "visible": true, "staffIds": [],
                "leadCapture": { "title": null, "body": "Free class", "buttonLabel": null, "successMessage": null } },
              { "id": "vid", "kind": "video", "visible": true, "staffIds": [],
                "video": { "title": null, "caption": "Tour", "embedUrl": "https://www.youtube-nocookie.com/embed/abc", "video": null } },
              { "id": "logos", "kind": "logoStrip", "visible": true, "staffIds": [],
                "logoStrip": { "title": null, "items": [{ "url": null, "label": "Acme", "image": { "url": "/a.png", "thumbhash": "t", "aspectRatio": 2 } }] } },
              { "id": "league", "kind": "featuredLeague", "visible": true, "staffIds": [],
                "featuredLeague": { "title": null, "blurb": null, "showStandings": true,
                  "league": { "id": "A1", "name": "Fall", "description": null, "startDate": "2026-09-08T00:00:00Z", "endDate": null,
                    "registrationOpen": true, "registrationClosesAt": null, "spotsRemaining": 3,
                    "standings": [{ "teamName": "Hawks", "wins": 3, "losses": 1, "played": 4 }] } } },
              { "id": "board", "kind": "challengeLeaderboard", "visible": true, "staffIds": [],
                "challengeLeaderboard": { "title": null, "maxCount": 5,
                  "challenge": { "id": "C1", "name": "30 in 30", "description": null, "startAt": "2026-10-01T00:00:00Z", "endAt": "2026-10-31T00:00:00Z",
                    "sessionCount": 30, "registrationCount": 12, "leaderboardEnabled": true, "leaderboardNameDisplay": "ALIAS",
                    "entries": [{ "rank": 1, "displayName": "Anonymous", "completedSessionCount": 12, "completed": false, "anonymous": true, "isViewer": false }] } } },
              { "id": "list", "kind": "challengesList", "visible": true, "staffIds": [],
                "challengesList": { "title": null, "maxCount": null, "items": [] } },
              { "id": "pricing", "kind": "pricingTable", "visible": true, "staffIds": [],
                "pricingTable": { "title": null,
                  "columns": [{ "id": "P1", "name": "Drop-in", "kind": "pass", "priceCents": 2500, "effectivePriceCents": 2500, "introOffer": false,
                    "sessionCount": 1, "billingCycle": null, "highlight": true, "blurb": null },
                    { "id": "P2", "name": "30 days unlimited", "kind": "pass", "priceCents": 12000, "effectivePriceCents": 12000, "introOffer": false,
                    "sessionCount": null, "billingCycle": null, "expiration": { "after": { "value": 30, "unit": "days" }, "at": null }, "highlight": false, "blurb": null }],
                  "features": [{ "label": "Mat rental", "cells": [{ "included": true, "text": null }] }] } },
              { "id": "ig", "kind": "instagramFeed", "visible": true, "staffIds": [],
                "instagramFeed": { "title": null, "maxItems": 6, "layout": "carousel", "username": "studio",
                  "items": [{ "permalink": "https://instagram.com/p/1", "caption": null, "image": { "url": "/i.jpg", "thumbhash": "t" } }] } }
            ]
            """,
        )
        assertEquals(
            listOf(
                HomeBlockKind.RichText, HomeBlockKind.CallToAction, HomeBlockKind.Location, HomeBlockKind.LeadCapture,
                HomeBlockKind.Video, HomeBlockKind.LogoStrip, HomeBlockKind.FeaturedLeague, HomeBlockKind.ChallengeLeaderboard,
                HomeBlockKind.ChallengesList, HomeBlockKind.PricingTable, HomeBlockKind.InstagramFeed,
            ),
            blocks.map { it.kind },
        )
        assertEquals(RichTextImageSide.Start, blocks[0].richText?.imageSide)
        assertEquals(HeroCtaTargetKind.Products, blocks[0].richText?.cta?.targetKind)
        assertEquals(Instant.parse("2030-01-01T00:00:00Z"), blocks[1].callToAction?.countdownTo)
        assertEquals(listOf(WeekDay.Monday, WeekDay.Unknown), blocks[2].location?.location?.hours?.map { it.day })
        assertEquals(3, blocks[6].featuredLeague?.league?.spotsRemaining)
        assertTrue(blocks[7].challengeLeaderboard?.challenge?.entries?.single()?.anonymous == true)
        assertTrue(blocks[9].pricingTable?.columns?.first()?.highlight == true)
        // An unlimited pass's column carries its time limit for the "Use within 30 days" line.
        assertEquals(null, blocks[9].pricingTable?.columns?.first()?.validity)
        assertEquals(ShopValidity(30, "days"), blocks[9].pricingTable?.columns?.last()?.validity)
        // An unknown layout falls back rather than failing the page.
        assertEquals(InstagramFeedLayout.Unknown, blocks[10].instagramFeed?.layout)
    }

    @Test fun decodesTheFeaturedEventKinds() {
        val blocks = json.decodeFromString(
            ListSerializer(HomePageBlock.serializer()),
            """
            [
              { "id": "night", "kind": "featuredSession", "visible": true, "staffIds": [],
                "featuredSession": { "title": "This Friday", "blurb": null, "sessionId": "s1", "activityId": "a1",
                  "event": { "id": "a1", "name": "AFTERGLOW 2.0 – REVIVAL", "type": "performance.concert", "synopsis": "A rave.",
                    "poster": null, "runStartDate": "2026-11-06", "runEndDate": "2026-11-06", "venueName": "The Warehouse",
                    "metadata": [], "minPriceCents": 3887, "maxPriceCents": 4100, "upcomingShowtimeCount": 1,
                    "showtimes": [{ "id": "s1", "startAt": "2026-11-07T03:00:00Z", "endAt": "2026-11-07T12:00:00Z",
                      "spotsRemaining": null, "soldOut": false, "sellsTickets": true, "metadata": [] }] } } },
              { "id": "run", "kind": "featuredActivity", "visible": true, "staffIds": [],
                "featuredActivity": { "title": null, "blurb": "Book now", "sessionId": null, "activityId": "a2",
                  "event": { "id": "a2", "name": "Hamlet", "type": "performance.theater", "metadata": [],
                    "minPriceCents": 4100, "maxPriceCents": 4100, "upcomingShowtimeCount": 5,
                    "showtimes": [{ "id": "s2", "startAt": "2026-11-07T00:00:00Z", "soldOut": true, "sellsTickets": false, "metadata": [] }] } } },
              { "id": "gone", "kind": "featuredActivity", "visible": true, "staffIds": [], "featuredActivity": { "event": null } }
            ]
            """,
        )
        assertEquals(listOf(HomeBlockKind.FeaturedSession, HomeBlockKind.FeaturedActivity, HomeBlockKind.FeaturedActivity), blocks.map { it.kind })

        val night = blocks[0].featuredSession?.event?.toDomain()!!
        assertEquals("This Friday", blocks[0].featuredSession?.title)
        assertEquals("s1", blocks[0].featuredSession?.sessionId)
        assertTrue(night.isOneOff)
        assertEquals(EventPrice(3887, from = true), night.price)
        val nightAction = night.eventPresentation(pinnedSession = true)
        assertEquals(EventAction.GET_TICKETS, nightAction.action)
        assertEquals(0, nightAction.moreDates)

        val run = blocks[1].featuredActivity?.event?.toDomain()!!
        assertFalse(run.isOneOff)
        assertEquals(EventPrice(4100, from = false), run.price)
        // Only sets on sale: each person's price, with how many it takes.
        assertEquals(EventPrice(3700, from = true, setSize = 5), run.copy(minPriceCents = 3700, maxPriceCents = 4200, minPriceSetSize = 5).price)
        val runAction = run.eventPresentation()
        assertEquals(EventAction.SEE_DATES, runAction.action)
        assertEquals(4, runAction.moreDates)
        // Pinned to its one session, a sold-out night offers the sheet (and its waitlist) instead.
        assertEquals(EventAction.VIEW_EVENT, run.eventPresentation(pinnedSession = true).action)

        // A block whose event is gone renders nothing.
        assertTrue(blockHasContent(blocks[0], page(emptyList()), emptySet()))
        assertFalse(blockHasContent(blocks[2], page(emptyList()), emptySet()))
    }

    @Test fun aOneOffThatIsNotATicketOrderBooks() {
        val night = ProductionDto(
            id = website.sessions.core.model.Id("a"),
            name = "Workshop",
            upcomingShowtimeCount = 1,
            showtimes = listOf(ShowtimeDto(website.sessions.core.model.Id("s"), Instant.parse("2026-11-07T00:00:00Z"), sellsTickets = false)),
        ).toDomain()
        assertEquals(EventAction.BOOK, night.eventPresentation().action)
        assertNull(night.price)
    }

    /** A spin class selling Member and Drop-in prices books: only a performance says "Get tickets". */
    @Test fun aClassThatSellsTicketTypesStillBooks() {
        fun oneOff(type: String?) = ProductionDto(
            id = website.sessions.core.model.Id("a"),
            name = "Rhythm Ride",
            type = type,
            upcomingShowtimeCount = 1,
            showtimes = listOf(ShowtimeDto(website.sessions.core.model.Id("s"), Instant.parse("2026-11-07T00:00:00Z"), sellsTickets = true)),
        ).toDomain()
        assertEquals(EventAction.BOOK, oneOff("cycling.indoor").eventPresentation().action)
        assertEquals(EventAction.GET_TICKETS, oneOff("performance.theater").eventPresentation().action)
        // No type: nothing says it isn't a performance, as on the web.
        assertEquals(EventAction.GET_TICKETS, oneOff(null).eventPresentation().action)
    }

    /** A night the viewer already holds offers their tickets, not "Get tickets" again. */
    @Test fun aHeldNightOffersItsTickets() {
        fun oneOff(type: String?, sellsTickets: Boolean, soldOut: Boolean = false) = ProductionDto(
            id = website.sessions.core.model.Id("a"),
            name = "VELVET. // MIDNIGHT",
            type = type,
            upcomingShowtimeCount = 1,
            showtimes = listOf(
                ShowtimeDto(website.sessions.core.model.Id("s"), Instant.parse("2026-11-28T03:00:00Z"), sellsTickets = sellsTickets, soldOut = soldOut),
            ),
        ).toDomain()
        val held = setOf(website.sessions.core.model.Id("s"))
        assertEquals(EventAction.SHOW_TICKETS, oneOff("performance.theater", true).eventPresentation(heldSessionIds = held).action)
        assertEquals(EventAction.SHOW_TICKETS, oneOff("performance.theater", true, soldOut = true).eventPresentation(heldSessionIds = held).action)
        assertEquals(EventAction.VIEW_BOOKING, oneOff("cycling.indoor", false).eventPresentation(heldSessionIds = held).action)
        assertEquals(
            EventAction.GET_TICKETS,
            oneOff("performance.theater", true).eventPresentation(heldSessionIds = setOf(website.sessions.core.model.Id("other"))).action,
        )
    }

    // endregion

    // region Event date line

    private val toronto = java.time.ZoneId.of("America/Toronto")

    /** The JDK's CLDR clock may space "10 PM" with a narrow no-break space. */
    private fun dateLine(start: String, end: String?, locale: Locale = Locale.US) =
        EventDateLine.format(Instant.parse(start), end?.let(Instant::parse), toronto, locale).replace(' ', ' ').replace(' ', ' ')

    @Test fun frenchWritesTheHourWithH() =
        assertEquals("ven. 6 nov. · 22 h – 7 h", dateLine("2026-11-07T03:00:00Z", "2026-11-07T12:00:00Z", Locale.FRENCH))

    @Test fun frenchKeepsHalfHoursAfterTheH() =
        assertEquals("ven. 6 nov. · 19 h 30 – 22 h", dateLine("2026-11-07T00:30:00Z", "2026-11-07T03:00:00Z", Locale.FRENCH))

    @Test fun spanishUsesAPlainTwentyFourHourClock() =
        assertEquals("vie, 6 nov · 22:00 – 7:00", dateLine("2026-11-07T03:00:00Z", "2026-11-07T12:00:00Z", Locale.forLanguageTag("es")))

    @Test fun aBlurbLeadsWithItsFirstParagraph() {
        assertEquals("One night only.", firstParagraph("One night only.\n\nDoors at 9.\nBring ID."))
        assertEquals("Line one\nline two", firstParagraph("  Line one\nline two  "))
        assertNull(firstParagraph("  \n "))
        assertNull(firstParagraph(null))
    }

    @Test fun anOvernightEventKeepsToTheTime() =
        assertEquals("Fri, Nov 6 · 10 PM – 7 AM", dateLine("2026-11-07T03:00:00Z", "2026-11-07T12:00:00Z"))

    @Test fun halfHoursKeepTheirMinutes() =
        assertEquals("Fri, Nov 6 · 7:30 PM – 10 PM", dateLine("2026-11-07T00:30:00Z", "2026-11-07T03:00:00Z"))

    @Test fun aMissingEndShowsTheStartAlone() =
        assertEquals("Fri, Nov 6 · 10 PM", dateLine("2026-11-07T03:00:00Z", null))

    @Test fun aDayOrLongerSpellsOutBothEnds() =
        assertEquals("Fri, Nov 6, 10 PM – Sun, Nov 8, 2 AM", dateLine("2026-11-07T03:00:00Z", "2026-11-08T07:00:00Z"))

    // endregion

    // region Hero text theme + backdrop

    private fun hero(textTheme: HeroTextTheme, brightness: Double?) = HeroBlockConfig(
        background = HeroBackground(HeroBackgroundKind.Image, image = HomeBlockImage(url = "/x", brightness = brightness)),
        textTheme = textTheme,
    )

    @Test fun autoResolvesDarkTextOnABrightImage() = assertTrue(hero(HeroTextTheme.Auto, 0.8).resolvedTextIsDark)

    @Test fun autoResolvesLightTextOnADarkImage() = assertFalse(hero(HeroTextTheme.Auto, 0.3).resolvedTextIsDark)

    @Test fun autoFallsBackToLightWhenBrightnessIsUnknown() = assertFalse(hero(HeroTextTheme.Auto, null).resolvedTextIsDark)

    @Test fun explicitThemesWin() {
        assertTrue(hero(HeroTextTheme.Dark, 0.1).resolvedTextIsDark)
        assertFalse(hero(HeroTextTheme.Light, 0.9).resolvedTextIsDark)
    }

    private fun backdrop(kind: HeroBackgroundKind, value: HeroTextBackdrop?) =
        HeroBlockConfig(background = HeroBackground(kind), textBackdrop = value).resolvedTextBackdrop

    @Test fun mediaDefaultsToWashWhenUnset() = assertEquals(HeroTextBackdrop.Wash, backdrop(HeroBackgroundKind.Image, null))

    @Test fun theGradientNeverPaintsATextBackdrop() =
        assertEquals(HeroTextBackdrop.None, backdrop(HeroBackgroundKind.Gradient, HeroTextBackdrop.Panel))

    @Test fun explicitBackdropChoicesWin() {
        assertEquals(HeroTextBackdrop.None, backdrop(HeroBackgroundKind.Video, HeroTextBackdrop.None))
        assertEquals(HeroTextBackdrop.Panel, backdrop(HeroBackgroundKind.Image, HeroTextBackdrop.Panel))
    }

    @Test fun anUnknownBackdropDegradesToTheDefault() =
        assertEquals(HeroTextBackdrop.Wash, backdrop(HeroBackgroundKind.Image, HeroTextBackdrop.Unknown))

    // endregion

    // region Money, carousels, countdown, hours

    @Test fun formatsPricesAsTheWebDoes() = assertEquals("$25.00", HomeMoney.format(2500, "USD", Locale.US))

    @Test fun formatsFractionalAmounts() = assertEquals("$25.50", HomeMoney.format(2550, "USD", Locale.US))

    @Test fun usesTheNarrowSymbolForAForeignDollar() = assertEquals("$220.00", HomeMoney.format(22_000, "CAD", Locale.US))

    @Test fun anEffectivePriceBelowTheListPriceStrikesItThrough() {
        val format = { cents: Int -> HomeMoney.format(cents, "USD", Locale.US) }
        assertEquals(EffectivePrice("$80.00", "$100.00"), effectivePrice(10_000, 8_000, format))
        assertEquals(EffectivePrice("$100.00", null), effectivePrice(10_000, 10_000, format))
        assertEquals(EffectivePrice("$100.00", null), effectivePrice(10_000, null, format))
    }

    @Test fun anEmptyCarouselShowsEveryRecord() {
        val records = listOf("a", "b", "c")
        assertEquals(listOf("a" to null, "b" to null, "c" to null), resolveCarousel(emptyList(), records) { it })
    }

    @Test fun aCuratedCarouselKeepsItsOrderAndSkipsMissingRecords() {
        val records = listOf("a", "b", "c")
        val items = listOf(CarouselItem("c", "Lead"), CarouselItem("zzz"), CarouselItem("a", ""))
        assertEquals(listOf("c" to "Lead", "a" to null), resolveCarousel(items, records) { it })
    }

    @Test fun theCountdownSplitsTheRemainingTimeAndHidesOncePassed() {
        val now = Instant.parse("2026-10-19T12:00:00Z")
        assertEquals(CountdownParts(1, 2, 3, 4), countdownParts(now.plusSeconds(86_400 + 2 * 3_600 + 3 * 60 + 4), now))
        assertNull(countdownParts(now, now))
        assertNull(countdownParts(now.minusSeconds(5), now))
    }

    @Test fun weeklyHoursCollapseIdenticalDaysAndNameClosedGaps() {
        fun day(day: WeekDay, open: String, close: String) = WeeklyHoursDay(day, listOf(WeeklyHoursRange(open, close)))
        val lines = formatWeeklyHours(
            listOf(
                day(WeekDay.Monday, "06:00", "21:00"),
                day(WeekDay.Tuesday, "06:00", "21:00"),
                day(WeekDay.Wednesday, "06:00", "21:00"),
                day(WeekDay.Friday, "06:30", "12:00"),
            ),
            Locale.US,
            "Closed",
        )
        assertEquals(
            listOf(
                WeeklyHoursLine("Mon–Wed", "6 AM–9 PM"),
                WeeklyHoursLine("Thu", "Closed"),
                WeeklyHoursLine("Fri", "6:30 AM–12 PM"),
            ),
            lines,
        )
        assertTrue(formatWeeklyHours(null, Locale.US, "Closed").isEmpty())
    }

    @Test fun assetPathsResolveAgainstTheHost() {
        assertEquals("https://go.sessions.website/assets/a.jpg", HomeAssets.resolve("/assets/a.jpg", "https://go.sessions.website"))
        assertEquals("https://cdn.example.com/a.jpg", HomeAssets.resolve("https://cdn.example.com/a.jpg", "https://go.sessions.website"))
        assertNull(HomeAssets.resolve("", "https://go.sessions.website"))
    }

    // endregion

    // region Page assembly

    private fun page(blocks: List<HomePageBlock>, collecting: Boolean = false) = HomePage(
        businessName = "Studio",
        primaryLocationName = null,
        currencyCode = "USD",
        blocks = blocks,
        staff = emptyList(),
        activities = emptyList(),
        reviews = emptyList(),
        reviewCount = 0,
        reviewAverage = null,
        socialLinks = emptyList(),
        emailMarketingCollecting = collecting,
        emailMarketingDescriptor = null,
    )

    @Test fun aPageWithNoVisibleBlocksFallsBackToHeroScheduleReviews() {
        val hidden = HomePageBlock(id = "x", kind = HomeBlockKind.Faq, visible = false)
        assertEquals(
            listOf(HomeBlockKind.Hero, HomeBlockKind.Schedule, HomeBlockKind.Reviews),
            page(listOf(hidden)).renderedBlocks.map { it.kind },
        )
    }

    @Test fun blocksWithoutContentAndUnknownKindsAreLeftOut() {
        val blocks = listOf(
            HomePageBlock(id = "hero", kind = HomeBlockKind.Hero),
            HomePageBlock(id = "faq", kind = HomeBlockKind.Faq, faq = FaqBlockConfig(items = emptyList())),
            HomePageBlock(id = "future", kind = HomeBlockKind.Unknown),
            HomePageBlock(id = "lead", kind = HomeBlockKind.LeadCapture, leadCapture = LeadCaptureBlockConfig()),
            HomePageBlock(id = "stats", kind = HomeBlockKind.Stats, stats = StatsBlockConfig(items = listOf(StatsItem("12", "Years")))),
            HomePageBlock(id = "reviews", kind = HomeBlockKind.Reviews),
        )
        val entries = homeBlockEntries(page(blocks), emptySet())
        assertEquals(listOf("block-hero", "hero-accessory", "block-stats"), entries.map { it.key })
        // The lead form appears once the business collects consent.
        val collecting = homeBlockEntries(page(blocks, collecting = true), emptySet())
        assertEquals(listOf("block-hero", "hero-accessory", "block-lead", "block-stats"), collecting.map { it.key })
    }

    @Test fun theHeroAccessoryLeadsAPageWithoutAHero() {
        val blocks = listOf(HomePageBlock(id = "schedule", kind = HomeBlockKind.Schedule))
        assertEquals(listOf("hero-accessory", "block-schedule"), homeBlockEntries(page(blocks), emptySet()).map { it.key })
    }

    @Test fun noHeroAccessoryLeavesNoSlot() {
        val blocks = listOf(
            HomePageBlock(id = "hero", kind = HomeBlockKind.Hero),
            HomePageBlock(id = "schedule", kind = HomeBlockKind.Schedule),
        )
        assertEquals(
            listOf("block-hero", "block-schedule"),
            homeBlockEntries(page(blocks), emptySet(), hasHeroAccessory = false).map { it.key },
        )
    }

    @Test fun aPageWithoutALeadingHeroOpensOnABrandCover() {
        val blocks = listOf(
            HomePageBlock(id = "schedule", kind = HomeBlockKind.Schedule),
            HomePageBlock(id = "hero", kind = HomeBlockKind.Hero),
        )
        // The account card follows the synthesized cover, not the later hero.
        assertEquals(
            listOf("brand-cover", "hero-accessory", "block-schedule", "block-hero"),
            homeBlockEntries(page(blocks), emptySet(), synthesizeCover = true).map { it.key },
        )
        assertEquals(
            listOf("brand-cover", "block-schedule", "block-hero"),
            homeBlockEntries(page(blocks), emptySet(), hasHeroAccessory = false, synthesizeCover = true).map { it.key },
        )
    }

    @Test fun aLeadingHeroIsTheCover() {
        val blocks = listOf(
            HomePageBlock(id = "hero", kind = HomeBlockKind.Hero),
            HomePageBlock(id = "schedule", kind = HomeBlockKind.Schedule),
        )
        assertEquals(
            listOf("block-hero", "hero-accessory", "block-schedule"),
            homeBlockEntries(page(blocks), emptySet(), synthesizeCover = true).map { it.key },
        )
    }

    @Test fun aBlockCtaFindsItsTargetsRow() {
        val blocks = listOf(
            HomePageBlock(id = "hero", kind = HomeBlockKind.Hero),
            HomePageBlock(id = "schedule", kind = HomeBlockKind.Schedule),
        )
        val entries = homeBlockEntries(page(blocks), emptySet())
        assertEquals(2, homeBlockIndex(entries, "schedule"))
        assertNull(homeBlockIndex(entries, "gone"))
        assertNull(homeBlockIndex(entries, null))
    }

    @Test fun socialLinksComeFromSessionsSocialMetadata() {
        // Stored values are handles and paths; the URL is the web's socialLinkHref,
        // in catalog order (tiktok before website) whatever the metadata order.
        val links = homeSocialLinks(
            listOf(
                MetadataEntryDto("sessions.social.website", listOf("studio.example")),
                MetadataEntryDto("sessions.social.tiktok", listOf("studio")),
                MetadataEntryDto("sessions.social.instagram", listOf("https://instagram.com/studio")),
                MetadataEntryDto("sessions.social.strava.club", listOf("clubs/42")),
                MetadataEntryDto("sessions.social.unknown", listOf("x")),
                MetadataEntryDto("other", listOf("x")),
            ),
        )
        assertEquals(
            listOf(
                "https://instagram.com/studio",
                "https://tiktok.com/@studio",
                "https://studio.example",
                "https://www.strava.com/clubs/42",
            ),
            links.map { it.url },
        )
        assertEquals("Strava Club", links.last().label)
    }

    // The blocks that replaced the About page.

    @Test fun decodesTheAboutBlockKinds() {
        val blocks = json.decodeFromString(
            ListSerializer(HomePageBlock.serializer()),
            """
            [
              { "id": "highlights", "kind": "highlights", "visible": true },
              { "id": "amenities", "kind": "amenities", "visible": true },
              { "id": "locations", "kind": "locations", "visible": false }
            ]
            """,
        )
        assertEquals(listOf(HomeBlockKind.Highlights, HomeBlockKind.Amenities, HomeBlockKind.Locations), blocks.map { it.kind })
        assertFalse(blocks.last().visible)
    }

    /** Compact when asked; tiles when absent (an older selection) and for a value a newer server sends. */
    @Test fun decodesTheDetailsLayout() {
        val compact = decode("""{ "id": "highlights", "kind": "highlights", "visible": true, "highlights": { "layout": "compact" }, "amenities": null }""")
        assertEquals(HomeBlockDetailsLayout.Compact, compact.highlights?.layout)
        assertEquals(HomeBlockDetailsLayout.Compact, compact.highlights.resolvedLayout)
        assertNull(compact.amenities)

        val tiles = decode("""{ "id": "amenities", "kind": "amenities", "visible": true, "amenities": { "layout": "tiles" } }""")
        assertEquals(HomeBlockDetailsLayout.Tiles, tiles.amenities.resolvedLayout)

        val future = decode("""{ "id": "amenities", "kind": "amenities", "visible": true, "amenities": { "layout": "carousel" } }""")
        assertEquals(HomeBlockDetailsLayout.Unknown, future.amenities?.layout)
        assertEquals(HomeBlockDetailsLayout.Tiles, future.amenities.resolvedLayout)

        val unset = decode("""{ "id": "highlights", "kind": "highlights", "visible": true }""")
        assertEquals(HomeBlockDetailsLayout.Tiles, unset.highlights.resolvedLayout)
    }

    @Test fun theBusinessFieldsMapToKnownTagsAndPolicyLinks() {
        val dto = json.decodeFromString(
            HomeBusinessDto.serializer(),
            """
            {
              "name": "Studio",
              "highlights": ["locally-owned", "from-the-future", "audience.beginners"],
              "amenities": ["shower", "wifi"],
              "calendar": { "url": "https://example.com/cal.ics", "googleUrl": "https://calendar.google.com/x" },
              "url": { "go": "https://go.sessions.website/@studio" },
              "policies": { "blocks": [
                { "id": "p1", "builtInKind": "privacy", "slug": "privacy", "mode": "default", "visible": true },
                { "id": "p2", "builtInKind": "terms", "slug": "terms", "mode": "default", "visible": false }
              ] }
            }
            """,
        )
        val page = dto.toDomain()
        // An unknown value from a newer server has no label, so no tile.
        assertEquals(listOf("locally-owned", "audience.beginners"), page.highlights.map { it.value })
        assertEquals(listOf("shower", "wifi"), page.amenities.map { it.value })
        assertEquals(listOf("privacy"), page.policies.map { it.slug })
        assertEquals("https://go.sessions.website/@studio", page.publicPageUrl)
    }

    @Test fun theAboutBlocksHideWithoutContent() {
        val blocks = listOf(
            HomePageBlock(id = "hero", kind = HomeBlockKind.Hero),
            HomePageBlock(id = "highlights", kind = HomeBlockKind.Highlights),
            HomePageBlock(id = "amenities", kind = HomeBlockKind.Amenities),
            HomePageBlock(id = "locations", kind = HomeBlockKind.Locations),
        )
        val empty = homeBlockEntries(page(blocks), emptySet(), hasHeroAccessory = false)
        assertEquals(listOf("block-hero"), empty.map { it.key })

        val filled = page(blocks).copy(
            highlights = listOf(AboutTag("locally-owned", "📍", 0)),
            locations = listOf(PublicLocation(id = "l1", name = "Downtown", slug = "downtown")),
        )
        assertEquals(
            listOf("block-hero", "block-highlights", "block-locations"),
            homeBlockEntries(filled, emptySet(), hasHeroAccessory = false).map { it.key },
        )
    }

    @Test fun theTilesAreTwoColumnsOnAPhoneAndMoreWhenWide() {
        assertEquals(2, featureTileColumns(360.dp))
        assertEquals(2, featureTileColumns(411.dp))
        assertEquals(3, featureTileColumns(600.dp))
        assertEquals(4, featureTileColumns(900.dp))
    }

    @Test fun theLocationsBlockListsOnlyTheSelectedLocationOnItsPage() {
        val a = PublicLocation(id = "a", name = "Downtown", slug = "downtown", isPrimary = true)
        val b = PublicLocation(id = "b", name = "Uptown", slug = "uptown")
        val base = page(emptyList()).copy(locations = listOf(a, b), locationPages = true)
        assertEquals(listOf("a", "b"), base.coveredLocations.map { it.id })
        assertEquals(listOf("b"), base.atLocation("b").coveredLocations.map { it.id })
        // Per-location pages off: every location, whatever was picked.
        assertEquals(listOf("a", "b"), base.copy(locationPages = false).atLocation("b").coveredLocations.map { it.id })
    }

    @Test fun aBlankSocialValueLinksNowhere() {
        // A field the owner cleared is stored empty (or as whitespace): no link.
        val links = homeSocialLinks(
            listOf(
                MetadataEntryDto("sessions.social.instagram", listOf("")),
                MetadataEntryDto("sessions.social.tiktok", listOf("   ")),
                MetadataEntryDto("sessions.social.website", listOf("studio.example", "")),
            ),
        )
        assertEquals(listOf("https://studio.example"), links.map { it.url })
    }

    // endregion

    // region Markdown

    @Test fun markdownSplitsParagraphsListsAndHeadings() {
        val blocks = parseMarkdown("# Hours\n\nWe open **early**.\nSee [the map](https://example.com).\n\n- Mats\n- Towels\n\n1. Book\n2. Come")
        assertEquals(MdBlock.Heading(listOf(MdSpan("Hours"))), blocks[0])
        assertEquals(
            MdBlock.Paragraph(
                listOf(MdSpan("We open "), MdSpan("early", bold = true), MdSpan(". See "), MdSpan("the map", url = "https://example.com"), MdSpan(".")),
            ),
            blocks[1],
        )
        assertEquals(MdBlock.Bullets(listOf(listOf(MdSpan("Mats")), listOf(MdSpan("Towels"))), ordered = false), blocks[2])
        assertEquals(MdBlock.Bullets(listOf(listOf(MdSpan("Book")), listOf(MdSpan("Come"))), ordered = true), blocks[3])
    }

    @Test fun markdownEmphasisLeavesUnmatchedMarkersAndSnakeCaseAlone() {
        assertEquals(listOf(MdSpan("a "), MdSpan("b", italic = true), MdSpan(" c")), parseInline("a *b* c"))
        assertEquals(listOf(MdSpan("2 * 3 = 6")), parseInline("2 * 3 = 6"))
        assertEquals(listOf(MdSpan("snake_case_name")), parseInline("snake_case_name"))
        assertEquals(listOf(MdSpan("x", bold = true)), parseInline("__x__"))
    }

    // endregion

    // region The profile header's Example / Sample / Private / Test mode tag

    @Test fun aDemoWinsOverTestMode() {
        assertEquals(HomeStatusTag.Demo, HomeStatusTag.of(isDemo = true, isTestMode = true))
        assertEquals(HomeStatusTag.Demo, HomeStatusTag.of(isDemo = true, isTestMode = false))
        assertEquals(HomeStatusTag.TestMode, HomeStatusTag.of(isDemo = false, isTestMode = true))
        assertNull(HomeStatusTag.of(isDemo = false, isTestMode = false))
        // A sample (its team reads it as one) wins over the test mode it usually also is; an example wins over both.
        assertEquals(HomeStatusTag.Sample, HomeStatusTag.of(isDemo = false, isSample = true, isTestMode = true))
        assertEquals(HomeStatusTag.Demo, HomeStatusTag.of(isDemo = true, isSample = true, isTestMode = true))
        assertEquals(true, HomeStatusTag.isSample("sample"))
        assertEquals(false, HomeStatusTag.isSample("standard"))
    }

    @Test fun privateWinsOverTestModeButNotOverAnExampleOrASample() {
        assertEquals(HomeStatusTag.Private, HomeStatusTag.of(isDemo = false, isPrivate = true, isTestMode = false))
        // Its sheet says when its payments are in test mode too.
        assertEquals(HomeStatusTag.Private, HomeStatusTag.of(isDemo = false, isPrivate = true, isTestMode = true))
        assertEquals(HomeStatusTag.Sample, HomeStatusTag.of(isDemo = false, isSample = true, isPrivate = true, isTestMode = true))
        assertEquals(HomeStatusTag.Demo, HomeStatusTag.of(isDemo = true, isSample = true, isPrivate = true, isTestMode = true))
        assertTrue(HomeStatusTag.isPrivate("private"))
        assertFalse(HomeStatusTag.isPrivate("public"))
        assertFalse(HomeStatusTag.isPrivate(null))
    }

    @Test fun testModeIsForTheTeamOnly() {
        assertTrue(HomeStatusTag.viewerIsOnTeam(listOf("b1", "b2"), "b2"))
        // A customer, signed in or out, never sees it.
        assertFalse(HomeStatusTag.viewerIsOnTeam(listOf("b1"), "b2"))
        assertFalse(HomeStatusTag.viewerIsOnTeam(null, "b2"))
        assertFalse(HomeStatusTag.viewerIsOnTeam(listOf("b1"), null))
    }

    @Test fun thePageReadsTheTagOffTheBusiness() {
        assertEquals(HomeStatusTag.Demo, HomeBusinessDto(kind = "showcase", stripe = HomeStripeDto("test")).toDomain().statusTag)
        assertEquals(HomeStatusTag.TestMode, HomeBusinessDto(kind = "standard", stripe = HomeStripeDto("test")).toDomain().statusTag)
        assertNull(HomeBusinessDto(kind = "standard", stripe = HomeStripeDto("live")).toDomain().statusTag)
        val private = HomeBusinessDto(
            kind = "standard",
            stripe = HomeStripeDto("test"),
            channels = HomeChannelsDto(HomePublicChannelDto(privacy = "private")),
        ).toDomain()
        assertEquals(HomeStatusTag.Private, private.statusTag)
        assertTrue(private.isTestMode)
        assertNull(
            HomeBusinessDto(kind = "standard", stripe = HomeStripeDto("live"), channels = HomeChannelsDto(HomePublicChannelDto(privacy = "public")))
                .toDomain().statusTag,
        )
        // A kept answer from before the fields: no tag.
        assertNull(HomeBusinessDto().toDomain().statusTag)
    }

    @Test fun theTestModeSheetSaysWhatTheServerDecided() {
        // The server picks the line (`BusinessStripe.testRecordClearing`): deleted with a sandbox,
        // cleared after a week at a business that set up payments, otherwise kept.
        assertEquals(TestModeClearing.Deleted, HomeBusinessDto(kind = "agentSandbox", stripe = HomeStripeDto("test", "deleted")).toDomain().testModeClearing)
        assertEquals(TestModeClearing.Cleared, HomeBusinessDto(kind = "standard", stripe = HomeStripeDto("test", "cleared")).toDomain().testModeClearing)
        assertEquals(TestModeClearing.Kept, HomeBusinessDto(kind = "standard", stripe = HomeStripeDto("test", "kept")).toDomain().testModeClearing)
        // An answer without the field never promises a clearing.
        assertEquals(TestModeClearing.Kept, HomeBusinessDto(kind = "standard", stripe = HomeStripeDto("test")).toDomain().testModeClearing)
        assertEquals(TestModeClearing.Kept, TestModeClearing.of(null))
    }

    // endregion
}
