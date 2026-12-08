package website.sessions.core.push

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.util.suspendRunCatching
import java.util.Locale
import kotlin.coroutines.resume

/**
 * The Firebase project a build sends pushes through. Each app reads it from
 * its `sessions.firebase.*` Gradle properties (see the app's
 * `app/build.gradle.kts`), which the repository does not carry: a build
 * without them has push turned off, and [isConfigured] is how every caller
 * finds that out.
 */
data class PushConfig(
    val projectId: String,
    val applicationId: String,
    val apiKey: String,
    val senderId: String,
) {
    val isConfigured: Boolean
        get() = listOf(projectId, applicationId, apiKey, senderId).all { it.isNotBlank() }
}

/** Who a registered device is notified for: a buyer of one business, or staff of every business they work at. */
object PushAudience {
    const val BUYER = "buyer"
    const val STAFF = "staff"
}

/**
 * Registers this install's FCM token with Sessions, the Android counterpart
 * to the iOS `registerPushDeviceIfPossible`: the `registerPushDevice`
 * mutation with `platform: android`. Shared by Blueprint (a buyer
 * of its pinned business) and Business (staff, every business at once).
 *
 * Reads nothing from an app's `BuildConfig`: the app passes its [config],
 * whether it is a debug build (which picks the sandbox environment), its
 * version name and its package name.
 */
class PushRegistrar(
    private val context: Context,
    private val client: GraphQlClient,
    private val config: PushConfig,
    private val isDebugBuild: Boolean,
    private val appVersion: String?,
    private val appBundleId: String = context.packageName,
) {
    /** False on a build with no Firebase project; nothing else here runs then. */
    val isAvailable: Boolean get() = config.isConfigured

    /** Whether the OS lets this app post notifications at all. */
    fun notificationsAllowed(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun messaging(): FirebaseMessaging? {
        if (!isAvailable) return null
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId(config.projectId)
                    .setApplicationId(config.applicationId)
                    .setApiKey(config.apiKey)
                    .setGcmSenderId(config.senderId)
                    .build(),
            )
        }
        return FirebaseMessaging.getInstance()
    }

    private suspend fun currentToken(): String? {
        val messaging = messaging() ?: return null
        return suspendCancellableCoroutine { continuation ->
            messaging.token.addOnCompleteListener { task ->
                continuation.resume(if (task.isSuccessful) task.result else null)
            }
        }
    }

    /**
     * Fetches the token and registers it; a no-op when push is unavailable.
     * [businessHandle] is null for Business (staff hear from every business
     * they work at); [mutedCategories] is null for a buyer app.
     */
    suspend fun register(businessHandle: String?, audience: String, mutedCategories: List<String>?) {
        val token = currentToken() ?: return
        register(token, businessHandle, audience, mutedCategories)
    }

    /** Registers [token] — a fresh one from `FirebaseMessagingService.onNewToken`. Best effort. */
    suspend fun register(token: String, businessHandle: String?, audience: String, mutedCategories: List<String>?) {
        if (!isAvailable) return
        suspendRunCatching {
            client.execute<RegisterVars, RegisterData>(
                REGISTER_NAME,
                REGISTER,
                RegisterVars(
                    token = token,
                    platform = "android",
                    environment = if (isDebugBuild) "sandbox" else "production",
                    appBundleId = appBundleId,
                    businessHandle = businessHandle,
                    audience = audience,
                    mutedCategories = mutedCategories,
                    locale = Locale.getDefault().toLanguageTag(),
                    appVersion = appVersion,
                ),
            )
        }
    }

    /** Disables this install's token on sign-out (best effort). */
    suspend fun unregister() {
        val token = currentToken() ?: return
        suspendRunCatching {
            client.execute<UnregisterVars, UnregisterData>(UNREGISTER_NAME, UNREGISTER, UnregisterVars(token))
        }
    }

    @Serializable private data class RegisterVars(
        val token: String,
        val platform: String,
        val environment: String,
        val appBundleId: String,
        val businessHandle: String?,
        val audience: String,
        val mutedCategories: List<String>?,
        val locale: String?,
        val appVersion: String?,
    )
    @Serializable private data class RegisterData(val registerPushDevice: Payload) {
        @Serializable data class Payload(val success: Boolean = false, val errors: List<OperationError> = emptyList())
    }
    @Serializable private data class UnregisterVars(val token: String)
    @Serializable private data class UnregisterData(val unregisterPushDevice: Boolean = false)

    private companion object {
        // The Android document, shared by the white-label and Business apps and
        // registered with the server as a persisted document. Each iPhone app sends its own text.
        const val REGISTER_NAME = "RegisterPushDevice"
        val REGISTER = """
            mutation RegisterPushDevice(${'$'}token: String! ${'$'}platform: AppPlatform! ${'$'}environment: PushEnvironment! ${'$'}appBundleId: String! ${'$'}businessHandle: String ${'$'}audience: PushAudience ${'$'}mutedCategories: [PushCategory!] ${'$'}locale: String ${'$'}appVersion: String) { registerPushDevice(token: ${'$'}token platform: ${'$'}platform environment: ${'$'}environment appBundleId: ${'$'}appBundleId businessHandle: ${'$'}businessHandle audience: ${'$'}audience mutedCategories: ${'$'}mutedCategories locale: ${'$'}locale appVersion: ${'$'}appVersion) { success errors { field message } } }
        """

        const val UNREGISTER_NAME = "UnregisterPushDevice"
        val UNREGISTER = """
            mutation UnregisterPushDevice(${'$'}token: String!) {
              unregisterPushDevice(token: ${'$'}token)
            }
        """
    }
}
