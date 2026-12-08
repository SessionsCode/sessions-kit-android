package website.sessions.buyer.ui.alerts

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import kotlinx.coroutines.delay
import website.sessions.buyer.app.BuyerEvents
import website.sessions.buyer.app.Deps
import website.sessions.buyer.app.LocalBuyerEvents
import java.time.Instant

/**
 * Asks for notifications at the first moment they mean something — a beat
 * after the person's first booking or purchase lands — never at launch,
 * before they've seen anything. Asked once per install (Android 13+ only;
 * earlier versions grant it with the install); the Notifications page
 * still turns them on later. The twin of iOS `askForPushAfterPurchase`.
 *
 * Wraps the app's root: it listens to the buyer screens' [BuyerEvents], so
 * the request outlives the booking sheet that closes as it lands. Each event
 * still reaches the listener above it.
 */
@Composable
fun AskForNotificationsAfterPurchase(content: @Composable () -> Unit) {
    val container = Deps.current
    val context = LocalContext.current
    var landed by remember { mutableIntStateOf(0) }
    val outer by rememberUpdatedState(LocalBuyerEvents.current)
    val events = remember {
        object : BuyerEvents {
            override fun booked(sessionId: String, bookingId: String?, title: String, startsAt: Instant?, isWaitlisted: Boolean) {
                outer.booked(sessionId, bookingId, title, startsAt, isWaitlisted)
                if (!isWaitlisted) landed++
            }

            override fun purchased(productId: String, productName: String) {
                outer.purchased(productId, productName)
                landed++
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) container.session.registerPushIfAllowed()
    }
    LaunchedEffect(landed) {
        if (landed == 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@LaunchedEffect
        if (!container.push.isAvailable || container.push.notificationsAllowed()) return@LaunchedEffect
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ASKED, false)) return@LaunchedEffect
        // Once the confirmation is on screen.
        delay(1_000)
        prefs.edit { putBoolean(KEY_ASKED, true) }
        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    CompositionLocalProvider(LocalBuyerEvents provides events, content = content)
}

private const val PREFS = "sessions.notifications"
private const val KEY_ASKED = "askedAfterPurchase"
