package website.sessions.buyer.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.buyer.ui.home.BusinessNavPage.Account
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
}
