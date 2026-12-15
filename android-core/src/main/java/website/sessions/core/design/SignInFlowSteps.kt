package website.sessions.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PendingGetCredentialRequest
import website.sessions.core.auth.PasskeyCoordinator
import website.sessions.core.auth.SignInFlow
import website.sessions.core.auth.passkeyResponseJson

/**
 * Every step of a [SignInFlow], each handing over to the next: email (or
 * passkey), create an account, the code (with a new account's passkey card
 * between the boxes and "Create"), and the passkey offer after a code sign-in.
 * Sits inside a [SignInScaffold]; the app supplies the email step's words and
 * the hand-off.
 *
 * @param emailError An app's own line for the email step when the flow has
 * none (Business: why a debug sign-in link was refused).
 * @param createAccountMessage An app's own line under the create-account
 * step's title ("Create a Sessions account to continue with Juniper Line.").
 */
@Composable
fun SignInFlowSteps(
    flow: SignInFlow,
    emailMessage: String?,
    onSignedIn: () -> Unit,
    emailTitle: String? = null,
    emailError: String? = null,
    createAccountMessage: String? = null,
) {
    val context = LocalContext.current
    val state by flow.state.collectAsState()
    val handOff by rememberUpdatedState(onSignedIn)
    val authenticator = remember(context) { PasskeyCoordinator(context).authenticator(context) }

    // The email field offers this device's passkeys from the keyboard and
    // autofill: armed with a challenge of its own whenever the step shows.
    LaunchedEffect(state.step) {
        if (state.step == SignInFlow.Step.Email) flow.armAutofill()
    }
    val credentialRequest = remember(state.autofillOptions) {
        state.autofillOptions?.let { options ->
            PendingGetCredentialRequest(GetCredentialRequest(listOf(GetPublicKeyCredentialOption(options)))) { response ->
                response.passkeyResponseJson()?.let { flow.completeAutofill(it, authenticator) { handOff() } }
            }
        }
    }

    SignInStepTransition(state.step) { step ->
        when (step) {
            SignInFlow.Step.Email -> SignInEmailStep(
                title = emailTitle,
                message = emailMessage,
                email = state.email,
                onEmailChange = flow::setEmail,
                error = state.error?.resolve() ?: emailError,
                isBusy = state.isSending,
                isPasskeyBusy = state.isPasskeyBusy,
                passkeyProblem = state.passkeyProblem,
                onDismissProblem = flow::dismissPasskeyProblem,
                onSend = flow::sendCode,
                onPasskey = if (flow.allowsPasskeys) ({ flow.signInWithPasskey(authenticator) { handOff() } }) else null,
                onCreateAccount = if (flow.allowsCreateAccount) flow::showCreateAccount else null,
                credentialRequest = credentialRequest.takeIf { flow.allowsPasskeys },
            )
            SignInFlow.Step.CreateAccount -> SignInCreateAccountStep(
                name = state.name,
                onNameChange = flow::setName,
                email = state.email,
                onEmailChange = flow::setEmail,
                error = state.error?.resolve(),
                nameError = state.nameError?.resolve(),
                isBusy = state.isSending,
                onCreate = flow::createAccount,
                onSignIn = flow::showSignIn,
                message = createAccountMessage,
            )
            SignInFlow.Step.Code -> SignInCodeStep(
                email = state.email.trim(),
                code = state.code,
                onCodeChange = flow::setCode,
                error = state.error?.resolve(),
                isBusy = state.isSending,
                onVerify = { flow.verifyCode { handOff() } },
                onResend = flow::resendCode,
                onChangeEmail = flow::backToEmail,
                holdsCompleteCode = state.holdsCompleteCode,
                createsAccount = state.mode == SignInFlow.Mode.CreateAccount,
                beforeAction = if (state.offersSignUpPasskey) {
                    {
                        SignInSignUpPasskeyCard(
                            saved = state.signUpPasskey != null,
                            isBusy = state.isPasskeyBusy,
                            problem = state.signUpPasskeyProblem,
                            onCreate = { flow.createSignUpPasskey(authenticator) },
                            onDismissProblem = flow::dismissSignUpPasskeyProblem,
                        )
                    }
                } else {
                    null
                },
            )
            SignInFlow.Step.OfferPasskey -> SignInOfferPasskeyStep(
                error = state.passkeyError?.resolve(),
                isBusy = state.isPasskeyBusy,
                onAdd = { flow.addPasskey(authenticator) { handOff() } },
                onContinue = { flow.declinePasskeyOffer { handOff() } },
            )
        }
    }
}
