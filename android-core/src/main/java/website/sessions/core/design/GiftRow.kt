package website.sessions.core.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Redeem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import website.sessions.core.R
import website.sessions.core.model.Id
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * A pass or membership bought for somebody else — `PurchaseItem.gift`, from
 * the buyer's side of the order. Both apps decode it into this and draw it
 * with [GiftSummaryRow], so the buyer's purchase sheet and the staff customer
 * page say the same thing (the web's `purchaseGift` row and the iPhone twin).
 */
data class PurchaseGift(
    val id: Id,
    val recipientName: String,
    val recipientEmail: String,
    val message: String? = null,
    val scheduledSendAt: Instant? = null,
    val sentAt: Instant? = null,
    val claimedAt: Instant? = null,
    /** True both when the buyer kept it and when staff gave it back to them. */
    val keptByBuyer: Boolean = false,
    val awaitingClaim: Boolean = false,
) {
    /**
     * A future-dated gift whose email has not gone yet: the menu, sheet and
     * toast speak of changing the address, since the email still goes on its day.
     */
    fun isScheduled(now: Instant = Instant.now()): Boolean =
        awaitingClaim && sentAt == null && scheduledSendAt != null && scheduledSendAt.isAfter(now)
}

/** Who is looking at the gift: the buyer ("Yours since") or staff ("Returned to …"). */
enum class GiftAudience { Buyer, Staff }

/** The gift row's status line, before it is put into words. */
sealed interface GiftStatus {
    data class Sent(val at: Instant) : GiftStatus
    data class Scheduled(val at: Instant) : GiftStatus
    data object NotSent : GiftStatus
    data class Kept(val at: Instant) : GiftStatus
    data class Claimed(val at: Instant) : GiftStatus
}

/**
 * Where the gift stands, in the order every client checks it. Null for a gift
 * that neither waits nor was claimed — its payment was reversed — which shows
 * no status line at all.
 */
fun PurchaseGift.status(now: Instant = Instant.now()): GiftStatus? = when {
    awaitingClaim && sentAt != null -> GiftStatus.Sent(sentAt)
    isScheduled(now) -> GiftStatus.Scheduled(scheduledSendAt!!)
    awaitingClaim -> GiftStatus.NotSent
    claimedAt != null && keptByBuyer -> GiftStatus.Kept(claimedAt)
    claimedAt != null -> GiftStatus.Claimed(claimedAt)
    else -> null
}

/** "Oct 20, 2026" in [zone]: the medium date the web's gift row uses. */
fun giftDate(instant: Instant, zone: ZoneId): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(zone).format(instant)

@Composable
private fun GiftStatus.label(audience: GiftAudience, ownerName: String, zone: ZoneId): String = when (this) {
    is GiftStatus.Sent -> stringResource(R.string.gift_status_sent, giftDate(at, zone))
    is GiftStatus.Scheduled -> stringResource(R.string.gift_status_scheduled, giftDate(at, zone))
    GiftStatus.NotSent -> stringResource(R.string.gift_status_not_sent)
    is GiftStatus.Kept -> if (audience == GiftAudience.Buyer) {
        stringResource(R.string.gift_status_kept_buyer, giftDate(at, zone))
    } else {
        stringResource(R.string.gift_status_kept_staff, ownerName, giftDate(at, zone))
    }
    is GiftStatus.Claimed -> stringResource(R.string.gift_status_claimed, giftDate(at, zone))
}

/**
 * A failure whose words are the action's own fallback ("Couldn't keep this
 * gift"): its [sessionsUserMessage] is null, so no raw transport or GraphQL
 * text reaches a toast.
 */
private class GiftActionFailed(cause: Throwable) : Exception(cause)

/**
 * Runs a gift mutation, letting only the payload's own message through: a
 * [UserFacingException] (the screen's `errors[0].message`) stays as it is,
 * anything else becomes [GiftActionFailed].
 */
private suspend fun guarded(block: suspend () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: UserFacingException) {
        throw e
    } catch (e: Exception) {
        throw GiftActionFailed(e)
    }
}

/**
 * The "Gift" summary row: who it is for, where the email goes and where it
 * stands. While the gift waits for its recipient, a trailing "…" menu offers
 * "Resend gift email" ("Change recipient email" before a future-dated gift has
 * gone) and keeping it — "Keep it myself" for the buyer, "Give to {owner}" for
 * staff — behind a confirmation on [confirm].
 *
 * [resend] and [keep] run the screen's mutation and throw a
 * [UserFacingException] carrying only the payload's `errors[0].message`; each
 * screen reloads its data inside them. [beforeConfirm] runs before the keep
 * confirmation opens, for a screen that is itself a sheet and must close
 * first. [ownerName] is the buyer the gift falls back to (staff copy). Dates
 * are drawn in [zone].
 */
@Composable
fun GiftSummaryRow(
    gift: PurchaseGift,
    audience: GiftAudience,
    productName: String,
    zone: ZoneId,
    confirm: ConfirmationState,
    resend: suspend (recipientEmail: String?) -> Unit,
    keep: suspend () -> Unit,
    modifier: Modifier = Modifier,
    ownerName: String = "",
    beforeConfirm: () -> Unit = {},
) {
    val brand = LocalBrandTheme.current
    var menuOpen by remember { mutableStateOf(false) }
    var resending by remember { mutableStateOf(false) }
    val keepRequest = keepGiftRequest(gift, audience, productName, ownerName, zone, keep)
    val scheduled = gift.isScheduled()

    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.gift_row_label),
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
            )
            Text(
                stringResource(R.string.gift_row_value, gift.recipientName),
                style = SessionsType.rowTitle,
                color = brand.surfacePrimaryText,
            )
            Text(gift.recipientEmail, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            gift.status()?.let {
                Text(it.label(audience, ownerName, zone), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
        }
        if (gift.awaitingClaim) {
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Filled.MoreHoriz,
                        contentDescription = stringResource(R.string.gift_menu, gift.recipientName),
                        tint = brand.surfacePrimaryText,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (scheduled) R.string.gift_menu_change else R.string.gift_menu_resend)) },
                        leadingIcon = { Icon(if (scheduled) Icons.Outlined.Edit else Icons.AutoMirrored.Outlined.Send, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            resending = true
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (audience == GiftAudience.Buyer) {
                                    stringResource(R.string.gift_menu_keep_buyer)
                                } else {
                                    stringResource(R.string.gift_menu_keep_staff, ownerName)
                                },
                            )
                        },
                        leadingIcon = { Icon(Icons.Outlined.Redeem, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            beforeConfirm()
                            confirm.request(keepRequest)
                        },
                    )
                }
            }
        }
    }

    if (resending) {
        ResendGiftSheet(gift = gift, zone = zone, onDismiss = { resending = false }, send = resend)
    }
}

/**
 * The keep confirmation, in the buyer's ("Keep gift") or staff's ("Give gift
 * to {owner}") words. A failure toasts the action's own fallback, with the
 * payload's message beneath it when there is one. A gift whose email hasn't
 * gone out has no link to stop, so its message says the email won't be sent.
 */
@Composable
fun keepGiftRequest(
    gift: PurchaseGift,
    audience: GiftAudience,
    productName: String,
    ownerName: String,
    zone: ZoneId,
    perform: suspend () -> Unit,
): ConfirmationRequest = if (audience == GiftAudience.Buyer) {
    ConfirmationRequest(
        title = stringResource(R.string.gift_keep_title_buyer),
        message = if (gift.isScheduled()) {
            stringResource(
                R.string.gift_keep_message_buyer_scheduled,
                productName,
                gift.recipientName,
                giftDate(gift.scheduledSendAt!!, zone),
            )
        } else {
            stringResource(R.string.gift_keep_message_buyer, productName, gift.recipientName)
        },
        confirmLabel = stringResource(R.string.gift_keep_confirm_buyer),
        successMessage = stringResource(R.string.gift_keep_success_buyer),
        failureMessage = stringResource(R.string.gift_keep_error),
        illustration = ConfirmIllustrationKind.Approve,
        tone = ConfirmationRequest.Tone.Neutral,
        perform = { guarded(perform) },
    )
} else {
    ConfirmationRequest(
        title = stringResource(R.string.gift_keep_title_staff, ownerName),
        message = if (gift.isScheduled()) {
            stringResource(
                R.string.gift_keep_message_staff_scheduled,
                ownerName,
                productName,
                gift.recipientName,
                giftDate(gift.scheduledSendAt!!, zone),
            )
        } else {
            stringResource(R.string.gift_keep_message_staff, ownerName, productName, gift.recipientName)
        },
        confirmLabel = stringResource(R.string.gift_keep_confirm_staff, ownerName),
        successMessage = stringResource(R.string.gift_keep_success_staff, ownerName),
        failureMessage = stringResource(R.string.gift_give_error, ownerName),
        illustration = ConfirmIllustrationKind.Approve,
        tone = ConfirmationRequest.Tone.Neutral,
        perform = { guarded(perform) },
    )
}

/** Non-empty and has an "@": the check every client makes before sending. */
fun isPlausibleGiftEmail(email: String): Boolean = email.trim().let { it.isNotEmpty() && '@' in it }

/**
 * "Resend gift" — or "Change recipient email" for a future-dated gift that
 * has not gone yet: the recipient's address, prefilled and correctable, and
 * Send (Save). An unchanged address resends to it; a corrected one replaces it
 * on the gift. Reports "Gift email sent" ("Recipient email updated") and
 * closes. A refusal stays under the field, marked invalid and announced,
 * until the address is edited.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResendGiftSheet(
    gift: PurchaseGift,
    zone: ZoneId,
    onDismiss: () -> Unit,
    send: suspend (recipientEmail: String?) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !sending })
    var email by remember(gift.id) { mutableStateOf(gift.recipientEmail) }
    var error by remember { mutableStateOf<String?>(null) }
    val scheduled = gift.isScheduled()
    val sentMessage = stringResource(if (scheduled) R.string.gift_resend_updated else R.string.gift_resend_sent)
    val fallback = stringResource(R.string.gift_resend_error)
    val helper = if (scheduled) {
        stringResource(R.string.gift_change_helper, giftDate(gift.scheduledSendAt!!, zone))
    } else {
        stringResource(R.string.gift_resend_helper, gift.recipientName)
    }
    val trimmed = email.trim()
    val valid = isPlausibleGiftEmail(trimmed)

    fun submit() {
        if (sending || !valid) return
        sending = true
        error = null
        scope.launch {
            try {
                guarded { send(trimmed.takeIf { it != gift.recipientEmail }) }
                toasts.show(sentMessage, tone = Toast.Tone.Positive)
                runCatching { sheetState.hide() }
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = (e as? UserFacingException)?.message?.takeIf { it.isNotBlank() } ?: fallback
            } finally {
                sending = false
            }
        }
    }

    SessionsModalBottomSheet(
        onDismissRequest = { if (!sending) onDismiss() },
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
            Text(
                stringResource(if (scheduled) R.string.gift_change_title else R.string.gift_resend_title),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    error = null
                },
                label = { Text(stringResource(R.string.gift_resend_email_label)) },
                supportingText = {
                    val shown = error
                    if (shown != null) {
                        Text(shown, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                    } else {
                        Text(helper)
                    }
                },
                isError = error != null,
                singleLine = true,
                readOnly = sending,
                shape = brandFieldShape(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
            SessionsButton(
                stringResource(if (scheduled) R.string.gift_change_save else R.string.gift_resend_send),
                onClick = { submit() },
                enabled = valid,
                loading = sending,
            )
        }
    }
}
