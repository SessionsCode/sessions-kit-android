package website.sessions.core.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent

/** Open a URL in a Chrome Custom Tab (the in-app browser hand-off). */
fun openCustomTab(context: Context, url: String) {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
    try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
    } catch (e: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }
}

/**
 * Open a link this app claims (a verified App Link) in the browser. Where a
 * claimed link has no screen, a plain `ACTION_VIEW` — or a Custom Tab with no
 * package — would resolve straight back to this app, so both are pinned to
 * the default browser.
 */
fun openInBrowser(context: Context, url: String) {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
    val browser = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
    val browserPackage = context.packageManager.resolveActivity(browser, 0)?.activityInfo?.packageName
        ?.takeIf { it != context.packageName }
    try {
        val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
        if (browserPackage != null) tab.intent.setPackage(browserPackage) else tab.intent.selector = browser
        tab.launchUrl(context, uri)
    } catch (e: ActivityNotFoundException) {
        // No browser at all: nothing can open it without coming back here.
    }
}
