package website.sessions.buyer.ui.account

import website.sessions.core.design.SessionsModalBottomSheet
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.util.rethrowIfCancellation

/**
 * Redeem a gift card code against the business: `redeemGiftCard` adds its
 * balance to the viewer's account — iPhone's `RedeemGiftCardSheet`. The
 * account (white label) and a business page (Go) open the same sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RedeemGiftCardSheet(onDismiss: () -> Unit, onRedeemed: () -> Unit = {}) {
    val brand = LocalBrandTheme.current
    val container = Deps.current
    val toasts = LocalToastCenter.current
    val businessId = LocalBusiness.current.chrome?.id
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val redeemed = stringResource(R.string.account_redeem_success)
    val fallback = stringResource(R.string.account_redeem_failed)

    SessionsModalBottomSheet(
        onDismissRequest = { if (!working) onDismiss() },
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(stringResource(R.string.account_redeem_title), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)

            Text(
                stringResource(R.string.account_redeem_message),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
            )

            OutlinedTextField(
                value = code,
                onValueChange = {
                    code = it
                    error = null
                },
                shape = brandFieldShape(),
                label = { Text(stringResource(R.string.account_redeem_code_label)) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { message -> { Text(message) } },
                enabled = !working,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth(),
            )

            SessionsButton(
                stringResource(R.string.account_redeem_submit),
                enabled = code.isNotBlank() && businessId != null && !working,
                loading = working,
                onClick = {
                    val business = businessId ?: return@SessionsButton
                    working = true
                    error = null
                    scope.launch {
                        try {
                            container.account.redeemGiftCard(code, business)
                            toasts.show(redeemed)
                            onRedeemed()
                            onDismiss()
                        } catch (e: Exception) {
                            e.rethrowIfCancellation()
                            error = e.accountMessage(fallback)
                        } finally {
                            working = false
                        }
                    }
                },
            )
            SessionsButton(stringResource(R.string.common_cancel), variant = ButtonVariant.Secondary, enabled = !working, onClick = onDismiss)
        }
    }
}
