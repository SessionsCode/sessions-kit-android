package website.sessions.buyer.ui.reviews

import website.sessions.core.design.PeekInset
import website.sessions.core.design.PeekAction
import website.sessions.core.design.Peekable
import androidx.compose.material3.HorizontalDivider
import website.sessions.core.util.loadCachedThenFresh
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.util.rethrowIfCancellation
import website.sessions.core.design.initials
import website.sessions.core.design.ErrorState
import website.sessions.core.design.rememberConfirmationState
import website.sessions.core.design.UserFacingException
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.ConfirmationRequest
import website.sessions.core.design.ConfirmationHost
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.core.design.Avatar
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.data.MyReview
import website.sessions.buyer.data.ReviewRefused
import website.sessions.buyer.data.ReviewTarget
import website.sessions.buyer.data.ReviewsRepository
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.rememberViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Navigation for the reviews area. */
object ReviewRoutes {
    const val MY_REVIEWS = "my_reviews"
}

/** The buyer's reviews of this business, with Update and Delete — the web's `AccountReviewsModel`. */
class MyReviewsViewModel(
    private val repository: ReviewsRepository,
    private val businessHandle: String?,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadStatus<List<MyReview>>>(LoadStatus.Idle)
    val state: StateFlow<LoadStatus<List<MyReview>>> = _state.asStateFlow()

    /** Loads, keeping the list on screen during a refetch after a change. */
    fun load() {
        // The reviews kept from the last visit draw at once and refresh in place.
        _state.loadCachedThenFresh(viewModelScope) { repository.mine(businessHandle) }
    }

    /**
     * Removes the row (the list animates it out), deletes it, and puts it
     * back if the server refuses. Returns null on success, else the reason.
     */
    suspend fun delete(review: MyReview, failed: String): String? {
        val rows = _state.value.valueOrNull ?: return null
        val index = rows.indexOf(review).takeIf { it >= 0 } ?: return null
        _state.value = LoadStatus.Loaded(rows - review)
        return try {
            repository.delete(review.id)
            null
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            val current = _state.value.valueOrNull.orEmpty()
            if (review !in current) {
                _state.value = LoadStatus.Loaded(current.toMutableList().apply { add(index.coerceAtMost(size), review) })
            }
            (e as? ReviewRefused)?.message ?: failed
        }
    }
}

/** "My reviews", pushed from the Account tab's Reviews row. */
@Composable
fun MyReviewsScreen(navController: NavController) {
    val container = Deps.current
    val handle = LocalBusiness.current.handle
    val vm = rememberViewModel { MyReviewsViewModel(container.reviews, handle) }
    val status by vm.state.collectAsState()
    val changes by container.reviews.changes.collectAsState()
    val toasts = LocalToastCenter.current
    val confirm = rememberConfirmationState()
    val failed = stringResource(R.string.reviews_error_request_failed)
    val deletedMessage = stringResource(R.string.reviews_delete_toast)
    val deleteHeading = stringResource(R.string.reviews_delete_heading)
    val deleteBody = stringResource(R.string.reviews_delete_message)
    val deleteAction = stringResource(R.string.reviews_delete_action)
    val deleteFailed = stringResource(R.string.reviews_delete_failed)
    // Delete asks first through the shared confirmation; the row animates out
    // and the toast reports the outcome.
    fun deleteConfirmation(review: MyReview) = ConfirmationRequest(
        title = deleteHeading,
        message = deleteBody,
        confirmLabel = deleteAction,
        successMessage = deletedMessage,
        failureMessage = deleteFailed,
        illustration = ConfirmIllustrationKind.Delete,
    ) { vm.delete(review, failed)?.let { throw UserFacingException(it) } }
    var updating by remember { mutableStateOf<MyReview?>(null) }
    var savedMessage by remember { mutableStateOf<Int?>(null) }

    // First load, and a refetch after any review is written or updated.
    LaunchedEffect(changes) { vm.load() }
    savedMessage?.let { message ->
        val text = stringResource(message)
        LaunchedEffect(message) {
            savedMessage = null
            toasts.show(text)
        }
    }

    ScreenScaffold(
        title = stringResource(R.string.reviews_mine_heading),
        onBack = { navController.popBackStack() },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val current = status) {
                is LoadStatus.Idle, is LoadStatus.Loading -> MyReviewsSkeleton()
                is LoadStatus.Failed -> MyReviewsError(onRetry = { vm.load() })
                is LoadStatus.Loaded -> if (current.value.isEmpty()) {
                    MyReviewsEmpty()
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        items(current.value, key = { it.id.raw }) { review ->
                            MyReviewRow(
                                review = review,
                                onUpdate = { updating = review },
                                onDelete = { confirm.request(deleteConfirmation(review)) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    updating?.let { review ->
        ReviewSheet(
            targets = listOf(review.target),
            onDismiss = { updating = null },
            onFinished = { outcome ->
                updating = null
                if (outcome != ReviewOutcome.Deleted) savedMessage = outcome.message
            },
        )
    }

    ConfirmationHost(confirm)
}

@Composable
private fun MyReviewRow(review: MyReview, onUpdate: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    var menuOpen by remember { mutableStateOf(false) }
    val date = remember(review.createdAt) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(review.createdAt.atZone(ZoneId.systemDefault()))
    }
    val update = stringResource(R.string.reviews_mine_update)
    val delete = stringResource(R.string.reviews_mine_delete)
    // A press and hold shows the whole review and the business's reply (the row cuts it at four
    // lines), with the ⋮'s own choices under it: Update, then Delete, which still asks first.
    Peekable(
        preview = { MyReviewPeek(review, date) },
        modifier = modifier,
        actions = listOf(
            PeekAction(update, Icons.Default.Edit, onClick = onUpdate),
            PeekAction(delete, Icons.Default.Delete, destructive = true, onClick = onDelete),
        ),
    ) {
        SessionsCard(modifier = Modifier.fillMaxWidth(), padding = Spacing.md) {
            Row(verticalAlignment = Alignment.Top) {
                Avatar(imageUrl = review.target.imageUrl, initials = initials(review.targetName), diameter = 44.dp, brandFill = review.target.kind == ReviewTarget.Kind.Business)
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(review.targetName, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    if (review.staffName != null) {
                        Text(review.businessName, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StarRatingDisplay(review.rating)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(date, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                    }
                    review.body?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            style = SessionsType.rowSubtitle,
                            color = brand.surfacePrimaryText,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (review.status == "flagged" || review.status == "removed") {
                        Text(
                            stringResource(if (review.status == "removed") R.string.reviews_mine_status_removed else R.string.reviews_mine_status_flagged),
                            style = SessionsType.caption,
                            color = brand.surfacePrimaryTextSubdued,
                        )
                    }
                    review.response?.takeIf { it.isNotBlank() }?.let { response ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(brand.radii.cardShape)
                                .background(brand.accent.copy(alpha = 0.08f))
                                .padding(Spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                        ) {
                            Text(stringResource(R.string.reviews_mine_response_heading), style = SessionsType.caption, color = brand.surfacePrimaryText)
                            Text(response, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        }
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.reviews_mine_menu_label), tint = brand.surfacePrimaryTextSubdued)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.reviews_mine_update)) },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onUpdate()
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.reviews_mine_delete), color = brand.critical) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = brand.critical) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
    }
}

/** The review whole: who it's for, its stars and day, every line of it, and the business's reply. */
@Composable
private fun MyReviewPeek(review: MyReview, date: String) {
    val brand = LocalBrandTheme.current
    Column(Modifier.fillMaxWidth().padding(PeekInset), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(imageUrl = review.target.imageUrl, initials = initials(review.targetName), diameter = 52.dp, brandFill = review.target.kind == ReviewTarget.Kind.Business)
            Spacer(Modifier.width(Spacing.md))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(review.targetName, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
                if (review.staffName != null) {
                    Text(review.businessName, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StarRatingDisplay(review.rating)
            Spacer(Modifier.width(Spacing.sm))
            Text(date, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
        review.body?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
        }
        review.response?.takeIf { it.isNotBlank() }?.let { response ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(brand.radii.cardShape)
                    .background(brand.accent.copy(alpha = 0.08f))
                    .padding(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(stringResource(R.string.reviews_mine_response_heading), style = SessionsType.captionStrong, color = brand.surfacePrimaryText)
                Text(response, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
        }
    }
}

/** Mirrors [MyReviewRow]'s box: avatar, name, stars + date, a body line. */
@Composable
private fun MyReviewsSkeleton() {
    Column(Modifier.fillMaxSize().padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        repeat(3) {
            SessionsCard(modifier = Modifier.fillMaxWidth(), padding = Spacing.md) {
                Row {
                    SkeletonView(Modifier.size(44.dp), shape = LocalBrandTheme.current.radii.roundShape)
                    Spacer(Modifier.width(Spacing.md))
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        SkeletonText(characters = 20, style = SessionsType.rowSubtitle)
                        SkeletonText(characters = 13, style = SessionsType.caption)
                        SkeletonText(characters = 40, style = SessionsType.caption)
                    }
                }
            }
        }
    }
}

/** "You haven't written any reviews", with the star tile — the web's `EmptyState`. */
@Composable
private fun MyReviewsEmpty() {
    val brand = LocalBrandTheme.current
    Box(Modifier.fillMaxSize().padding(Spacing.lg)) {
        SessionsCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Box(
                    Modifier.size(56.dp).clip(brand.radii.cardShape).background(brand.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = brand.accentText)
                }
                Text(
                    stringResource(R.string.reviews_mine_empty),
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.reviews_mine_empty_subheading),
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun MyReviewsError(onRetry: () -> Unit) {
    ErrorState(onRetry = onRetry, modifier = Modifier.fillMaxSize())
}
