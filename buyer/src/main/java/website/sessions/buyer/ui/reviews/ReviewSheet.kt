package website.sessions.buyer.ui.reviews

import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.initials
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.design.UserFacingException
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.ConfirmationHost
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.AppSession
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.app.SignInPurpose
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.model.Id
import website.sessions.buyer.data.ReviewEntry
import website.sessions.buyer.data.ReviewRefused
import website.sessions.buyer.data.ReviewTarget
import website.sessions.buyer.data.ReviewsRepository

/** What a finished sheet did, and the snackbar line that says so. */
enum class ReviewOutcome(@StringRes val message: Int) {
    Published(R.string.reviews_sheet_published_toast),
    Updated(R.string.reviews_sheet_updated_toast),
    Deleted(R.string.reviews_delete_toast),
}

/** The content languages a review can be written in, as the web offers. */
private val reviewLanguages = listOf("en" to R.string.reviews_language_en, "fr" to R.string.reviews_language_fr, "es" to R.string.reviews_language_es)

private fun normalizeLanguage(locale: String?): String {
    val code = locale?.replace('_', '-')?.substringBefore('-')?.lowercase() ?: "en"
    return if (reviewLanguages.any { it.first == code }) code else "en"
}

/**
 * The sheet's state — a port of the web's `ReviewSheetModel`: the target
 * picker (more than one target), stars, text, language, and the add /
 * update / delete mutations.
 */
@Stable
internal class ReviewSheetState(
    val targets: List<ReviewTarget>,
    private val sessionId: Id?,
    private val repository: ReviewsRepository,
    private val deviceLocale: String,
) {
    var selectedIndex by mutableIntStateOf(0)
        private set
    var rating by mutableIntStateOf(0)
    var body by mutableStateOf("")
    var language by mutableStateOf("en")
    var submitting by mutableStateOf(false)
        private set
    var deleting by mutableStateOf(false)
        private set
    /** The server's reason, or a client validation message resource. */
    var error by mutableStateOf<String?>(null)
    var ratingMissing by mutableStateOf(false)

    init {
        select(0)
    }

    val target: ReviewTarget get() = targets[selectedIndex]
    val isEditing: Boolean get() = target.existingReview != null
    val busy: Boolean get() = submitting || deleting
    val showsLanguagePicker: Boolean get() = body.isNotBlank()

    fun select(index: Int) {
        selectedIndex = index
        val existing = targets[index].existingReview
        rating = existing?.rating ?: 0
        body = existing?.body.orEmpty()
        // The language the review was stored with, else the device's — the
        // best guess at what they'll write in.
        language = normalizeLanguage(existing?.language ?: deviceLocale)
        error = null
        ratingMissing = false
    }

    /** Publishes or updates; null while it can't be sent or was refused. */
    suspend fun submit(failed: String): ReviewOutcome? {
        if (busy) return null
        if (rating < 1) {
            ratingMissing = true
            return null
        }
        submitting = true
        error = null
        val text = body.trim().ifEmpty { null }
        val lang = if (text == null) null else language
        return try {
            val existing = target.existingReview
            if (existing != null) {
                repository.update(existing.id, rating, text, lang)
                ReviewOutcome.Updated
            } else {
                repository.add(target, sessionId, rating, text, lang)
                ReviewOutcome.Published
            }
        } catch (e: ReviewRefused) {
            error = e.message
            null
        } catch (_: Exception) {
            error = failed
            null
        } finally {
            submitting = false
        }
    }

    suspend fun delete(failed: String): ReviewOutcome? {
        val existing = target.existingReview ?: return null
        if (busy) return null
        deleting = true
        error = null
        return try {
            repository.delete(existing.id)
            ReviewOutcome.Deleted
        } catch (e: ReviewRefused) {
            error = e.message
            null
        } catch (_: Exception) {
            error = failed
            null
        } finally {
            deleting = false
        }
    }
}

/**
 * Write, update or delete a review — the web's `ReviewSheet`: who it's for,
 * the stars, an optional body and the language it's written in, then
 * Publish / Update. Updating offers Delete review behind a confirmation.
 * [onFinished] runs once the server took the change; the caller says so.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewSheet(
    targets: List<ReviewTarget>,
    onDismiss: () -> Unit,
    onFinished: (ReviewOutcome) -> Unit,
    sessionId: Id? = null,
) {
    if (targets.isEmpty()) return
    val container = Deps.current
    val brand = LocalBrandTheme.current
    val scope = rememberCoroutineScope()
    val deviceLocale = LocalConfiguration.current.locales[0].toLanguageTag()
    val state = remember(targets, sessionId) { ReviewSheetState(targets, sessionId, container.reviews, deviceLocale) }
    val failed = stringResource(R.string.reviews_error_request_failed)
    val confirm = rememberConfirmationState()
    val deleteHeading = stringResource(R.string.reviews_delete_heading)
    val deleteBody = stringResource(R.string.reviews_delete_message)
    val deleteAction = stringResource(R.string.reviews_delete_action)
    val deletedMessage = stringResource(R.string.reviews_delete_toast)
    val deleteFailed = stringResource(R.string.reviews_delete_failed)

    SessionsModalBottomSheet(
        onDismissRequest = { if (!state.busy) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            Text(
                stringResource(if (state.isEditing) R.string.reviews_sheet_edit_heading else R.string.reviews_sheet_heading),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(imageUrl = state.target.imageUrl, initials = initials(state.target.name), diameter = 48.dp, brandFill = state.target.kind == ReviewTarget.Kind.Business)
                Spacer(Modifier.width(Spacing.md))
                Text(subheading(state.target), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            }

            if (state.targets.size > 1) {
                Field(stringResource(R.string.reviews_sheet_target_label)) {
                    TargetPicker(state)
                }
            }

            Field(stringResource(R.string.reviews_sheet_rating_label)) {
                StarRatingPicker(rating = state.rating, enabled = !state.busy) {
                    state.rating = it
                    state.ratingMissing = false
                }
            }

            Field(stringResource(R.string.reviews_sheet_body_label)) {
                OutlinedTextField(
                    value = state.body,
                    onValueChange = { state.body = it },
                    enabled = !state.busy,
                    placeholder = { Text(stringResource(R.string.reviews_sheet_body_placeholder)) },
                    minLines = 4,
                    maxLines = 10,
                    shape = brandFieldShape(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            AnimatedVisibility(
                visible = state.showsLanguagePicker,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                LanguagePicker(state)
            }

            val message = state.error ?: if (state.ratingMissing) stringResource(R.string.reviews_sheet_rating_required) else null
            AnimatedVisibility(
                visible = message != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Text(message.orEmpty(), style = SessionsType.rowSubtitle, color = brand.critical)
            }

            SessionsButton(
                text = stringResource(if (state.isEditing) R.string.reviews_sheet_update else R.string.reviews_sheet_publish),
                onClick = {
                    scope.launch { state.submit(failed)?.let(onFinished) }
                },
                enabled = !state.busy,
                loading = state.submitting,
            )

            if (state.isEditing) {
                TextButton(
                    onClick = {
                        // Asks first; the shared confirmation reports the outcome.
                        confirm.request(
                            ConfirmationRequest(
                                title = deleteHeading,
                                message = deleteBody,
                                confirmLabel = deleteAction,
                                successMessage = deletedMessage,
                                failureMessage = deleteFailed,
                                illustration = ConfirmIllustrationKind.Delete,
                            ) {
                                val outcome = state.delete(failed) ?: throw UserFacingException(state.error ?: failed)
                                onFinished(outcome)
                            },
                        )
                    },
                    enabled = !state.busy,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = brand.critical)
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.reviews_delete_action), color = brand.critical, style = SessionsType.rowTitle)
                }
            }
        }
    }

    ConfirmationHost(confirm)
}


@Composable
private fun Field(title: String, content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(title, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
        content()
    }
}

@Composable
private fun TargetPicker(state: ReviewSheetState) {
    val brand = LocalBrandTheme.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !state.busy) { expanded = true }
                .padding(vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(imageUrl = state.target.imageUrl, initials = initials(state.target.name), diameter = 28.dp, brandFill = state.target.kind == ReviewTarget.Kind.Business)
            Spacer(Modifier.width(Spacing.sm))
            Text(state.target.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ExpandMore, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            state.targets.forEachIndexed { index, target ->
                DropdownMenuItem(
                    text = { Text(target.name) },
                    onClick = {
                        state.select(index)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun LanguagePicker(state: ReviewSheetState) {
    val brand = LocalBrandTheme.current
    var expanded by remember { mutableStateOf(false) }
    val current = reviewLanguages.firstOrNull { it.first == state.language } ?: reviewLanguages.first()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.reviews_sheet_language_label),
            style = SessionsType.rowSubtitle,
            color = brand.surfacePrimaryTextSubdued,
            modifier = Modifier.weight(1f),
        )
        Box {
            TextButton(onClick = { expanded = true }, enabled = !state.busy) {
                Text(stringResource(current.second), color = brand.accentText)
                Icon(Icons.Default.ExpandMore, contentDescription = null, tint = brand.accentText)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                reviewLanguages.forEach { (code, label) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        onClick = {
                            state.language = code
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

/** Five tappable stars — the web's large `StarRating` with `onChange`. */
@Composable
internal fun StarRatingPicker(rating: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    val ratingLabel = stringResource(R.string.reviews_sheet_rating_label)
    val ratingValue = stringResource(R.string.reviews_rating_value, rating)
    Row(
        Modifier.semantics {
            contentDescription = ratingLabel
            stateDescription = ratingValue
        },
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        (1..5).forEach { star ->
            val label = stringResource(R.string.reviews_star, star)
            Box(
                Modifier
                    .size(48.dp)
                    .selectable(selected = star == rating, enabled = enabled, role = Role.RadioButton) { onChange(star) }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = null,
                    tint = if (star <= rating) LocalBrandTheme.current.warning else LocalBrandTheme.current.surfacePrimaryTextSubdued,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
    }
}

/** Read-only stars for a list row. */
@Composable
internal fun StarRatingDisplay(rating: Int) {
    val label = stringResource(R.string.reviews_rating_value, rating)
    Row(Modifier.semantics { contentDescription = label }) {
        (1..5).forEach { star ->
            Icon(
                if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (star <= rating) LocalBrandTheme.current.warning else LocalBrandTheme.current.surfacePrimaryTextSubdued,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
internal fun subheading(target: ReviewTarget): String =
    if (target.kind == ReviewTarget.Kind.Staff && !target.businessName.isNullOrBlank()) {
        stringResource(R.string.reviews_sheet_staff_subheading, target.name, target.businessName)
    } else {
        target.name
    }

/**
 * The viewer's way into the review sheet for one business: whether they may
 * write one, or already have one to update — the web's
 * `BusinessPublicReviewsViewer` half of the reviews block. Build it with
 * [rememberReviewEntry], feed [onWriteReview] / [actionLabel] to the reviews
 * block, and render [ReviewSheetHost] beside it.
 */
@Stable
class ReviewEntryController internal constructor(
    private val repository: ReviewsRepository,
    private val session: AppSession,
    private val handle: String,
    private val scope: CoroutineScope,
) {
    /** Null while loading, or for a signed-in viewer with nothing to do here. Signed out: [ReviewEntry.Write]. */
    var entry by mutableStateOf<ReviewEntry?>(null)
        private set
    internal var target by mutableStateOf<ReviewTarget?>(null)
    internal var sheetOpen by mutableStateOf(false)
    internal var pendingMessage by mutableStateOf(false)
    internal var signInPurpose: SignInPurpose? = null

    /** "Write a review" / "Update your review", or null when there's no entry. */
    @get:StringRes
    val actionLabel: Int?
        get() = when (entry) {
            ReviewEntry.Write -> R.string.reviews_block_write
            is ReviewEntry.Update -> R.string.reviews_block_update
            null -> null
        }

    /** The reviews block's `onWriteReview`: null hides the button. */
    val onWriteReview: (() -> Unit)?
        get() = if (entry != null) ({ open() }) else null

    /** Re-reads the viewer's state — after sign-in, and after any review change. */
    suspend fun refresh() {
        if (session.currentUser == null) {
            target = null
            entry = ReviewEntry.Write
            return
        }
        try {
            val viewer = repository.viewer(handle)
            target = viewer?.target
            entry = viewer?.entry
        } catch (_: Exception) {
            if (target == null) entry = null
        }
    }

    /** Opens the sheet — after the sign-in sheet for a signed-out viewer. */
    fun open() {
        if (session.currentUser != null && target != null) {
            sheetOpen = true
            return
        }
        val intent = signInPurpose?.let { SignInIntent.Purpose(it) } ?: SignInIntent.Browse
        session.whenSignedIn(intent) {
            scope.launch {
                refresh()
                if (entry == null || target == null) pendingMessage = true else sheetOpen = true
            }
        }
    }
}

/** Builds the [ReviewEntryController] for [handle], refreshing on sign-in and on every review change. */
@Composable
fun rememberReviewEntry(handle: String): ReviewEntryController {
    val container = Deps.current
    val scope = rememberCoroutineScope()
    val phase by container.session.phase.collectAsState()
    val changes by container.reviews.changes.collectAsState()
    val controller = remember(handle) { ReviewEntryController(container.reviews, container.session, handle, scope) }
    controller.signInPurpose = SignInPurpose.custom(R.string.reviews_sign_in_heading, R.string.reviews_sign_in_reason)
    LaunchedEffect(controller, phase is AppPhase.SignedIn, changes) { controller.refresh() }
    return controller
}

/**
 * Presents [controller]'s sheet. [onSaved] runs once the server took the
 * change (say `outcome.message` in a snackbar; the controller and anything
 * reading `ReviewsRepository.changes` refresh themselves). [onMessage]
 * reports a viewer who signed in but can't review this business yet.
 */
@Composable
fun ReviewSheetHost(
    controller: ReviewEntryController,
    onSaved: (ReviewOutcome) -> Unit,
    onMessage: (String) -> Unit,
) {
    val notEligible = stringResource(R.string.reviews_not_eligible)
    LaunchedEffect(controller.pendingMessage) {
        if (controller.pendingMessage) {
            controller.pendingMessage = false
            onMessage(notEligible)
        }
    }
    val target = controller.target
    if (controller.sheetOpen && target != null) {
        ReviewSheet(
            targets = listOf(target),
            onDismiss = { controller.sheetOpen = false },
            onFinished = { outcome ->
                controller.sheetOpen = false
                // A delete was already reported by its confirmation.
                if (outcome != ReviewOutcome.Deleted) onSaved(outcome)
            },
        )
    }
}
