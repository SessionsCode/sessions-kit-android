package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import java.time.Instant

/** "Active passes" counts what the web's `isUsablePurchase` does — the iOS app's `OwnedProduct.isUsable`. */
class ActivePassesTest {
    private val now = Instant.parse("2026-10-20T12:00:00Z")

    private fun purchase(
        type: String,
        status: String,
        remaining: Int? = null,
        balance: Int? = null,
        periodEnd: Instant? = null,
        kind: String? = null,
        used: Int? = null,
    ) = Purchase(
        id = Id("gid://Sessions/Entitlement/e1"),
        status = status,
        name = "e",
        priceSubunits = 0,
        sessionsRemaining = remaining,
        sessionsUsed = used,
        balanceRemainingSubunits = balance,
        expiresAt = null,
        currentPeriodEnd = periodEnd,
        giftCardCode = null,
        billingInterval = null,
        billingIssueReason = null,
        cancellationAt = null,
        handle = null,
        productType = type,
        kind = kind,
    )

    @Test fun anUnlimitedPassSaysUnlimitedUntilAUseIsCounted() {
        val unlimited = purchase("Pass", "active", kind = "pass")
        assertTrue(unlimited.isUnlimitedPass)
        assertEquals(PurchaseHolding.Unlimited, unlimited.holding)
        assertEquals(PurchaseHolding.Unlimited, purchase("Pass", "active", kind = "pass", used = 0).holding)
        assertEquals(PurchaseHolding.Used(3), purchase("Pass", "active", kind = "pass", used = 3).holding)
        // A pack still holding credits counts them down, whatever its product says now.
        val pack = purchase("Pass", "active", remaining = 7, kind = "pass")
        assertFalse(pack.isUnlimitedPass)
        assertEquals(PurchaseHolding.Left(7), pack.holding)
        // An unlimited membership has no line; a gift card its balance.
        assertNull(purchase("Membership", "active", kind = "membership").holding)
        assertEquals(PurchaseHolding.Balance(2500), purchase("GiftCard", "active", balance = 2500, kind = "giftCard").holding)
    }

    @Test fun countsLivePassesMembershipsAndGiftCardsWithBalance() {
        // An unlimited membership has no credits left to count, and is active.
        assertTrue(purchase("Membership", "active").isUsable(now))
        assertTrue(purchase("Pass", "active", remaining = 3).isUsable(now))
        assertTrue(purchase("Membership", "pastDue").isUsable(now))
        // A gift card counts while it has a balance.
        assertTrue(purchase("GiftCard", "active", balance = 2500).isUsable(now))
        assertFalse(purchase("GiftCard", "active", balance = 0).isUsable(now))
    }

    @Test fun aCancelledMembershipRunsToTheEndOfItsPaidPeriod() {
        assertTrue(purchase("Membership", "cancelled", periodEnd = now.plusSeconds(86_400)).isUsable(now))
        assertFalse(purchase("Membership", "cancelled", periodEnd = now.minusSeconds(86_400)).isUsable(now))
        assertFalse(purchase("Pass", "exhausted").isUsable(now))
        assertFalse(purchase("PhysicalProduct", "active").isUsable(now))
    }
}
