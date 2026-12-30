package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.core.model.Id
import java.time.Instant

/** The card step's lead, the done state's date and the SetupIntent id, as the web's page model reads them. */
class KeepYourMembershipTest {
    private fun card(refused: Boolean = false) = KeepYourMembership.Card("visa", "4242", 4, 2028, verified = !refused, refused = refused)

    private fun membership(id: String, firstChargeAt: String?, onSessions: Boolean = false) =
        KeepYourMembership.Membership(Id(id), "Unlimited", firstChargeAt?.let(Instant::parse), 15900, "cad", onSessions)

    private fun move(card: KeepYourMembership.Card?, vararg memberships: KeepYourMembership.Membership) =
        KeepYourMembership("Tremble", KeepYourMembership.SourcePlatform.Mindbody, card, memberships.toList())

    @Test fun leadsByWhatTheCardNeeds() {
        assertEquals(KeepYourMembership.Lead.Add, move(null).lead)
        assertEquals(KeepYourMembership.Lead.Update, move(card(refused = true)).lead)
        assertEquals(KeepYourMembership.Lead.Keep, move(card()).lead)
    }

    @Test fun firstChargeIsTheEarliestStillToMove() {
        val moved = move(
            card(),
            membership("a", "2027-01-15T05:00:00Z"),
            membership("b", "2026-12-01T05:00:00Z", onSessions = true),
            membership("c", "2026-12-30T05:00:00Z"),
            membership("d", null),
        )
        assertEquals(Instant.parse("2026-12-30T05:00:00Z"), moved.firstCharge)
        assertNull(move(card(), membership("e", null)).firstCharge)
    }

    @Test fun setupIntentIdLeadsItsSecret() {
        assertEquals("seti_123", KeepYourMembershipCardIntent.setupIntentIdFrom("seti_123_secret_abc"))
        assertEquals("seti_123", KeepYourMembershipCardIntent.setupIntentIdFrom("seti_123"))
    }
}
