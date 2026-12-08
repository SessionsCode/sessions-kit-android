package website.sessions.core.push

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PushMessageTest {
    @Test fun readsEveryStaffKey() {
        val message = PushMessage.from(
            mapOf(
                "title" to "New booking",
                "subtitle" to "Yoga Flow",
                "body" to "Ana booked 2 spots",
                "kind" to "bookingConfirmed",
                "businessHandle" to "studio",
                "sessionId" to "gid://sessions/Session/1",
            ),
        )
        assertEquals(
            PushMessage(
                title = "New booking",
                subtitle = "Yoga Flow",
                body = "Ana booked 2 spots",
                kind = "bookingConfirmed",
                businessHandle = "studio",
                sessionId = "gid://sessions/Session/1",
            ),
            message,
        )
    }

    @Test fun blankKeysAreAbsent() {
        val message = PushMessage.from(mapOf("title" to "Spot open", "subtitle" to "", "url" to " "))!!
        assertNull(message.subtitle)
        assertNull(message.url)
    }

    @Test fun fallsBackToTheNotificationPayload() {
        val message = PushMessage.from(emptyMap(), fallbackTitle = "Hello", fallbackBody = "World")!!
        assertEquals("Hello", message.title)
        assertEquals("World", message.body)
    }

    @Test fun noTitleIsNoNotification() {
        assertNull(PushMessage.from(mapOf("body" to "orphan")))
    }

    @Test fun configNeedsEveryValue() {
        assertTrue(PushConfig("p", "a", "k", "s").isConfigured)
        assertFalse(PushConfig("p", "a", "", "s").isConfigured)
    }
}
