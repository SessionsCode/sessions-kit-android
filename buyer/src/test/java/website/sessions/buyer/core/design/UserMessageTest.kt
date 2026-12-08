package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.core.graphql.GraphQlError
import website.sessions.core.graphql.GraphQlException
import java.io.IOException

/** Only a server's own message reaches a failure toast; technical text never does. */
class UserMessageTest {
    @Test fun graphQlErrorsShowTheFirstMessage() {
        val error = GraphQlException.GraphQlErrors(
            listOf(GraphQlError("This membership has already ended"), GraphQlError("second")),
        )
        assertEquals("This membership has already ended", error.sessionsUserMessage())
    }

    @Test fun userFacingExceptionsShowTheirMessage() {
        assertEquals("Card is in use", UserFacingException("Card is in use").sessionsUserMessage())
    }

    @Test fun technicalErrorsShowNothing() {
        assertNull(GraphQlException.Transport(IOException("Unable to resolve host")).sessionsUserMessage())
        assertNull(GraphQlException.HttpStatus(500, "<html>").sessionsUserMessage())
        assertNull(GraphQlException.Decoding("Unexpected JSON token").sessionsUserMessage())
        assertNull(IllegalStateException("boom").sessionsUserMessage())
        assertNull(GraphQlException.GraphQlErrors(listOf(GraphQlError("  "))).sessionsUserMessage())
    }
}
