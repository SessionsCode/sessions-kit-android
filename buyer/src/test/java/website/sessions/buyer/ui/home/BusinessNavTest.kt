package website.sessions.buyer.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
}
