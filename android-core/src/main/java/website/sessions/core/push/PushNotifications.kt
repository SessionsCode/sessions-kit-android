package website.sessions.core.push

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * One push as Sessions sends it over FCM: a data-only message whose string
 * keys are `title`, `subtitle`, `body`, `url`, `kind`, and, for staff,
 * `businessHandle` and `sessionId`.
 */
data class PushMessage(
    val title: String,
    val subtitle: String? = null,
    val body: String? = null,
    val url: String? = null,
    val kind: String? = null,
    val businessHandle: String? = null,
    val sessionId: String? = null,
    val sessionTitle: String? = null,
) {
    companion object {
        /**
         * Reads a message's data map. [fallbackTitle] / [fallbackBody] are a
         * notification payload's, for a message sent from the Firebase console.
         * Null when there is no title to show.
         */
        fun from(data: Map<String, String>, fallbackTitle: String? = null, fallbackBody: String? = null): PushMessage? {
            fun value(key: String) = data[key]?.takeIf { it.isNotBlank() }
            val title = value("title") ?: fallbackTitle?.takeIf { it.isNotBlank() } ?: return null
            return PushMessage(
                title = title,
                subtitle = value("subtitle"),
                body = value("body") ?: fallbackBody?.takeIf { it.isNotBlank() },
                url = value("url"),
                kind = value("kind"),
                businessHandle = value("businessHandle"),
                sessionId = value("sessionId"),
                sessionTitle = value("sessionTitle"),
            )
        }
    }
}

/** Draws a [PushMessage] as a notification; each app's `FirebaseMessagingService` stays a thin adapter. */
object PushNotifications {
    /** Intent extras a tapped notification carries to the app's activity. */
    const val EXTRA_KIND = "kind"
    const val EXTRA_BUSINESS_HANDLE = "businessHandle"
    const val EXTRA_SESSION_ID = "sessionId"
    const val EXTRA_SESSION_TITLE = "sessionTitle"

    /**
     * Posts [message] on [channelId] (created as [channelName] the first time).
     * The tap opens [activity]: with the message's `url` as an `ACTION_VIEW`
     * when it has one, and the `kind`, `businessHandle` and
     * `sessionId` extras either way. A no-op without the
     * notification permission.
     */
    fun show(
        context: Context,
        message: PushMessage,
        notificationId: Int,
        activity: Class<out Activity>,
        @DrawableRes smallIcon: Int,
        channelId: String,
        channelName: String,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_DEFAULT),
        )
        val intent = (message.url?.let { Intent(Intent.ACTION_VIEW, Uri.parse(it), context, activity) } ?: Intent(context, activity))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        message.kind?.let { intent.putExtra(EXTRA_KIND, it) }
        message.businessHandle?.let { intent.putExtra(EXTRA_BUSINESS_HANDLE, it) }
        message.sessionId?.let { intent.putExtra(EXTRA_SESSION_ID, it) }
        message.sessionTitle?.let { intent.putExtra(EXTRA_SESSION_TITLE, it) }
        val pending = PendingIntent.getActivity(
            context, notificationId, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(smallIcon)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setSubText(message.subtitle)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}
