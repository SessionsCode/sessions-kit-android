package website.sessions.buyer.ui.alerts

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import website.sessions.buyer.R
import website.sessions.buyer.app.Deps
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing

/**
 * The top of the Notifications page: whether this install gets push
 * notifications — "On", or "Off" with the one way to turn them on. Hidden
 * without Firebase. The twin of iOS `PushNotificationsSection`.
 */
@Composable
internal fun PushNotificationsSection(modifier: Modifier = Modifier) {
    val container = Deps.current
    if (!container.push.isAvailable) return
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var allowed by remember { mutableStateOf(container.push.notificationsAllowed()) }
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { allowed = container.push.notificationsAllowed() }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        asked = true
        allowed = granted && container.push.notificationsAllowed()
        if (allowed) container.session.registerPushIfAllowed()
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(R.string.acct_notifications_push), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            Text(stringResource(R.string.acct_notifications_description), style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
        SessionsCard(modifier = Modifier.fillMaxWidth(), padding = Spacing.md) {
            Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (allowed) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                    contentDescription = null,
                    tint = brand.accentText,
                )
                Spacer(Modifier.width(Spacing.md))
                Text(
                    stringResource(if (allowed) R.string.acct_notifications_on else R.string.acct_notifications_off),
                    style = SessionsType.rowTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.weight(1f),
                )
                when {
                    allowed -> Unit
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !asked -> TextButton(onClick = {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }) { Text(stringResource(R.string.acct_notifications_turn_on), color = brand.accentText) }
                    else -> TextButton(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    }) { Text(stringResource(R.string.acct_notifications_open_settings), color = brand.accentText) }
                }
            }
        }
    }
}
