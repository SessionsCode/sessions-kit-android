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
 * `BuyerAppLink.parse` against the cases the AASA generator and the iPhone
 * buyer apps read (the shared buyer-link cases), so what
 * the apps claim and what they can open can't drift apart.
 */
class BuyerAppLinkTest {
    /** The shared fixture, found by walking up from the module to the repo root. */
    private val fixture: JsonObject by lazy {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            // The shared cases: beside the server that writes them, or in
            // a published copy's own `fixtures/`.
            for (path in listOf("apps/web/server/app-links/buyer-link-cases.json", "fixtures/buyer-link-cases.json")) {
                val file = File(dir, path)
                if (file.isFile) return@lazy Json.parseToJsonElement(file.readText()).jsonObject
            }
            dir = dir.parentFile
        }
        error("buyer-link-cases.json not found above ${System.getProperty("user.dir")}")
    }

    private val host get() = fixture.getValue("host").jsonPrimitive.content

    @Test fun readsEverySharedCase() {
        val cases = fixture.getValue("cases").jsonArray.map { it.jsonObject }
        assertTrue(cases.isNotEmpty())
        for (case in cases) {
            val name = case.getValue("name").jsonPrimitive.content
            val link = BuyerAppLink.parse(case.getValue("url").jsonPrimitive.content, listOf(host))
            val expected = case["expect"]
            if (expected == null || expected is JsonNull) {
                assertNull(name, link)
                continue
            }
            val expect = expected.jsonObject
            val want = expect["teamInvite"]?.jsonPrimitive?.content?.let { BuyerAppLink.TeamInvite(it) }
                ?: expect["familyInvite"]?.jsonPrimitive?.content?.let { BuyerAppLink.FamilyInvite(it) }
                ?: error("$name expects neither kind of link")
            assertEquals(name, want, link)
        }
    }

    @Test fun readsTheHostCaseInsensitively() {
        assertEquals(
            BuyerAppLink.FamilyInvite("fam_456"),
            BuyerAppLink.parse("https://GO.sessions.website/account/family/accept?invite=fam_456", listOf("go.sessions.website")),
        )
    }

    @Test fun decodesAnEncodedToken() {
        assertEquals(
            BuyerAppLink.FamilyInvite("a b+c"),
            BuyerAppLink.parse("https://go.sessions.website/account/family/accept?invite=a%20b%2Bc", listOf("go.sessions.website")),
        )
    }

    @Test fun ignoresAFamilyInviteOnAnotherHost() {
        // The accept page used to be read off any host by its path alone.
        assertNull(BuyerAppLink.parse("https://example.com/account/family/accept?invite=fam_456", listOf("go.sessions.website")))
    }
}
