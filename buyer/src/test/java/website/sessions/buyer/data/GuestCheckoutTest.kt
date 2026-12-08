package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as the iOS `GuestCheckoutTests.swift`, plus the bridge's messages. */
class GuestCheckoutTest {
    @Test fun needsAnEmailAndAChallengeTokenWhenTheChallengeIsArmed() {
        var guest = GuestBuyer(siteKey = "0xSITE")
        assertFalse(guest.isComplete)
        guest = guest.copy(email = "sam@example.com")
        // An armed challenge has to hand back a token first.
        assertFalse(guest.isComplete)
        guest = guest.receiveToken("tok_1")
        assertTrue(guest.isComplete)
    }

    @Test fun needsOnlyAnEmailWhenNoChallengeIsConfigured() {
        assertTrue(GuestBuyer(siteKey = null, email = "sam@example.com").isComplete)
    }

    @Test fun asksForAFreshTokenAfterOneIsSpent() {
        val guest = GuestBuyer(siteKey = "0xSITE", email = "sam@example.com").receiveToken("tok_1")
        val reset = guest.resetChallenge()
        assertNull(reset.challengeToken)
        assertEquals(guest.challengeGeneration + 1, reset.challengeGeneration)
        assertFalse(reset.isComplete)
    }

    @Test fun sendsTheTokenOnCheckoutButNotOnAPreview() {
        val guest = GuestBuyer(siteKey = "0xSITE", name = "  Sam Lee ", email = " sam@example.com ").receiveToken("tok_1")
        assertEquals(BuyerInput(email = "sam@example.com", name = "Sam Lee", botChallengeToken = "tok_1"), guest.input)
        // Spending the single-use token on a preview would fail the checkout after it.
        assertEquals(BuyerInput(email = "sam@example.com", createAccount = null), guest.previewInput)
    }

    @Test fun onlyABusinessThatTakesGuestsMakesOne() {
        assertNull(GuestBuyer.from(GuestCheckoutPolicy.Disabled))
        assertEquals("0xSITE", GuestBuyer.from(GuestCheckoutPolicy(true, "0xSITE"))?.siteKey)
    }

    @Test fun readsTheChallengePagesMessages() {
        assertEquals(BotChallengeMessage.Token("tok_1"), BotChallengeMessage.parse("""{"type":"token","token":"tok_1"}"""))
        assertEquals(BotChallengeMessage.Token(null), BotChallengeMessage.parse("""{"type":"token","token":null}"""))
        assertEquals(BotChallengeMessage.Size(65), BotChallengeMessage.parse("""{"type":"size","height":65}"""))
        assertNull(BotChallengeMessage.parse("not json"))
        assertNull(BotChallengeMessage.parse("""{"type":"other"}"""))
    }

    /** The same cases as the iOS `productSheetAsksForSignInOnlyOnBuy`. */
    @Test fun productSheetAsksForSignInOnlyOnBuy() {
        val guests = GuestCheckoutPolicy(enabled = true, siteKey = null)

        // A pass or membership always needs an account, guests or not — so a
        // signed-out viewer reads the sheet, and Buy asks them to sign in.
        for (kind in listOf(ProductKind.Pass, ProductKind.Membership)) {
            val policy = ProductCheckoutGate.guestCheckout(kind, guests)
            assertEquals(ProductCheckoutGate.SignIn, ProductCheckoutGate.resolve(isSignedIn = false, guestCheckout = policy))
            assertEquals(ProductCheckoutGate.Account, ProductCheckoutGate.resolve(isSignedIn = true, guestCheckout = policy))
        }

        // A gift card checks out as a guest where the business takes them…
        val giftCard = ProductCheckoutGate.guestCheckout(ProductKind.GiftCard, guests)
        assertEquals(ProductCheckoutGate.Guest, ProductCheckoutGate.resolve(isSignedIn = false, guestCheckout = giftCard))
        // …and asks for a sign-in on Buy where it doesn't.
        val noGuests = ProductCheckoutGate.guestCheckout(ProductKind.Physical, GuestCheckoutPolicy.Disabled)
        assertEquals(ProductCheckoutGate.SignIn, ProductCheckoutGate.resolve(isSignedIn = false, guestCheckout = noGuests))
    }
}
