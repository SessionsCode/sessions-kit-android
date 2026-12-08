package website.sessions.buyer.data

import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.core.model.Id
import java.time.Instant

/** Which included challenges make the checkout offer a leaderboard name. */
class ProductLeaderboardAliasTest {
    private fun challenge(enabled: Boolean, display: String?) = IncludedChallengeDto(
        id = Id("c1"),
        name = "SUNRISE WEEK",
        sessionCount = 7,
        endAt = Instant.parse("2026-12-31T12:00:00Z"),
        url = ResourceUrlDto("https://go.sessions.website/@demo/challenges/sunrise-week"),
        leaderboardEnabled = enabled,
        leaderboardNameDisplay = display,
    )

    private fun asks(vararg challenges: IncludedChallengeDto) =
        ProductDto(typename = "Pass", id = Id("p1"), name = "Ten-class pass", challenges = challenges.toList())
            .toProduct()
            .challenges
            .map { it.asksForAlias }

    @Test fun aBoardThatShowsChosenNamesAsksForOne() {
        assertEquals(listOf(true), asks(challenge(enabled = true, display = "ALIAS")))
    }

    @Test fun aBoardThatNamesMembersItselfDoesNot() {
        assertEquals(listOf(false), asks(challenge(enabled = true, display = "FIRST_NAME")))
    }

    @Test fun aSwitchedOffBoardDoesNot() {
        assertEquals(listOf(false), asks(challenge(enabled = false, display = "ALIAS")))
    }

    @Test fun aDocumentThatDoesNotSelectTheBoardDoesNot() {
        assertEquals(listOf(false), asks(challenge(enabled = false, display = null)))
    }
}
