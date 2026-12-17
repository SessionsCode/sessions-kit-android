package website.sessions.buyer.ui.account

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.checkout.CheckoutCodeKind
import website.sessions.buyer.ui.checkout.CheckoutCodeSheet
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.util.UiText
import website.sessions.core.util.rethrowIfCancellation

/**
 * Redeem a gift card code against the business: `redeemGiftCard` adds its
 * balance to the viewer's account — iPhone's `RedeemGiftCardSheet`. The
 * account (white label) and a business page (Go) open the same sheet.
 *
 * The checkout's gift card sheet with the redeem's words: the business's
 * card, whose code slot fills in as the code is typed, the same field with
 * Paste and Scan, and the checkmark (Redeem) at the header's end.
 *
 * [initialCode] fills the field from a gift card link the app was opened with; the person still
 * confirms it.
 */
@Composable
fun RedeemGiftCardSheet(onDismiss: () -> Unit, onRedeemed: () -> Unit = {}, initialCode: String = "") {
    val container = Deps.current
    val toasts = LocalToastCenter.current
    val chrome = LocalBusiness.current.chrome
    val redeemed = stringResource(R.string.account_redeem_success)
    val fallback = stringResource(R.string.account_redeem_failed)

    CheckoutCodeSheet(
        kind = CheckoutCodeKind.GiftCard,
        title = stringResource(R.string.account_redeem_title),
        confirmLabel = stringResource(R.string.account_redeem_submit),
        businessName = chrome?.name,
        businessIconUrl = chrome?.iconUrl,
        onDismiss = onDismiss,
        initialValue = initialCode,
        onApply = { code ->
            val business = chrome?.id
            if (business == null) {
                UiText.Raw(fallback)
            } else {
                try {
                    container.account.redeemGiftCard(code, business)
                    toasts.show(redeemed)
                    onRedeemed()
                    null
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    UiText.Raw(e.accountMessage(fallback))
                }
            }
        },
    )
}
