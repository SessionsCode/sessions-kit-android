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
 * `AccountLink.parse` against the cases the AASA generator and iPhone Go read
 * (the shared account-link cases), so what Go claims and
 * what it can open can't drift apart.
 */
class AccountLinkTest {
    private val fixture: JsonObject by lazy {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            // The shared cases: beside the server that writes them, or in
            // a published copy's own `fixtures/`.
            for (path in listOf("apps/web/server/app-links/account-link-cases.json", "fixtures/account-link-cases.json")) {
                val file = File(dir, path)
                if (file.isFile) return@lazy Json.parseToJsonElement(file.readText()).jsonObject
            }
            dir = dir.parentFile
        }
        error("account-link-cases.json not found above ${System.getProperty("user.dir")}")
    }

    @Test fun readsEverySharedCase() {
        val host = fixture.getValue("host").jsonPrimitive.content
        val cases = fixture.getValue("cases").jsonArray.map { it.jsonObject }
        assertTrue(cases.isNotEmpty())
        for (case in cases) {
            val name = case.getValue("name").jsonPrimitive.content
            val link = AccountLink.parse(case.getValue("url").jsonPrimitive.content, listOf(host))
            val expected = case["expect"]
            if (expected == null || expected is JsonNull) {
                assertNull(name, link)
            } else {
                assertEquals(name, expected.jsonPrimitive.content, link?.wire)
            }
            val business = case["business"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content
            assertEquals(name, business, AccountLink.businessHandle(case.getValue("url").jsonPrimitive.content, listOf(host)))
        }
    }

    @Test fun neverReadsAnInviteAsAnAccountPage() {
        assertNull(AccountLink.parse("https://go.sessions.website/account/family/accept?invite=fam_456", listOf("go.sessions.website")))
    }
}
