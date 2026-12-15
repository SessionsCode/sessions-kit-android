package website.sessions.core.auth

import android.content.Context
import androidx.annotation.StringRes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import website.sessions.core.R
import website.sessions.core.design.SignInProblem
import website.sessions.core.design.sessionsUserMessage
import website.sessions.core.graphql.OperationError
import website.sessions.core.util.UiText
import website.sessions.core.util.orUiText
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.util.toUiText

/** The auth calls a [SignInFlow] makes; [AuthClient] is the real one. */
interface SignInBackend {
    suspend fun requestMagicCode(email: String): List<OperationError>
    suspend fun createAccount(email: String, name: String?): List<OperationError>
    suspend fun startSignUpPasskey(email: String, name: String?): SignUpPasskeyChallenge
    suspend fun finishSignUpPasskey(token: String, credential: String): String
    suspend fun redeemCode(email: String, code: String, passkey: String?): CodeSignIn
    suspend fun beginPasskeySignIn(email: String?): PasskeySignInCeremony
    suspend fun beginPasskeyCreate(): PasskeyCreateCeremony
}

/** `startSignUpPasskey`'s creation options and the token that carries its challenge. */
data class SignUpPasskeyChallenge(val options: String, val token: String)

/** A code sign-in, and whether the account has a passkey after it (null when the server didn't say). */
data class CodeSignIn(val session: AuthSession, val hasPasskey: Boolean?)

/** A started passkey sign-in: its request options, finished on the client that started it. */
interface PasskeySignInCeremony {
    val options: String
    suspend fun finish(credential: String): AuthSession
}

/** A started passkey registration on the signed-in account. */
interface PasskeyCreateCeremony {
    val options: String
    suspend fun finish(credential: String, name: String?)
}

/**
 * Where this device remembers a "Continue" to the after-sign-in passkey
 * offer, so it isn't asked again on every code for a while.
 */
interface PasskeyOfferMemory {
    fun declinedAt(): Long?
    fun rememberDeclined(at: Long)
}

/**
 * [PasskeyOfferMemory] in the app's shared preferences, `<storagePrefix>sessions.sign_in`
 * (Sessions Kit names one per business).
 */
class SharedPreferencesPasskeyOfferMemory(context: Context, storagePrefix: String = "") : PasskeyOfferMemory {
    private val prefs = context.applicationContext.getSharedPreferences(storagePrefix + "sessions.sign_in", Context.MODE_PRIVATE)

    override fun declinedAt(): Long? = prefs.getLong(KEY, 0L).takeIf { it > 0L }

    override fun rememberDeclined(at: Long) {
        prefs.edit().putLong(KEY, at).apply()
    }

    private companion object {
        const val KEY = "passkeyOfferDeclinedAt"
    }
}

/**
 * The sign-in every Android app runs: passkey or emailed code, creating an
 * account (name and email, then a passkey made while the code travels, then
 * the code), and one offer to add a passkey after a code sign-in to an
 * account that has none. The twin of the iOS sign-in models and the web's
 * sign-in sheet. Each app's view model owns one, on its own scope, with its
 * own error copy; android-core's sign-in steps draw it.
 *
 * Every call that signs someone in takes the hand-off ([onSignedIn]) rather
 * than running it itself, so the offer step can hold it.
 */
class SignInFlow(
    private val scope: CoroutineScope,
    private val backend: SignInBackend,
    private val offers: PasskeyOfferMemory,
    private val messages: Messages,
    /** Whether the email step offers "Create an account". */
    val allowsCreateAccount: Boolean = true,
    /**
     * Whether passkeys are offered at all: the email step's button and
     * autofill, a new account's passkey card and the offer after a code.
     * Off in Sessions Kit, inside a business's own app, whose signing
     * identity the server's `rpId` can't associate with (the white label's
     * `webcredentials` rule).
     */
    val allowsPasskeys: Boolean = true,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** The app's own copy for the errors the flow raises before the server answers. */
    data class Messages(
        @param:StringRes val invalidEmail: Int,
        @param:StringRes val codeLength: Int,
        @param:StringRes val sendFailed: Int,
        @param:StringRes val codeFailed: Int,
    )

    enum class Step { Email, CreateAccount, Code, OfferPasskey }

    /** Which way the code step was reached: it decides what Resend sends and whether the offer can show. */
    enum class Mode { SignIn, CreateAccount }

    data class State(
        val step: Step = Step.Email,
        val mode: Mode = Mode.SignIn,
        val email: String = "",
        val name: String = "",
        val code: String = "",
        val isSending: Boolean = false,
        /** A passkey ceremony is running, so its button spins. */
        val isPasskeyBusy: Boolean = false,
        /** Why a passkey didn't sign in; drawn as a callout under the passkey button. */
        val passkeyProblem: SignInProblem? = null,
        /** The server's message, or a localized fallback — never an exception's own text. */
        val error: UiText? = null,
        /** The create-account step's name field. */
        val nameError: UiText? = null,
        /** Adding a passkey on the offer step failed: drawn above its buttons. */
        val passkeyError: UiText? = null,
        /** A passkey made while the code travels (`finishSignUpPasskey`), attached when the code is redeemed. */
        val signUpPasskey: String? = null,
        /** Saving the sign-up passkey failed: the titled callout in the code step's passkey card. */
        val signUpPasskeyProblem: SignInProblem? = null,
        /** The request options the email field's autofill offers passkeys for; null until armed. */
        val autofillOptions: String? = null,
        /** The flow's [allowsPasskeys], carried so the state alone decides what draws. */
        val passkeysAllowed: Boolean = true,
        /**
         * The address [startOnCreateAccountCode] was handed (a guest who has
         * just paid with it), which needs no name: their checkout may not
         * have asked for one. It holds while that is still the address, so a
         * refused code can be retried from the form; one typed by hand asks
         * for a name as usual.
         */
        val nameOptionalFor: String? = null,
    ) {
        /**
         * The code step's passkey card: only for a new account, until a
         * passkey is held (then it folds to its "saved" line).
         */
        val offersSignUpPasskey: Boolean get() = step == Step.Code && mode == Mode.CreateAccount && passkeysAllowed

        /**
         * Whether a whole code waits for the step's button ("Create") rather
         * than submitting itself: only while the sign-up passkey card is on
         * offer and no passkey is made yet, so the passkey can come first. The
         * code field lets go of focus instead, so the keyboard drops and the
         * card and the button are in reach. Everywhere else a sixth digit
         * submits. The web's `ConfirmationCodeField` `completion="wait"`.
         */
        val holdsCompleteCode: Boolean get() = offersSignUpPasskey && signUpPasskey == null
        val emailValid: Boolean get() = email.contains("@") && email.contains(".")
        val codeValid: Boolean get() = code.length >= 6
    }

    private val _state = MutableStateFlow(State(passkeysAllowed = allowsPasskeys))
    val state: StateFlow<State> = _state.asStateFlow()

    /** The ceremony the email field's autofill is armed with. */
    private var autofill: PasskeySignInCeremony? = null
    private var arming: Job? = null
    private var autofillFailures = 0

    fun setEmail(value: String) = _state.update { it.copy(email = value, error = null, passkeyProblem = null) }

    fun setName(value: String) = _state.update { it.copy(name = value, nameError = null) }

    fun setCode(value: String) = _state.update {
        // Typing the code is the answer to a failed passkey: the callout goes.
        it.copy(code = value, error = null, signUpPasskeyProblem = if (value.isNotEmpty()) null else it.signUpPasskeyProblem)
    }

    /** "Create an account" under the email step. */
    fun showCreateAccount() = _state.update {
        it.copy(step = Step.CreateAccount, mode = Mode.CreateAccount, error = null, nameError = null, passkeyProblem = null)
    }

    /** "Sign in instead" under the create-account step. */
    fun showSignIn() = _state.update {
        it.copy(step = Step.Email, mode = Mode.SignIn, error = null, nameError = null, signUpPasskey = null, signUpPasskeyProblem = null)
    }

    /** Validate the email, request a magic code, and advance to the Code step. */
    fun sendCode() {
        val current = _state.value
        if (!current.emailValid) {
            _state.update { it.copy(error = UiText.Res(messages.invalidEmail)) }
            return
        }
        scope.launch {
            _state.update { it.copy(isSending = true, error = null, passkeyProblem = null) }
            try {
                val errors = backend.requestMagicCode(current.email)
                if (errors.isNotEmpty()) {
                    _state.update { it.copy(isSending = false, error = errors.first().message.orUiText(messages.sendFailed)) }
                } else {
                    _state.update { it.copy(isSending = false, step = Step.Code, mode = Mode.SignIn) }
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _state.update { it.copy(isSending = false, error = e.toUiText(messages.sendFailed)) }
            }
        }
    }

    /**
     * Ask for the account: the code goes out now, and the code step offers a
     * passkey while it travels. The code is what creates the account either way.
     */
    fun createAccount() {
        val current = _state.value
        val name = current.name.trim()
        if (name.isEmpty() && current.nameOptionalFor != current.email.trim()) {
            _state.update { it.copy(nameError = UiText.Res(R.string.design_signIn_error_name)) }
            return
        }
        if (!current.emailValid) {
            _state.update { it.copy(error = UiText.Res(messages.invalidEmail)) }
            return
        }
        scope.launch {
            _state.update { it.copy(isSending = true, error = null, nameError = null) }
            try {
                val errors = backend.createAccount(current.email.trim(), name.ifEmpty { null })
                if (errors.isNotEmpty()) {
                    _state.update { it.copy(isSending = false, error = errors.first().message.orUiText(messages.sendFailed)) }
                } else {
                    _state.update {
                        it.copy(
                            isSending = false,
                            step = Step.Code,
                            mode = Mode.CreateAccount,
                            code = "",
                            signUpPasskey = null,
                            signUpPasskeyProblem = null,
                        )
                    }
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _state.update { it.copy(isSending = false, error = e.toUiText(messages.sendFailed)) }
            }
        }
    }

    /**
     * Opens on a new account's code step for an address a code has already
     * gone to: a guest who has just paid with it, whose confirmation sent a
     * create-account code (`createAccount(email, name)`) before raising the
     * sheet. Nothing is sent here. [name] is the one they checked out with,
     * if any, never an invented one. [sendError] is why that code didn't go:
     * the sheet then opens on the create-account form with the reason, for
     * the guest to fix or retry from there, as the web's `startCreateAccount`
     * does.
     */
    fun startOnCreateAccountCode(email: String, name: String?, sendError: UiText? = null) {
        autofill = null
        val address = email.trim()
        _state.value = State(
            step = if (sendError == null) Step.Code else Step.CreateAccount,
            mode = Mode.CreateAccount,
            email = address,
            name = name?.trim().orEmpty(),
            error = sendError,
            passkeysAllowed = allowsPasskeys,
            nameOptionalFor = address,
        )
    }

    /** "Resend code": a new account asks for the account again, a sign-in for a sign-in code. */
    fun resendCode() {
        val current = _state.value
        scope.launch {
            _state.update { it.copy(error = null) }
            try {
                val errors = when (current.mode) {
                    Mode.CreateAccount -> backend.createAccount(current.email.trim(), current.name.trim().ifEmpty { null })
                    Mode.SignIn -> backend.requestMagicCode(current.email)
                }
                if (errors.isNotEmpty()) {
                    _state.update { it.copy(error = errors.first().message.orUiText(messages.sendFailed)) }
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _state.update { it.copy(error = e.toUiText(messages.sendFailed)) }
            }
        }
    }

    /**
     * The code step's "Create passkey": made now, attached by the code. Only
     * the card's button spins — the code boxes stay live the whole time. A
     * dismissed system sheet leaves the card as it was, without a word.
     */
    fun createSignUpPasskey(authenticator: PasskeyAuthenticator) {
        val current = _state.value
        if (current.isPasskeyBusy || current.signUpPasskey != null) return
        scope.launch {
            _state.update { it.copy(isPasskeyBusy = true, signUpPasskeyProblem = null) }
            try {
                val challenge = backend.startSignUpPasskey(current.email.trim(), current.name.trim().ifEmpty { null })
                val credential = authenticator.register(challenge.options)
                val sealed = backend.finishSignUpPasskey(challenge.token, credential)
                _state.update { it.copy(isPasskeyBusy = false, signUpPasskey = sealed) }
            } catch (e: PasskeyCancelled) {
                _state.update { it.copy(isPasskeyBusy = false) }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _state.update {
                    it.copy(isPasskeyBusy = false, signUpPasskeyProblem = SignInProblem(SignInProblem.Kind.PasskeySaveFailed))
                }
            }
        }
    }

    /** The passkey card's failure callout dismiss. */
    fun dismissSignUpPasskeyProblem() = _state.update { it.copy(signUpPasskeyProblem = null) }

    /**
     * Redeem the entered code (with the passkey made before it, if any). A
     * code sign-in to an account with no passkey holds the hand-off on one
     * offer to add one, unless this device said no in the last 30 days.
     */
    fun verifyCode(onSignedIn: () -> Unit) {
        val current = _state.value
        if (!current.codeValid) {
            _state.update { it.copy(error = UiText.Res(messages.codeLength)) }
            return
        }
        scope.launch {
            _state.update { it.copy(isSending = true, error = null, passkeyProblem = null) }
            try {
                val result = backend.redeemCode(current.email.trim(), current.code, current.signUpPasskey)
                val offer = allowsPasskeys && current.mode == Mode.SignIn && result.hasPasskey == false && !declinedRecently()
                if (offer) {
                    _state.update { it.copy(isSending = false, step = Step.OfferPasskey, passkeyError = null) }
                } else {
                    _state.update { it.copy(isSending = false) }
                    onSignedIn()
                }
            } catch (e: AuthException) {
                _state.update {
                    it.copy(isSending = false, error = e.errors.firstOrNull()?.message.orUiText(messages.codeFailed))
                }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _state.update { it.copy(isSending = false, error = e.toUiText(messages.codeFailed)) }
            }
        }
    }

    /**
     * "Use a different email": back to the step the address was typed on.
     * A passkey made for the old address is dropped.
     */
    fun backToEmail() = _state.update {
        it.copy(
            step = if (it.mode == Mode.CreateAccount) Step.CreateAccount else Step.Email,
            code = "",
            error = null,
            passkeyProblem = null,
            passkeyError = null,
            signUpPasskey = null,
            signUpPasskeyProblem = null,
        )
    }

    /** Back to a fresh email step, as a sheet does once it has signed someone in. */
    fun reset() {
        autofill = null
        _state.value = State(email = _state.value.email, passkeysAllowed = allowsPasskeys)
    }

    /** The offer's "Add a passkey": adds one to the account just signed in to, then hands off. */
    fun addPasskey(authenticator: PasskeyAuthenticator, onSignedIn: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSending = true, isPasskeyBusy = true, passkeyError = null) }
            try {
                val ceremony = backend.beginPasskeyCreate()
                val credential = authenticator.register(ceremony.options)
                ceremony.finish(credential, null)
                _state.update { it.copy(isSending = false, isPasskeyBusy = false) }
                onSignedIn()
            } catch (e: PasskeyCancelled) {
                _state.update { it.copy(isSending = false, isPasskeyBusy = false) }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _state.update { it.copy(isSending = false, isPasskeyBusy = false, passkeyError = passkeyError(e)) }
            }
        }
    }

    /** The offer's "Continue": remembered on this device for 30 days, then the hand-off. */
    fun declinePasskeyOffer(onSignedIn: () -> Unit) {
        offers.rememberDeclined(now())
        onSignedIn()
    }

    /** Run the platform passkey ceremony; on success invoke [onSignedIn]. */
    fun signInWithPasskey(authenticator: PasskeyAuthenticator, onSignedIn: () -> Unit) {
        scope.launch {
            _state.update { it.copy(isSending = true, isPasskeyBusy = true, error = null, passkeyProblem = null) }
            var options: String? = null
            var credential: String? = null
            try {
                // A ceremony of its own: the autofill's stays armed beside it.
                val ceremony = backend.beginPasskeySignIn(_state.value.email.trim().ifBlank { null })
                options = ceremony.options
                credential = authenticator.assert(ceremony.options)
                ceremony.finish(credential)
                _state.update { it.copy(isSending = false, isPasskeyBusy = false) }
                onSignedIn()
            } catch (e: PasskeyCancelled) {
                // Dismissing the system sheet is a choice, not a failure.
                passkeyFailed(null)
            } catch (e: PasskeyNoCredential) {
                passkeyFailed(SignInProblem(SignInProblem.Kind.PasskeyNone))
            } catch (e: AuthException) {
                signalIfUnknown(e, authenticator, options, credential)
                passkeyFailed(SignInProblem(SignInProblem.Kind.PasskeyFailed, e.errors.firstOrNull()?.message?.takeIf { it.isNotBlank() }))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                // The server's message when there is one, never the exception's own text.
                passkeyFailed(SignInProblem(SignInProblem.Kind.PasskeyFailed, e.sessionsUserMessage()))
            }
        }
    }

    private fun passkeyFailed(problem: SignInProblem?) =
        _state.update { it.copy(isSending = false, isPasskeyBusy = false, passkeyProblem = problem) }

    /** The failure callout's dismiss. */
    fun dismissPasskeyProblem() = _state.update { it.copy(passkeyProblem = null) }

    /**
     * Arms the email field's autofill with a passkey challenge, so the
     * keyboard and autofill can offer this device's passkeys as the field is
     * tapped. Quiet: a failure only leaves the field without the offer.
     */
    fun armAutofill() {
        if (!allowsPasskeys) return
        if (autofill != null || arming?.isActive == true) return
        arming = scope.launch {
            try {
                val ceremony = backend.beginPasskeySignIn(null)
                autofill = ceremony
                _state.update { it.copy(autofillOptions = ceremony.options) }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
            }
        }
    }

    /**
     * A passkey picked from the email field's autofill. Never says anything
     * when it fails — nobody pressed a button — but re-arms, so the next tap
     * offers passkeys again.
     */
    fun completeAutofill(credential: String, authenticator: PasskeyAuthenticator?, onSignedIn: () -> Unit) {
        val ceremony = autofill ?: return
        autofill = null
        _state.update { it.copy(autofillOptions = null) }
        scope.launch {
            _state.update { it.copy(isSending = true, isPasskeyBusy = true) }
            try {
                ceremony.finish(credential)
                _state.update { it.copy(isSending = false, isPasskeyBusy = false) }
                onSignedIn()
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                if (e is AuthException && authenticator != null) signalIfUnknown(e, authenticator, ceremony.options, credential)
                _state.update { it.copy(isSending = false, isPasskeyBusy = false) }
                if (++autofillFailures <= MAX_AUTOFILL_REARMS) armAutofill()
            }
        }
    }

    /**
     * `finishPasskeySignIn` names `$.credential.id` when the passkey belongs
     * to no account (it was deleted): tell the provider so it stops offering it.
     */
    private suspend fun signalIfUnknown(
        e: AuthException,
        authenticator: PasskeyAuthenticator,
        options: String?,
        credential: String?,
    ) {
        if (e.errors.none { it.field == UNKNOWN_CREDENTIAL_FIELD }) return
        val rpId = options?.let { jsonString(it, "rpId") } ?: return
        val id = credential?.let { jsonString(it, "id") } ?: return
        try {
            authenticator.signalUnknownCredential(rpId, id)
        } catch (signal: Exception) {
            signal.rethrowIfCancellation()
        }
    }

    private fun declinedRecently(): Boolean {
        val at = offers.declinedAt() ?: return false
        return now() - at < OFFER_QUIET_MILLIS
    }

    private fun passkeyError(e: Exception): UiText = when (e) {
        is AuthException -> e.errors.firstOrNull()?.message.orUiText(R.string.design_signIn_createPasskey_failed)
        else -> e.toUiText(R.string.design_signIn_createPasskey_failed)
    }

    companion object {
        /** How long a "Continue" to the passkey offer holds on this device: the web's 30 days. */
        const val OFFER_QUIET_MILLIS = 30L * 24 * 60 * 60 * 1000

        private const val MAX_AUTOFILL_REARMS = 3

        /** `$.credential.id`, as [OperationError.field] carries it. */
        private val UNKNOWN_CREDENTIAL_FIELD = listOf("credential", "id")

        private val json = Json { ignoreUnknownKeys = true }

        private fun jsonString(raw: String, key: String): String? = try {
            (json.parseToJsonElement(raw) as? JsonObject)?.get(key)?.jsonPrimitive?.content
        } catch (e: Exception) {
            null
        }
    }
}
