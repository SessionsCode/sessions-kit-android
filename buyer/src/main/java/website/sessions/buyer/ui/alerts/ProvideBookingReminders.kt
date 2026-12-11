package website.sessions.buyer.ui.alerts

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import website.sessions.buyer.app.Deps
import website.sessions.buyer.ui.session.BookingReminders
import website.sessions.buyer.ui.session.LocalBookingReminders
import website.sessions.buyer.ui.session.PushReminderStatus

/**
 * Offers notifications where they mean something — the booked page's "Remind me before class" step,
 * whose Turn on is the only thing that shows the system's prompt — rather than asking on its own as a
 * booking lands, or at launch. The twin of iOS `VerticalsHost.pushReminders`.
 *
 * Android 13+ asks for POST_NOTIFICATIONS, once per install: after Turn on (whatever the answer) the
 * step is never offered again, and the Notifications page still turns them on later. Earlier versions
 * grant it with the install, so there is nothing to offer. A build without push offers nothing.
 *
 * Wraps the app's root, so the request outlives the sheet whose step asked.
 */
@Composable
fun ProvideBookingReminders(content: @Composable () -> Unit) {
    val container = Deps.current
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val pending = remember { arrayOfNulls<(PushReminderStatus) -> Unit>(1) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val allowed = granted && container.push.notificationsAllowed()
        if (allowed) container.session.registerPushIfAllowed()
        pending[0]?.invoke(if (allowed) PushReminderStatus.Granted else PushReminderStatus.Declined)
        pending[0] = null
    }
    val reminders = remember(container, prefs, permission) {
        object : BookingReminders {
            override fun status(): PushReminderStatus? = when {
                !container.push.isAvailable -> null
                // Push registers only with a viewer: a buyer who checked out signed out is neither
                // offered reminders nor told they're on. iPhone's `VerticalsHost.pushReminderStatus`.
                container.session.currentUser == null -> null
                container.push.notificationsAllowed() -> PushReminderStatus.Granted
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> PushReminderStatus.Declined
                prefs.getBoolean(KEY_ASKED, false) -> PushReminderStatus.Declined
                else -> PushReminderStatus.NotDetermined
            }

            override fun request(onAnswer: (PushReminderStatus) -> Unit) {
                if (status() != PushReminderStatus.NotDetermined) {
                    onAnswer(status() ?: PushReminderStatus.Declined)
                    return
                }
                // Asked once per install, as before: the flag is set as the prompt goes up.
                prefs.edit { putBoolean(KEY_ASKED, true) }
                pending[0] = onAnswer
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    CompositionLocalProvider(LocalBookingReminders provides reminders, content = content)
}

private const val PREFS = "sessions.notifications"

/** The same flag the old after-purchase prompt kept, so an install it already asked is never asked again. */
private const val KEY_ASKED = "askedAfterPurchase"
