package website.sessions.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

class CodeDigitsTest {
    @Test fun keepsOnlyTheDigitsOfAPastedCode() {
        assertEquals("123456", codeDigits("123 456", 6))
        assertEquals("482731", codeDigits("Your code is 482-731.", 6))
    }

    @Test fun stopsAtTheLength() {
        assertEquals("123456", codeDigits("12345678", 6))
    }

    @Test fun refusesLetters() {
        assertEquals("", codeDigits("abc", 6))
    }
}
