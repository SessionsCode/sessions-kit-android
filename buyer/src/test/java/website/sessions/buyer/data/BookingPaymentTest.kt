package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.R
import website.sessions.core.model.Id
import website.sessions.core.util.UiText

/**
 * The booked page's money row and the refund line under its Cancel: what the web booking page
 * says ("Paid $54.62", "Past the refund cutoff — no refund"). The same cases as the iOS
 * `BookingPaymentTests`.
 */
class BookingPaymentTest {
    private val money: (Int) -> String = { "$%d.%02d".format(it / 100, it % 100) }

    /** A string resource and its arguments, so the rules are checked without a Context. */
    private fun UiText?.key(): Pair<Int, List<Any>>? = (this as UiText.Res?)?.let { it.id to it.args.toList() }

    private fun order(total: Int, balanceDue: Int = 0, vararg fundings: Pair<String, Int>, refunded: Int = 0) =
        BookingPayment.Order(total, balanceDue, fundings.toList(), refunded)

    @Test fun aPaidTicketSaysWhatWasPaidNotTheListPrice() {
        val payment = BookingPayment.of(listOf(order(5462, 0, "external" to 5462)), credit = null, hasItems = true)
        assertEquals(R.string.session_booking_paid to listOf<Any>("$54.62"), payment.title(money).key())
        assertEquals(emptyList<UiText>(), payment.subtitle(money))
        assertTrue(payment.paidSomething)
    }

    @Test fun everyOrderCountsAndOnlyMoneyIsPaid() {
        val payment = BookingPayment.of(
            listOf(
                order(4000, 0, "payment" to 3000, "giftCard" to 1000),
                order(2000, 0, "payment" to 1500, "waived" to 500),
            ),
            credit = null,
            hasItems = true,
        )
        assertEquals(R.string.session_booking_paid to listOf<Any>("$55.00"), payment.title(money).key())
    }

    @Test fun aBalanceStillOwedIsSaid() {
        val deposit = BookingPayment.of(listOf(order(5000, 4000, "payment" to 1000)), credit = null, hasItems = true)
        assertEquals(R.string.session_booking_paid to listOf<Any>("$10.00"), deposit.title(money).key())
        assertEquals(listOf(R.string.session_booking_balance_due to listOf<Any>("$40.00")), deposit.subtitle(money).map { it.key() })

        val payLater = BookingPayment.of(listOf(order(5000, 5000)), credit = null, hasItems = true)
        assertEquals(R.string.session_booking_balance_due to listOf<Any>("$50.00"), payLater.title(money).key())
        assertEquals(emptyList<UiText>(), payLater.subtitle(money))
        // Nothing paid yet, so cancelling has no refund to rule out.
        assertFalse(payLater.paidSomething)
        assertNull(entry(preview(withinWindow = true), paid = payLater.paidSomething))
    }

    @Test fun aPartRefundIsSaidUnderThePayment() {
        val payment = BookingPayment.of(listOf(order(6000, 0, "payment" to 6000, refunded = 2000)), credit = null, hasItems = true)
        assertEquals(listOf(R.string.session_booking_refunded to listOf<Any>("$20.00")), payment.subtitle(money).map { it.key() })
    }

    @Test fun aPassOrMembershipNamesWhatPaid() {
        val pass = BookingPayment.of(
            listOf(order(0)),
            credit = BookingPayment.Credit(BookingPayment.Credit.Kind.Pass, "10-class pass"),
            hasItems = true,
        )
        assertEquals(R.string.session_booking_paid_with to listOf<Any>("10-class pass"), pass.title(money).key())
        val unnamed = BookingPayment.of(emptyList(), BookingPayment.Credit(BookingPayment.Credit.Kind.Membership, null), hasItems = true)
        assertEquals(R.string.session_booking_paid_with_membership to emptyList<Any>(), unnamed.title(money).key())
    }

    @Test fun aCompReadsFree() {
        assertEquals(R.string.session_booking_free to emptyList<Any>(), BookingPayment.of(emptyList(), null, hasItems = false).title(money).key())
        assertEquals(R.string.session_booking_free to emptyList<Any>(), BookingPayment.of(listOf(order(0)), null, hasItems = true).title(money).key())
        assertFalse(BookingPayment.of(emptyList(), null, hasItems = false).paidSomething)
    }

    // The refund line under Cancel.

    private fun preview(
        refund: Int = 0,
        penalty: Int = 0,
        forfeited: Int = 0,
        withinWindow: Boolean = false,
        restored: Int = 0,
        sources: List<String> = emptyList(),
    ) = CancellationPreview(refund, penalty, 0, forfeited, withinWindow, restored, "giftCard" in sources, sources)

    private fun entry(
        preview: CancellationPreview?,
        paid: Boolean = true,
        membership: Boolean = false,
        pass: Boolean = false,
        onWaitlist: Boolean = false,
    ) = CancellationNotice.entryDetail(onWaitlist, preview, paid, membership, pass, money).key()

    @Test fun pastTheCutoffCancelSaysNoRefund() {
        assertEquals(R.string.session_cancel_entry_no_refund to emptyList<Any>(), entry(preview()))
        // A free place has no refund to rule out; a waitlist was never charged.
        assertNull(entry(preview(), paid = false))
        assertNull(entry(preview(), onWaitlist = true))
    }

    @Test fun twoChargesToOneCardAreOneRefundToItNotASplit() {
        fun visa(amount: Int, last4: String = "4242") = RefundShare(amount, "stripe", "visa", last4)
        val sameCard = CancellationPreview.refundSources(listOf(visa(1100), visa(1400)))
        assertEquals(listOf("stripe"), sameCard)
        assertEquals(
            R.string.session_cancel_entry_refund to listOf<Any>("$25.00"),
            entry(preview(refund = 2500, withinWindow = true, sources = sameCard)),
        )
        // Two different cards, or two cards nobody named, are still a split.
        assertEquals(listOf("stripe", "stripe"), CancellationPreview.refundSources(listOf(visa(1100), visa(1400, "1881"))))
        assertEquals(2, CancellationPreview.refundSources(listOf(RefundShare(1100, "stripe", null, null), RefundShare(1400, "stripe", null, null))).size)
        // A share of nothing goes nowhere.
        assertEquals(
            listOf("stripe"),
            CancellationPreview.refundSources(listOf(visa(2500), RefundShare(0, "giftCard", null, null, giftCardCode = "ABCD"))),
        )
        // Two shares to one gift card, or two handed back outside Sessions, are one refund each way;
        // two different gift cards are a split.
        fun giftCard(amount: Int, code: String) = RefundShare(amount, "giftCard", null, null, giftCardCode = code)
        assertEquals(listOf("giftCard"), CancellationPreview.refundSources(listOf(giftCard(500, "ABCD"), giftCard(700, "ABCD"))))
        assertEquals(listOf("giftCard", "giftCard"), CancellationPreview.refundSources(listOf(giftCard(500, "ABCD"), giftCard(700, "WXYZ"))))
        assertEquals(
            listOf("external"),
            CancellationPreview.refundSources(listOf(RefundShare(500, "external", null, null), RefundShare(700, "external", null, null))),
        )
    }

    @Test fun theWiresCardsDecideTheRefundSources() {
        // Read off the wire the way the session page reads it: the card each share names is what
        // makes two charges one refund.
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val preview = json.decodeFromString<CancellationPreviewDto>(
            """
            {"refundAmount": 2500, "withinWindow": true, "refundBreakdown": [
              {"amount": 1100, "source": "stripe", "card": {"brand": "visa", "last4": "4242"}, "giftCardCode": null},
              {"amount": 1400, "source": "stripe", "card": {"brand": "visa", "last4": "4242"}, "giftCardCode": null}
            ]}
            """,
        ).toModel()
        assertEquals(listOf("stripe"), preview.refundSources)
    }

    @Test fun theSessionQueryNamesEachSharesCard() {
        // Both bookings the session page reads (the held place and the waitlisted one) ask which card
        // or gift card each share goes back to; without it every card share is unnamed and never merges.
        val selection = "refundBreakdown { amount source card { brand last4 } giftCardCode }"
        assertEquals(2, GraphQlDocuments.SESSION.split(selection).size - 1)
    }

    @Test fun aRefundSaysHowMuchAndWhere() {
        assertEquals(
            R.string.session_cancel_entry_refund to listOf<Any>("$54.62"),
            entry(preview(refund = 5462, withinWindow = true, sources = listOf("stripe"))),
        )
        assertEquals(
            R.string.session_cancel_entry_refund to listOf<Any>("$40.00"),
            entry(preview(refund = 4000, penalty = 1462, sources = listOf("stripe"))),
        )
        assertEquals(
            R.string.session_cancel_entry_refund_gift_card to listOf<Any>("$20.00"),
            entry(preview(refund = 2000, withinWindow = true, sources = listOf("giftCard"))),
        )
        assertEquals(
            R.string.session_cancel_entry_refund_split to listOf<Any>("$50.00"),
            entry(preview(refund = 5000, withinWindow = true, sources = listOf("giftCard", "stripe"))),
        )
        // Paid at the box office: no card is promised.
        assertEquals(
            R.string.session_cancel_entry_refund_external to listOf<Any>("$54.62"),
            entry(preview(refund = 5462, withinWindow = true, sources = listOf("external"))),
        )
    }

    @Test fun aCreditComesBackToItsPassOrMembership() {
        assertEquals(R.string.session_cancel_entry_pass_restored to emptyList<Any>(), entry(preview(withinWindow = true, restored = 1), pass = true))
        assertEquals(
            R.string.session_cancel_entry_membership_restored to emptyList<Any>(),
            entry(preview(withinWindow = true, restored = 1), membership = true),
        )
        // An unlimited membership spent nothing, so nothing changes.
        assertEquals(R.string.session_cancel_entry_membership_unaffected to emptyList<Any>(), entry(preview(withinWindow = true), membership = true))
        // A limited one past the cutoff loses the credit.
        assertEquals(R.string.session_cancel_entry_no_refund to emptyList<Any>(), entry(preview(forfeited = 1), pass = true))
    }

    /**
     * Paid by card: the card is the line — its brand's tile and "•••• 4242" (the tile names the
     * brand; TalkBack says "Visa ending in 4242") — keeping what the buyer is still out as its
     * amount; Google Pay draws its own mark, beside a "Paid" line for money that came some other
     * way. Only what no tile can show is named in words. The pass carries its own artwork.
     */
    /**
     * A class on a basket reads its own money (`Booking.paidAmount`, `refundedAmount`), not the
     * order's: three $35 classes on a $105 card order, one refunded. The same case as the iOS
     * `aBasketClassReadsItsOwnMoney`.
     */
    @Test fun aBasketClassReadsItsOwnMoney() {
        fun line(total: Int, paid: Int, refunded: Int) = BookingPayment.of(
            listOf(
                BookingPayment.Order(
                    total, 0, listOf("payment" to total), refunded = 3500,
                    cards = listOf(PaidCard("visa", "4242", amount = total)),
                ),
            ),
            credit = null,
            hasItems = true,
            paid = paid,
            refunded = refunded,
        ).chipLines(money).single()
        val kept = line(10500, 3500, 0)
        assertEquals("$35.00", kept.amount)
        assertEquals(emptyList<UiText>(), kept.detail)
        // A two-class basket, the other refunded: $35, and the other's refund isn't said.
        val twoClass = line(7000, 3500, 0)
        assertEquals("$35.00", twoClass.amount)
        assertEquals(emptyList<UiText>(), twoClass.detail)
        // A $50 refund spanning two classes, $15 of it against this one.
        val spanned = line(10500, 3500, 1500)
        assertEquals("$20.00", spanned.amount)
        assertEquals(listOf<Pair<Int, List<Any>>?>(R.string.session_booking_refunded_amount to listOf<Any>("$15.00")), spanned.detail.map { it.key() })
    }

    @Test fun aCardThatPaidIsTheLineNamedByItsBrandAndLastFour() {
        val payment = BookingPayment.of(
            listOf(
                BookingPayment.Order(5000, 0, listOf("payment" to 5000), refunded = 1000, cards = listOf(PaidCard("visa", "4242", amount = 5000))),
            ),
            credit = BookingPayment.Credit(BookingPayment.Credit.Kind.Membership, "Unlimited", artUrl = "https://example.com/m.png"),
            hasItems = true,
        )
        val lines = payment.chipLines(money)
        assertEquals(listOf("credit", "card:visa:4242:"), lines.map { it.id })
        assertEquals("https://example.com/m.png", lines[0].artUrl)
        assertEquals(BookedPaymentChipLine.Method.Card, lines[1].method)
        assertEquals("visa", lines[1].cardBrand)
        assertEquals(UiText.Raw("•••• 4242"), lines[1].label)
        assertEquals("$40.00", lines[1].amount)
        assertEquals(listOf<Pair<Int, List<Any>>?>(R.string.session_booking_refunded_amount to listOf<Any>("$10.00")), lines[1].detail.map { it.key() })

        val mixed = BookingPayment.of(
            listOf(
                BookingPayment.Order(
                    3000, 0, listOf("payment" to 2000, "giftCard" to 1000),
                    cards = listOf(PaidCard("mastercard", "4444", wallet = "googlePay", amount = 2000)),
                ),
            ),
            credit = null,
            hasItems = true,
        ).chipLines(money)
        assertEquals(UiText.Raw("•••• 4444"), mixed[0].label)
        assertEquals("googlePay", mixed[0].cardWallet)
        assertEquals(listOf("$20.00", "$10.00"), mixed.map { it.amount })
        assertEquals(R.string.session_booking_card_ending to listOf<Any>("1111"), cardChipLabel(null, "1111").key())
        assertEquals(UiText.Raw("Interac •••• 1111"), cardChipLabel("interac", "1111"))
        assertEquals(UiText.Raw("•••• 1111"), cardChipLabel("visa", "1111", wallet = "applePay"))
        assertEquals(UiText.Raw("Link •••• 1111"), cardChipLabel("visa", "1111", wallet = "link"))
        // No entitlement read, so the membership's line opens nothing; a card's opens the receipt.
        assertNull(lines[0].target)
        assertEquals(BookedPaymentChipLine.Target.Receipt, lines[1].target)
    }

    /** A pass's line opens its purchase sheet, which lists every booking made with it. */
    @Test fun aPassLineOpensItsPurchaseSheet() {
        val id = Id("gid://Sessions/Entitlement/e-1")
        val lines = BookingPayment.of(
            emptyList(),
            credit = BookingPayment.Credit(BookingPayment.Credit.Kind.Pass, "10-class pass", entitlementId = id),
            hasItems = true,
        ).chipLines(money)
        assertEquals(listOf("credit"), lines.map { it.id })
        assertEquals(BookedPaymentChipLine.Target.Entitlement(id), lines[0].target)
    }
}
