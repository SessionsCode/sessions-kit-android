package website.sessions.buyer.ui.challenges

import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.util.localizedFormatter
import website.sessions.core.design.EmptyState
import website.sessions.core.design.ErrorState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.InlineError
import website.sessions.core.design.brandFieldShape
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.ProgressRing
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.ResourceHeader
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandGradientBrush
import website.sessions.core.model.Id
import website.sessions.core.util.LoadStatus
import website.sessions.buyer.data.ChallengeDetail
import website.sessions.buyer.data.ChallengeViewerRegistration
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.rememberViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import website.sessions.core.vocabulary.vocabularyText

/**
 * A challenge's page, opened by id (`Routes.challenge(id)`) — the web's
 * `ChallengeDetailsPage`: the header band in the challenge's colours, the one
 * next step (join, or the viewer's standing once in, with the share action
 * once finished), the description and headline figures, and the leaderboard
 * with the viewer's own row pinned above it.
 */
@Composable
fun ChallengeDetailScreen(id: String, navController: NavController) {
    val container = Deps.current
    val session = container.session
    val chrome = LocalBusiness.current.chrome
    val phase by session.phase.collectAsState()
    val context = LocalContext.current

    val vm = rememberViewModel { ChallengeDetailViewModel(Id(id), container.challenges, container.repository) }
    val status by vm.state.collectAsState()
    val registration by vm.registration.collectAsState()
    val joining by vm.joining.collectAsState()
    val joinError by vm.joinError.collectAsState()
    val joinSheetOpen by vm.joinSheetOpen.collectAsState()
    val joined by vm.joined.collectAsState()
    val toasts = LocalToastCenter.current
    val joinedMessage = joined?.let { stringResource(R.string.community_challenge_joined, it) }
    LaunchedEffect(joinedMessage) {
        joinedMessage?.let {
            toasts.show(it)
            vm.clearJoined()
        }
    }
    val nameSaved by vm.nameSaved.collectAsState()
    val nameSavedMessage = nameSaved?.let { stringResource(R.string.challenges_name_saved, it) }
    LaunchedEffect(nameSavedMessage) {
        nameSavedMessage?.let {
            toasts.show(it)
            vm.clearNameSaved()
        }
    }
    val sharing by vm.sharing.collectAsState()
    val shareFailed by vm.shareFailed.collectAsState()
    val savingName by vm.savingName.collectAsState()
    val nameError by vm.nameError.collectAsState()
    val nameFailed by vm.nameFailed.collectAsState()
    var naming by remember { mutableStateOf(false) }

    // Reloads on sign-in, so the viewer half (standing, pinned row) arrives.
    LaunchedEffect(phase) { vm.load() }

    // The challenge's mark, name and dates in the large header that folds
    // into the bar: a skeleton while it loads, "Challenge" when it can't.
    val loaded = (status as? LoadStatus.Loaded)?.value
    val headerName = when (status) {
        is LoadStatus.Idle, is LoadStatus.Loading -> null
        else -> loaded?.name ?: stringResource(R.string.challenges_eyebrow)
    }
    ScreenScaffold(
        title = headerName.orEmpty(),
        onBack = { navController.popBackStack() },
        resource = ResourceHeader(
            name = headerName,
            identifyingLine = loaded?.let { dateRange(it.startAt, it.endAt, chrome?.timezone) },
            media = { ChallengeMark(loaded?.let { ChallengeAppearance.of(it.colors) }) },
        ),
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            when (val s = status) {
                is LoadStatus.Idle, is LoadStatus.Loading -> ChallengeDetailSkeleton(padding)
                is LoadStatus.Failed -> ChallengeMessage(
                    heading = stringResource(R.string.challenges_error_heading),
                    text = stringResource(R.string.challenges_error_description),
                    retry = { vm.load() },
                )
                is LoadStatus.Loaded -> {
                    val challenge = s.value
                    if (challenge == null) {
                        ChallengeMessage(
                            heading = stringResource(R.string.challenges_not_found_heading),
                            text = stringResource(R.string.challenges_not_found_text),
                            retry = null,
                        )
                    } else {
                        if (joinSheetOpen) {
                            ChallengeJoinSheet(
                                challenge = challenge,
                                timezone = chrome?.timezone,
                                joining = joining,
                                error = joinError,
                                onJoin = vm::join,
                                onDismiss = vm::closeJoinSheet,
                            )
                        }
                        ChallengeDetailContent(
                            challenge = challenge,
                            registration = registration,
                            padding = padding,
                            timezone = chrome?.timezone,
                            joining = joining,
                            sharing = sharing,
                            shareFailed = shareFailed,
                            onJoin = { session.whenSignedIn(SignInIntent.Account) { vm.openJoinSheet() } },
                            onShare = { vm.share { url -> shareAchievementLink(context, url) } },
                            onChooseName = {
                                vm.clearNameError()
                                naming = true
                            },
                        )
                        if (naming) {
                            ChallengeNameSheet(
                                challengeName = challenge.name,
                                saving = savingName,
                                error = nameError ?: if (nameFailed) stringResource(R.string.challenges_name_failed) else null,
                                onSave = { alias -> vm.saveLeaderboardName(alias) { naming = false } },
                                onDismiss = { naming = false },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChallengeDetailContent(
    challenge: ChallengeDetail,
    registration: ChallengeViewerRegistration?,
    padding: PaddingValues,
    timezone: String?,
    joining: Boolean,
    sharing: Boolean,
    shareFailed: Boolean,
    onJoin: () -> Unit,
    onShare: () -> Unit,
    onChooseName: () -> Unit,
) {
    val appearance = ChallengeAppearance.of(challenge.colors)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(
                start = Spacing.lg,
                end = Spacing.lg,
                top = padding.calculateTopPadding() + Spacing.lg,
                bottom = padding.calculateBottomPadding() + Spacing.lg,
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        if (registration != null) {
            ChallengeStandingPanel(challenge, registration, appearance, timezone, sharing, shareFailed, onShare)
        } else {
            ChallengeJoinPanel(challenge, joining, onJoin)
        }
        // Only for a member the board can't name yet — signed up by a pass
        // purchase, which brings no alias, so the board lists them as Anonymous.
        if (registration != null && challenge.asksForAlias && registration.alias == null) {
            ChallengeNameCallout(appearance, onChooseName)
        }
        ChallengeSummaryCard(challenge.description, "${challenge.sessionCount}", "${challenge.registrationCount}")
        registration?.attendance?.let { ChallengeAttendanceSection(it, appearance) }
        if (challenge.showsLeaderboard) {
            ChallengeLeaderboardSection(challenge, registration, appearance)
        }
    }
}

/** The challenge's own mark for the page header: its colours behind the trophy. */
@Composable
private fun ChallengeMark(appearance: ChallengeAppearance?) {
    val brand = LocalBrandTheme.current
    val accent = appearance?.accent
    val band = if (accent != null) {
        Brush.linearGradient(listOf(accent, appearance.secondary ?: accent))
    } else {
        brandGradientBrush()
    }
    Box(
        Modifier
            .size(56.dp)
            .clip(brand.radii.nested.smShape)
            .background(brand.surfacePrimaryBackground),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.matchParentSize().background(band, alpha = 0.35f))
        Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = brand.surfacePrimaryText)
    }
}

@Composable
private fun dateRange(start: Instant?, end: Instant?, timezone: String?): String? {
    if (start == null || end == null) return null
    val zone = timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
    val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
    return stringResource(
        R.string.challenges_date_range,
        format.format(start.atZone(zone)),
        format.format(end.atZone(zone)),
    )
}

@Composable
private fun ChallengeJoinPanel(challenge: ChallengeDetail, joining: Boolean, onJoin: () -> Unit) {
    val brand = LocalBrandTheme.current
    SessionsCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.challenges_join_title),
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                )
                Text(
                    vocabularyText().challengeJoinGoal(challenge.sessionCount),
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
            SessionsButton(text = stringResource(R.string.challenges_join_title), onClick = onJoin, loading = joining)
        }
    }
}

/**
 * The viewer's standing once in: how far to go and their rank, or — finished,
 * in the finished material — where and when, with the share action.
 */
@Composable
private fun ChallengeStandingPanel(
    challenge: ChallengeDetail,
    registration: ChallengeViewerRegistration,
    appearance: ChallengeAppearance,
    timezone: String?,
    sharing: Boolean,
    shareFailed: Boolean,
    onShare: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val material = appearance.finish(registration.entry?.won == true)
    val tint = if (registration.completed) material.base else appearance.accent ?: brand.accent
    val rank = registration.entry?.rank
    val remaining = (challenge.sessionCount - registration.completedSessionCount).coerceAtLeast(0)
    val subtitle = if (registration.completed || remaining == 0) {
        val zone = timezone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
        val date = registration.completedAt?.let { localizedFormatter("MMMd", zone).format(it) }
        when {
            rank != null && date != null -> stringResource(R.string.challenges_finished_rank_and_date, rank, date)
            date != null -> stringResource(R.string.challenges_finished_date, date)
            rank != null -> stringResource(R.string.challenges_rank, rank)
            else -> null
        }
    } else if (rank != null) {
        vocabularyText().challengeToGo(remaining, rank)
    } else {
        vocabularyText().challengeToGo(remaining)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(brand.radii.cardShape)
            .background(
                Brush.linearGradient(
                    listOf(tint.copy(alpha = if (registration.completed) 0.22f else 0.12f), brand.surfacePrimaryBackground),
                ),
            )
            .border(BorderStroke(1.dp, tint.copy(alpha = 0.4f)), brand.radii.cardShape)
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            ProgressRing(
                fraction = if (registration.completed) 1f else registration.fraction,
                diameter = 56.dp,
                strokeWidth = 6.dp,
            ) {
                if (registration.completed) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                } else {
                    Text(
                        "${registration.completedSessionCount}/${challenge.sessionCount}",
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryText,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(
                        if (registration.completed) R.string.challenges_joined_title_complete else R.string.challenges_joined_title,
                    ),
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                )
                subtitle?.let { Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued) }
            }
        }
        if (registration.completed) {
            SessionsButton(
                text = stringResource(R.string.challenges_share),
                onClick = onShare,
                variant = ButtonVariant.Secondary,
                loading = sharing,
            )
            if (shareFailed) {
                Text(stringResource(R.string.challenges_share_error), style = SessionsType.caption, color = brand.critical)
            }
        }
    }
}

/** "Choose your leaderboard name" — opens [ChallengeNameSheet]. */
@Composable
private fun ChallengeNameCallout(appearance: ChallengeAppearance, onChooseName: () -> Unit) {
    val brand = LocalBrandTheme.current
    val accent = appearance.accent ?: brand.accent
    SessionsCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(brandFieldShape())
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        stringResource(R.string.challenges_name_heading),
                        style = SessionsType.rowTitleStrong,
                        color = brand.surfacePrimaryText,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.challenges_name_description),
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryTextSubdued,
                    )
                }
            }
            SessionsButton(
                text = stringResource(R.string.challenges_name_callout),
                onClick = onChooseName,
                variant = ButtonVariant.Secondary,
            )
        }
    }
}

/** The alias field on its own, saved through `registerForChallenge`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChallengeNameSheet(
    challengeName: String,
    saving: Boolean,
    error: String?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    var alias by rememberSaveable { mutableStateOf("") }
    val canSave = alias.isNotBlank() && !saving
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Keeps the save button above the keyboard.
                .imePadding()
                .padding(horizontal = Spacing.xl)
                .padding(bottom = Spacing.xl, top = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.challenges_name_heading),
                    style = SessionsType.pageTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.semantics { heading() },
                )
                Text(challengeName, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
            OutlinedTextField(
                value = alias,
                onValueChange = { alias = it },
                shape = brandFieldShape(),
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.challenges_name_label)) },
                supportingText = { Text(stringResource(R.string.challenges_name_help)) },
                singleLine = true,
                isError = error != null,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(alias) }),
            )
            InlineError(error)
            SessionsButton(
                text = stringResource(R.string.challenges_name_save),
                onClick = { onSave(alias) },
                loading = saving,
                enabled = canSave,
            )
        }
    }
}

@Composable
private fun ChallengeSummaryCard(description: String?, sessionCount: String?, registrationCount: String?) {
    val brand = LocalBrandTheme.current
    SessionsCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            description?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText) }
            Row(Modifier.fillMaxWidth()) {
                ChallengeStat(sessionCount, vocabularyText().challengeStatCaption, Modifier.weight(1f))
                ChallengeStat(registrationCount, stringResource(R.string.challenges_stat_participants), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ChallengeStat(value: String?, caption: String, modifier: Modifier) {
    val brand = LocalBrandTheme.current
    Column(modifier.semantics(mergeDescendants = true) {}) {
        if (value != null) {
            Text(value, style = SessionsType.numberMedium, color = brand.surfacePrimaryText)
        } else {
            SkeletonText(characters = 4, style = SessionsType.rowTitle)
        }
        Text(caption, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
    }
}

/** The page before its query lands, from the same pieces it resolves into. */
@Composable
private fun ChallengeDetailSkeleton(padding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = Spacing.lg,
                end = Spacing.lg,
                top = padding.calculateTopPadding() + Spacing.lg,
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        SkeletonView(Modifier.fillMaxWidth().height(96.dp))
        ChallengeSummaryCard(description = null, sessionCount = null, registrationCount = null)
        repeat(3) { SkeletonView(Modifier.fillMaxWidth().height(56.dp)) }
    }
}

/** The shared error state (with retry), or the not-found empty state. */
@Composable
private fun ChallengeMessage(heading: String, text: String, retry: (() -> Unit)?) {
    if (retry != null) {
        ErrorState(onRetry = retry, modifier = Modifier.fillMaxSize())
    } else {
        EmptyState(title = heading, icon = Icons.Outlined.EmojiEvents, modifier = Modifier.fillMaxSize(), message = text)
    }
}
