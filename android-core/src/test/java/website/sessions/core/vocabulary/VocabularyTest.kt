package website.sessions.core.vocabulary

import org.junit.Assert.assertEquals
import org.junit.Test

/** The admission noun, the same cases the web and Swift resolvers hold. */
class VocabularyTest {
    @Test fun aCoachedClassAdmitsPeople() {
        val boxingClass = Vocabulary.resolve(listOf("class"), listOf("boxing"))
        assertEquals(VocabularyTerm.Coach, boxingClass.staff)
        assertEquals(VocabularyTerm.Person, boxingClass.admission)
        assertEquals(VocabularyTerm.Person, Vocabulary.resolve(listOf("class"), listOf("tennis")).admission)
    }

    @Test fun aCoachedBookingOrGameAdmitsPlayers() {
        assertEquals(VocabularyTerm.Player, Vocabulary.resolve(listOf("appointment"), listOf("tennis")).admission)
        assertEquals(VocabularyTerm.Player, Vocabulary.resolve(listOf("booking"), listOf("tennis")).admission)
        assertEquals(VocabularyTerm.Player, Vocabulary.resolve(listOf("league"), listOf("soccer")).admission)
    }

    @Test fun aBusinessThatRunsAnyClassesAdmitsPeople() {
        // A boxing gym that also books personal training.
        assertEquals(VocabularyTerm.Person, Vocabulary.resolve(listOf("class", "appointment"), listOf("boxing")).admission)
        // Court bookings and league games, no classes.
        assertEquals(VocabularyTerm.Player, Vocabulary.resolve(listOf("booking", "league"), listOf("tennis")).admission)
    }

    @Test fun anUncoachedClassAdmitsPeople() {
        assertEquals(VocabularyTerm.Person, Vocabulary.resolve(listOf("class"), listOf("yoga")).admission)
    }
}
