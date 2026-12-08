package website.sessions.kit

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.mutableStateListOf
import website.sessions.buyer.app.AppContainer
import website.sessions.buyer.app.BuyerBuild
import website.sessions.buyer.core.env.AppEnvironment
import website.sessions.core.push.PushConfig

/**
 * The buyer graph for each business a host app shows, one per business and
 * environment for the process's life — what Blueprint's `Application` holds
 * for its one. Each keeps its own session (encrypted preferences named for
 * the business and environment), its own caches, and settles any sign-out it
 * owes as it starts.
 */
internal object KitRuntime {
    private val graphs = mutableMapOf<String, KitGraph>()

    /** No Firebase project: the kit never registers for push in a business's app. */
    private val NoPush = PushConfig(projectId = "", applicationId = "", apiKey = "", senderId = "")

    fun graph(context: Context, handle: String, previewToken: String?): KitGraph {
        val environment = previewToken?.let { AppEnvironment.Production.copy(previewToken = it) } ?: AppEnvironment.Production
        val prefix = storagePrefix(environment.host, handle, previewToken != null)
        return synchronized(graphs) {
            graphs.getOrPut(prefix) {
                val app = context.applicationContext
                val container = AppContainer(
                    app,
                    BuyerBuild(
                        push = NoPush,
                        isDebugBuild = (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
                        appVersion = versionName(app),
                        pinnedBusinessHandle = handle,
                        passkeys = false,
                        storagePrefix = prefix,
                    ),
                    environment = environment,
                    pinsBusiness = true,
                )
                container.session.bootstrap()
                KitGraph(container)
            }
        }
    }

    /**
     * `sessions_kit.<host>[.preview].<handle>.`: every preference file and
     * cache the business's graph keeps, apart per business and environment.
     */
    fun storagePrefix(host: String, handle: String, preview: Boolean): String =
        "sessions_kit.$host" + (if (preview) ".preview" else "") + ".$handle."

    private fun versionName(context: Context): String = runCatching {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "unknown"
}

/**
 * One business's graph and what every provider and element showing it
 * shares: the one sheet presenter, and which of them draws the sheets — the
 * first still on screen — so two elements raise one sign-in sheet, never two.
 */
internal class KitGraph(val container: AppContainer) {
    val presenter = KitPresenter()

    /** The providers showing this business, oldest first; the first draws the sheets. */
    val sheetHosts = mutableStateListOf<Any>()
}
