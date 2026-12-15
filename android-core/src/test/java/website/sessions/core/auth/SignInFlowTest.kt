package website.sessions.core.auth

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import website.sessions.core.design.SignInProblem
import website.sessions.core.graphql.OperationError
import website.sessions.core.model.Id

@OptIn(ExperimentalCoroutinesApi::class)
class SignInFlowTest {
    private class FakeBackend : SignInBackend {
        val calls = mutableListOf<String>()
        var hasPasskey: Boolean? = false
        var redeemedPasskey: String? = null
        var finishSignInErrors: List<OperationError> = emptyList()
        var passkeysCreated = 0

        override suspend fun requestMagicCode(email: String): List<OperationError> {
            calls += "signIn:$email"
            return emptyList()
        }

        override suspend fun createAccount(email: String, name: String?): List<OperationError> {
            calls += "createAccount:$email:$name"
            return emptyList()
        }

        override suspend fun startSignUpPasskey(email: String, name: String?): SignUpPasskeyChallenge {
            calls += "startSignUpPasskey:$email"
            return SignUpPasskeyChallenge(options = """{"challenge":"c"}""", token = "ceremony")
        }

        override suspend fun finishSignUpPasskey(token: String, credential: String): String {
            calls += "finishSignUpPasskey:$token:$credential"
            return "sealed-passkey"
        }

        override suspend fun redeemCode(email: String, code: String, passkey: String?): CodeSignIn {
            calls += "redeem:$email:$code"
            redeemedPasskey = passkey
            return CodeSignIn(AuthSession("jwt", Id("usr_1")), hasPasskey)
        }

        override suspend fun beginPasskeySignIn(email: String?): PasskeySignInCeremony {
            calls += "beginPasskeySignIn:$email"
            return object : PasskeySignInCeremony {
                override val options = """{"challenge":"c","rpId":"sessions.test"}"""
                override suspend fun finish(credential: String): AuthSession {
                    if (finishSignInErrors.isNotEmpty()) throw AuthException(finishSignInErrors)
                    return AuthSession("jwt", Id("usr_1"))
                }
            }
        }

        override suspend fun beginPasskeyCreate(): PasskeyCreateCeremony {
            calls += "beginPasskeyCreate"
            return object : PasskeyCreateCeremony {
                override val options = """{"challenge":"c"}"""
                override suspend fun finish(credential: String, name: String?) {
                    passkeysCreated++
                }
            }
        }
    }

    private class FakeAuthenticator : PasskeyAuthenticator {
        var cancel = false
        var fail = false
        val signals = mutableListOf<Pair<String, String>>()

        override suspend fun assert(requestJson: String): String {
            if (cancel) throw PasskeyCancelled()
            return """{"id":"cred-1","response":{}}"""
        }

        override suspend fun register(optionsJson: String): String {
            if (cancel) throw PasskeyCancelled()
            if (fail) throw IllegalStateException("authenticator broke")
            return """{"id":"cred-new"}"""
        }

        override suspend fun signalUnknownCredential(rpId: String, credentialId: String) {
            signals += rpId to credentialId
        }
    }

    private class FakeOffers(var at: Long? = null) : PasskeyOfferMemory {
        override fun declinedAt() = at
        override fun rememberDeclined(at: Long) {
            this.at = at
        }
    }

    private val messages = SignInFlow.Messages(invalidEmail = 1, codeLength = 2, sendFailed = 3, codeFailed = 4)
    private val now = 1_000_000_000_000L

    private fun TestScope.flow(backend: SignInBackend, offers: PasskeyOfferMemory = FakeOffers()) =
        SignInFlow(TestScope(UnconfinedTestDispatcher(testScheduler)), backend, offers, messages, now = { now })

    private fun SignInFlow.enterCode() {
        setCode("123456")
    }

    private fun SignInFlow.startNewAccount() {
        showCreateAccount()
        setName("Casey")
        setEmail("casey@example.com")
        createAccount()
    }

    @Test
    fun withPasskeysOffNothingOffersOne() = runTest {
        // Sessions Kit, in a business's own app: the email step arms no autofill, a new
        // account's code step has no passkey card, and a code sign-in skips the offer.
        val backend = FakeBackend()
        val flow = SignInFlow(TestScope(UnconfinedTestDispatcher(testScheduler)), backend, FakeOffers(), messages, allowsPasskeys = false, now = { now })
        flow.armAutofill()
        assertNull(flow.state.value.autofillOptions)
        assertFalse(backend.calls.any { it.startsWith("beginPasskeySignIn") })

        flow.startNewAccount()
        assertFalse(flow.state.value.offersSignUpPasskey)

        flow.backToEmail()
        flow.showSignIn()
        flow.setEmail("casey@example.com")
        flow.sendCode()
        flow.enterCode()
        var signedIn = false
        flow.verifyCode { signedIn = true }
        assertTrue(signedIn)
        assertEquals(SignInFlow.Step.Code, flow.state.value.step)

        flow.reset()
        assertFalse(flow.state.value.passkeysAllowed)
    }

    @Test
    fun createAccountGoesStraightToTheCodeWithThePasskeyCard() = runTest {
        val backend = FakeBackend()
        val flow = flow(backend)
        flow.startNewAccount()

        assertEquals(SignInFlow.Step.Code, flow.state.value.step)
        assertTrue(flow.state.value.offersSignUpPasskey)
        assertNull(flow.state.value.signUpPasskey)
        assertTrue("createAccount:casey@example.com:Casey" in backend.calls)
        assertFalse(backend.calls.any { it.startsWith("signIn:") })
    }

    @Test
    fun aPasskeyMadeOnTheCodeStepIsSentWithTheCode() = runTest {
        val backend = FakeBackend()
        val flow = flow(backend)
        flow.startNewAccount()
        flow.setCode("12")
        flow.createSignUpPasskey(FakeAuthenticator())

        // Still the code step, digits kept: the card only folds to its saved line.
        assertEquals(SignInFlow.Step.Code, flow.state.value.step)
        assertEquals("12", flow.state.value.code)
        assertEquals("sealed-passkey", flow.state.value.signUpPasskey)
        assertTrue("finishSignUpPasskey:ceremony:{\"id\":\"cred-new\"}" in backend.calls)

        var signedIn = false
        flow.enterCode()
        flow.verifyCode { signedIn = true }
        assertEquals("sealed-passkey", backend.redeemedPasskey)
        // A new account never sees the offer, whatever the server says.
        assertTrue(signedIn)
        assertEquals(SignInFlow.Step.Code, flow.state.value.step)
    }

    @Test
    fun theCodeAloneCreatesTheAccount() = runTest {
        val backend = FakeBackend()
        val flow = flow(backend)
        flow.startNewAccount()
        var signedIn = false
        flow.enterCode()
        flow.verifyCode { signedIn = true }
        assertTrue(signedIn)
        assertNull(backend.redeemedPasskey)
    }

    @Test
    fun createAccountNeedsAName() = runTest {
        val backend = FakeBackend()
        val flow = flow(backend)
        flow.showCreateAccount()
        flow.setEmail("casey@example.com")
        flow.createAccount()
        assertNotNull(flow.state.value.nameError)
        assertEquals(SignInFlow.Step.CreateAccount, flow.state.value.step)
        assertTrue(backend.calls.isEmpty())
    }

    @Test
    fun cancellingThePasskeySheetLeavesTheCardQuietly() = runTest {
        val flow = flow(FakeBackend())
        flow.startNewAccount()
        flow.createSignUpPasskey(FakeAuthenticator().apply { cancel = true })
        assertEquals(SignInFlow.Step.Code, flow.state.value.step)
        assertNull(flow.state.value.signUpPasskey)
        assertNull(flow.state.value.signUpPasskeyProblem)
        assertFalse(flow.state.value.isPasskeyBusy)
    }

    @Test
    fun aFailedPasskeyShowsTheProblemUntilTheCodeIsTyped() = runTest {
        val flow = flow(FakeBackend())
        flow.startNewAccount()
        flow.createSignUpPasskey(FakeAuthenticator().apply { fail = true })
        assertEquals(SignInProblem.Kind.PasskeySaveFailed, flow.state.value.signUpPasskeyProblem?.kind)
        assertNull(flow.state.value.signUpPasskey)

        flow.setCode("1")
        assertNull(flow.state.value.signUpPasskeyProblem)
    }

    @Test
    fun noPasskeyCardInSignInMode() = runTest {
        val flow = flow(FakeBackend())
        flow.setEmail("casey@example.com")
        flow.sendCode()
        assertEquals(SignInFlow.Step.Code, flow.state.value.step)
        assertFalse(flow.state.value.offersSignUpPasskey)
    }

    @Test
    fun resendInCreateAccountModeAsksForTheAccountAgain() = runTest {
        val backend = FakeBackend()
        val flow = flow(backend)
        flow.startNewAccount()
        backend.calls.clear()
        flow.resendCode()
        assertEquals(listOf("createAccount:casey@example.com:Casey"), backend.calls)
    }

    @Test
    fun changeEmailDropsThePasskey() = runTest {
        val flow = flow(FakeBackend())
        flow.startNewAccount()
        flow.createSignUpPasskey(FakeAuthenticator())
        assertNotNull(flow.state.value.signUpPasskey)
        flow.backToEmail()
        assertNull(flow.state.value.signUpPasskey)
        assertEquals(SignInFlow.Step.CreateAccount, flow.state.value.step)
    }

    @Test
    fun aCodeSignInWithNoPasskeyHoldsTheHandOffOnTheOffer() = runTest {
        val backend = FakeBackend().apply { hasPasskey = false }
        val flow = flow(backend)
        flow.setEmail("casey@example.com")
        flow.sendCode()
        assertEquals(SignInFlow.Step.Code, flow.state.value.step)

        var signedIn = 0
        flow.enterCode()
        flow.verifyCode { signedIn++ }
        assertEquals(0, signedIn)
        assertEquals(SignInFlow.Step.OfferPasskey, flow.state.value.step)

        flow.addPasskey(FakeAuthenticator()) { signedIn++ }
        assertEquals(1, signedIn)
        assertEquals(1, backend.passkeysCreated)
    }

    @Test
    fun noOfferWhenTheAccountHasAPasskey() = runTest {
        val flow = flow(FakeBackend().apply { hasPasskey = true })
        flow.setEmail("casey@example.com")
        flow.sendCode()
        var signedIn = false
        flow.enterCode()
        flow.verifyCode { signedIn = true }
        assertTrue(signedIn)
        assertEquals(SignInFlow.Step.Code, flow.state.value.step)
    }

    @Test
    fun continueIsRememberedForThirtyDays() = runTest {
        val offers = FakeOffers()
        val flow = flow(FakeBackend(), offers)
        flow.setEmail("casey@example.com")
        flow.sendCode()
        flow.enterCode()
        flow.verifyCode {}
        assertEquals(SignInFlow.Step.OfferPasskey, flow.state.value.step)
        var signedIn = false
        flow.declinePasskeyOffer { signedIn = true }
        assertTrue(signedIn)
        assertEquals(now, offers.at)

        // A second code sign-in on this device inside the 30 days: straight through.
        val again = flow(FakeBackend(), offers)
        again.setEmail("casey@example.com")
        again.sendCode()
        var handedOff = false
        again.enterCode()
        again.verifyCode { handedOff = true }
        assertTrue(handedOff)

        // Past the 30 days: offered again.
        offers.at = now - SignInFlow.OFFER_QUIET_MILLIS - 1
        val later = flow(FakeBackend(), offers)
        later.setEmail("casey@example.com")
        later.sendCode()
        later.enterCode()
        later.verifyCode {}
        assertEquals(SignInFlow.Step.OfferPasskey, later.state.value.step)
    }

    @Test
    fun aPasskeyOnNoAccountIsSignalled() = runTest {
        val backend = FakeBackend().apply {
            finishSignInErrors = listOf(OperationError(field = listOf("credential", "id"), message = "No account"))
        }
        val authenticator = FakeAuthenticator()
        val flow = flow(backend)
        flow.signInWithPasskey(authenticator) {}
        assertEquals(listOf("sessions.test" to "cred-1"), authenticator.signals)
        assertNotNull(flow.state.value.passkeyProblem)
    }

    @Test
    fun autofillArmsItsOwnCeremonyAndFinishesQuietly() = runTest {
        val backend = FakeBackend()
        val flow = flow(backend)
        flow.armAutofill()
        assertNotNull(flow.state.value.autofillOptions)
        assertEquals(listOf("beginPasskeySignIn:null"), backend.calls)

        var signedIn = false
        flow.completeAutofill("""{"id":"cred-1"}""", FakeAuthenticator()) { signedIn = true }
        assertTrue(signedIn)
        assertNull(flow.state.value.passkeyProblem)
    }

    @Test
    fun aFailedAutofillSaysNothingAndReArms() = runTest {
        val backend = FakeBackend().apply {
            finishSignInErrors = listOf(OperationError(message = "Challenge missing or expired."))
        }
        val flow = flow(backend)
        flow.armAutofill()
        flow.completeAutofill("""{"id":"cred-1"}""", FakeAuthenticator()) {}
        assertNull(flow.state.value.passkeyProblem)
        assertNull(flow.state.value.error)
        assertNotNull(flow.state.value.autofillOptions)
        assertEquals(2, backend.calls.count { it == "beginPasskeySignIn:null" })
    }

    @Test
    fun aGuestsCodeOpensOnTheCodeStepWithoutSendingAgain() = runTest {
        // The confirmation's account offer already sent the code: the sheet lands on the
        // code step, creating an account for that address, and sends nothing itself.
        val backend = FakeBackend()
        val flow = flow(backend)
        flow.startOnCreateAccountCode(" guest@example.com ", null)

        val state = flow.state.value
        assertEquals(SignInFlow.Step.Code, state.step)
        assertEquals(SignInFlow.Mode.CreateAccount, state.mode)
        assertEquals("guest@example.com", state.email)
        assertEquals("", state.name)
        assertTrue(state.offersSignUpPasskey)
        assertTrue(backend.calls.isEmpty())

        // Resend asks for the account again, with no invented name.
        flow.resendCode()
        assertEquals(listOf("createAccount:guest@example.com:null"), backend.calls)

        var signedIn = false
        flow.enterCode()
        flow.verifyCode { signedIn = true }
        assertTrue(signedIn)
    }

    @Test
    fun aGuestsRefusedCodeOpensTheFormWithTheReasonAndNeedsNoName() = runTest {
        val backend = FakeBackend()
        val flow = flow(backend)
        flow.startOnCreateAccountCode("guest@example.com", null, sendError = website.sessions.core.util.UiText.Raw("Slow down"))
        assertEquals(SignInFlow.Step.CreateAccount, flow.state.value.step)
        assertEquals(website.sessions.core.util.UiText.Raw("Slow down"), flow.state.value.error)

        // Retried from the form: the guest was never asked for a name, so none is needed.
        flow.createAccount()
        assertNull(flow.state.value.nameError)
        assertEquals(SignInFlow.Step.Code, flow.state.value.step)
        assertEquals(listOf("createAccount:guest@example.com:null"), backend.calls)

        // An address typed by hand asks for a name as usual.
        flow.backToEmail()
        flow.setEmail("someone@example.com")
        flow.createAccount()
        assertNotNull(flow.state.value.nameError)
    }

    @Test
    fun aGuestsNameRidesTheirCode() = runTest {
        val backend = FakeBackend()
        val flow = flow(backend)
        flow.startOnCreateAccountCode("guest@example.com", " Sam Lee ")
        assertEquals("Sam Lee", flow.state.value.name)
        flow.resendCode()
        assertEquals(listOf("createAccount:guest@example.com:Sam Lee"), backend.calls)
    }

    @Test
    fun aWholeCodeWaitsForCreateOnlyWhileThePasskeyIsOnOffer() = runTest {
        val backend = FakeBackend()
        val flow = flow(backend)

        // Signing in: the sixth digit submits.
        flow.setEmail("casey@example.com")
        flow.sendCode()
        assertEquals(SignInFlow.Step.Code, flow.state.value.step)
        assertFalse(flow.state.value.holdsCompleteCode)

        // Creating an account with the passkey card showing: it waits for "Create".
        flow.reset()
        flow.startNewAccount()
        assertTrue(flow.state.value.holdsCompleteCode)

        // A passkey made: nothing left to take first, so the code submits again.
        flow.createSignUpPasskey(FakeAuthenticator())
        assertNotNull(flow.state.value.signUpPasskey)
        assertFalse(flow.state.value.holdsCompleteCode)

        // The guest's code step holds too, while its card is on offer.
        flow.startOnCreateAccountCode("guest@example.com", null)
        assertTrue(flow.state.value.holdsCompleteCode)

        // A failed passkey leaves the card (as its failure) on offer: still waiting.
        flow.createSignUpPasskey(FakeAuthenticator().apply { fail = true })
        assertNotNull(flow.state.value.signUpPasskeyProblem)
        assertTrue(flow.state.value.holdsCompleteCode)
    }

    @Test
    fun withNoPasskeyCardTheCodeAlwaysSubmits() = runTest {
        // Sessions Kit, in a business's own app: no card, so nothing to wait for.
        val backend = FakeBackend()
        val flow = SignInFlow(TestScope(UnconfinedTestDispatcher(testScheduler)), backend, FakeOffers(), messages, allowsPasskeys = false, now = { now })
        flow.startNewAccount()
        assertFalse(flow.state.value.offersSignUpPasskey)
        assertFalse(flow.state.value.holdsCompleteCode)
        flow.startOnCreateAccountCode("guest@example.com", null)
        assertFalse(flow.state.value.holdsCompleteCode)
    }
}
