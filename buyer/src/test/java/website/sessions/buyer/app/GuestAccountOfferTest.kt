package website.sessions.buyer.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.buyer.data.GuestBuyer
import website.sessions.buyer.ui.auth.SignInViewModel
import website.sessions.core.auth.CodeSignIn
import website.sessions.core.auth.PasskeyCreateCeremony
import website.sessions.core.auth.PasskeyOfferMemory
import website.sessions.core.auth.PasskeySignInCeremony
import website.sessions.core.auth.SignInBackend
import website.sessions.core.auth.SignInFlow
import website.sessions.core.auth.SignUpPasskeyChallenge
import website.sessions.core.graphql.OperationError
import website.sessions.core.util.UiText

/** The account a guest is offered on their confirmation, and the sign-in sheet it opens. */
@OptIn(ExperimentalCoroutinesApi::class)
class GuestAccountOfferTest {
    private val guestBuyer = GuestBuyer(siteKey = null, name = "  Sam Lee ", email = " sam@example.com ")

    @Test fun onlyAGuestCompletionIsOffered() {
        val guest = CompletedGuest.of(asGuest = true, buyer = guestBuyer)
        assertEquals(CompletedGuest("sam@example.com", "Sam Lee"), guest)
        // Checked out signed in: no offer.
        assertNull(CompletedGuest.of(asGuest = false, buyer = guestBuyer))
        assertNull(CompletedGuest.of(asGuest = true, buyer = null))
        // A guest who gave no name sends none — never an invented one.
        assertEquals(CompletedGuest("sam@example.com", null), CompletedGuest.of(true, guestBuyer.copy(name = "  ")))

        assertTrue(GuestAccountOffer.shows(guest, signedIn = false))
        assertFalse(GuestAccountOffer.shows(null, signedIn = false))
    }

    @Test fun theOfferLeavesOnceSignedIn() {
        val guest = CompletedGuest("sam@example.com", "Sam Lee")
        assertTrue(GuestAccountOffer.shows(guest, signedIn = false))
        assertFalse(GuestAccountOffer.shows(guest, signedIn = true))
    }

    @Test fun createAccountSendsTheCodeThenOpensTheCodeStep() = runTest {
        val sent = mutableListOf<Pair<String, String?>>()
        val gate = CompletableDeferred<Unit>()
        val intents = mutableListOf<SignInIntent>()
        val offer = GuestAccountOffer(
            TestScope(UnconfinedTestDispatcher(testScheduler)),
            send = { email, name ->
                sent += email to name
                gate.await()
                emptyList()
            },
            requestSignIn = { intents += it },
        )

        offer.start(CompletedGuest("sam@example.com", "Sam Lee"), "Juniper Line", "https://cdn.test/juniper.png")
        // The code is on its way: the card spins, and a second tap sends nothing more.
        assertTrue(offer.busy.value)
        offer.start(CompletedGuest("sam@example.com", "Sam Lee"), "Juniper Line", null)
        assertEquals(listOf("sam@example.com" to "Sam Lee"), sent)
        assertTrue(intents.isEmpty())

        gate.complete(Unit)
        assertFalse(offer.busy.value)
        assertEquals(
            listOf(SignInIntent.CreateAccount("sam@example.com", "Sam Lee", "Juniper Line", "https://cdn.test/juniper.png", sendError = null)),
            intents,
        )
    }

    @Test fun aRefusedCodeOpensTheSheetWithTheReason() = runTest {
        val intents = mutableListOf<SignInIntent>()
        val offer = GuestAccountOffer(
            TestScope(UnconfinedTestDispatcher(testScheduler)),
            send = { _, _ -> listOf(OperationError(message = "Too many codes")) },
            requestSignIn = { intents += it },
        )
        offer.start(CompletedGuest("sam@example.com", null), "Juniper Line", null)
        val intent = intents.single() as SignInIntent.CreateAccount
        assertEquals(UiText.Raw("Too many codes"), intent.sendError)
        assertNull(intent.name)
        assertFalse(offer.busy.value)
    }

    @Test fun theSheetOpensOnTheCreateAccountCodeStepForTheGuest() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val backend = RecordingBackend()
            val vm = SignInViewModel(backend, NoOffers)
            val intent = SignInIntent.CreateAccount("sam@example.com", "Sam Lee", "Juniper Line", null)
            vm.prepare(intent)
            val state = vm.flow.state.value
            assertEquals(SignInFlow.Step.Code, state.step)
            assertEquals(SignInFlow.Mode.CreateAccount, state.mode)
            assertEquals("sam@example.com", state.email)
            // Opened on the code already sent: nothing goes out again.
            assertTrue(backend.calls.isEmpty())

            // Recomposing (or rotating) with the same raise keeps what was typed.
            vm.flow.setCode("12")
            vm.prepare(intent)
            assertEquals("12", vm.flow.state.value.code)

            // The next ordinary sign-in starts fresh, not on the guest's code step.
            vm.prepare(SignInIntent.Account)
            assertEquals(SignInFlow.Step.Email, vm.flow.state.value.step)
            assertEquals(SignInFlow.Mode.SignIn, vm.flow.state.value.mode)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private object NoOffers : PasskeyOfferMemory {
        override fun declinedAt(): Long? = null
        override fun rememberDeclined(at: Long) = Unit
    }

    private class RecordingBackend : SignInBackend {
        val calls = mutableListOf<String>()
        override suspend fun requestMagicCode(email: String): List<OperationError> = emptyList<OperationError>().also { calls += "signIn:$email" }
        override suspend fun createAccount(email: String, name: String?): List<OperationError> = emptyList<OperationError>().also { calls += "createAccount:$email" }
        override suspend fun startSignUpPasskey(email: String, name: String?): SignUpPasskeyChallenge = error("unused")
        override suspend fun finishSignUpPasskey(token: String, credential: String): String = error("unused")
        override suspend fun redeemCode(email: String, code: String, passkey: String?): CodeSignIn = error("unused")
        override suspend fun beginPasskeySignIn(email: String?): PasskeySignInCeremony = error("unused")
        override suspend fun beginPasskeyCreate(): PasskeyCreateCeremony = error("unused")
    }
}
