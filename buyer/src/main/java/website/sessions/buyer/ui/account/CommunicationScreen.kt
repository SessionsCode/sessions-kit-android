package website.sessions.buyer.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.buyer.data.AccountProfile
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.ui.ScreenScaffold
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.core.design.Avatar
import website.sessions.core.design.EmptyState
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.initials
import website.sessions.core.util.LoadStatus

/**
 * Communication: the marketing emails each business may send, one toggle per
 * business that collects consent, pushed from the Communication row on
 * account settings — the web's `/account/settings/communication` and iOS
 * `AccountCommunicationView`. In the white label only that business's row
 * shows, as the settings section did.
 */
@Composable
fun CommunicationScreen(navController: NavController) {
    val container = Deps.current
    val context = LocalContext.current
    val chrome = LocalBusiness.current.chrome
    val vm = rememberViewModel { AccountProfileViewModel(container, context.applicationContext, chrome?.id?.raw) }
    val status by vm.state.collectAsState()
    val notice by vm.notice.collectAsState()
    LaunchedEffect(Unit) { vm.load() }

    ScreenScaffold(
        title = stringResource(R.string.acct_settings_communication),
        onBack = { navController.popBackStack() },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                when (val s = status) {
                    is LoadStatus.Idle, is LoadStatus.Loading -> AccountSection(stringResource(R.string.acct_marketing_heading)) {
                        AccountSkeletonList(3)
                    }
                    is LoadStatus.Failed -> AccountErrorCard(onRetry = { vm.load() })
                    is LoadStatus.Loaded -> MarketingEmails(s.value, vm)
                }
            }
            AccountToast(notice, onShown = vm::clearNotice, modifier = Modifier.align(Alignment.TopCenter))
        }
    }
}

/**
 * One list, its description once under the heading: each row's consent words
 * are its own second line, so nothing stacks under the last of them.
 */
@Composable
private fun MarketingEmails(profile: AccountProfile, vm: AccountProfileViewModel) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.acct_marketing_heading),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.acct_marketing_description),
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
            )
        }
        if (profile.marketing.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.acct_communication_empty),
                icon = Icons.Outlined.MailOutline,
                compact = true,
            )
            return@Column
        }
        AccountCardList(profile.marketing, key = { it.id.raw }) { business ->
            Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                Avatar(imageUrl = business.iconUrl, initials = initials(business.name), diameter = 36.dp, rounded = true, brandFill = true)
                Spacer(Modifier.width(Spacing.md))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(business.name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                    Text(vm.disclosure(business), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                    vm.withdrawalHint(business)?.let { hint ->
                        Text(hint, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                    }
                }
                Spacer(Modifier.width(Spacing.sm))
                Switch(
                    checked = business.subscribed,
                    onCheckedChange = { vm.setSubscribed(business, it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = brand.accent, checkedThumbColor = brand.accentOn),
                )
            }
        }
    }
}
