package website.sessions.buyer.ui.leagues

import androidx.compose.ui.res.pluralStringResource
import website.sessions.core.design.InlineError
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.flow.MutableStateFlow
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.app.SignInPurpose
import website.sessions.core.design.Avatar
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.Pill
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.model.Id
import website.sessions.buyer.data.TeamInvite
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.rememberViewModel

/**
 * A team invite link the app was opened with, waiting for the tabs to come up
 * — `MainActivity` writes it from the launching (or a new) intent, and the
 * root navigation opens the accept screen and clears it.
 */
object PendingTeamInvite {
    val token = MutableStateFlow<String?>(null)
}

object TeamInviteRoutes {
    const val INVITE = "team_invite/{token}"
    fun invite(token: String) = "team_invite/${android.net.Uri.encode(token)}"
}

/**
 * The accept screen for a team invite link — the web's `/teams/invite/<token>`:
 * who invited you to which team, who is on it, and accepting. Signed out, the
 * sign-in sheet opens over it and the invite reads again as the viewer.
 */
@Composable
fun TeamInviteScreen(token: String, navController: NavController) {
    val container = Deps.current
    val phase by container.session.phase.collectAsState()
    val vm = rememberViewModel { TeamInviteViewModel(container.leagues) }
    val status by vm.status.collectAsState()
    val joined by vm.joined.collectAsState()
    val signedIn = phase is AppPhase.SignedIn

    // Read anonymously first; again once the viewer has signed in.
    LaunchedEffect(token, signedIn) { vm.load(token) }

    ScreenScaffold(title = stringResource(R.string.leagues_invite_title), onBack = { navController.popBackStack() }) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.lg),
        ) {
            AnimatedContent(targetState = status to joined, label = "invite") { (current, team) ->
                when {
                    team != null -> InviteMessage(
                        title = stringResource(R.string.leagues_invite_success_heading, team.second),
                        message = stringResource(R.string.leagues_invite_success_text),
                    ) {
                        SessionsButton(stringResource(R.string.leagues_invite_view_team), onClick = { openTeam(navController, team.first) })
                    }
                    current is TeamInviteViewModel.Status.Loading -> InviteSkeleton()
                    current is TeamInviteViewModel.Status.Failed -> InviteMessage(
                        title = stringResource(R.string.leagues_invite_error_heading),
                        message = stringResource(R.string.leagues_invite_error_text),
                    ) {
                        SessionsButton(stringResource(R.string.leagues_invite_error_retry), onClick = { vm.load(token) }, variant = ButtonVariant.Secondary)
                    }
                    current is TeamInviteViewModel.Status.NotFound -> InviteMessage(
                        title = stringResource(R.string.leagues_invite_not_found_heading),
                        message = stringResource(R.string.leagues_invite_not_found_text),
                    ) {}
                    current is TeamInviteViewModel.Status.Loaded -> {
                        val invite = current.invite
                        when {
                            signedIn && invite.viewerIsMember -> InviteMessage(
                                title = stringResource(R.string.leagues_invite_member_heading, invite.teamName),
                                message = stringResource(R.string.leagues_invite_member_text),
                            ) {
                                SessionsButton(stringResource(R.string.leagues_invite_view_team), onClick = { openTeam(navController, invite.teamId) })
                            }
                            invite.status != "pending" -> InviteMessage(
                                title = stringResource(R.string.leagues_invite_inactive_heading),
                                message = stringResource(R.string.leagues_invite_inactive_text),
                            ) {}
                            else -> PendingInvite(invite, signedIn, vm, navController)
                        }
                    }
                }
            }
        }
    }
}

private fun openTeam(navController: NavController, team: Id) {
    navController.navigate(LeagueRoutes.team(team)) {
        // The invite is done with; back from the team goes where the link was opened.
        popUpTo(TeamInviteRoutes.INVITE) { inclusive = true }
    }
}

@Composable
private fun PendingInvite(invite: TeamInvite, signedIn: Boolean, vm: TeamInviteViewModel, navController: NavController) {
    val brand = LocalBrandTheme.current
    val session = Deps.current.session
    val accepting by vm.accepting.collectAsState()
    val error by vm.error.collectAsState()
    val signInHeading = stringResource(R.string.leagues_invite_sign_in)
    val signInReason = stringResource(R.string.leagues_invite_sign_in_context, invite.teamName)

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(imageUrl = null, initials = leagueInitials(invite.teamName), diameter = 72.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                stringResource(R.string.leagues_invite_heading, invite.teamName),
                style = SessionsType.pageTitle,
                color = brand.surfacePrimaryText,
                textAlign = TextAlign.Center,
            )
            Text(
                invite.inviterName?.let { stringResource(R.string.leagues_invite_invited_by, it) }
                    ?: stringResource(R.string.leagues_invite_invited),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
                textAlign = TextAlign.Center,
            )
            invite.leagues.forEach {
                Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, textAlign = TextAlign.Center)
            }
        }

        InlineError(error?.resolve())

        if (invite.roster.isEmpty()) {
            // "You'd be the first" is a reason to accept; a gap reads as a failed load.
            Text(stringResource(R.string.leagues_invite_roster_empty), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, textAlign = TextAlign.Center)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                    Column {
                        invite.roster.forEachIndexed { index, teammate ->
                            if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                            Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                Avatar(imageUrl = teammate.photoUrl, initials = leagueInitials(teammate.name), diameter = 32.dp)
                                Spacer(Modifier.width(Spacing.md))
                                Text(teammate.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                                when {
                                    teammate.isCaptain -> Pill(stringResource(R.string.leagues_role_captain), brand.accent)
                                    teammate.isSubstitute -> Pill(stringResource(R.string.leagues_role_substitute), brand.surfacePrimaryTextSubdued)
                                }
                            }
                        }
                    }
                }
                if (invite.rosterOverflow > 0) {
                    Text(
                        pluralStringResource(R.plurals.leagues_invite_roster_more, invite.rosterOverflow, invite.rosterOverflow),
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryTextSubdued,
                    )
                }
            }
        }

        if (signedIn && invite.signedInAsSomeoneElse) {
            SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(stringResource(R.string.leagues_invite_wrong_account_heading, invite.email.orEmpty()), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                    Text(stringResource(R.string.leagues_invite_wrong_account_text, invite.email.orEmpty()), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (!signedIn) {
                SessionsButton(signInHeading, onClick = {
                    session.requestSignIn(SignInIntent.Purpose(SignInPurpose.custom(R.string.leagues_invite_sign_in, R.string.leagues_invite_sign_in_context, invite.teamName)))
                })
            } else if (!invite.signedInAsSomeoneElse) {
                SessionsButton(stringResource(R.string.leagues_invite_accept), onClick = { vm.accept() }, loading = accepting)
            }
            // Nothing to decline server-side: an unaccepted invite simply stays unused.
            SessionsButton(
                stringResource(R.string.leagues_invite_not_now),
                onClick = { navController.popBackStack() },
                variant = ButtonVariant.Secondary,
            )
        }
    }
}

/** A centred heading, message and action — the invite's end states. */
@Composable
private fun InviteMessage(title: String, message: String, actions: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    Column(
        Modifier.fillMaxWidth().padding(top = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(title, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText, textAlign = TextAlign.Center)
        Text(message, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, textAlign = TextAlign.Center)
        actions()
    }
}

/** The pending invite's shape while it loads. */
@Composable
private fun InviteSkeleton() {
    val brand = LocalBrandTheme.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        SkeletonView(Modifier.size(72.dp), shape = brand.radii.roundShape)
        SkeletonText(characters = 25, style = SessionsType.sectionTitle)
        SkeletonText(characters = 30, style = SessionsType.rowSubtitle)
        SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
            Column {
                repeat(3) { index ->
                    if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.4f))
                    Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        SkeletonView(Modifier.size(32.dp), shape = brand.radii.roundShape)
                        Spacer(Modifier.width(Spacing.md))
                        SkeletonText(characters = 17, style = SessionsType.rowSubtitle)
                    }
                }
            }
        }
        SkeletonView(Modifier.fillMaxWidth().height(50.dp), shape = brand.radii.buttonShape)
    }
}
