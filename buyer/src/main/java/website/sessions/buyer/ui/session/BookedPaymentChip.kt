package website.sessions.buyer.ui.session

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.BookedPayment
import website.sessions.buyer.data.BookedPaymentChipLine
import website.sessions.buyer.ui.account.rememberReceiptOpener
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.util.Money
import website.sessions.core.util.UiText
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.Peekable

/**
 * What a booking just made paid, as the payment card's lines — the web's
 * `bookedPaymentLinesFromRecord`: the pass or membership with what is left on it, or the card and
 * what it was charged. Empty when nothing paid.
 */
@Composable
internal fun landedChipLines(payment: BookedPayment?, currency: String): List<BookedPaymentChipLine> = when (payment) {
    null -> emptyList()
    is BookedPayment.Card -> listOf(
        BookedPaymentChipLine(
            id = "card",
            method = BookedPaymentChipLine.Method.Card,
            label = UiText.Res(R.string.session_booking_card),
            amount = Money.format(payment.amount, currency),
        ),
    )
    is BookedPayment.Credit -> listOf(
        BookedPaymentChipLine(
            id = "credit",
            method = BookedPaymentChipLine.Method.Pass,
            label = UiText.Raw(payment.name),
            detail = when (val remaining = payment.remaining) {
                null -> emptyList()
                0 -> listOf(UiText.Raw(stringResource(R.string.booking_confirmation_none_remaining)))
                else -> listOf(UiText.Raw(pluralStringResource(R.plurals.booking_confirmation_remaining, remaining, remaining)))
            },
        ),
    )
}

/**
 * What paid for a booking and the reference that goes with it, as one quiet card on the booked
 * step — the step's resource, drawn like the check-in's place: each method's tile, its name and
 * what it has left or owes, and the amount; the confirmation code under them; and a ⋮ on the
 * trailing edge with what can be done with the payment (View receipt, Copy confirmation code).
 * The web's `BookedPaymentCard`. Nothing when there is neither a payment nor a code.
 */
@Composable
fun BookedPaymentChip(
    lines: List<BookedPaymentChipLine>,
    code: String?,
    receiptUrl: String?,
    modifier: Modifier = Modifier,
) {
    if (lines.isEmpty() && code == null) return
    // A press and hold shows it whole: the full pass name and the code, large.
    Peekable(preview = { BookedPaymentPeek(lines, code) }, modifier = modifier) {
        BookedPaymentCard(lines, code, receiptUrl)
    }
}

@Composable
private fun BookedPaymentCard(
    lines: List<BookedPaymentChipLine>,
    code: String?,
    receiptUrl: String?,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val receipts = rememberReceiptOpener()
    val eyebrow = stringResource(R.string.booking_confirmation_code_eyebrow)
    val copied = stringResource(R.string.booking_confirmation_code_copied)
    var menuOpen by remember { mutableStateOf(false) }
    // With nothing that paid to name, the code is the card's one line.
    val shown = lines.ifEmpty { listOf(BookedPaymentChipLine(id = "code", method = null, label = UiText.Raw(eyebrow))) }
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier
            .fillMaxWidth()
            .background(brand.surfaceTertiaryBackground, shape)
            .border(1.dp, brand.surfacePrimaryBorder, shape),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            Modifier
                .weight(1f)
                .padding(start = Spacing.md, top = Spacing.sm, bottom = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            shown.forEachIndexed { index, line ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) { Tile(line.method) }
                    // The method and its amount on one line, so the amount never sits apart; what it
                    // has left and the confirmation code under them across the full width, each on a
                    // single line.
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            Text(
                                line.label.resolve(),
                                style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                                color = brand.surfacePrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            line.amount?.let {
                                Text(it, style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold), color = brand.surfacePrimaryText, maxLines = 1, softWrap = false)
                            }
                        }
                        if (line.detail.isNotEmpty()) {
                            Text(
                                line.detail.map { it.resolve() }.joinToString(" · "),
                                style = SessionsType.rowSubtitle,
                                color = brand.surfacePrimaryTextSubdued,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (code != null && index == shown.lastIndex) {
                            // A reference, not the news: the card's own type, a step quieter than what
                            // paid. The code itself never breaks or truncates; the word before it gives
                            // way first.
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (lines.isNotEmpty()) {
                                    Text(
                                        eyebrow,
                                        style = SessionsType.caption,
                                        color = brand.surfacePrimaryTextSubdued,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                Text(code, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
        if (receiptUrl != null || code != null) {
            Box {
                val opening = receiptUrl != null && receipts.opening == receiptUrl
                IconButton(onClick = { menuOpen = true }, enabled = !opening) {
                    if (opening) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = brand.surfacePrimaryTextSubdued)
                    } else {
                        Icon(
                            Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.session_booking_payment_actions),
                            tint = brand.surfacePrimaryTextSubdued,
                        )
                    }
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = brand.surfacePrimaryBackground,
                ) {
                    receiptUrl?.let { url ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.purchases_orders_view_receipt), color = brand.surfacePrimaryText) },
                            leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null, tint = brand.surfacePrimaryText) },
                            onClick = {
                                menuOpen = false
                                receipts.open(url)
                            },
                        )
                    }
                    code?.let { value ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.booking_confirmation_code_copy), color = brand.surfacePrimaryText) },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = brand.surfacePrimaryText) },
                            onClick = {
                                menuOpen = false
                                context.getSystemService(ClipboardManager::class.java)
                                    ?.setPrimaryClip(ClipData.newPlainText(eyebrow, value))
                                toasts.show(copied)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** A line's method: its small card, a blank one for nothing paid yet, else a receipt mark. */
@Composable
private fun Tile(method: BookedPaymentChipLine.Method?) {
    val brand = LocalBrandTheme.current
    when (method) {
        BookedPaymentChipLine.Method.Pass -> ProductMiniCard(ProductCardKind.Pass, currentBusinessIssuer(), size = ProductMiniCardSize.Mark)
        BookedPaymentChipLine.Method.Membership -> ProductMiniCard(ProductCardKind.Membership, currentBusinessIssuer(), size = ProductMiniCardSize.Mark)
        BookedPaymentChipLine.Method.Card -> Box(
            Modifier
                .size(width = 24.dp, height = 15.dp)
                .background(brand.surfacePrimaryText, RoundedCornerShape(3.dp)),
        )
        BookedPaymentChipLine.Method.Later -> Box(
            Modifier
                .size(width = 24.dp, height = 15.dp)
                .border(1.dp, brand.surfacePrimaryBorder, RoundedCornerShape(3.dp)),
        )
        null -> Box(
            Modifier
                .size(28.dp)
                .background(brand.accent.copy(alpha = 0.14f), RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * The business on screen, as a pass or membership card's issuer: its name and icon, so every small
 * card wears the business's own mark (its initials when it has no icon), never a bare glyph.
 */
@Composable
internal fun currentBusinessIssuer(): ProductCardIssuer? =
    LocalBusiness.current.chrome?.let { ProductCardIssuer(it.name, it.iconUrl) }
