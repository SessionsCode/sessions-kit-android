package website.sessions.core.design

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import website.sessions.core.R

/**
 * Apple Pay's or Google Pay's own acceptance mark, as the owners publish it: the official vector
 * artwork (`ic_wallet_apple_pay`, `ic_wallet_google_pay`), drawn unaltered — never tinted, clipped
 * or shadowed, which both forbid — at the width of the card tile it stands in for, so a wallet is
 * never smaller than a card beside it. Leave a quarter of its height clear around it (Apple's
 * rule; Google's half-G is less). The web's `PaymentWalletMark` and iPhone's, from the same art.
 * Decorative: the line beside it names the wallet ("Google Pay, Visa ending in 4242"). Draws
 * nothing for a wallet without a mark ([walletHasMark]).
 */
@Composable
fun PaymentWalletMark(wallet: String?, width: Dp, modifier: Modifier = Modifier) {
    val art = walletMarkArt(wallet) ?: return
    Image(
        painter = painterResource(art),
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = modifier.width(width),
    )
}

/**
 * Whether [wallet] (as `Purchase.cards` names it: `applePay`, `googlePay`…) has a mark to draw.
 * Samsung Pay and Link publish none for merchants, so they are named in words.
 */
fun walletHasMark(wallet: String?): Boolean = walletMarkArt(wallet) != null

@DrawableRes
private fun walletMarkArt(wallet: String?): Int? = when (wallet) {
    "applePay" -> R.drawable.ic_wallet_apple_pay
    "googlePay" -> R.drawable.ic_wallet_google_pay
    else -> null
}
