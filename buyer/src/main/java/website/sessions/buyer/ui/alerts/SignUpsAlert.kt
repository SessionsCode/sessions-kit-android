package website.sessions.buyer.ui.alerts

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.app.SignInPurpose
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.ConfirmationHost
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.rememberConfirmationState
import website.sessions.buyer.R
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.data.AlertContext
import website.sessions.buyer.data.AlertKinds
import website.sessions.buyer.data.AlertViewer
import website.sessions.buyer.data.LeagueDetail
import website.sessions.buyer.ui.booking.AvailabilityAlertSheet
import website.sessions.buyer.ui.booking.channelList
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * "Notify me when sign-ups open" — the league's call to action while sign-ups
 * open later or are closed, in place of Sign up. Strong until an alert is set,
 * then "You’ll be notified by email"; it opens the alert sheet in sign-ups
 * mode. The web's `PublicLeagueSheet` trigger.
 */
@Composable
fun SignUpsAlertButton(league: LeagueDetail) {
    val container = Deps.current
    val repo = container.bookingManagement
    val phase by container.session.phase.collectAsState()
    val signedIn = phase is AppPhase.SignedIn
    val toasts = LocalToastCenter.current
    val scope = rememberCoroutineScope()
    var viewer by remember { mutableStateOf<AlertViewer?>(null) }
    var viewerFailed by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    // Here rather than in the sheet: deleting closes the sheet, and the
    // confirmation still reports the outcome after it has gone.
    val confirm = rememberConfirmationState()
    ConfirmationHost(confirm)

    suspend fun loadViewer() {
        viewerFailed = false
        val loaded = runCatching { repo.alertViewer(league.id) }.getOrNull()
        viewer = loaded
        viewerFailed = loaded == null
    }
    LaunchedEffect(league.id, signedIn) {
        if (signedIn) loadViewer() else viewer = null
    }
    val existing = viewer?.alerts?.firstOrNull { it.kind == AlertKinds.SIGN_UPS && it.status != "sent" && it.activityId == league.id }
    val set = existing != null && existing.status != "paused"
    val opens = league.registrationOpensAt?.takeIf { it.isAfter(Instant.now()) }
    val locale = LocalConfiguration.current.locales[0]
    val label = when {
        set -> stringResource(R.string.signups_alert_trigger_set, channelList(existing!!.channels))
        opens != null -> stringResource(
            R.string.signups_alert_trigger_with_date,
            stringResource(R.string.signups_alert_opens, monthDay(opens, locale)),
        )
        else -> stringResource(R.string.signups_alert_heading)
    }

    // Strong until there is an alert (even a paused one), then secondary with a filled bell.
    AlertTriggerButton(
        text = label,
        variant = if (existing != null) ButtonVariant.Secondary else ButtonVariant.Primary,
        filledBell = existing != null,
        onClick = {
            if (signedIn) {
                editing = true
            } else {
                container.session.requestSignIn(
                    SignInIntent.Purpose(
                        SignInPurpose(
                            kind = SignInPurpose.Kind.Custom,
                            subject = league.name,
                            business = league.businessName,
                            headingRes = R.string.signups_alert_sign_in_heading,
                            reasonRes = R.string.signups_alert_sign_in_reason,
                        ),
                    ),
                ) {
                    scope.launch {
                        loadViewer()
                        editing = true
                    }
                }
            }
        },
    )

    if (editing) {
        AvailabilityAlertSheet(
            repo = repo,
            context = AlertContext(
                eligible = true,
                activityId = league.id,
                activityName = league.name,
                businessName = league.businessName.orEmpty(),
                staff = emptyList(),
                seedStaff = null,
            ),
            viewer = viewer,
            existing = existing,
            confirm = confirm,
            onSaved = { message, alert ->
                message?.let { toasts.show(it) }
                viewer = viewer?.let { v -> v.copy(alerts = listOfNotNull(alert) + v.alerts.filter { it.id != existing?.id }) }
                editing = false
            },
            onDismiss = { editing = false },
            signUps = true,
            viewerFailed = viewerFailed,
            onRetryViewer = { scope.launch { loadViewer() } },
        )
    }
}

/** The design system's button, with a bell before the label (`SessionsButton` has no icon slot). */
@Composable
private fun AlertTriggerButton(text: String, variant: ButtonVariant, filledBell: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    val secondary = variant == ButtonVariant.Secondary
    val foreground = if (secondary) brand.accentText else brand.accentOn
    Row(
        Modifier
            .fillMaxWidth()
            .clip(brand.radii.buttonShape)
            .background(if (secondary) brand.accent.copy(alpha = 0.10f) else brand.accent)
            .then(if (secondary) Modifier.border(BorderStroke(1.dp, brand.accent.copy(alpha = 0.4f)), brand.radii.buttonShape) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.md, horizontal = Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (filledBell) Icons.Filled.Notifications else Icons.Outlined.Notifications,
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(20.dp),
        )
        Text(text, style = SessionsType.rowTitleStrong, color = foreground)
    }
}

/** "September 1" in the viewer's own words — the web's month-and-day format. */
internal fun monthDay(instant: Instant, locale: java.util.Locale): String =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMMd"), locale)
        .format(instant.atZone(ZoneId.systemDefault()))
