package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.BrandToken
import java.nio.file.Files
import java.util.Base64

class BusinessIdentityTest {
    private val accent = "--sessions-color-accent"

    /** What `scripts/white-label/build.ts` bakes: iOS's `BusinessIdentity` JSON, base64. */
    private fun baked(handle: String = "Tremble-Ottawa") = Base64.getEncoder().encodeToString(
        """{"handle":"$handle","name":"TREMBLE Ottawa","iconURL":"/assets/icon.png","colorScheme":"dark",
           "tokens":[{"name":"$accent","value":"#FF3366"}]}""".toByteArray(),
    )

    @Test fun decodesTheWhiteLabelBuildsBakedIdentity() {
        val identity = BusinessIdentities.decodeBaked(baked())!!
        assertEquals("tremble-ottawa", identity.handle)
        assertEquals("TREMBLE Ottawa", identity.name)
        assertEquals("/assets/icon.png", identity.iconUrl)
        assertEquals(BrandColorScheme.Dark, identity.brand.colorScheme)
        assertEquals("#FF3366", identity.brand.value(accent))
    }

    @Test fun aBlankOrBrokenBakedIdentityIsNone() {
        assertNull(BusinessIdentities.decodeBaked(null))
        assertNull(BusinessIdentities.decodeBaked(""))
        assertNull(BusinessIdentities.decodeBaked("not base64 json"))
    }

    @Test fun keepsEachBusinessByHandleAcrossInstances() {
        val dir = Files.createTempDirectory("identities").toFile()
        val identity = BusinessIdentity(
            handle = "still-water",
            name = "Still Water Yoga",
            iconUrl = "/icon.png",
            colorScheme = "light",
            tokens = listOf(BrandToken(accent, "#123456")),
        )
        BusinessIdentities(dir).save(identity)
        // A fresh store (the next launch) reads it from disk, whatever the handle's case.
        val read = BusinessIdentities(dir).load("Still-Water")
        assertEquals(identity, read)
        assertEquals("#123456", read!!.brand.value(accent))
        assertNull(BusinessIdentities(dir).load("someone-else"))
    }

    @Test fun theBakedIdentityAnswersOnlyForItsOwnBusinessUntilOneIsKept() {
        val dir = Files.createTempDirectory("identities").toFile()
        val store = BusinessIdentities(dir, baked = baked())
        assertEquals("TREMBLE Ottawa", store.load("tremble-ottawa")?.name)
        assertNull(store.load("other"))
        store.save(BusinessIdentity(handle = "tremble-ottawa", name = "TREMBLE"))
        assertEquals("TREMBLE", store.load("tremble-ottawa")?.name)
    }

    @Test fun aChromesIdentityKeepsItsBrand() {
        val brand = BrandTheme(BrandColorScheme.Dark, listOf(BrandToken(accent, "#00FF00")))
        val chrome = BusinessChrome(
            id = website.sessions.core.model.Id("b1"),
            handle = "Studio",
            name = "Studio",
            timezone = null,
            goUrl = null,
            calendarUrl = null,
            googleCalendarUrl = null,
            iconUrl = "/i.png",
            platformStripePublishableKey = null,
            brand = brand,
            hasProducts = false,
            hasChallenges = false,
        )
        val identity = BusinessIdentity.of(chrome)
        assertEquals("studio", identity.handle)
        assertEquals("dark", identity.colorScheme)
        assertEquals("#00FF00", identity.brand.value(accent))
    }

    @Test fun fileNamesKeepOnlySafeCharacters() {
        assertEquals("a-b_c", safeFileName("A-B_C"))
        assertEquals("ab", safeFileName("../a/b"))
        assertTrue(safeFileName("../") == null)
    }
}
