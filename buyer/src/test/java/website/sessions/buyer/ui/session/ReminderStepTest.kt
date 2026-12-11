package website.sessions.buyer.ui.session

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.buyer.data.ReminderStep

/**
 * Go and Blueprint open the booked page's reminder step the same way, as iPhone's `ReminderStep(_:)`:
 * Turn on while the system can still ask, "Reminders on" once the app may notify, nothing once declined.
 */
class ReminderStepTest {
    @Test fun offeredWhileTheSystemCanStillAsk() {
        assertEquals(ReminderStep.Offered, reminderStepFor(PushReminderStatus.NotDetermined))
    }

    @Test fun onWhenNotificationsAreAlreadyAllowed() {
        assertEquals(ReminderStep.On, reminderStepFor(PushReminderStatus.Granted))
    }

    @Test fun noneWhenDeclinedOrTheAppSendsNoPush() {
        assertNull(reminderStepFor(PushReminderStatus.Declined))
        assertNull(reminderStepFor(null))
    }
}
