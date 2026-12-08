package website.sessions.buyer.ui.leagues

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The same cases as the web's `leagueFixtureLabel` tests. */
class LeagueFixtureLabelTest {
    private val none = LeagueFixtureLabel(null, null)

    @Test fun readsTheRoundAndTheCourtTheLeagueSyncWrites() {
        assertEquals(LeagueFixtureLabel("Week 6", "Double Gym B"), LeagueFixtureLabel.of("Week 6 · Double Gym B"))
    }

    @Test fun keepsACourtThatHasTheSeparatorInItWhole() {
        assertEquals(LeagueFixtureLabel("Playoffs", "Gym · North"), LeagueFixtureLabel.of("Playoffs · Gym · North"))
    }

    @Test fun readsANumberedRoundWithNoCourt() {
        assertEquals(LeagueFixtureLabel("Week 6", null), LeagueFixtureLabel.of("Week 6"))
        assertEquals(LeagueFixtureLabel("Semaine 4", null), LeagueFixtureLabel.of("Semaine 4"))
    }

    @Test fun saysNothingForANameItCannotPlace() {
        assertEquals(none, LeagueFixtureLabel.of("Final"))
        assertEquals(none, LeagueFixtureLabel.of("Gym A"))
        // ASCII digits only, as the web and iPhone read a round number.
        assertEquals(none, LeagueFixtureLabel.of("Week ６"))
        assertEquals(none, LeagueFixtureLabel.of("Match"))
        assertEquals(none, LeagueFixtureLabel.of(""))
        assertEquals(none, LeagueFixtureLabel.of(null))
    }

    @Test fun joinsTheVenueAndTheCourtFromTheName() {
        assertEquals(
            "Lycée Claudel High School\u00A0· Double Gym B",
            LeagueFixtureLabel.where(venue = "Lycée Claudel High School", name = "Week 2 · Double Gym B"),
        )
    }

    @Test fun drawsWhicheverPartThereIs() {
        assertEquals("Rec Centre", LeagueFixtureLabel.where(venue = "Rec Centre", name = "Week 2"))
        assertEquals("Gym B", LeagueFixtureLabel.where(venue = null, name = "Week 2 · Gym B"))
        assertNull(LeagueFixtureLabel.where(venue = null, name = null))
    }

    @Test fun groupsConsecutiveFixturesSharingARound() {
        val runs = LeagueFixtureLabel.roundRuns(
            listOf("Week 1 · Gym A", "Week 1 · Gym B", "Final", "Week 2 · Gym A", "Week 1 · Gym C"),
        )
        assertEquals(
            listOf(
                LeagueFixtureLabel.RoundRun("Week 1", 0..1),
                LeagueFixtureLabel.RoundRun("Week 2", 3..3),
                LeagueFixtureLabel.RoundRun("Week 1", 4..4),
            ),
            runs,
        )
        assertEquals(emptyList<LeagueFixtureLabel.RoundRun>(), LeagueFixtureLabel.roundRuns(listOf("Lions vs Tigers", null)))
    }
}
