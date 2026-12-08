package website.sessions.buyer.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.model.Id
import website.sessions.core.model.InstantIso8601Serializer
import java.time.Instant

/** The same cases as the iOS `AppointmentTests.swift`. */
class AppointmentPricingTest {
    private fun activity(mode: BookableActivity.PricingMode, pricePerIncrement: Int = 0) = BookableActivity(
        id = Id("a1"), name = "Massage", description = null, imageUrl = null, businessId = Id("b"), businessName = "Studio",
        stripePublishableKey = "pk_test", requiresApproval = true, acceptsTips = true, pricingMode = mode,
        incrementMinutes = 15, minIncrements = 2, pricePerIncrement = pricePerIncrement,
        services = listOf(
            BookableService(Id("thirty"), "30 min", null, 5500, 30, isAddOn = false),
            BookableService(Id("sixty"), "60 min", null, 9000, 60, isAddOn = false),
            BookableService(Id("hot"), "Hot stones", null, 2000, 15, isAddOn = true),
        ),
        practitioners = emptyList(), locationName = null, creditOptions = emptyList(), blocks = emptyList(),
    )

    @Test fun addsUpServices() {
        val a = activity(BookableActivity.PricingMode.Services)
        assertEquals(45, AppointmentPricing.durationMinutes(a, Id("thirty"), setOf(Id("hot"))))
        assertEquals(7500, AppointmentPricing.basePrice(a, Id("thirty"), setOf(Id("hot"))))
        assertEquals("From $55", AppointmentPricing.summary(a) { "$" + it / 100 })
    }

    @Test fun durationModeUsesTheMinimumSpan() {
        val a = activity(BookableActivity.PricingMode.Duration, pricePerIncrement = 2000)
        assertEquals(30, AppointmentPricing.durationMinutes(a, null, emptySet()))
        assertEquals(4000, AppointmentPricing.basePrice(a, null, emptySet()))
        assertEquals("$20 per 15 min", AppointmentPricing.summary(a) { "$" + it / 100 })
    }

    @Test fun countsTheIncrementsABookingOccupies() {
        val services = activity(BookableActivity.PricingMode.Services)
        // 30 minutes on 15-minute slots: two increments; 45 rounds to three, 75 to five.
        assertEquals(2, AppointmentPricing.increments(services, Id("thirty"), emptySet()))
        assertEquals(3, AppointmentPricing.increments(services, Id("thirty"), setOf(Id("hot"))))
        assertEquals(5, AppointmentPricing.increments(services, Id("sixty"), setOf(Id("hot"))))
        // No services and no end sent: the shortest allowed run.
        assertEquals(2, AppointmentPricing.increments(activity(BookableActivity.PricingMode.Duration), null, emptySet()))
    }

    @Test fun aPassSpendsItsCostForEveryIncrement() {
        // A length-priced booking runs at least `minIncrements`: two here, five on a longer one.
        val short = activity(BookableActivity.PricingMode.Duration, pricePerIncrement = 2000)
        val long = short.copy(minIncrements = 5)
        val pass = BookingCreditOption(Id("e1"), "10 visits", creditsRemaining = 4)
        assertTrue(pass.covers(AppointmentPricing.increments(short, null, emptySet())))
        assertEquals(false, pass.covers(AppointmentPricing.increments(long, null, emptySet())))
        assertEquals("10 visits · uses 2 of 4 left", pass.label(AppointmentPricing.increments(short, null, emptySet())))
        val pricey = pass.copy(creditCost = 2)
        assertTrue(pricey.covers(2))
        assertEquals(false, pricey.covers(3))
    }

    /** The app's own `Json` settings, from `AppContainer`, which don't encode defaults. */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
        serializersModule = SerializersModule { contextual(Instant::class, InstantIso8601Serializer) }
    }

    @Test fun appointmentLinesNameTheBuyer() {
        val activity = BookableActivity(
            id = Id("a1"), name = "Massage", description = null, imageUrl = null, businessId = Id("b"), businessName = "Studio",
            stripePublishableKey = null, requiresApproval = false, acceptsTips = false,
            pricingMode = BookableActivity.PricingMode.Duration, incrementMinutes = 30, minIncrements = 1, pricePerIncrement = 0,
            services = emptyList(), practitioners = emptyList(), locationName = null, creditOptions = emptyList(), blocks = emptyList(),
        )
        val selection = AppointmentSelection(activity, Instant.parse("2026-09-18T14:00:00Z"), null, null, null, null)
        val encoded = json.encodeToString(AppointmentInput.serializer(), selection.input(null))
        assertTrue(encoded, encoded.contains(""""participant":{"self":true}"""))
    }

    @Test fun namesTheLonePractitionerOnlyOnAStaffFulfilledActivity() {
        val withLee = activity(BookableActivity.PricingMode.Duration)
            .copy(practitioners = listOf(Practitioner(Id("m1"), "Dr. Lee", null)))
        fun staffMemberSent(a: BookableActivity): Boolean {
            val selection = AppointmentSelection(a, Instant.parse("2026-09-18T14:00:00Z"), null, null, null, null)
            return json.encodeToString(AppointmentInput.serializer(), selection.input(null)).contains(""""staffMember":"m1"""")
        }
        assertTrue(staffMemberSent(withLee.copy(fulfilledBy = "staff")))
        // A room that lists an instructor is still the room's schedule:
        // naming them makes checkout refuse the booking.
        assertEquals(false, staffMemberSent(withLee.copy(fulfilledBy = "facility")))
    }
}

/** The same cases as the iOS `nextAvailableOffersALaterOpenDayInTheLoadedWeekFirst`. */
class AppointmentSlotsTest {
    private val zone = java.time.ZoneId.of("America/Toronto")
    private fun at(day: Int, hour: Int) = java.time.LocalDateTime.of(2026, 11, day, hour, 0).atZone(zone).toInstant()
    private fun slot(start: Instant) = BookingSlot(start, start.plusSeconds(1_800), null, null)
    private fun day(d: Int) = java.time.LocalDate.of(2026, 11, d)

    @Test fun nextAvailableOffersALaterOpenDayInTheLoadedWeekFirst() {
        val loaded = listOf(slot(at(14, 9)), slot(at(19, 10)), slot(at(18, 15)))
        val afterWindow = at(25, 9)
        // Monday the 16th has nothing: the 18th, open in the strip, comes before the server's next.
        assertEquals(at(18, 15), AppointmentSlots.nextOpening(day(16), loaded, afterWindow, zone))
        // An opening earlier in the strip, or later the same day, isn't "next".
        assertEquals(at(18, 15), AppointmentSlots.nextOpening(day(14), loaded, afterWindow, zone))
        // Nothing left in the week: the server's opening past it.
        assertEquals(afterWindow, AppointmentSlots.nextOpening(day(19), loaded, afterWindow, zone))
        assertEquals(null, AppointmentSlots.nextOpening(day(19), loaded, null, zone))
    }
}
