package website.sessions.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyParseTypedTest {
    @Test
    fun readsTheLastSeparatorAsDecimalOnlyBeforeOneOrTwoDigits() {
        val cases = mapOf(
            "25" to 2500,
            "5.50" to 550,
            "5,50" to 550,
            "5,5" to 550,
            "1,000" to 100_000,
            "1.000,50" to 100_050,
            "1,000.50" to 100_050,
            "1 000,50 \$" to 100_050,
            ".50" to 50,
        )
        for ((text, cents) in cases) assertEquals(text, cents, Money.parseTyped(text))
    }

    @Test
    fun readsNothingAsNull() {
        assertNull(Money.parseTyped(""))
        assertNull(Money.parseTyped("$"))
        assertNull(Money.parseTyped(","))
    }
}
