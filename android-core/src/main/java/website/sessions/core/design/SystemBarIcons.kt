package website.sessions.core.design

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Keeps the status and navigation bar icons legible on what a screen paints under them: light
 * icons on a dark page ([darkBackground]), dark ones on a light page. A business's brand fixes its
 * own scheme whatever the app's appearance, so its screens ask for its own — the iPhone apps'
 * `brandPresentationScheme` — and a page that opens on a photo asks for light ones. Leaving puts
 * back whatever the screen beneath asked for, or the app's own appearance.
 */
@Composable
fun SystemBarIcons(darkBackground: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val context = LocalContext.current
    DisposableEffect(view, darkBackground) {
        val controller = context.findActivity()?.window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller == null) return@DisposableEffect onDispose {}
        val token = Any()
        val apply: (Boolean) -> Unit = { light ->
            controller.isAppearanceLightStatusBars = light
            controller.isAppearanceLightNavigationBars = light
        }
        SystemBarIconRequests.push(token, lightIcons = !darkBackground, current = controller.isAppearanceLightStatusBars)
            .let(apply)
        onDispose { SystemBarIconRequests.remove(token)?.let(apply) }
    }
}

/** [SystemBarIcons] for a business's brand: nothing while there is none. */
@Composable
fun BrandSystemBarIcons(scheme: BrandColorScheme?) {
    if (scheme != null) SystemBarIcons(darkBackground = scheme == BrandColorScheme.Dark)
}

/**
 * The screens asking for their bar icons, newest last. A pushed screen arrives before the one
 * under it leaves, so the newest request wins rather than the last to run; when the last request
 * goes, the icons go back to what they were before the first ([base]).
 */
internal class SystemBarIconStack {
    private val requests = mutableListOf<Pair<Any, Boolean>>()
    private var base: Boolean? = null

    /** Adds [token]'s request; returns whether the icons should now be light. */
    fun push(token: Any, lightIcons: Boolean, current: Boolean): Boolean {
        if (requests.isEmpty()) base = current
        requests.removeAll { it.first === token }
        requests += token to lightIcons
        return lightIcons
    }

    /** Drops [token]'s request; returns what the icons should now be, or null to leave them. */
    fun remove(token: Any): Boolean? {
        val index = requests.indexOfFirst { it.first === token }
        if (index < 0) return null
        val wasTop = index == requests.lastIndex
        requests.removeAt(index)
        if (!wasTop) return null
        return requests.lastOrNull()?.second ?: base.also { base = null }
    }
}

internal val SystemBarIconRequests = SystemBarIconStack()

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
