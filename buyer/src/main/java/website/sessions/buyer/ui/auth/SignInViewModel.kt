package website.sessions.buyer.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import website.sessions.buyer.R
import website.sessions.buyer.app.SignInIntent
import website.sessions.core.auth.PasskeyOfferMemory
import website.sessions.core.auth.SignInBackend
import website.sessions.core.auth.SignInFlow

/**
 * Holds the buyer apps' [SignInFlow] (passkey or emailed code, creating an
 * account, and the passkey offer after a code) for the sheet's lifetime, the
 * Kotlin counterpart to the iOS `SignInViewModel`. android-core's
 * `SignInFlowSteps` draws it.
 */
class SignInViewModel(
    backend: SignInBackend,
    offers: PasskeyOfferMemory,
    /** False in Sessions Kit: no passkey anywhere in the flow (see `BuyerBuild.passkeys`). */
    allowsPasskeys: Boolean = true,
) : ViewModel() {
    val flow = SignInFlow(
        scope = viewModelScope,
        backend = backend,
        offers = offers,
        messages = SignInFlow.Messages(
            invalidEmail = R.string.auth_error_invalid_email,
            codeLength = R.string.auth_error_code_length,
            sendFailed = R.string.auth_error_send_failed,
            codeFailed = R.string.auth_error_code_failed,
        ),
        allowsPasskeys = allowsPasskeys,
    )

    /** The sheet's last intent, by identity: the view model outlives the sheet (and a rotation). */
    private var preparedFor: SignInIntent? = null

    /**
     * Readies the flow for the sheet [intent] raised, once per raise. A
     * guest's account offer ([SignInIntent.CreateAccount]) opens on the code
     * already sent; the next ordinary sign-in after one starts fresh rather
     * than on that guest's code step.
     */
    fun prepare(intent: SignInIntent) {
        if (preparedFor === intent) return
        val previous = preparedFor
        preparedFor = intent
        when {
            intent is SignInIntent.CreateAccount -> flow.startOnCreateAccountCode(intent.email, intent.name, intent.sendError)
            previous is SignInIntent.CreateAccount -> flow.reset()
        }
    }
}
