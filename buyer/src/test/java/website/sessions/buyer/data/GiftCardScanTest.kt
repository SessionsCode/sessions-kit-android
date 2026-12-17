package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * `GiftCardScan.parse` against the shared scan cases the web and iPhone read, so a scanned
 * QR code fills the same field on every client.
 */
class GiftCardScanTest {
    private val fixture: JsonObject by lazy {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            for (path in listOf("apps/web/server/app-links/gift-card-scan-cases.json", "fixtures/gift-card-scan-cases.json")) {
                val file = File(dir, path)
                if (file.isFile) return@lazy Json.parseToJsonElement(file.readText()).jsonObject
            }
            dir = dir.parentFile
        }
        error("gift-card-scan-cases.json not found above ${System.getProperty("user.dir")}")
    }

    @Test fun readsEverySharedCase() {
        val cases = fixture.getValue("cases").jsonArray.map { it.jsonObject }
        assertTrue(cases.isNotEmpty())
        for (case in cases) {
            val name = case.getValue("name").jsonPrimitive.content
            val scan = GiftCardScan.parse(case.getValue("text").jsonPrimitive.content)
            val expected = case["expect"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content
            assertEquals(name, expected, scan?.code)
            if (expected == null) {
                assertNull(name, scan)
            } else {
                val business = case["business"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content
                assertEquals(name, business, scan?.business)
            }
        }
    }

    @Test fun aLinkItMakesScansBackToItsCode() {
        val link = GiftCardScan.link("go.sessions.website", "tremble-ottawa", "tl3f-73jh")
        assertEquals("https://go.sessions.website/@tremble-ottawa/redeem/gift-card/TL3F-73JH", link)
        assertEquals(GiftCardScan("TL3F-73JH", "tremble-ottawa"), GiftCardScan.parse(link))
        assertEquals(GiftCardScan.Link("tremble-ottawa", "TL3F-73JH"), GiftCardScan.link(link, listOf("go.sessions.website")))
        assertNull(GiftCardScan.link(link, listOf("go.sessions.dev")))
        assertNull(AccountLink.parse(link, listOf("go.sessions.website")))
    }
}
