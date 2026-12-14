package website.sessions.buyer.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import website.sessions.buyer.data.OrganizationLink
import website.sessions.buyer.data.OrganizationPlaceBusiness
import website.sessions.buyer.data.OrganizationPlaceNear
import org.junit.Test
import website.sessions.buyer.ui.home.BusinessNavPage.Account
import website.sessions.buyer.ui.home.BusinessNavPage.Discover
import website.sessions.buyer.ui.home.BusinessNavPage.Home
import website.sessions.buyer.ui.home.BusinessNavPage.Schedule
import website.sessions.buyer.ui.home.BusinessNavPage.Session
import website.sessions.buyer.ui.home.BusinessNavPage.Shop

class BusinessNavTest {
    @Test fun listsTheTopLevelPagesWithTheCurrentOneMarked() {
        val rows = businessNavRows(BusinessNavPage.TopLevel, Schedule)
        assertEquals(listOf(Home, Schedule, Account), rows.map { it.page })
        assertEquals(listOf(false, true, false), rows.map { it.isCurrent })
        assertEquals(listOf(0, 0, 0), rows.map { it.depth })
        assertEquals(listOf(false, false, false), rows.map { it.onTrail })
    }

    @Test fun theShopSitsUnderHomeAsTheMenusBreadcrumb() {
        val rows = businessNavRows(BusinessNavPage.TopLevel, Shop)
        assertEquals(listOf(Home, Shop, Schedule, Account), rows.map { it.page })
        assertEquals(listOf(0, 1, 0, 0), rows.map { it.depth })
        assertEquals(listOf(false, true, false, false), rows.map { it.isCurrent })
        // Home holds the page you're on.
        assertEquals(listOf(true, false, false, false), rows.map { it.onTrail })
    }

    @Test fun aSessionSitsUnderSchedule() {
        val rows = businessNavRows(BusinessNavPage.TopLevel, Session)
        assertEquals(listOf(Home, Schedule, Session, Account), rows.map { it.page })
        assertEquals(listOf(0, 0, 1, 0), rows.map { it.depth })
        assertEquals(listOf(false, false, true, false), rows.map { it.isCurrent })
        assertEquals(listOf(false, true, false, false), rows.map { it.onTrail })
    }

    @Test fun onlyTheShopAndASessionHaveAParent() {
        assertEquals(Home, Shop.parent)
        assertEquals(Schedule, Session.parent)
        assertEquals(listOf(null, null, null), BusinessNavPage.TopLevel.map { it.parent })
    }

    @Test fun sessionsGoTabsListTheirOwnPagesUnderTheSessionsMark() {
        val opened = mutableListOf<BusinessNavPage>()
        val nav = BusinessNav.sessions(listOf(Discover, Schedule, Account)) { opened += it }
        assertEquals("Sessions", nav.name)
        assertEquals(BrandTitleMark.Sessions, nav.mark)
        assertTrue(nav.markOnlyUnderLargeTitle)
        val rows = businessNavRows(nav.pages, Discover)
        assertEquals(listOf(Discover, Schedule, Account), rows.map { it.page })
        assertEquals(listOf(true, false, false), rows.map { it.isCurrent })
        assertEquals(listOf(0, 0, 0), rows.map { it.depth })
        nav.open(Account)
        assertEquals(listOf(Account), opened)
    }

    @Test fun aBusinessesNavNamesTheBusinessThroughout() {
        val nav = BusinessNav(name = "Still Water Yoga", iconUrl = null) {}
        assertEquals(BrandTitleMark.Icon, nav.mark)
        assertFalse(nav.markOnlyUnderLargeTitle)
        assertEquals(null, Discover.parent)
    }

    @Test fun aTabPageShowsTheMarkAloneUntilItsHeadingCollapses() {
        val tabs = BusinessNav.sessions(listOf(Discover, Schedule, Account)) {}
        assertFalse(showsNavName(tabs, namesPageInBar = false, headingGone = false))
        assertTrue(showsNavName(tabs, namesPageInBar = false, headingGone = true))
        // A bar that names the page from the start (Schedule's search) names it at once.
        assertTrue(showsNavName(tabs, namesPageInBar = true, headingGone = false))
    }

    @Test fun aTabPageNamesItselfBesideTheMarkNeverSessions() {
        val tabs = BusinessNav.sessions(listOf(Discover, Schedule, Account)) {}
        assertEquals("My sessions" to null, navTitleWords(tabs, page = "Schedule", subtitle = "My sessions"))
        // Before its heading has gone, the page's nav name stands in.
        assertEquals("Schedule" to null, navTitleWords(tabs, page = "Schedule", subtitle = null))
        val business = BusinessNav(name = "Still Water Yoga", iconUrl = null) {}
        assertEquals("Still Water Yoga" to "Schedule", navTitleWords(business, page = "Schedule", subtitle = "Schedule"))
    }

    @Test fun aBusinessesBarAlwaysNamesTheBusiness() {
        val business = BusinessNav(name = "Still Water Yoga", iconUrl = null) {}
        assertTrue(showsNavName(business, namesPageInBar = false, headingGone = false))
        assertTrue(showsNavName(business, namesPageInBar = false, headingGone = true))
        assertTrue(showsNavName(null, namesPageInBar = false, headingGone = false))
    }

    private fun business(
        id: String,
        name: String,
        city: String,
        region: String,
        count: Int = 1,
        icon: String? = null,
        regionName: String? = null,
        country: String = "CA",
    ) =
        OrganizationPlaceBusiness(
            id = id,
            name = name,
            handle = name.lowercase().replace(' ', '-'),
            iconUrl = icon,
            locations = listOf(OrganizationPlaceBusiness.Location(city, region, regionName, country)),
            locationCount = count,
        )

    private val locationCount: (Int) -> String = { "$it locations" }

    @Test fun aBusinessWithNoOrganizationHasNoSwitcher() {
        assertNull(businessNavPlaceRows(null, "a", locationCount, "Near you"))
        val alone = OrganizationLink("TREMBLE", "tremble", listOf(business("a", "TREMBLE Ottawa", "Ottawa", "ON")))
        assertNull(businessNavPlaceRows(alone, "a", locationCount, "Near you"))
    }

    @Test fun listsTheOrganizationsBusinessesWithThisOneChecked() {
        val organization = OrganizationLink(
            "TREMBLE",
            "tremble",
            listOf(
                business("b", "TREMBLE Toronto", "Toronto", "ON", count = 3),
                business("a", "TREMBLE Ottawa", "Ottawa", "ON"),
            ),
            near = OrganizationPlaceNear("CA", "ON"),
        )
        val rows = businessNavPlaceRows(organization, "a", locationCount, "Near you")!!
        assertEquals(listOf("TREMBLE Ottawa", "TREMBLE Toronto"), rows.map { it.name })
        assertEquals(listOf("tremble-ottawa", "tremble-toronto"), rows.map { it.handle })
        assertEquals(listOf(true, false), rows.map { it.isCurrent })
        assertEquals(listOf("Ottawa", "3 locations"), rows.map { it.detail })
        assertEquals(listOf("Near you", "Near you"), rows.map { it.badge })
        // One region: no headings; no avatars: pins.
        assertEquals(listOf(null, null), rows.map { it.heading })
        assertEquals(listOf(null, null), rows.map { it.iconUrl })
    }

    @Test fun keepsEveryBusinessesAvatarEvenWhenShared() {
        fun rows(first: String?, second: String?) = businessNavPlaceRows(
            OrganizationLink(
                "TREMBLE",
                "tremble",
                listOf(
                    business("a", "TREMBLE Ottawa", "Ottawa", "ON", icon = first),
                    business("b", "TREMBLE Toronto", "Toronto", "ON", icon = second),
                ),
            ),
            "a",
            locationCount,
            "Near you",
        )!!.map { it.iconUrl }
        // Each business keeps its avatar, a shared one too; a pin only without one.
        assertEquals(listOf("https://x/mark.png", "https://x/mark.png"), rows("https://x/mark.png", "https://x/mark.png"))
        assertEquals(listOf("https://x/ottawa.png", null), rows("https://x/ottawa.png", null))
        assertEquals(listOf("https://x/ottawa.png", "https://x/toronto.png"), rows("https://x/ottawa.png", "https://x/toronto.png"))
    }

    @Test fun moreThanSixBusinessesOpenInTheSheet() {
        assertEquals(6, BUSINESS_NAV_PLACES_MENU_MAX)
        assertFalse(businessNavPlacesOpenSheet(6))
        assertTrue(businessNavPlacesOpenSheet(7))
        val seven = (1..7).map { BusinessNavPlace("$it", "TREMBLE $it", "t$it", null, null, null, false) }
        assertTrue(BusinessNavPlaces(seven, null, { _, _, _ -> }, {}).opensAsSheet)
        assertFalse(BusinessNavPlaces(seven.take(6), null, { _, _, _ -> }, {}).opensAsSheet)
    }

    @Test fun filtersTheSheetByNameCityOrRegion() {
        val places = listOf(
            BusinessNavPlace("a", "TREMBLE Ottawa", "a", "Ottawa", null, null, true, heading = "Ontario, Canada"),
            BusinessNavPlace("b", "TREMBLE Miami", "b", "3 locations", null, null, false, heading = "Florida, United States"),
            BusinessNavPlace("c", "TREMBLE Montréal", "c", "Montréal", null, null, false, heading = "Québec, Canada"),
        )
        assertEquals(listOf("a", "b", "c"), filterBusinessNavPlaces(places, "  ").map { it.id })
        assertEquals(listOf("b"), filterBusinessNavPlaces(places, "miami").map { it.id })
        assertEquals(listOf("a", "c"), filterBusinessNavPlaces(places, "canada").map { it.id })
        // Accents don't matter.
        assertEquals(listOf("c"), filterBusinessNavPlaces(places, "montreal").map { it.id })
    }

    @Test fun groupsBusinessesByRegionWhenTheySpanMoreThanOne() {
        val organization = OrganizationLink(
            "TREMBLE",
            "tremble",
            listOf(
                business("m", "TREMBLE Miami", "Miami", "FL", regionName = "Florida", country = "US"),
                business("a", "TREMBLE Ottawa", "Ottawa", "ON", regionName = "Ontario"),
            ),
        )
        val saved = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.US)
        try {
            val rows = businessNavPlaceRows(organization, "a", locationCount, "Near you")!!
            // Each region named with its country, so a brand across borders reads plainly.
            assertEquals(listOf("Florida, United States", "Ontario, Canada"), rows.map { it.heading })
        } finally {
            java.util.Locale.setDefault(saved)
        }
    }

    @Test fun aSiblingOpensOnThePageYoureOn() {
        assertEquals(Home, Home.siblingPage)
        assertEquals(Schedule, Schedule.siblingPage)
        assertEquals(Account, Account.siblingPage)
        assertEquals(Shop, Shop.siblingPage)
        // A session is this business's own: the other one opens on its Schedule.
        assertEquals(Schedule, Session.siblingPage)
        assertEquals(listOf("", "/schedule", "/account", "/products", "/schedule"), listOf(Home, Schedule, Account, Shop, Session).map { it.webPath })
    }

    @Test fun opensSiblingsOnTheGoHostTheBusinessIsOn() {
        assertEquals("https://go.sessions.website/@tremble-ottawa", sessionsGoUrl(null, "/@tremble-ottawa"))
        assertEquals(
            "https://go.preview.sessions.website/brands/tremble",
            sessionsGoUrl("https://go.preview.sessions.website/@tremble-miami?x=1", "/brands/tremble"),
        )
    }
}
