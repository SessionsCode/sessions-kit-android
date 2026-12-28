package website.sessions.buyer.ui.checkout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.minimumInteractiveComponentSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import website.sessions.buyer.R
import website.sessions.buyer.data.GiftCardScan
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.GiftCardCodeCard
import website.sessions.core.design.InlineError
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.SessionsCloseButton
import website.sessions.core.design.SessionsConfirmButton
import website.sessions.core.design.SessionsConfirmLabel
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.rememberReduceMotion
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.core.util.Money
import website.sessions.core.util.UiText
import kotlin.math.max

// The checkout's codes, one sheet per kind — the web's and iPhone's checkout code sheets.
//
// - In the card's row, two tinted pills, Discount and Gift card ([CheckoutCodes]); each opens its
//   own short sheet ([CheckoutCodeSheet]): a ticket stub over the discount field, the business's
//   gift card over the gift card's, whose code slot fills in as it's typed.
// - The sheet's checkmark (or Done on the keyboard) tries the code through the checkout's own
//   preview. A refused code keeps the sheet up with the server's reason under the field, which
//   shakes once, the text selected so typing replaces it; an accepted one closes the sheet.
// - Applied, the pill gives way to an [AppliedCodeRow]: the kind's tile, the code (a gift card's
//   last four only), what it took off and an X to remove it.

/** The two kinds of code a checkout takes. */
enum class CheckoutCodeKind { Discount, GiftCard }

/** One code the preview credited, and what it took off (null when the preview didn't say). */
data class AppliedCheckoutCode(val kind: CheckoutCodeKind, val code: String, val amountOff: Int?)

/** How a code is drawn: the gift card's masked form and its card face's slot. */
object CheckoutCodeFormat {
    /** The code's letters and digits alone, in capitals: what the slot and the mask read. */
    fun normalized(code: String): String = code.filter { it.isLetterOrDigit() }.uppercase()

    /** A gift card's last four, never the whole code. */
    fun lastFour(code: String): String = normalized(code).takeLast(4)

    /** "•••• 32J4". */
    fun maskedGiftCard(code: String): String = "•••• ${lastFour(code)}"

    /**
     * The card face's code slot: what's typed in groups of four, a group still being typed padded
     * with `·`, and at least [minGroups] groups, the untyped ones all dots. A code longer than
     * those groups (Sessions mints 26 characters) is complete as it is: its short last group gets
     * no dots, as on the web and iPhone.
     */
    fun slotGroups(code: String, minGroups: Int = 4): List<SlotGroup> {
        val normalized = normalized(code)
        val groups = normalized.chunked(4)
        val pads = normalized.length <= minGroups * 4
        return List(max(minGroups, groups.size)) { index ->
            val typed = groups.getOrNull(index).orEmpty()
            SlotGroup(typed, if (pads) 4 - typed.length else 0)
        }
    }

    /** One group of four in the slot: [typed] characters, then [missing] faint dots. */
    data class SlotGroup(val typed: String, val missing: Int)
}

/**
 * The codes in the card's row: an applied row for each code the preview credited, and a pill for
 * each kind this checkout takes that isn't applied yet ([offersDiscount], [offersGiftCard]).
 * Every row and pill comes and goes animated. While a gift card the buyer holds already pays
 * ([besideHeldGiftCard]), the gift card pill offers to use another in its place: an order spends
 * one gift card.
 *
 * A code that applies while the checkout is up takes TalkBack's focus through [focus]. A checkout
 * that draws its codes in more than one place passes one [focus] to each, with [active] true only
 * where they're showing. The product sheet does this: a code that covers the whole price takes the
 * card's row away, and the applied code moves to where the card was.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheckoutCodes(
    discount: AppliedCheckoutCode?,
    giftCard: AppliedCheckoutCode?,
    offersDiscount: Boolean,
    offersGiftCard: Boolean,
    currency: String,
    onAdd: (CheckoutCodeKind) -> Unit,
    onRemove: (CheckoutCodeKind) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    besideHeldGiftCard: Boolean = false,
    focus: CheckoutCodesFocus = rememberCheckoutCodesFocus(discount?.code, giftCard?.code),
    active: Boolean = true,
) {
    Column(modifier.fillMaxWidth()) {
        AppliedSlot(CheckoutCodeKind.Discount, discount, currency, enabled, onRemove, focus, active)
        AppliedSlot(CheckoutCodeKind.GiftCard, giftCard, currency, enabled, onRemove, focus, active)
        val pillDiscount = offersDiscount && discount == null
        val pillGiftCard = offersGiftCard && giftCard == null
        AnimatedVisibility(visible = pillDiscount || pillGiftCard, enter = sessionsEnter(), exit = sessionsExit()) {
            FlowRow(
                Modifier.padding(top = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                PillSlot(pillDiscount) { CheckoutCodePill(CheckoutCodeKind.Discount, enabled) { onAdd(CheckoutCodeKind.Discount) } }
                PillSlot(pillGiftCard) {
                    CheckoutCodePill(CheckoutCodeKind.GiftCard, enabled, besideHeldGiftCard) { onAdd(CheckoutCodeKind.GiftCard) }
                }
            }
        }
    }
}

/**
 * The code that just applied and is still to take TalkBack's focus, kept above the checkout's
 * [CheckoutCodes] so that whichever one is showing the code takes it. A code already applied as
 * the checkout opens never takes it.
 */
@Stable
class CheckoutCodesFocus internal constructor(discount: String?, giftCard: String?) {
    internal var pending by mutableStateOf<CheckoutCodeKind?>(null)
    private val was = mutableMapOf(CheckoutCodeKind.Discount to discount, CheckoutCodeKind.GiftCard to giftCard)

    internal fun observe(kind: CheckoutCodeKind, code: String?) {
        val arrived = code != null && was[kind] == null
        was[kind] = code
        if (arrived) {
            pending = kind
        } else if (code == null && pending == kind) {
            pending = null
        }
    }
}

/** A [CheckoutCodesFocus] that follows the checkout's applied [discount] and [giftCard] codes. */
@Composable
fun rememberCheckoutCodesFocus(discount: String?, giftCard: String?): CheckoutCodesFocus {
    val focus = remember { CheckoutCodesFocus(discount, giftCard) }
    LaunchedEffect(discount) { focus.observe(CheckoutCodeKind.Discount, discount) }
    LaunchedEffect(giftCard) { focus.observe(CheckoutCodeKind.GiftCard, giftCard) }
    return focus
}

@Composable
private fun AppliedSlot(
    kind: CheckoutCodeKind,
    code: AppliedCheckoutCode?,
    currency: String,
    enabled: Boolean,
    onRemove: (CheckoutCodeKind) -> Unit,
    codesFocus: CheckoutCodesFocus,
    active: Boolean,
) {
    // Keep the last code while the row leaves, so it doesn't blank before it folds.
    var shown by remember { mutableStateOf(code) }
    if (code != null) shown = code
    // A code that applies while the checkout is up (never one already on as it opens) takes
    // TalkBack's focus once its sheet has gone, as iOS's `.accessibilityFocused` and the web's focus
    // on Remove do, so focus doesn't fall back to the top of the screen. Only the codes that are
    // showing take it: the card's row may be folding away under a code that covered the price.
    val focus = remember { FocusRequester() }
    val context = LocalContext.current
    val window = LocalWindowInfo.current
    LaunchedEffect(codesFocus, active) {
        if (!active) return@LaunchedEffect
        while (true) {
            snapshotFlow { codesFocus.pending == kind }.first { it }
            val talkBack = context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
            if (talkBack) {
                // The code's sheet is its own window: wait for it to go, and this one to have focus again.
                delay(100)
                snapshotFlow { window.isWindowFocused }.first { it }
                runCatching { focus.requestFocus() }
            }
            if (codesFocus.pending == kind) codesFocus.pending = null
        }
    }
    AnimatedVisibility(visible = code != null, enter = sessionsEnter(), exit = sessionsExit()) {
        shown?.let { applied ->
            AppliedCodeRow(
                applied,
                currency,
                enabled = enabled,
                onRemove = { onRemove(applied.kind) },
                modifier = Modifier.padding(vertical = Spacing.xs).focusRequester(focus).focusable(),
            )
        }
    }
}

@Composable
private fun PillSlot(visible: Boolean, content: @Composable () -> Unit) {
    val reduceMotion = rememberReduceMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) fadeIn() else fadeIn() + scaleIn(initialScale = 0.9f),
        exit = if (reduceMotion) fadeOut() else fadeOut() + scaleOut(targetScale = 0.9f),
    ) { content() }
}

/** The kind's glyph: a price tag for a discount, a gift for a gift card. */
private fun CheckoutCodeKind.icon() = when (this) {
    CheckoutCodeKind.Discount -> Icons.Outlined.Sell
    CheckoutCodeKind.GiftCard -> Icons.Outlined.CardGiftcard
}

/** The pill's word beside a held gift card: "Another gift card". */
@Composable
private fun CheckoutCodeKind.pillWord(besideHeldGiftCard: Boolean): String =
    if (this == CheckoutCodeKind.GiftCard && besideHeldGiftCard) stringResource(R.string.checkout_code_another_gift_card) else noun()

/** "Discount" / "Gift card": the pill's word and the applied row's subtitle. */
@Composable
private fun CheckoutCodeKind.noun(): String = stringResource(
    when (this) {
        CheckoutCodeKind.Discount -> R.string.checkout_discount
        CheckoutCodeKind.GiftCard -> R.string.checkout_gift_card
    },
)

/** "Add discount" / "Add gift card": the pill's name to TalkBack and its sheet's heading. */
@Composable
fun CheckoutCodeKind.addLabel(): String = stringResource(
    when (this) {
        CheckoutCodeKind.Discount -> R.string.checkout_code_add_discount
        CheckoutCodeKind.GiftCard -> R.string.checkout_code_add_gift_card
    },
)

/**
 * "Use another gift card": the gift card pill's name to TalkBack and its sheet's heading while a
 * gift card the buyer holds already pays; [addLabel] otherwise.
 */
@Composable
fun CheckoutCodeKind.addLabel(besideHeldGiftCard: Boolean): String =
    if (this == CheckoutCodeKind.GiftCard && besideHeldGiftCard) stringResource(R.string.checkout_code_use_another_gift_card) else addLabel()

/** One kind's entry point: its glyph and noun on the accent's soft wash, in a capsule. */
@Composable
fun CheckoutCodePill(kind: CheckoutCodeKind, enabled: Boolean = true, besideHeldGiftCard: Boolean = false, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    val name = kind.addLabel(besideHeldGiftCard)
    Row(
        Modifier
            // A small clickable keeps its size; Compose widens its touch area to 48dp in hit testing.
            .clip(brand.radii.roundShape)
            .background(brand.accent.copy(alpha = 0.12f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = name }
            .padding(horizontal = Spacing.md, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(kind.icon(), contentDescription = null, tint = brand.accentText, modifier = Modifier.size(16.dp))
        // The pill reads as its name alone ("Add discount"), not the name and then the word again.
        Text(kind.pillWord(besideHeldGiftCard), style = SessionsType.captionStrong, color = brand.accentText, modifier = Modifier.clearAndSetSemantics {})
    }
}

/** The face codes are drawn in: monospaced and semibold, a little apart. */
private fun codeStyle(size: Float, tracking: Float) = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontSize = size.sp,
    letterSpacing = tracking.em,
)

/**
 * An applied code in the card's row: the kind's glyph on a tile of the brand's wash (as the pill
 * it replaced), the code (a gift card's last four only) over the kind's name, what it took off in
 * the positive colour, and an X to remove it. TalkBack reads "Discount SPRING, minus $18.00" as one element, with Remove as its one
 * action; the X is for touch alone.
 */
@Composable
fun AppliedCodeRow(
    code: AppliedCheckoutCode,
    currency: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val brand = LocalBrandTheme.current
    val drawn = if (code.kind == CheckoutCodeKind.GiftCard) CheckoutCodeFormat.maskedGiftCard(code.code) else code.code.trim().uppercase()
    val amount = code.amountOff?.takeIf { it > 0 }?.let { Money.format(it, currency) }
    val subject = when (code.kind) {
        CheckoutCodeKind.Discount -> stringResource(R.string.checkout_code_discount_spoken, drawn)
        CheckoutCodeKind.GiftCard -> stringResource(R.string.checkout_code_gift_card_spoken, CheckoutCodeFormat.lastFour(code.code))
    }
    val spoken = amount?.let { stringResource(R.string.checkout_code_applied_spoken, subject, it) } ?: subject
    val removeLabel = stringResource(R.string.checkout_remove_code)
    Row(
        modifier
            .fillMaxWidth()
            // One element to TalkBack, its children's own semantics (the X's button among them) cleared.
            .clearAndSetSemantics {
                contentDescription = spoken
                if (enabled) customActions = listOf(CustomAccessibilityAction(removeLabel) { onRemove(); true })
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(brand.radii.nested.smShape)
                .background(brand.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(code.kind.icon(), contentDescription = null, tint = brand.accentText, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(drawn, style = codeStyle(14f, 0.04f), color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(code.kind.noun(), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
        if (amount != null) {
            Text(
                "−$amount",
                style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                color = brand.positive,
            )
        }
        // A small round X for touch; TalkBack has the row's Remove action instead.
        Box(
            Modifier
                .size(28.dp)
                .clip(brand.radii.roundShape)
                .background(brand.surfacePrimaryTextSubdued.copy(alpha = 0.12f))
                .clickable(enabled = enabled, role = Role.Button, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(14.dp))
        }
    }
}

/**
 * One kind's code sheet, sized to its content: the drag handle, the X at the header's start and
 * the checkmark ([confirmLabel], Apply by default) at its end, the kind's picture, one big code
 * field that has focus as the sheet opens, and its help line.
 *
 * [onApply] tries the code: null when it took (the sheet slides away, then [onDismiss]), else the
 * reason it didn't (the server's words, or a localized fallback), which the sheet says under the field. [title] and [help] default to the
 * checkout's; the account's Redeem a gift card sheet passes its own title and a [description] of
 * what redeeming does, under the card, and keeps the checkout's help line. [initialValue] fills the field
 * (a gift card link the app was opened with) without applying it: the person confirms.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutCodeSheet(
    kind: CheckoutCodeKind,
    onDismiss: () -> Unit,
    onApply: suspend (String) -> UiText?,
    title: String = kind.addLabel(),
    help: String? = null,
    description: String? = null,
    confirmLabel: String = stringResource(R.string.checkout_apply_code),
    businessName: String? = LocalBusiness.current.chrome?.name,
    businessIconUrl: String? = LocalBusiness.current.chrome?.iconUrl,
    initialValue: String = "",
) {
    val brand = LocalBrandTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var applying by remember { mutableStateOf(false) }

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    SessionsModalBottomSheet(
        onDismissRequest = { if (!applying) onDismiss() },
        sheetState = sheetState,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        CheckoutCodeSheetContent(
            kind = kind,
            title = title,
            help = help ?: stringResource(
                when (kind) {
                    CheckoutCodeKind.Discount -> R.string.checkout_code_discount_help
                    CheckoutCodeKind.GiftCard -> R.string.checkout_code_gift_card_help
                },
            ),
            description = description,
            confirmLabel = confirmLabel,
            businessName = businessName,
            businessIconUrl = businessIconUrl,
            onClose = { if (!applying) close() },
            onApplyingChange = { applying = it },
            onApply = onApply,
            onApplied = { close() },
            initialValue = initialValue,
        )
    }
}

/**
 * What [CheckoutCodeSheet] holds, under its drag handle: the header, the picture, the field and its
 * help or refusal. Split out so a preview can draw it without the sheet's window.
 */
@Composable
internal fun CheckoutCodeSheetContent(
    kind: CheckoutCodeKind,
    title: String,
    help: String,
    description: String? = null,
    confirmLabel: String,
    businessName: String?,
    businessIconUrl: String?,
    onClose: () -> Unit,
    onApplyingChange: (Boolean) -> Unit,
    onApply: suspend (String) -> UiText?,
    onApplied: () -> Unit,
    initialValue: String = "",
    initialError: String? = null,
    requestsFocus: Boolean = true,
) {
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val view = LocalView.current
    val focus = remember { FocusRequester() }
    var field by remember { mutableStateOf(TextFieldValue(initialValue, TextRange(initialValue.length))) }
    var error by remember { mutableStateOf(initialError) }
    // Google's scanner couldn't start (no Play services module, an emulator): not the person's
    // doing, so a neutral note under the field rather than the field's error, gone once they type.
    var noCamera by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }

    // Focus lands in the field as the sheet opens, the keyboard with it.
    LaunchedEffect(Unit) {
        if (!requestsFocus) return@LaunchedEffect
        delay(120)
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }

    fun apply() {
        val candidate = field.text.trim()
        if (candidate.isEmpty() || applying) return
        scope.launch {
            applying = true
            onApplyingChange(true)
            error = null
            val refusal = try {
                onApply(candidate)
            } finally {
                applying = false
                onApplyingChange(false)
            }
            if (refusal == null) {
                keyboard?.hide()
                onApplied()
            } else {
                error = when (refusal) {
                    is UiText.Raw -> refusal.value
                    is UiText.Res -> context.getString(refusal.id, *refusal.args)
                }
                // The text stays, selected, so typing replaces it.
                field = field.copy(selection = TextRange(0, field.text.length))
                runCatching { focus.requestFocus() }
                if (!reduceMotion) {
                    shake.snapTo(0f)
                    shake.animateTo(
                        0f,
                        keyframes {
                            durationMillis = 360
                            -10f at 50
                            10f at 110
                            -7f at 170
                            7f at 230
                            -3f at 290
                        },
                    )
                }
            }
        }
    }

    val giftCard = kind == CheckoutCodeKind.GiftCard
    val fieldLabel = stringResource(if (giftCard) R.string.checkout_gift_card_code else R.string.checkout_discount_code)
    Column(
        Modifier
            .fillMaxWidth()
            .semantics { paneTitle = title }
            .padding(bottom = Spacing.xl),
    ) {
        // The header: X at the start, the heading, the checkmark at the end (Material's sheet shape).
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SessionsCloseButton(onClick = onClose, enabled = !applying)
            Text(
                title,
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = Spacing.xs).semantics { heading() },
            )
            SessionsConfirmButton(
                onClick = { apply() },
                label = SessionsConfirmLabel.Custom(confirmLabel),
                enabled = field.text.isNotBlank(),
                loading = applying,
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.lg).padding(top = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (giftCard) {
                GiftCardCodeFace(code = field.text, businessName = businessName, businessIconUrl = businessIconUrl)
            } else {
                TicketStubIllustration()
            }
            if (description != null) {
                Text(description, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
            val critical = brand.critical
            OutlinedTextField(
                value = field,
                onValueChange = {
                    // Capitals whatever the keyboard sends (a hardware keyboard or a paste skips the
                    // IME's caps): codes are matched without case, and the card's slot reads in capitals.
                    val upper = it.text.uppercase().takeIf { caps -> caps.length == it.text.length }?.let { caps -> it.copy(text = caps) } ?: it
                    if (upper.text != field.text) {
                        error = null
                        noCamera = false
                    }
                    field = upper
                },
                label = { Text(fieldLabel) },
                textStyle = codeStyle(if (giftCard) 18f else 22f, 0.08f).copy(color = brand.surfacePrimaryText),
                singleLine = true,
                isError = error != null,
                // Read-only, never disabled, while the code is checked: disabling drops focus, and a
                // refused code has to stay in a focused field so typing replaces it.
                readOnly = applying,
                shape = brandFieldShape(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { apply() }),
                trailingIcon = if (giftCard) {
                    {
                        // Each icon keeps its 48dp target, but the two overlap so the 32dp circles
                        // sit 6dp apart and read as one pair, as on iPhone; a hair off the field's edge.
                        Row(
                            Modifier.padding(end = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy((-10).dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PastePill(enabled = !applying) { pasted ->
                                // A copied gift card link pastes as its code, as on the web; other
                                // text goes in as it is, in capitals unless it's a link.
                                val text = GiftCardScan.parse(pasted)?.code
                                    ?: pasted.takeIf { "://" in it }
                                    ?: pasted.uppercase()
                                field = TextFieldValue(text, TextRange(text.length))
                                error = null
                                noCamera = false
                            }
                            // A scanned gift card is the person's own card in hand: its code goes in
                            // and is tried at once, through the same apply as the checkmark (beside a
                            // held card, the scanned one replaces it for this checkout as a typed one does).
                            ScanPill(enabled = !applying) { outcome ->
                                noCamera = false
                                when (outcome) {
                                    is GiftCardScanOutcome.Code -> {
                                        view.scanHaptic(accepted = true)
                                        field = TextFieldValue(outcome.code, TextRange(outcome.code.length))
                                        error = null
                                        apply()
                                    }
                                    GiftCardScanOutcome.NotAGiftCard -> {
                                        view.scanHaptic(accepted = false)
                                        error = context.getString(R.string.checkout_code_scan_not_gift_card)
                                    }
                                    GiftCardScanOutcome.Unavailable -> {
                                        error = null
                                        noCamera = true
                                        // Back to typing: the field takes focus, keyboard and all.
                                        focus.requestFocus()
                                    }
                                }
                            }
                        }
                    }
                } else {
                    null
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = brand.accent,
                    focusedLabelColor = brand.accentText,
                    cursorColor = brand.accent,
                    errorBorderColor = critical,
                    errorLabelColor = critical,
                    errorCursorColor = critical,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                    .focusRequester(focus),
            )
            // The help line, or in its place why there's no camera to scan with, or the server's
            // reason a code didn't take.
            Column {
                AnimatedVisibility(visible = error == null && !noCamera, enter = sessionsEnter(), exit = sessionsExit()) {
                    Text(help, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.padding(horizontal = Spacing.xs))
                }
                AnimatedVisibility(visible = error == null && noCamera, enter = sessionsEnter(), exit = sessionsExit()) {
                    NoCameraNote(Modifier.padding(horizontal = Spacing.xs))
                }
                InlineError(error, Modifier.padding(horizontal = Spacing.xs))
            }
        }
    }
}

/**
 * Under the gift card field when Google's scanner can't start: a camera glyph, "No camera to scan
 * with" and the way on, in the help line's neutral ink, never the error's critical one.
 */
@Composable
private fun NoCameraNote(modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            Icons.Outlined.PhotoCamera,
            contentDescription = null,
            tint = brand.surfacePrimaryTextSubdued,
            modifier = Modifier.size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.checkout_code_scan_unavailable_title), style = SessionsType.captionStrong, color = brand.surfacePrimaryText)
            Text(stringResource(R.string.checkout_code_scan_unavailable), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
    }
}

/** "Paste" in the gift card field's trailing edge: the clipboard's text, straight into the field. */
@Composable
private fun PastePill(enabled: Boolean, onPaste: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    FieldIconPill(Icons.Outlined.ContentPaste, stringResource(R.string.checkout_code_paste), enabled) {
        clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let(onPaste)
    }
}

/**
 * Paste and Scan in the gift card field's trailing edge: a tinted round icon each, so the two
 * leave the field room for a whole code. Words only as their labels, each a full touch target.
 */
@Composable
private fun FieldIconPill(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .minimumInteractiveComponentSize()
            .clip(brand.radii.roundShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(32.dp).clip(brand.radii.roundShape).background(brand.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(18.dp))
        }
    }
}

/** A light tap as a scan lands: confirm for a gift card, reject for any other code (iPhone's twin). */
private fun View.scanHaptic(accepted: Boolean) {
    performHapticFeedback(
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                if (accepted) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
            else -> HapticFeedbackConstants.CONTEXT_CLICK
        },
    )
}

/** What a gift card scan came back with; a cancelled scan reports nothing. */
internal sealed interface GiftCardScanOutcome {
    data class Code(val code: String) : GiftCardScanOutcome
    /** A QR code that isn't a gift card's link or code. */
    data object NotAGiftCard : GiftCardScanOutcome
    /** No scanner on this device (no Google Play services, or its module couldn't load). */
    data object Unavailable : GiftCardScanOutcome
}

/**
 * "Scan" beside Paste: Google's code scanner (Play services draws the camera, so the app asks for
 * no camera permission and carries no camera library), QR codes only. What it reads goes through
 * [GiftCardScan]: a gift card link's code or a bare code; anything else isn't a gift card.
 */
@Composable
private fun ScanPill(enabled: Boolean, onResult: (GiftCardScanOutcome) -> Unit) {
    val context = LocalContext.current
    var scanning by remember { mutableStateOf(false) }
    FieldIconPill(Icons.Outlined.QrCodeScanner, stringResource(R.string.checkout_code_scan), enabled && !scanning) {
        scanning = true
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        runCatching { GmsBarcodeScanning.getClient(context, options).startScan() }
            .onFailure {
                scanning = false
                onResult(GiftCardScanOutcome.Unavailable)
            }
            .getOrNull()
            ?.addOnSuccessListener { barcode ->
                val scan = barcode.rawValue?.let(GiftCardScan::parse)
                onResult(if (scan != null) GiftCardScanOutcome.Code(scan.code) else GiftCardScanOutcome.NotAGiftCard)
            }
            ?.addOnFailureListener { onResult(GiftCardScanOutcome.Unavailable) }
            ?.addOnCompleteListener { scanning = false }
    }
}

/** A ticket's outline: a rounded card with a notch bitten out of its top and foot at [notchX]. */
private fun ticketShape(notchX: Float, notchRadius: Float, corner: Float) = GenericShape { size, _ ->
    val body = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(corner, corner))) }
    val notches = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(Offset(notchX, 0f), notchRadius))
        addOval(androidx.compose.ui.geometry.Rect(Offset(notchX, size.height), notchRadius))
    }
    addPath(Path.combine(PathOperation.Difference, body, notches))
}

/**
 * The discount sheet's picture: a ticket stub on the brand's accent wash, tipped a little — a "%" in
 * its stub past a dashed perforation with a notch at each end, two lines of text beside it.
 * Decorative.
 */
@Composable
fun TicketStubIllustration(modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val stub = 52.dp
    Box(
        modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(brand.radii.cardShape)
            .background(brand.accent.copy(alpha = 0.12f))
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val shape = with(density) { ticketShape(stub.toPx(), 6.dp.toPx(), brand.radii.nested.sm.toPx()) }
        val rule = brand.surfacePrimaryTextSubdued.copy(alpha = 0.22f)
        Box(
            Modifier
                .size(width = 168.dp, height = 64.dp)
                .rotate(-4f)
                .shadow(4.dp, shape)
                .background(brand.surfacePrimaryBackground, shape),
        ) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(stub).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text("%", style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold), color = brand.accent)
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().padding(horizontal = Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                ) {
                    Box(Modifier.fillMaxWidth(0.8f).height(6.dp).clip(CircleShape).background(brand.accent.copy(alpha = 0.5f)))
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(rule))
                }
            }
            // The perforation, between the notches.
            Canvas(Modifier.fillMaxHeight().width(2.dp).offset(x = stub - 1.dp)) {
                val dash = 4.dp.toPx()
                drawLine(
                    rule,
                    Offset(size.width / 2, 8.dp.toPx()),
                    Offset(size.width / 2, size.height - 8.dp.toPx()),
                    strokeWidth = size.width,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 0.75f)),
                )
            }
        }
    }
}

/**
 * The gift card sheet's picture, and the Redeem a gift card sheet's: the business's gift card drawn
 * as the web's shop draws it, in its surface-dominant blend ([GiftCardCodeCard]), with a code slot
 * along its foot that fills in group by group as [code] is typed. Decorative: the field beside it
 * says the same.
 */
@Composable
fun GiftCardCodeFace(code: String, businessName: String?, businessIconUrl: String?, modifier: Modifier = Modifier) {
    val ink = LocalBrandTheme.current.surfacePrimaryText
    Box(modifier.fillMaxWidth().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        GiftCardCodeCard(
            kindLabel = stringResource(R.string.checkout_gift_card),
            issuer = businessName?.takeIf { it.isNotBlank() }?.let { ProductCardIssuer(it, businessIconUrl) },
            modifier = Modifier.widthIn(max = 320.dp),
        ) { fontSize ->
            // A long code (26 characters) wraps onto a second line a group at a time: the groups
            // are the only places the line can break.
            Text(slotText(code, ink), style = codeStyle(fontSize.value, 0.12f), maxLines = 2)
        }
    }
}

/** The slot's groups: typed characters in the card's ink, what's left as faint dots. */
private fun slotText(code: String, ink: Color): AnnotatedString = buildAnnotatedString {
    CheckoutCodeFormat.slotGroups(code).forEachIndexed { index, group ->
        if (index > 0) append(" ")
        withStyle(SpanStyle(color = ink)) { append(group.typed) }
        if (group.missing > 0) withStyle(SpanStyle(color = ink.copy(alpha = 0.4f))) { append("·".repeat(group.missing)) }
    }
}

/**
 * Which kind's sheet is up, if any: the state a checkout holds for [CheckoutCodes]'s pills.
 */
@Composable
fun rememberCheckoutCodeSheet() = remember { mutableStateOf<CheckoutCodeKind?>(null) }
