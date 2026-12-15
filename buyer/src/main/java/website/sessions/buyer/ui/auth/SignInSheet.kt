package website.sessions.buyer.ui.auth

import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.buyer.ui.LocalBusiness
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.auth.SharedPreferencesPasskeyOfferMemory
import website.sessions.core.auth.SignInFlow
import website.sessions.core.design.SignInFlowSteps
import website.sessions.core.design.SignInIdentity
import website.sessions.core.design.SignInScaffold
import website.sessions.core.design.brandSheetShape
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.app.SignInPurpose
import website.sessions.buyer.ui.rememberViewModel

/**
 * Bottom-sheet sign-in flow (passkey or magic code, creating an account, and
 * the passkey offer after a code), drawn by the shared sign-in steps, the
 * Kotlin counterpart to the iOS `SignInView`. Raised for any
 * [SignInIntent]; on success it refreshes the
 * [website.sessions.buyer.app.AppSession] and dismisses itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignInSheet(
    intent: SignInIntent,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val container = Deps.current
    val session = container.session
    val vm = rememberViewModel {
        SignInViewModel(container.authClient, SharedPreferencesPasskeyOfferMemory(context, container.build.storagePrefix), allowsPasskeys = container.build.passkeys)
    }
    val chrome = LocalBusiness.current.chrome
    // A guest's account offer opens on the code it already sent; done before
    // the steps draw, so the email step never flashes first.
    vm.prepare(intent)
    val createAccount = intent as? SignInIntent.CreateAccount

    val onSignedIn: () -> Unit = {
        // The view model outlives the sheet, so start the next one fresh
        // rather than on this sign-in's code step (as Polls does).
        vm.flow.reset()
        session.handleSignIn()
        onDismiss()
    }

    SessionsModalBottomSheet(
        // Already signed in behind the passkey offer: closing the sheet is
        // the same as Continue, minus remembering the answer.
        onDismissRequest = {
            if (vm.flow.state.value.step == SignInFlow.Step.OfferPasskey) onSignedIn() else onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        // A purchase flow says why ("Sign in to book …"), since the button that
        // raised the sheet keeps its own label.
        val purpose = when (intent) {
            is SignInIntent.Purpose -> intent.purpose
            is SignInIntent.Register -> SignInPurpose.book(intent.title, null)
            else -> null
        }
        // Opened from a guest's account offer, the sheet names the business they
        // paid instead ("…to continue with Juniper Line"), led by its mark in Go too.
        val offerBusiness = createAccount?.businessName?.takeIf { it.isNotBlank() }
        SignInScaffold(
            insets = false,
            identity = chrome?.let { SignInIdentity.Business(it.name, it.iconUrl) }
                ?: offerBusiness?.let { SignInIdentity.Business(it, createAccount.businessIconUrl) }
                ?: SignInIdentity.Sessions,
        ) {
            SignInFlowSteps(
                flow = vm.flow,
                emailTitle = purpose?.heading(),
                emailMessage = purpose?.reason()
                    ?: offerBusiness?.let { stringResource(R.string.guest_account_sign_in_continue, it) }
                    ?: stringResource(if (container.build.passkeys) R.string.auth_prompt else R.string.auth_prompt_code),
                createAccountMessage = offerBusiness?.let { stringResource(R.string.guest_account_create_continue, it) },
                onSignedIn = onSignedIn,
            )
        }
    }
}
