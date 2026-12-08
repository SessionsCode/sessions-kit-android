package website.sessions.buyer.ui.checkout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.buyer.data.GuestBuyer

/**
 * Name, email and the bot challenge for a guest checkout — the web's guest
 * fields, and the twin of the iOS `GuestBuyerForm`.
 */
@Composable
fun GuestBuyerForm(guest: GuestBuyer, onChange: (GuestBuyer) -> Unit) {
    val brand = LocalBrandTheme.current
    val environment = Deps.current.environment
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(stringResource(R.string.checkout_guest_heading), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        OutlinedTextField(
            value = guest.name,
            onValueChange = { onChange(guest.copy(name = it)) },
            shape = brandFieldShape(),
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.checkout_guest_name)) },
            singleLine = true,
        )
        OutlinedTextField(
            value = guest.email,
            onValueChange = { onChange(guest.copy(email = it)) },
            shape = brandFieldShape(),
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.checkout_guest_email)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        Text(
            stringResource(R.string.checkout_guest_account_note),
            style = SessionsType.rowSubtitle,
            color = brand.surfacePrimaryTextSubdued,
        )
        guest.siteKey?.let { siteKey ->
            BotChallengeWebView(
                url = environment.botChallengeUrl(siteKey),
                generation = guest.challengeGeneration,
                onToken = { token -> onChange(guest.receiveToken(token)) },
            )
        }
    }
}
