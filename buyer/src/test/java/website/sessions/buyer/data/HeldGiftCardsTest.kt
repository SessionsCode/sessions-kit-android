package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.core.model.Id

/** A gift card the buyer holds, as a product checkout offers it — the web's and iPhone's rule. */
class HeldGiftCardsTest {
    private fun card(id: String, balance: Int, createdAt: String = "2026-11-01T00:00:00Z") =
        HeldGiftCard(Id(id), "TL3F-73JH-R4N2-32J4", balance, createdAt)

    @Test fun keepsOnlyThisBusinessesLiveGiftCardsWithABalanceOldestFirst() {
        val json = """
        {"me":{"entitlements":[
          {"id":"e1","kind":"giftCard","status":"active","balanceRemaining":500,"giftCardCode":"AAAA-BBBB","createdAt":"2026-12-01T00:00:00Z","owner":{"business":{"id":"b1"}}},
          {"id":"e2","kind":"giftCard","status":"active","balanceRemaining":900,"giftCardCode":"CCCC-DDDD","createdAt":"2026-11-01T00:00:00Z","owner":{"business":{"id":"b1"}}},
          {"id":"e3","kind":"giftCard","status":"active","balanceRemaining":0,"giftCardCode":"EEEE","createdAt":"2026-11-01T00:00:00Z","owner":{"business":{"id":"b1"}}},
          {"id":"e4","kind":"giftCard","status":"active","balanceRemaining":900,"giftCardCode":"FFFF","createdAt":"2026-11-01T00:00:00Z","owner":{"business":{"id":"b2"}}},
          {"id":"e5","kind":"pass","status":"active","createdAt":"2026-11-01T00:00:00Z","owner":{"business":{"id":"b1"}}}
        ]}}
        """
        val data = Json { ignoreUnknownKeys = true }.decodeFromString(HeldGiftCardsData.serializer(), json)
        assertEquals(listOf(Id("e2"), Id("e1")), data.heldAt(Id("b1")).map { it.id })
    }

    @Test fun prefersTheOldestCardThatCoversElseTheFullest() {
        val cards = listOf(card("a", 1000), card("b", 3000, "2026-11-02T00:00:00Z"), card("c", 8000, "2026-11-03T00:00:00Z"))
        assertEquals(Id("b"), HeldGiftCard.preferred(cards, 2500)?.id)
        assertEquals(Id("c"), HeldGiftCard.preferred(cards, 10000)?.id)
        assertNull(HeldGiftCard.preferred(emptyList(), 100))
    }

    @Test fun paysWhatItsBalanceCoversAndLeavesTheRestToTheCard() {
        assertEquals(HeldGiftCardSplit(covered = 2000, remainder = 3000), card("a", 2000).split(5000))
        assertEquals(HeldGiftCardSplit(covered = 1500, remainder = 0), card("a", 2000).split(1500))
    }

    @Test fun showsOnlyTheLastFour() {
        assertEquals("32J4", card("a", 100).last4)
    }

    @Test fun keepsEveryBusinesssCardsWhenTheBusinessIsUnknown() {
        val json = """
        {"me":{"entitlements":[
          {"id":"e1","kind":"giftCard","status":"active","balanceRemaining":500,"giftCardCode":"AAAA","createdAt":"2026-12-01T00:00:00Z","owner":{"business":{"id":"b1"}}},
          {"id":"e2","kind":"giftCard","status":"active","balanceRemaining":900,"giftCardCode":"BBBB","createdAt":"2026-11-01T00:00:00Z","owner":{"business":{"id":"b2"}}}
        ]}}
        """
        val data = Json { ignoreUnknownKeys = true }.decodeFromString(HeldGiftCardsData.serializer(), json)
        assertEquals(listOf(Id("e2"), Id("e1")), data.heldAt(null).map { it.id })
    }

    @Test fun readsASessionsGiftCardOptionAndSkipsOneItCantSettle() {
        fun option(code: String?, balance: Int?) = CreditOptionDto(
            typename = "GiftCardPaymentOption",
            entitlement = CreditEntitlementDto(Id("g"), balanceRemaining = balance, giftCardCode = code),
        )
        val pass = CreditOptionDto(typename = "PassPaymentOption", entitlement = CreditEntitlementDto(Id("p"), creditsRemaining = 3))
        assertEquals(HeldGiftCard(Id("g"), "TL3F-32J4", 5000, ""), heldGiftCardOption(listOf(pass, option("TL3F-32J4", 5000))))
        assertNull(heldGiftCardOption(listOf(pass)))
        assertNull(heldGiftCardOption(listOf(option(null, 5000))))
        assertNull(heldGiftCardOption(listOf(option("TL3F", 0))))
    }

    @Test fun aBalanceTriesThePreferredCardFirstThenTheFullest() {
        val cards = listOf(card("a", 1000), card("b", 3000, "2026-11-02T00:00:00Z"), card("c", 8000, "2026-11-03T00:00:00Z"))
        assertEquals(listOf("b", "c", "a"), heldGiftCardsToTry(cards, 2500).map { it.id.raw })
        assertEquals(listOf("c", "b", "a"), heldGiftCardsToTry(cards, 10000).map { it.id.raw })
        assertEquals(emptyList<HeldGiftCard>(), heldGiftCardsToTry(cards, 0))
        assertEquals(emptyList<HeldGiftCard>(), heldGiftCardsToTry(emptyList(), 2500))
    }

    @Test fun anAppliedHeldCardReadsByItsLastFourATypedCodeAsTyped() {
        val held = listOf(card("a", 1000))
        assertEquals("•••• 32J4", appliedGiftCardLabel("TL3F-73JH-R4N2-32J4", held))
        assertEquals("•••• 32J4", appliedGiftCardLabel("tl3f-73jh-r4n2-32j4", held))
        assertEquals("ZZZZ-1111", appliedGiftCardLabel("ZZZZ-1111", held))
    }
}
