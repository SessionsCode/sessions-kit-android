package website.sessions.core.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import website.sessions.core.R
import website.sessions.core.graphql.GraphQlException
import java.io.IOException
import java.util.UUID

/**
 * A destructive (or consequential) action waiting for the person to confirm
 * it — the native form of the web's confirm → report → animate beats, and
 * the Android twin of the Swift `ConfirmationRequest`.
 *
 * Hand one to [ConfirmationState.request] from the trigger instead of running
 * the mutation. [ConfirmationHost] presents the sheet, runs [perform] behind a
 * busy primary button, closes, and reports the outcome through the
 * [ToastCenter]: [successMessage] on success, or [failureMessage] with the
 * server's message as its detail on failure. [perform] animates the row out
 * itself (mark it removing, then hold the refetch [SessionsMotion.LEAVE_MS]).
 *
 * Copy rules: [title] names the act and the thing ("Cancel Unlimited monthly",
 * or its kind when it has no name: "Delete alert"), never "this" and never a
 * question mark; [message] says what actually happens; [confirmLabel] repeats
 * the verb with the kind of thing ("Cancel membership"), never a bare verb; the
 * toasts name the object. [illustration] is the shared spot drawing for the
 * act; every caller names it, since [confirmLabel] is localized and can't be
 * read for its verb.
 *
 * [tone] is [Tone.Destructive] (red) only when there is nothing to switch
 * back: a reversible act (unpair, disconnect, sign out, close) is
 * [Tone.Neutral].
 */
data class ConfirmationRequest(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val successMessage: String,
    val failureMessage: String,
    val illustration: ConfirmIllustrationKind,
    val tone: Tone = Tone.Destructive,
    val id: String = UUID.randomUUID().toString(),
    val perform: suspend () -> Unit,
) {
    enum class Tone {
        /** Takes something away for good: critical primary button. */
        Destructive,

        /** A reversible but consequential switch: accent primary button. */
        Neutral,
    }
}

/** Holds the confirmation on screen; see [rememberConfirmationState]. */
@Stable
class ConfirmationState {
    var current: ConfirmationRequest? by mutableStateOf(null)
        internal set

    /** Opens the confirmation sheet for [request]. */
    fun request(request: ConfirmationRequest) {
        current = request
    }
}

@Composable
fun rememberConfirmationState(): ConfirmationState = remember { ConfirmationState() }

/**
 * An error whose message is meant for people — a GraphQL `errors[0].message`
 * or a mutation's own `userErrors` entry. Throw it from a
 * [ConfirmationRequest.perform] that reads a mutation's error payload.
 */
class UserFacingException(message: String) : Exception(message)

/**
 * The message to show people for this error, or null when it is technical.
 * Only a GraphQL error's first message or a [UserFacingException] qualify, so
 * nothing like an exception's `toString()` ever reaches the screen.
 */
fun Throwable.sessionsUserMessage(): String? = when (this) {
    is UserFacingException -> message
    is GraphQlException.GraphQlErrors -> errors.firstOrNull()?.message?.takeIf { it.isNotBlank() }
    is GraphQlException.Transport -> null
    is IOException -> null
    else -> null
}

/**
 * Presents [state]'s request as a confirmation `ModalBottomSheet`: the spot
 * [ConfirmIllustration], the title, the message, the primary button repeating the
 * verb (critical when destructive, spinning while [ConfirmationRequest.perform]
 * runs) and a secondary "Go back". Place one per screen, anywhere in its tree.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmationHost(state: ConfirmationState) {
    val request = state.current ?: return
    val brand = LocalBrandTheme.current
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    var busy by remember(request.id) { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !busy },
    )

    fun close(after: () -> Unit) {
        scope.launch {
            busy = false
            runCatching { sheetState.hide() }
            if (state.current?.id == request.id) state.current = null
            after()
        }
    }

    SessionsModalBottomSheet(
        onDismissRequest = { if (!busy) state.current = null },
        sheetState = sheetState,
        shape = brandSheetShape(),
        containerColor = brand.surfacePrimaryBackground,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !busy),
    ) {
        ConfirmationContent(
            illustration = request.illustration,
            title = request.title,
            message = request.message,
            confirmLabel = request.confirmLabel,
            destructive = request.tone == ConfirmationRequest.Tone.Destructive,
            busy = busy,
            onDismiss = { close {} },
            onConfirm = {
                busy = true
                scope.launch {
                    val result = try {
                        request.perform()
                        null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        e
                    }
                    close {
                        if (result == null) {
                            toasts.show(request.successMessage, tone = Toast.Tone.Positive)
                        } else {
                            toasts.show(
                                request.failureMessage,
                                detail = result.sessionsUserMessage(),
                                tone = Toast.Tone.Critical,
                            )
                        }
                    }
                }
            },
        )
    }
}

/**
 * The one shape of a short confirmation, inside whatever sheet presents it:
 * the spot [illustration], the [title] naming the act and the thing, the
 * [message] saying what happens, then the primary repeating the verb with the
 * kind ([confirmLabel], critical when [destructive], spinning while [busy])
 * and `Go back` ([dismissLabel] only for a real alternative, like
 * `Keep playing`). [extra] sits between the copy and the buttons, for a note
 * field or the thing being confirmed; a sheet with a field keeps the plain
 * layout, so it passes a null
 * [illustration]. The column scrolls and rides above the keyboard; [alternative] sits between the primary
 * and `Go back`, for a real second choice (Decline beside Approve). [ConfirmationHost] uses it; so does any
 * confirmation that needs its own sheet (a note, a custom flow).
 */
@Composable
fun ConfirmationContent(
    illustration: ConfirmIllustrationKind?,
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    busy: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissLabel: String = stringResource(R.string.design_confirmation_keep),
    /** The sheet's own surface, which the illustration's fills sit over. */
    surface: Color = LocalBrandTheme.current.surfacePrimaryBackground,
    alternative: (@Composable () -> Unit)? = null,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    Column(
        modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xl)
            .padding(bottom = Spacing.lg)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        if (illustration != null) {
            ConfirmIllustration(illustration, Modifier.padding(top = Spacing.sm), surface = surface)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                title,
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            if (!message.isNullOrEmpty()) {
                Text(
                    message,
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                    textAlign = TextAlign.Center,
                )
            }
        }
        extra?.invoke(this)
        Column(
            Modifier.padding(top = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            SessionsButton(
                confirmLabel,
                onClick = onConfirm,
                variant = if (destructive) ButtonVariant.Destructive else ButtonVariant.Primary,
                enabled = confirmEnabled && !busy,
                loading = busy,
            )
            alternative?.invoke()
            SessionsButton(
                dismissLabel,
                onClick = onDismiss,
                variant = ButtonVariant.Secondary,
                enabled = !busy,
            )
        }
    }
}

/**
 * A short confirmation in its own sheet, for one that doesn't run through
 * [ConfirmationState] (it reports or navigates its own way). Same shape as
 * [ConfirmationHost]; the person can't swipe it away while [busy].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmationSheet(
    /** Null for a sheet with a field, which keeps the plain layout. */
    illustration: ConfirmIllustrationKind?,
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    busy: Boolean = false,
    confirmEnabled: Boolean = true,
    dismissLabel: String = stringResource(R.string.design_confirmation_keep),
    /**
     * False when the person must pick one of the two buttons (a conflict whose
     * secondary is a real choice, not a way out): no swipe or back dismisses it.
     */
    dismissible: Boolean = true,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { dismissible && !busy },
    )
    val scope = rememberCoroutineScope()
    SessionsModalBottomSheet(
        onDismissRequest = { if (dismissible && !busy) onDismiss() },
        sheetState = sheetState,
        shape = brandSheetShape(),
        containerColor = brand.surfacePrimaryBackground,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = dismissible && !busy),
    ) {
        ConfirmationContent(
            illustration = illustration,
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            onConfirm = onConfirm,
            onDismiss = {
                scope.launch {
                    runCatching { sheetState.hide() }
                    onDismiss()
                }
            },
            destructive = destructive,
            busy = busy,
            confirmEnabled = confirmEnabled,
            dismissLabel = dismissLabel,
            extra = extra,
        )
    }
}

/**
 * Confirms signing out of Sessions, for an app whose account card would
 * otherwise sign out on one tap: "Sign out of Sessions", [message] saying what
 * stays behind, `Sign out` and `Go back`. Signing in again undoes it, so it is
 * the quieter tone.
 */
@Composable
fun SignOutConfirmation(message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmationSheet(
        illustration = ConfirmIllustrationKind.SignOut,
        title = stringResource(R.string.design_signOut_heading),
        message = message,
        confirmLabel = stringResource(R.string.design_accountCard_signOut),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
