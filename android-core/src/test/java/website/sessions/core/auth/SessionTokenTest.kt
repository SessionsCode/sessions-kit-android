package website.sessions.core.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class SessionTokenTest {
    private fun jwt(payload: String): String {
        val encode = { part: String -> Base64.getUrlEncoder().withoutPadding().encodeToString(part.toByteArray()) }
        return encode("""{"alg":"HS256"}""") + "." + encode(payload) + ".signature"
    }

    @Test
    fun readsTheSubjectAndExpiry() {
        val token = jwt("""{"sub":"user_1","exp":1700000000,"jti":"sess_1"}""")
        assertEquals("user_1", SessionToken.subject(token))
        assertEquals(1_700_000_000_000L, SessionToken.expiresAtMillis(token))
    }

    @Test
    fun aTokenWithoutASubjectOrNotAJwtHasNone() {
        assertNull(SessionToken.subject(jwt("""{"exp":1700000000}""")))
        assertNull(SessionToken.subject("not-a-token"))
        assertNull(SessionToken.subject(""))
    }
}
