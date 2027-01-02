package website.sessions.core.env

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Settings → Developer reads from a paste: the same cases as iOS `DebugSettingsTests`. */
class DebugSetupTest {
    private val token =
        "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJkZWJ1ZyIsInByZXZpZXciOiJjbGF1ZGUvc29tZS1icmFuY2giLCJleHAiOjE3OTk1MDk0MDl9.c2lnbmF0dXJl"

    @Test fun readsTheInstallPageSetup() {
        assertEquals(
            DebugSetup(preview = token, business = "Demo-Studio", signIn = "abc123"),
            DebugSetup.parse("sessions-debug:?preview=$token&business=Demo-Studio&signIn=abc123"),
        )
    }

    @Test fun readsAPartialSetup() {
        assertEquals(DebugSetup(business = "demo"), DebugSetup.parse("sessions-debug:?business=demo"))
    }

    @Test fun readsAPreviewLink() {
        assertEquals(
            DebugSetup(preview = token),
            DebugSetup.parse("https://go.sessions.website/@demo?debug=$token"),
        )
    }

    @Test fun readsABareToken() {
        assertEquals(DebugSetup(preview = token), DebugSetup.parse("  $token\n"))
    }

    @Test fun readsASignInLink() {
        assertEquals(
            DebugSetup(signIn = "tok_123"),
            DebugSetup.parse("https://go.sessions.website/auth/sign-in/redeem/tok_123"),
        )
        assertEquals(
            DebugSetup(signIn = "tok_123"),
            DebugSetup.parse("https://go.sessions.website/auth/sign-in/redeem/tok_123/"),
        )
    }

    @Test fun emptyParamsCountAsAbsent() {
        assertEquals(DebugSetup(business = "demo"), DebugSetup.parse("sessions-debug:?preview=&business=demo&signIn="))
    }

    @Test fun anythingElseIsEmpty() {
        assertTrue(DebugSetup.parse("").isEmpty)
        assertTrue(DebugSetup.parse("   ").isEmpty)
        assertTrue(DebugSetup.parse("hello there").isEmpty)
        assertTrue(DebugSetup.parse("https://go.sessions.website/@demo").isEmpty)
        assertTrue(DebugSetup.parse("https://go.sessions.website/auth/sign-in/redeem/").isEmpty)
        // An `eyJ…` with a path or query isn't a bare token.
        assertTrue(DebugSetup.parse("eyJhbGc/iOi").isEmpty)
    }

    @Test fun labelsAPreviewToken() {
        assertEquals(DebugPreviewLabel("claude/some-branch", 1799509409L), DebugPreviewLabel.of(token))
    }

    @Test fun anUnreadableTokenHasNoLabel() {
        assertNull(DebugPreviewLabel.of("not-a-token"))
        assertNull(DebugPreviewLabel.of("a.b.c"))
        // A JWT without a `preview` claim: {"sub":"debug"}.
        assertNull(DebugPreviewLabel.of("eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJkZWJ1ZyJ9.c2ln"))
    }

    @Test fun keepsOnlyTheFieldsAnAppReads() {
        val setup = DebugSetup(preview = token, business = "Demo", signIn = "abc")
        assertEquals(DebugSetup(preview = token), setup.kept(setOf(DebugSettingsField.Preview)))
        assertTrue(DebugSetup(signIn = "abc").kept(setOf(DebugSettingsField.Preview)).isEmpty)
        assertEquals(setup, setup.kept(DebugSettingsField.all))
    }

    /** The launch rule behind `DebugSettings.launchValue`, over plain extras and a saved value. */
    private fun pick(extras: Map<String, String>, extra: String, saved: String?) =
        DebugSettings.pick(extra, { extras[it] }) { saved }

    @Test fun aLaunchWithNoExtrasUsesTheSavedValue() {
        assertEquals("saved", pick(emptyMap(), "sessionsDebugPreview", "saved"))
        // Extras other than the three don't count.
        assertEquals("saved", pick(mapOf("sessionsDebugTab" to "account"), "sessionsDebugPreview", "saved"))
    }

    @Test fun anyOfTheThreeExtrasHidesEverythingSaved() {
        val launch = mapOf("sessionsDebugSignIn" to "fresh")
        assertEquals("fresh", pick(launch, "sessionsDebugSignIn", "saved"))
        assertNull(pick(launch, "sessionsDebugPreview", "saved"))
        assertNull(pick(launch, "sessionsDebugBusiness", "saved"))
    }

    @Test fun noneIsNoValue() {
        assertNull(pick(mapOf("sessionsDebugPreview" to "none"), "sessionsDebugPreview", "saved"))
        assertNull(pick(mapOf("sessionsDebugPreview" to " "), "sessionsDebugPreview", null))
        assertEquals("saved", pick(mapOf("sessionsDebugPreview" to " "), "sessionsDebugPreview", "saved"))
    }
}
