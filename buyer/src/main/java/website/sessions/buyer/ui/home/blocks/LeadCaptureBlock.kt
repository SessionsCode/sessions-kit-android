package website.sessions.buyer.ui.home.blocks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import website.sessions.buyer.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.buyer.data.LeadCaptureBlockConfig
import website.sessions.buyer.ui.checkout.BotChallengeWebView

/** Why a lead-capture submission didn't go through. */
sealed interface LeadError {
    data object EmailRequired : LeadError
    data object Generic : LeadError

    /** The server's own message (e.g. "This business is not accepting signups right now."). */
    data class Server(val message: String) : LeadError
}

/** One lead-capture form's state, held by the home view model so it outlives scrolling. */
data class LeadFormState(
    val name: String = "",
    val email: String = "",
    /** The bot-challenge token for a signed-out visitor. */
    val challengeToken: String? = null,
    /** Bumped to reload the challenge for a fresh token after a failure. */
    val challengeGeneration: Int = 0,
    val submitting: Boolean = false,
    val error: LeadError? = null,
    val submitted: Boolean = false,
)

/**
 * The lead-capture block: name + email that join the business's mailing list
 * through `subscribeToMarketingEmails`, with the consent disclosure worded as
 * `buildEmailMarketingConsentDisclosure` words it. Only on screen while the
 * business collects consent (the host checks). A signed-out visitor also
 * passes the bot challenge, loaded the way guest checkout loads it.
 */
@Composable
internal fun LeadCaptureBlock(
    config: LeadCaptureBlockConfig,
    context: HomeBlockContext,
    state: LeadFormState,
    /** The bot-challenge page for a signed-out visitor; null when signed in or none is configured. */
    botChallengeUrl: String?,
    onChange: (LeadFormState) -> Unit,
    onSubmit: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    SessionsCard(Modifier.padding(horizontal = Spacing.lg).fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_lead_title)))
            config.body?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
            }
            AnimatedContent(
                targetState = state.submitted,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "lead-capture",
            ) { submitted ->
                if (submitted) {
                    Text(
                        config.successMessage.orDefault(stringResource(R.string.homeblocks_lead_success)),
                        style = SessionsType.rowTitle,
                        color = brand.positive,
                    )
                } else {
                    LeadForm(config, context, state, botChallengeUrl, onChange, onSubmit)
                }
            }
        }
    }
}

@Composable
private fun LeadForm(
    config: LeadCaptureBlockConfig,
    context: HomeBlockContext,
    state: LeadFormState,
    botChallengeUrl: String?,
    onChange: (LeadFormState) -> Unit,
    onSubmit: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        OutlinedTextField(
            value = state.name,
            onValueChange = { onChange(state.copy(name = it)) },
            shape = brandFieldShape(),
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.homeblocks_lead_name_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            value = state.email,
            onValueChange = { onChange(state.copy(email = it, error = null)) },
            shape = brandFieldShape(),
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.homeblocks_lead_email_label)) },
            singleLine = true,
            isError = state.error == LeadError.EmailRequired,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSubmit() }),
        )
        botChallengeUrl?.let { url ->
            BotChallengeWebView(
                url = url,
                generation = state.challengeGeneration,
                onToken = { token -> onChange(state.copy(challengeToken = token)) },
            )
        }
        Text(consentDisclosure(context), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        state.error?.let { error ->
            Text(
                when (error) {
                    LeadError.EmailRequired -> stringResource(R.string.homeblocks_lead_email_required)
                    LeadError.Generic -> stringResource(R.string.homeblocks_lead_generic_error)
                    is LeadError.Server -> error.message
                },
                style = SessionsType.caption,
                color = brand.critical,
            )
        }
        SessionsButton(
            text = config.buttonLabel.orDefault(stringResource(R.string.homeblocks_lead_button)),
            onClick = onSubmit,
            loading = state.submitting,
            enabled = !state.submitting,
            fullWidth = false,
        )
    }
}

/** The web's `buildEmailMarketingConsentDisclosure`: names the sender, what's sent, and the way out. */
@Composable
private fun consentDisclosure(context: HomeBlockContext): String {
    val page = context.page
    val what = page.emailMarketingDescriptor?.trim()?.takeIf { it.isNotEmpty() }
    val first = if (what != null) {
        stringResource(R.string.homeblocks_lead_disclosure_descriptor, what, page.businessName)
    } else {
        stringResource(R.string.homeblocks_lead_disclosure_generic, page.businessName)
    }
    return first + " " + stringResource(R.string.homeblocks_lead_disclosure_unsubscribe)
}
