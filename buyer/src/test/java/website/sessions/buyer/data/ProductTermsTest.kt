package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** The same cases as the iOS `productTerms…` tests in `CheckoutAndFilterTests.swift`. */
class ProductTermsTest {
    private val toronto = ZoneId.of("America/Toronto")
    private val now = Instant.parse("2026-10-17T16:00:00Z")

    /** The patterns Android's `getBestDateTimePattern` gives these skeletons, per locale. */
    private val patterns = mapOf(
        Locale.US to mapOf("MMMMd" to "MMMM d", "yMMMMd" to "MMMM d, y"),
        Locale.CANADA_FRENCH to mapOf("MMMMd" to "d MMMM", "yMMMMd" to "d MMMM y"),
    )
    private val best: (Locale, String) -> String = { locale, skeleton -> patterns.getValue(locale).getValue(skeleton) }

    private fun pass(
        sessionCount: Int = 7,
        expiresAt: Instant? = null,
        expiresAfterValue: Int? = null,
        saleEndsAt: Instant? = null,
        coveredActivities: List<String>? = null,
        memberPrices: List<MemberPrice> = emptyList(),
        challenges: List<IncludedChallenge> = emptyList(),
        fromFirstSession: Boolean = false,
    ) = Product(
        id = website.sessions.core.model.Id("p1"),
        kind = ProductKind.Pass,
        name = "Harbour Yoga Sunrise Week",
        description = null,
        imageUrl = null,
        stripePublishableKey = null,
        priceSubunits = 9900,
        effectivePriceSubunits = 9900,
        sessionCount = sessionCount,
        billingInterval = null,
        billingCount = null,
        sessionsAccumulate = false,
        soldOut = false,
        expiresAfterValue = expiresAfterValue,
        expiresAfterUnit = expiresAfterValue?.let { "months" },
        expiryCountsFromFirstSession = fromFirstSession,
        fulfillmentInstructions = null,
        requiresRecurringConsent = false,
        expiresAt = expiresAt,
        saleEndsAt = saleEndsAt,
        coveredActivities = coveredActivities,
        challenges = challenges,
        memberPrices = memberPrices,
    )

    @Test fun listsTheSunriseWeekPassTermsInBusinessTime() {
        val rows = productTermsRows(
            pass(
                expiresAt = Instant.parse("2026-11-01T03:59:00Z"),
                saleEndsAt = Instant.parse("2026-10-25T03:59:00Z"),
                coveredActivities = listOf("Sunrise Week"),
                memberPrices = listOf(
                    MemberPrice("8x members", MemberPriceMode.Fixed, 1000),
                    MemberPrice("4x members", MemberPriceMode.Fixed, 2000),
                ),
            ),
            toronto,
            now,
            locale = Locale.US,
            bestPattern = best,
        )

        assertEquals(
            listOf("Expiry", "Sign-up closes", "Good for", "Guests", "4x members", "8x members"),
            rows.map { it.label },
        )
        // 23:59 on Oct 31 in Ottawa is already Nov 1 in UTC.
        assertEquals(true, rows[0].value.endsWith("31"))
        assertEquals(true, rows[1].value.endsWith("24"))
        assertEquals("Sunrise Week", rows[2].value)
        assertEquals(true, rows[4].value.contains("20"))
    }

    @Test fun skipsAClosedSaleAndStatesARelativeExpiry() {
        val rows = productTermsRows(
            pass(sessionCount = 1, expiresAfterValue = 6, saleEndsAt = now.minusSeconds(60)),
            toronto,
            now,
            locale = Locale.US,
            bestPattern = best,
        )

        assertEquals(listOf(TermRow("Expiry", "6 months after purchase")), rows)
    }

    @Test fun countsAFirstSessionClockFromTheFirstClass() {
        val rows = productTermsRows(pass(sessionCount = 1, expiresAfterValue = 1, fromFirstSession = true), toronto, now)

        assertEquals(listOf(TermRow("Expiry", "1 month after your first class")), rows)
    }

    @Test
    fun leadsWithTheChallengeThePassComesWith() {
        val rows = productTermsRows(
            pass(
                challenges = listOf(
                    IncludedChallenge(
                        name = "SUNRISE WEEK",
                        sessionCount = 7,
                        endsAt = Instant.parse("2026-10-31T16:00:00Z"),
                        url = "https://go.sessions.website/@harbour-yoga/challenges/sunrise-week",
                    ),
                ),
            ),
            toronto,
            now,
            locale = Locale.US,
            bestPattern = best,
        )
        assertEquals(
            TermRow("Challenge", "SUNRISE WEEK", "Included. Attend 7 sessions by October 31 to complete it."),
            rows.first(),
        )
    }

    @Test
    fun writesDatesInTheLocalesOwnOrder() {
        assertEquals("31 octobre", termDate(Instant.parse("2026-10-31T16:00:00Z"), toronto, now, Locale.CANADA_FRENCH, best))
        assertEquals("4 janvier 2027", termDate(Instant.parse("2027-01-04T16:00:00Z"), toronto, now, Locale.CANADA_FRENCH, best))
        assertEquals("January 4, 2027", termDate(Instant.parse("2027-01-04T16:00:00Z"), toronto, now, Locale.US, best))
    }
}
