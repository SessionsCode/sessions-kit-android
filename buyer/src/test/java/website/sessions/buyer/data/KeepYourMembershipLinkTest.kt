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
 * `KeepYourMembershipLink.parse` against the shared link cases the AASA, the manifests and
 * iPhone read, so a studio's migration email opens the same step on every client.
 */
class KeepYourMembershipLinkTest {
    private val fixture: JsonObject by lazy {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            for (path in listOf(
                "apps/web/server/app-links/keep-your-membership-link-cases.json",
                "fixtures/keep-your-membership-link-cases.json",
            )) {
                val file = File(dir, path)
                if (file.isFile) return@lazy Json.parseToJsonElement(file.readText()).jsonObject
            }
            dir = dir.parentFile
        }
        error("keep-your-membership-link-cases.json not found above ${System.getProperty("user.dir")}")
    }

    @Test fun readsEverySharedCase() {
        val host = fixture.getValue("host").jsonPrimitive.content
        val cases = fixture.getValue("cases").jsonArray.map { it.jsonObject }
        assertTrue(cases.isNotEmpty())
        for (case in cases) {
            val name = case.getValue("name").jsonPrimitive.content
            val expected = case["expect"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content
            assertEquals(name, expected, KeepYourMembershipLink.parse(case.getValue("url").jsonPrimitive.content, listOf(host)))
        }
    }

    @Test fun onlyTheAppsHost() {
        assertNull(KeepYourMembershipLink.parse("https://go.sessions.website/@tremble-ottawa/keep-your-membership", listOf("go.sessions.dev")))
        assertEquals(
            "tremble-ottawa",
            KeepYourMembershipLink.parse("https://GO.sessions.dev/@tremble-ottawa/keep-your-membership", listOf("go.sessions.dev")),
        )
    }

    @Test fun notAnotherLinksParser() {
        val url = "https://go.sessions.website/@tremble-ottawa/keep-your-membership"
        assertNull(AccountLink.parse(url, listOf("go.sessions.website")))
        assertNull(GiftCardScan.link(url, listOf("go.sessions.website")))
        assertNull(BuyerAppLink.parse(url, listOf("go.sessions.website")))
    }
}
