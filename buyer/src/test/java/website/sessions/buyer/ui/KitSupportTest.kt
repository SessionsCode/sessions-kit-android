package website.sessions.buyer.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.app.BuyerBuild
import website.sessions.buyer.ui.checkout.googlePayCountry
import website.sessions.core.push.PushConfig

/** What android-buyer gained for Sessions Kit: storage names, Google Pay's country, one destination list. */
class KitSupportTest {
    private val push = PushConfig("", "", "", "")

    @Test
    fun theAppsKeepTheirStorageNames() {
        val app = BuyerBuild(push = push, isDebugBuild = false, appVersion = "1.0")
        assertEquals("sessions_auth", app.storageName("sessions_auth"))
        assertTrue(app.passkeys)
    }

    @Test
    fun aKitGraphPrefixesEveryName() {
        val kit = BuyerBuild(push = push, isDebugBuild = false, appVersion = "1.0", passkeys = false, storagePrefix = "sessions_kit.harbour-yoga-downtown.")
        assertEquals("sessions_kit.harbour-yoga-downtown.sessions_auth", kit.storageName("sessions_auth"))
        assertEquals("sessions_kit.harbour-yoga-downtown.graphql-responses", kit.storageName("graphql-responses"))
    }

    @Test
    fun googlePayTakesTheCountryTheCurrencyNames() {
        assertEquals("CA", googlePayCountry("CAD", "US"))
        assertEquals("US", googlePayCountry("usd", "CA"))
        assertEquals("GB", googlePayCountry("GBP", "US"))
        // Shared or missing currencies fall back to the device's region.
        assertEquals("FR", googlePayCountry("EUR", "FR"))
        assertEquals("CA", googlePayCountry(null, "CA"))
        assertEquals("CA", googlePayCountry("C", "CA"))
    }

    @Test
    fun everyBuyerScreenIsListedOnce() {
        val routes = buyerDestinationList.map { it.route }
        assertEquals(routes.size, routes.toSet().size)
        assertTrue(Routes.SESSION in routes)
        assertTrue(Routes.ACCOUNT_SETTINGS in routes)
    }
}
