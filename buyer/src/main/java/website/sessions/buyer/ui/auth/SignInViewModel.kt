package website.sessions.buyer.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import website.sessions.buyer.R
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
}
