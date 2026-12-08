package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant

/** The home page's account card data: what `BusinessHomeAccount` keeps, leaves out and counts, as the web's card does. */
class BusinessHomeAccountTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    private val business = Id("gid://sessions/Business/1")
    private val now = Instant.parse("2026-11-26T12:00:00Z")

    private fun decode(raw: String): BusinessHomeAccount =
        json.decodeFromString(HomeAccountData.serializer(), raw).toHomeAccount(business, now)

    private val studio = """{"activityTypes": ["cycling.indoor"], "structures": ["class"], "hasPasses": true}"""

    /** A waitlist place, an offer or a cancelled one isn't a held night: the featured card keeps selling it. */
    @Test fun heldNightsAreTheConfirmedPlacesOnly() {
        val account = decode(
            """
            {"business": $studio, "me": {"upcoming": {"nodes": [
              {"id": "b1", "status": "confirmed", "session": {"id": "s1", "name": "Night", "startAt": "2026-11-28T03:00:00Z"}},
              {"id": "b2", "status": "waitlisted", "session": {"id": "s2", "name": "Night", "startAt": "2026-12-05T03:00:00Z"}},
              {"id": "b3", "status": "offered", "session": {"id": "s3", "name": "Night", "startAt": "2026-12-12T03:00:00Z"}},
              {"id": "b4", "status": "cancelled", "session": {"id": "s4", "name": "Night", "startAt": "2026-12-19T03:00:00Z"}}
            ]}}}
            """.trimIndent(),
        )
        assertEquals(setOf(Id("s1")), account.heldSessionIds)
    }

    @Test fun leadsWithTheNextPlaceAndItsSeats() {
        val account = decode(
            """
            {"business": $studio, "me": {"user": {"name": {"full": "Sam Ortiz"}, "avatar": {"url": "https://x/a.jpg"}},
             "upcoming": {"nodes": [
              {"id": "b1", "status": "cancelled", "session": {"id": "s1", "name": "Spin", "startAt": "2026-12-01T11:30:00Z"}},
              {"id": "b2", "status": "confirmed", "admissions": 3,
               "tickets": [{"spot": {"label": "B4"}}, {"spot": {"label": "B5"}}, {"spot": {"label": "B6"}}],
               "activity": {"id": "a1", "name": "Ride", "coverImage": {"url": "https://x/c.jpg", "thumbhash": "abc"}},
               "session": {"id": "s2", "name": null, "startAt": "2026-12-02T11:30:00Z",
                 "staff": [{"role": "assistant", "staffMember": {"name": {"full": "Kai"}}},
                           {"role": "instructor", "staffMember": {"name": {"full": "Maya Chen"}}}]}}
            ]}, "entitlements": []}}
            """,
        )
        assertEquals("Sam Ortiz", account.person.name)
        assertEquals("https://x/a.jpg", account.person.avatarUrl)
        val next = account.next!!
        assertEquals("b2", next.id.raw)
        assertEquals("Ride", next.title)
        assertEquals("Maya Chen", next.instructor)
        assertEquals(
            listOf(HomeAccountChip.Spot("B4"), HomeAccountChip.Spot("B5"), HomeAccountChip.More(1)),
            next.chips,
        )
    }

    @Test fun countsUnnamedTicketsAndTheWaitlist() {
        val tickets = HomeAccountBookingDto(Id("b"), "confirmed", admissions = 2)
        assertEquals(listOf(HomeAccountChip.Tickets(2)), tickets.chips())
        val single = HomeAccountBookingDto(Id("b"), "confirmed", admissions = 1, spot = HomeAccountSpotDto("12"))
        assertEquals(listOf(HomeAccountChip.Spot("12")), single.chips())
        val waitlisted = HomeAccountBookingDto(Id("b"), "offered", admissions = 2)
        assertEquals(listOf(HomeAccountChip.Waitlisted), waitlisted.chips())
    }

    @Test fun ranksMembershipsFirstAndSkipsMerchandise() {
        val account = decode(
            """
            {"business": $studio, "me": {"upcoming": {"nodes": []}, "entitlements": [
              {"id": "e0", "kind": "physical", "product": {"__typename": "PhysicalProduct", "name": "Socks"}},
              {"id": "e1", "kind": "pass", "creditsRemaining": 8, "expiresAt": "2027-01-01T00:00:00Z",
               "product": {"__typename": "Pass", "name": "10 Ride Pack", "sessionCount": 10, "featuredImage": {"url": "https://x/p.jpg"}}},
              {"id": "e3", "kind": "giftCard", "balanceRemaining": 2500, "product": {"__typename": "GiftCard", "name": "Gift card"}},
              {"id": "e2", "kind": "membership", "currentPeriodEnd": "2026-12-20T00:00:00Z",
               "product": {"__typename": "Membership", "name": "Unlimited", "sessionCount": null}}
            ]}}
            """,
        )
        assertEquals(listOf("e2", "e1", "e3"), account.entitlements.map { it.id.raw })
        assertNull(account.entitlements[0].counted)
        assertEquals(8 to 10, account.entitlements[1].counted)
        assertNull(account.next)
        assertTrue(account.showsPassBand)
        assertFalse(account.entitlements.any { it.billingIssue })
    }

    /** A declined renewal leads the wallet, ahead of a healthy membership, as on the web and iPhone. */
    @Test fun aDeclinedRenewalLeads() {
        val account = decode(
            """
            {"business": $studio, "me": {"upcoming": {"nodes": []}, "entitlements": [
              {"id": "e1", "kind": "membership", "currentPeriodEnd": "2026-12-20T00:00:00Z", "subscription": {"cancelsAt": null},
               "product": {"__typename": "Membership", "name": "Unlimited", "sessionCount": null}},
              {"id": "e2", "kind": "pass", "creditsRemaining": 3,
               "product": {"__typename": "Pass", "name": "5 Ride Pack", "sessionCount": 5}},
              {"id": "e3", "kind": "membership", "creditsRemaining": 4, "subscription": {"billingIssue": "cardDeclined"},
               "product": {"__typename": "Membership", "name": "8 a month", "sessionCount": 8}}
            ]}}
            """,
        )
        assertEquals(listOf("e3", "e1", "e2"), account.entitlements.map { it.id.raw })
        assertEquals(listOf(true, false, false), account.entitlements.map { it.billingIssue })
    }

    @Test fun anUnlimitedPassHasNoCountAndIsNeverUsedUp() {
        val account = decode(
            """
            {"business": $studio, "me": {"upcoming": {"nodes": []}, "entitlements": [
              {"id": "e1", "kind": "pass", "status": "active", "creditsRemaining": null, "expiresAt": "2027-01-01T00:00:00Z",
               "product": {"__typename": "Pass", "name": "30 days unlimited", "sessionCount": null}},
              {"id": "e2", "kind": "pass", "status": "active", "creditsRemaining": 3,
               "product": {"__typename": "Pass", "name": "5 Class Pack", "sessionCount": 5}}
            ]}}
            """,
        )
        val unlimited = account.entitlements.first { it.id.raw == "e1" }
        assertEquals(HomeEntitlementKind.Pass, unlimited.kind)
        assertTrue(unlimited.isUnlimitedPass)
        assertNull(unlimited.counted)
        val pack = account.entitlements.first { it.id.raw == "e2" }
        assertFalse(pack.isUnlimitedPass)
        assertEquals(3 to 5, pack.counted)
        assertTrue(pack.countIsOfTotal)
    }

    @Test fun aBalancePastThePassSizeIsNotCountedOutOfIt() {
        val account = decode(
            """
            {"business": $studio, "me": {"upcoming": {"nodes": []}, "entitlements": [
              {"id": "e1", "kind": "pass", "status": "active", "creditsRemaining": 4,
               "product": {"__typename": "Pass", "name": "Single Class", "sessionCount": 1}}
            ]}}
            """,
        )
        val pooled = account.entitlements.single()
        assertEquals(4 to 4, pooled.counted)
        assertFalse(pooled.countIsOfTotal)
    }

    @Test fun anUnlimitedPassIsReadFromWhatItHoldsNotTheProductAsItIsNow() {
        val account = decode(
            """
            {"business": $studio, "me": {"upcoming": {"nodes": []}, "entitlements": [
              {"id": "e1", "kind": "pass", "status": "active", "creditsRemaining": 7,
               "product": {"__typename": "Pass", "name": "Was a 10 pack", "sessionCount": null}},
              {"id": "e2", "kind": "pass", "status": "active", "creditsRemaining": null, "expiresAt": "2027-01-01T00:00:00Z",
               "product": {"__typename": "Pass", "name": "Was unlimited", "sessionCount": 10}}
            ]}}
            """,
        )
        // Sold as a 10 pack, then the product went unlimited: it still holds 7.
        val pack = account.entitlements.first { it.id.raw == "e1" }
        assertFalse(pack.isUnlimitedPass)
        assertEquals(7 to 7, pack.counted)
        assertFalse(pack.countIsOfTotal)
        // Sold unlimited, then the product became a 10 pack: still unlimited.
        assertTrue(account.entitlements.first { it.id.raw == "e2" }.isUnlimitedPass)
    }

    @Test fun cornerPrefersALiveChallengeHere() {
        val account = decode(
            """
            {"business": $studio, "me": {"upcoming": {"nodes": []}, "entitlements": [],
             "challengeRegistrations": {"nodes": [
              {"participant": {"attendedSessionCount": 7, "business": {"id": "gid://sessions/Business/2"}},
               "challenge": {"id": "c0", "name": "Elsewhere", "sessionCount": 5}, "progress": {"completedSessionCount": 1}},
              {"participant": {"attendedSessionCount": 7, "business": {"id": "gid://sessions/Business/1"}},
               "challenge": {"id": "c1", "name": "Ended", "endAt": "2026-11-01T00:00:00Z", "sessionCount": 5}, "progress": {"completedSessionCount": 1}},
              {"participant": {"attendedSessionCount": 7, "business": {"id": "gid://sessions/Business/1"}},
               "challenge": {"id": "c2", "name": "December 12", "endAt": "2026-12-31T00:00:00Z", "sessionCount": 12, "accentColor": "#ff5500"},
               "progress": {"completedSessionCount": 4}}
            ]}}}
            """,
        )
        val milestone = account.milestone!!
        assertEquals(HomeAccountMilestone.Source.Challenge(Id("c2"), "December 12", "#ff5500"), milestone.source)
        assertEquals(4, milestone.done)
        assertEquals(12, milestone.target)
        assertEquals(8, milestone.toGo)
    }

    @Test fun cornerFallsBackToTheNextLifetimeMilestone() {
        val account = decode(
            """
            {"business": $studio, "me": {"upcoming": {"nodes": [
               {"id": "b1", "status": "confirmed", "participant": {"attendedSessionCount": 4}, "activity": {"name": "Ride"},
                "session": {"id": "s1", "startAt": "2026-12-02T11:30:00Z"}}]},
             "entitlements": [{"id": "e1", "kind": "pass", "owner": {"attendedSessionCount": 7},
               "product": {"__typename": "Pass", "name": "Pack"}}]}}
            """,
        )
        val milestone = account.milestone!!
        assertEquals(HomeAccountMilestone.Source.Lifetime, milestone.source)
        assertEquals(7, milestone.done)
        assertEquals(10, milestone.target)
        assertFalse(milestone.complete)
    }

    /** A lapsed regular holds nothing and has nothing booked: their latest past place carries the count. */
    @Test fun lifetimeCountReadsTheirPastPlacesToo() {
        val account = decode(
            """
            {"business": $studio, "me": {"upcoming": {"nodes": []}, "entitlements": [],
             "recent": {"nodes": [{"id": "b9", "status": "confirmed", "participant": {"attendedSessionCount": 6},
               "session": {"id": "s9", "startAt": "2026-11-20T11:30:00Z"}}]}}}
            """,
        )
        val milestone = account.milestone!!
        assertEquals(HomeAccountMilestone.Source.Lifetime, milestone.source)
        assertEquals(6, milestone.done)
        assertEquals(10, milestone.target)
        assertEquals(milestone, account.lifetime)
    }

    /** A goal counts this Monday-start week's (or month's) confirmed places, past and upcoming, in the business's zone. */
    @Test fun aGoalCountsItsPeriodAndTakesTheCorner() {
        val account = decode(
            """
            {"business": $studio, "me": {"user": {"id": "u1"},
             "upcoming": {"nodes": [
               {"id": "b1", "status": "confirmed", "activity": {"name": "Ride"}, "session": {"id": "s1", "startAt": "2026-11-28T15:00:00Z"}},
               {"id": "b2", "status": "waitlisted", "activity": {"name": "Ride"}, "session": {"id": "s2", "startAt": "2026-11-29T15:00:00Z"}},
               {"id": "b3", "status": "confirmed", "activity": {"name": "Ride"}, "session": {"id": "s3", "startAt": "2026-12-01T15:00:00Z"}}]},
             "recent": {"nodes": [
               {"id": "b4", "status": "confirmed", "session": {"id": "s4", "startAt": "2026-11-24T15:00:00Z"}},
               {"id": "b5", "status": "cancelled", "session": {"id": "s5", "startAt": "2026-11-25T15:00:00Z"}},
               {"id": "b6", "status": "confirmed", "session": {"id": "s6", "startAt": "2026-11-21T15:00:00Z"}}]},
             "entitlements": []}}
            """,
        )
        assertEquals(Id("u1"), account.userId)
        val zone = java.time.ZoneId.of("America/Toronto")
        // Week of Mon Nov 23 – Sun Nov 29: b4 and b1 (b2 waitlisted, b5 cancelled, b6 the week before).
        val weekly = account.milestone(AttendanceGoal(3, GoalCadence.Week), zone, now)!!
        assertEquals(HomeAccountMilestone.Source.Goal(GoalCadence.Week), weekly.source)
        assertEquals(2, weekly.done)
        assertEquals(3, weekly.target)
        // November: b6, b4 and b1; b3 is December.
        assertEquals(3, account.milestone(AttendanceGoal(8, GoalCadence.Month), zone, now)!!.done)
        // No goal: the lifetime milestone stays.
        assertEquals(HomeAccountMilestone.Source.Lifetime, account.milestone(null, zone, now)!!.source)
    }

    @Test fun aGoalRoundTripsThroughItsStoredForm() {
        assertEquals("3:week", AttendanceGoalStore.encode(AttendanceGoal(3, GoalCadence.Week)))
        assertEquals(AttendanceGoal(8, GoalCadence.Month), AttendanceGoalStore.decode("8:month"))
        assertEquals(AttendanceGoal.MAX_COUNT, AttendanceGoalStore.decode("99:week")!!.count)
        assertNull(AttendanceGoalStore.decode("0:week"))
        assertNull(AttendanceGoalStore.decode(null))
    }

    @Test fun aMetTargetStopsAtItWithTheExtraBeside() {
        val met = HomeAccountMilestone(HomeAccountMilestone.Source.Lifetime, done = 11, target = 3)
        assertTrue(met.complete)
        assertEquals(3, met.shown)
        assertEquals(8, met.extra)
        assertEquals(0, met.toGo)
    }

    @Test fun aTheatreHasNoCornerAndAnEmptyOneIsTwoBands() {
        val account = decode(
            """
            {"business": {"activityTypes": ["theater"], "structures": ["session"]},
             "me": {"upcoming": {"nodes": []}, "entitlements": []}}
            """,
        )
        assertNull(account.milestone)
        assertFalse(account.showsPassBand)
        assertFalse(account.showsFooter)
    }

    @Test fun aBusinessWithNoActivityTypesPractisesWhenItRunsClasses() {
        assertTrue(PracticeActivities.practisedAt(emptyList(), listOf("class")))
        assertFalse(PracticeActivities.practisedAt(emptyList(), listOf("appointment")))
        assertFalse(PracticeActivities.practisedAt(listOf("health.massage"), listOf("class")))
        assertTrue(PracticeActivities.practisedAt(listOf("health.massage", "yoga"), emptyList()))
    }
}
