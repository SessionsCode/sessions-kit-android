package website.sessions.buyer.core.push

import android.app.Activity
import androidx.annotation.DrawableRes
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.buyer.app.AppContainer
import website.sessions.core.push.PushAudience
import website.sessions.core.push.PushMessage
import website.sessions.core.push.PushNotifications

/**
 * Receives FCM tokens and messages for a buyer app. A new token is registered
 * straight away — for the white label's pinned business, or for every
 * business in Sessions Go; a message is shown as a notification whose tap
 * opens its `url` (availability alerts) or just the app (session reminders),
 * the way the iOS app delegate routes a tapped push.
 *
 * Each app subclasses it to name its container, activity and icon.
 */
abstract class BuyerMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    protected abstract val container: AppContainer
    protected abstract val activity: Class<out Activity>
    @get:DrawableRes protected abstract val smallIcon: Int

    override fun onNewToken(token: String) {
        val container = container
        if (container.session.currentUser == null) return
        scope.launch {
            container.push.register(token, container.session.pushBusinessHandle, PushAudience.BUYER, mutedCategories = null)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val push = PushMessage.from(message.data, message.notification?.title, message.notification?.body) ?: return
        PushNotifications.show(
            context = this,
            message = push,
            notificationId = message.messageId.hashCode(),
            activity = activity,
            smallIcon = smallIcon,
            channelId = CHANNEL_ID,
            channelName = getString(R.string.acct_notifications_heading),
        )
    }

    private companion object {
        const val CHANNEL_ID = "sessions_updates"
    }
}
