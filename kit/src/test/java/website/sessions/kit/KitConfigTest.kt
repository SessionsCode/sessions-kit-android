package website.sessions.kit

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class KitConfigTest {
    private val logs = mutableListOf<String>()

    @Before fun captureLogs() {
        KitConfig.log = { logs += it }
    }

    @Test
    fun handlesNormalizeAsTheSharedFixturesSay() {
        // sessions-kit/handle-fixtures.json: the same cases iOS checks.
        val cases = Fixtures.read("handle-fixtures.json").jsonObject.getValue("cases").jsonArray
        assertTrue(cases.size >= 15)
        cases.forEach { case ->
            val input = case.jsonObject.getValue("input").jsonPrimitive.content
            val expected = case.jsonObject.getValue("handle").let { if (it is JsonNull) null else it.jsonPrimitive.content }
            assertEquals("normalizing \"$input\"", expected, KitConfig.normalizeHandle(input))
        }
    }

    private val manifest = KitManifest(business = "@manifest-gym", googlePayMerchant = "Manifest Gym", previewToken = null)

    @Test
    fun theArgumentWinsOverTheManifest() {
        val settings = KitConfig.resolve("argument-gym", null, null, outer = null, manifest = manifest)!!
        assertEquals("argument-gym", settings.handle)
        // What the argument leaves out still comes from the manifest.
        assertEquals("Manifest Gym", settings.googlePayMerchant)
        assertEquals(SessionsTheme.Business, settings.theme)
    }

    @Test
    fun withNoArgumentTheManifestNamesTheBusiness() {
        assertEquals("manifest-gym", KitConfig.resolve(null, null, null, outer = null, manifest = manifest)!!.handle)
    }

    @Test
    fun aNestedProviderInheritsAndOverrides() {
        val outer = KitConfig.resolve("outer-gym", SessionsTheme.App, "Outer", outer = null, manifest = manifest)!!
        val inherits = KitConfig.resolve(null, null, null, outer = outer, manifest = manifest)!!
        assertEquals("outer-gym", inherits.handle)
        assertEquals(SessionsTheme.App, inherits.theme)
        assertEquals("Outer", inherits.googlePayMerchant)

        val custom = SessionsTheme.custom(accent = androidx.compose.ui.graphics.Color(0xFF0B7A75))
        val overrides = KitConfig.resolve("@inner-gym", custom, "Inner", outer = outer, manifest = manifest)!!
        assertEquals("inner-gym", overrides.handle)
        assertEquals(custom, overrides.theme)
        assertEquals("Inner", overrides.googlePayMerchant)
    }

    @Test
    fun aBlankMerchantIsNoMerchant() {
        assertNull(KitConfig.resolve("gym", null, "  ", outer = null, manifest = KitManifest())!!.googlePayMerchant)
    }

    @Test
    fun noBusinessDrawsNothingAndSaysWhyOnce() {
        assertNull(KitConfig.resolve(null, null, null, outer = null, manifest = KitManifest()))
        assertNull(KitConfig.resolve(null, null, null, outer = null, manifest = KitManifest()))
        assertEquals(1, logs.count { "website.sessions.BUSINESS" in it })
    }

    @Test
    fun aNamedBusinessThatIsntAHandleNeverFallsBackToAnother() {
        // Never the manifest's business instead, and never a crash.
        assertNull(KitConfig.resolve("my gym!", null, null, outer = null, manifest = manifest))
        assertTrue(logs.any { "\"my gym!\" is not a business handle" in it })
        assertNull(KitConfig.resolve(null, null, null, outer = null, manifest = KitManifest(business = "not a handle")))
        assertNotNull(KitConfig.resolve("ok-gym", null, null, outer = null, manifest = KitManifest(business = "not a handle")))
    }

    @Test
    fun eachBusinessAndEnvironmentKeepsItsOwnStorage() {
        assertEquals("sessions_kit.go.sessions.website.harbour-yoga-4f2a.", KitRuntime.storagePrefix("go.sessions.website", "harbour-yoga-4f2a", preview = false))
        assertEquals("sessions_kit.go.sessions.website.preview.harbour-yoga-4f2a.", KitRuntime.storagePrefix("go.sessions.website", "harbour-yoga-4f2a", preview = true))
    }
}
