package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import java.time.Instant

/** Per-location public pages: the cases of the web's `publicLocation.test.ts`, plus the page model. */
class PublicLocationsTest {
    private val downtown = PublicLocation(id = "l1", name = "Harbour Yoga Downtown", slug = "downtown", city = "Miami", isPrimary = true)
    private val westside = PublicLocation(id = "l2", name = "Harbour Yoga Westside", slug = "westside", city = "Miami")
    private val locations = listOf(downtown, westside)

    private fun block(id: String, vararg scope: String, kind: HomeBlockKind = HomeBlockKind.Faq) =
        HomePageBlock(id = id, kind = kind, locations = scope.map { HomeBlockLocationRef(it) })

    private fun session(id: String, location: String?) = ScheduleSession(
        id = Id(id),
        title = "Spin",
        activityName = "Spin",
        description = null,
        startAt = Instant.parse("2026-11-20T17:00:00Z"),
        endAt = null,
        locationName = null,
        locationAddress = null,
        instructors = emptyList(),
        costSubunits = 0,
        locationId = location?.let { Id(it) },
    )

    private fun page(blocks: List<HomePageBlock>, locationPages: Boolean = true, all: List<PublicLocation> = locations) = HomePage(
        businessName = "Harbour Yoga",
        primaryLocationName = "Harbour Yoga Downtown",
        currencyCode = "USD",
        blocks = blocks,
        staff = emptyList(),
        activities = emptyList(),
        reviews = emptyList(),
        reviewCount = 0,
        reviewAverage = null,
        socialLinks = emptyList(),
        emailMarketingCollecting = false,
        emailMarketingDescriptor = null,
        locationPages = locationPages,
        locations = all,
    )

    @Test fun anUnscopedBlockShowsEverywhere() {
        val open = block("faq")
        assertTrue(blockShowsAtLocation(open, null, active = true))
        assertTrue(blockShowsAtLocation(open, "l1", active = true))
    }

    @Test fun aScopedBlockShowsOnlyAtItsLocations() {
        val scoped = block("faq", "l1")
        assertTrue(blockShowsAtLocation(scoped, "l1", active = true))
        assertFalse(blockShowsAtLocation(scoped, "l2", active = true))
        // "All locations" hides it.
        assertFalse(blockShowsAtLocation(scoped, null, active = true))
    }

    @Test fun scopesAreIgnoredWithoutLocationPages() {
        val scoped = block("faq", "l1")
        assertTrue(blockShowsAtLocation(scoped, null, active = false))
        assertTrue(blockShowsAtLocation(scoped, "l2", active = false))
    }

    @Test fun theScheduleKeepsTheLocationsSessionsAndThoseWithNone() {
        val sessions = listOf(session("a", "l1"), session("b", "l2"), session("c", null))
        assertEquals(listOf("a", "c"), filterSessionsByLocation(sessions, "l1").map { it.id.raw })
        assertEquals(listOf("a", "b", "c"), filterSessionsByLocation(sessions, null).map { it.id.raw })
    }

    @Test fun thePageFiltersScopedBlocksAtTheSelectedLocation() {
        val blocks = listOf(block("hero", kind = HomeBlockKind.Hero), block("downtown-only", "l1"), block("westside-only", "l2"))
        val base = page(blocks)
        assertEquals(listOf("hero"), base.renderedBlocks.map { it.id })
        assertEquals(listOf("hero", "downtown-only"), base.atLocation("l1").renderedBlocks.map { it.id })
        // Off: today's behaviour, every visible block.
        assertEquals(listOf("hero", "downtown-only", "westside-only"), page(blocks, locationPages = false).atLocation("l1").renderedBlocks.map { it.id })
        // One location: nothing to switch, no scopes.
        assertEquals(3, page(blocks, all = listOf(downtown)).renderedBlocks.size)
        assertFalse(page(blocks, all = listOf(downtown)).hasLocationPages)
    }

    @Test fun anUnpinnedLocationBlockFollowsTheSelectedLocation() {
        val primary = HomeBlockLocation(id = "l1", name = "Harbour Yoga Downtown")
        val following = HomePageBlock(id = "loc", kind = HomeBlockKind.Location, location = LocationBlockConfig(location = primary, pinned = false))
        val pinned = HomePageBlock(id = "pin", kind = HomeBlockKind.Location, location = LocationBlockConfig(location = primary, pinned = true))
        val atWestside = page(listOf(following, pinned)).atLocation("l2").renderedBlocks
        assertEquals("l2", atWestside.first { it.id == "loc" }.location?.location?.id)
        assertEquals("l1", atWestside.first { it.id == "pin" }.location?.location?.id)
        // "All locations" keeps the primary.
        assertEquals("l1", page(listOf(following)).renderedBlocks.single().location?.location?.id)
    }

    @Test fun theHeroLineNamesTheSelectedLocationElseThePrimary() {
        val base = page(emptyList())
        assertEquals("Harbour Yoga Downtown", base.heroLocationName)
        assertEquals("Harbour Yoga Westside", base.atLocation("l2").heroLocationName)
        // A stale pick reads as all locations.
        assertNull(base.atLocation("gone").currentLocation)
    }

    @Test fun theHeroStreetFollowsThePage() {
        val downtownAt = downtown.copy(street = "100 Harbour St, Unit 105", address = "100 Harbour St, Unit 105, Miami, FL")
        val withStreets = listOf(downtownAt, westside.copy(address = "2 NW 2nd Ave, Miami, FL"))
        // At a location: its street's first part.
        assertEquals("100 Harbour St", page(emptyList(), all = withStreets).atLocation("l1").heroStreet)
        // The all-locations page of a business with per-location pages: none.
        assertNull(page(emptyList(), all = withStreets).heroStreet)
        // One page for the whole business (a franchise's lone studio): its
        // primary location's address...
        val single = page(emptyList(), locationPages = false, all = withStreets)
        assertEquals("100 Harbour St, Unit 105, Miami, FL", single.heroStreet)
        assertEquals("100 Harbour St, Unit 105, Miami, FL", page(emptyList(), all = listOf(downtownAt)).heroStreet)
        // ...unless the operator wrote a subheadline.
        val hero = HomePageBlock(id = "hero", kind = HomeBlockKind.Hero, hero = HeroBlockConfig(subheadline = "Ride with us"))
        assertNull(page(listOf(hero), locationPages = false, all = withStreets).heroStreet)
    }

    @Test fun thePillDropsTheBusinessBrandWord() {
        assertEquals("Downtown", shortLocationName("Harbour Yoga Downtown", "Harbour Yoga Metro"))
        assertEquals("Metro East", shortLocationName("Harbour Yoga Metro East", "harbour yoga metro"))
        assertEquals("harbour yoga", shortLocationName("harbour yoga", "Harbour Yoga"))
        assertEquals("Studio North", shortLocationName("Studio North", "Harbour Yoga"))
        assertEquals("Harbour Yoga Downtown", shortLocationName("Harbour Yoga Downtown", null))
        assertEquals("Eastside", shortLocationName("Northwind Eastside", "Northwind Central"))
        assertEquals("Metro East", shortLocationName("Harbour Yoga Metro East", "Harbour Yoga Metro"))
        assertEquals("Northwind", shortLocationName("Northwind", "Northwind Central"))
    }

    @Test fun decodesTheBlockScopeAndPinned() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        val block = json.decodeFromString(
            HomePageBlock.serializer(),
            """{"id":"x","kind":"location","locations":[{"id":"l1"}],"location":{"showMap":true,"pinned":false}}""",
        )
        assertEquals(listOf("l1"), block.locations.map { it.id })
        assertFalse(block.location!!.pinned)
        // An older page with no `pinned` keeps the operator's location.
        assertTrue(json.decodeFromString(LocationBlockConfig.serializer(), """{"showMap":true}""").pinned)
    }

    @Test
    fun theRowLineIsTheStreetThenTheCity() {
        // The street tells two studios apart and gets someone there; the city
        // often repeats the name ("Miami Beach / Miami Beach").
        assertEquals("100 Harbour St", PublicLocation(id = "b", name = "Harbour Yoga Downtown", slug = "downtown", city = "Miami", street = "100 Harbour St, Unit 105").detail)
        assertEquals("Miami", PublicLocation(id = "b", name = "Harbour Yoga Downtown", slug = "downtown", city = "Miami").detail)
    }

    // Hand-computed through OKLab and linear sRGB (Ottosson's matrices), as
    // the web's `oklch(0.64 0.13 h)` renders: index 0 is hue 25 (a muted red),
    // index 1 hue 160 (a green), both in gamut.
    @Test fun markerColorMatchesTheWebsOklch() {
        assertRgb(207, 105, 99, markerColor(0))
        assertRgb(44, 164, 112, markerColor(1))
    }

    @Test fun markerColorsRepeatAfterEight() {
        // Index 5 is the teal, whose red clips.
        assertRgb(0, 162, 177, markerColor(5))
        assertTrue(markerColor(0) != markerColor(1))
        assertEquals(markerColor(0), markerColor(8))
    }

    @Test fun streetLineKeepsTheStreetsFirstPart() {
        assertEquals("100 Harbour St", streetLine("100 Harbour St, Suite 200"))
        assertNull(streetLine("  "))
        assertNull(streetLine(null))
    }

    private fun assertRgb(red: Int, green: Int, blue: Int, color: androidx.compose.ui.graphics.Color) {
        val tolerance = 1
        val actual = listOf(color.red, color.green, color.blue).map { Math.round(it * 255) }
        listOf(red, green, blue).zip(actual).forEach { (want, got) ->
            assertTrue("expected rgb($red, $green, $blue), got $actual", kotlin.math.abs(want - got) <= tolerance)
        }
    }

    /** A row names its location for a business with more than one, unless the view is scoped to one. */
    @Test fun scheduleRowsNameTheirLocationOnlyAcrossSeveral() {
        val two = listOf("downtown" to "Harbour Yoga Downtown", "westside" to "Harbour Yoga Westside")
        val all = scheduleRowMarkers(two, "Harbour Yoga Metro", scoped = false)
        assertEquals("Downtown", all["downtown"]?.name)
        assertEquals("Westside", all["westside"]?.name)
        assertTrue(scheduleRowMarkers(two, "Harbour Yoga Metro", scoped = true).isEmpty())
        assertTrue(scheduleRowMarkers(two.take(1), "Harbour Yoga Metro", scoped = false).isEmpty())
    }

    /**
     * Narrowed to one location, a schedule's rows carry no place: by the
     * switcher with location pages, by the Filters sheet without them.
     */
    @Test fun aScheduleNarrowedToOneLocationIsScoped() {
        val ids = listOf("eastside", "northside")
        // Location pages: the switcher's location, whatever the filter says.
        assertTrue(scheduleScopedToOneLocation(true, "eastside", emptySet(), ids))
        assertFalse(scheduleScopedToOneLocation(true, null, setOf("Eastside"), ids))
        // No pages: the Filters sheet's one location.
        assertTrue(scheduleScopedToOneLocation(false, null, setOf("Eastside"), ids))
        assertFalse(scheduleScopedToOneLocation(false, null, emptySet(), ids))
        assertFalse(scheduleScopedToOneLocation(false, null, setOf("Eastside", "Northside"), ids))
    }

    /** A line under the name is left out only when the name already says it, as whole words. */
    @Test fun repeatsNameMatchesWholeWordsOfTheName() {
        assertTrue(repeatsName("Ottawa", "TREMBLE Ottawa"))
        assertTrue(repeatsName("OTTAWA", "TREMBLE Ottawa"))
        assertTrue(repeatsName("TREMBLE Ottawa", "TREMBLE Ottawa"))
        assertTrue(repeatsName("Montreal", "Studio Montréal"))
        assertTrue(repeatsName("Saint-Laurent", "Yoga Saint Laurent"))
        assertTrue(repeatsName("  ", "TREMBLE Ottawa"))
        assertFalse(repeatsName("Ottawa · 100 Bank St", "TREMBLE Ottawa"))
        assertFalse(repeatsName("Kanata", "TREMBLE Ottawa"))
        assertFalse(repeatsName("Otta", "TREMBLE Ottawa"))
        assertFalse(repeatsName("Ottawa TREMBLE", "TREMBLE Ottawa"))
        assertFalse(repeatsName("Ottawa", null))
    }
}
