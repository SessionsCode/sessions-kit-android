package website.sessions.kit

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.data.CurrentUser
import website.sessions.core.model.Id

/** `onSignIn` hears a sign-in, never a kept session resuming at launch. */
class SignInsTest {
    private val casey = CurrentUser(Id("user_1"), "Casey", "casey@example.com")
    private val signedIn = AppPhase.SignedIn(casey)

    @Test fun aResumedSessionIsNoSignIn() = runTest {
        assertEquals(emptyList<SessionsUser>(), signInsOf(flowOf(AppPhase.Launching, signedIn)).toList())
    }

    @Test fun signingInIsOne() = runTest {
        assertEquals(
            listOf(SessionsUser("user_1", "casey@example.com", "Casey")),
            signInsOf(flowOf(AppPhase.Launching, AppPhase.Anonymous, signedIn)).toList(),
        )
    }

    @Test fun eachSignInAfterASignOutCounts() = runTest {
        val phases = flowOf(AppPhase.Launching, signedIn, AppPhase.Anonymous, signedIn, AppPhase.Anonymous, signedIn)
        assertEquals(2, signInsOf(phases).toList().size)
    }
}
