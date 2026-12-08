package website.sessions.kit

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build

/** Everything a [SessionsProvider] settles on: which business, how it looks, how it pays. */
internal data class KitSettings(
    /** The business's handle, normalized ([KitConfig.normalizeHandle]). */
    val handle: String,
    val theme: SessionsTheme,
    /** Google Pay's merchant name; null leaves Google Pay out. */
    val googlePayMerchant: String?,
    /** A preview deployment's `?debug=` token: debuggable host apps only, from the manifest. */
    val previewToken: String?,
)

/** The host app's `<meta-data>` for Sessions Kit, read once. */
internal data class KitManifest(
    val business: String? = null,
    val googlePayMerchant: String? = null,
    val previewToken: String? = null,
) {
    companion object {
        const val BUSINESS = "website.sessions.BUSINESS"
        const val GOOGLE_PAY_MERCHANT = "website.sessions.GOOGLE_PAY_MERCHANT"

        /** Internal: a preview deploy's token, honoured only in a debuggable build of the host. */
        const val PREVIEW_TOKEN = "website.sessions.PREVIEW_TOKEN"

        @Volatile private var cached: KitManifest? = null

        fun read(context: Context): KitManifest = cached ?: load(context.applicationContext).also { cached = it }

        private fun load(context: Context): KitManifest {
            val info = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getApplicationInfo(
                        context.packageName,
                        PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
                }
            }.getOrNull()
            val data = info?.metaData ?: return KitManifest()
            val debuggable = (info.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            return KitManifest(
                business = data.getString(BUSINESS),
                googlePayMerchant = data.getString(GOOGLE_PAY_MERCHANT),
                previewToken = data.getString(PREVIEW_TOKEN)?.takeIf { debuggable },
            )
        }
    }
}

internal object KitConfig {
    /** The server's business-app handle pattern (as the server checks it). */
    private val HANDLE = Regex("^[a-z0-9](?:[a-z0-9_-]*[a-z0-9])?$")

    /**
     * A business handle as the API takes it, or null when [raw] isn't one —
     * the rules and cases of `sessions-kit/handle-fixtures.json`,
     * which iOS shares: trimmed; a Sessions link (with a scheme, or starting
     * with its host) gives its first path segment; surrounding slashes and
     * one leading `@` go; lowercased; then it must match the handle pattern.
     */
    fun normalizeHandle(raw: String?): String? {
        var value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val scheme = value.indexOf("://")
        if (scheme >= 0) {
            value = value.substring(scheme + 3).substringAfter('/', "")
        } else if ('/' in value && '.' in value.substringBefore('/')) {
            // `go.sessions.website/@my-gym`: a link without its scheme.
            value = value.substringAfter('/')
        }
        value = value.trimStart('/').substringBefore('/').substringBefore('?').substringBefore('#')
        value = value.removePrefix("@").lowercase()
        return value.takeIf { HANDLE.matches(it) }
    }

    /**
     * What a [SessionsProvider] uses: each value from its own argument, else
     * from the provider around it ([outer]), else from the manifest — the way
     * a nested `<sessions-context>` overrides an outer one. Null, with the
     * reason logged once, when no business is named or the one named isn't a
     * handle: the kit then draws nothing rather than fail the host app.
     */
    fun resolve(
        business: String?,
        theme: SessionsTheme?,
        googlePayMerchant: String?,
        outer: KitSettings?,
        manifest: KitManifest,
    ): KitSettings? {
        val handle = when {
            business != null -> normalizeHandle(business) ?: return invalid("\"$business\" is not a business handle")
            outer != null -> outer.handle
            manifest.business != null -> normalizeHandle(manifest.business)
                ?: return invalid("the manifest's ${KitManifest.BUSINESS} \"${manifest.business}\" is not a business handle")
            else -> return invalid(
                "no business: pass SessionsProvider(business = \"your-handle\") or add " +
                    "<meta-data android:name=\"${KitManifest.BUSINESS}\" android:value=\"your-handle\" /> to your app's manifest",
            )
        }
        return KitSettings(
            handle = handle,
            theme = theme ?: outer?.theme ?: SessionsTheme.Business,
            googlePayMerchant = googlePayMerchant?.takeIf { it.isNotBlank() }
                ?: outer?.googlePayMerchant
                ?: manifest.googlePayMerchant?.takeIf { it.isNotBlank() },
            previewToken = outer?.previewToken ?: manifest.previewToken?.takeIf { it.isNotBlank() },
        )
    }

    /** Each problem already logged, so a recomposing element says it once. */
    private val logged = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /** Testing: what [invalid] has logged. */
    internal val loggedProblems: Set<String> get() = logged.toSet()

    /** Where the log goes; a test swaps it for the JVM's missing `android.util.Log`. */
    internal var log: (String) -> Unit = { android.util.Log.w("SessionsKit", it) }

    private fun invalid(problem: String): KitSettings? {
        if (logged.add(problem)) log("Sessions Kit draws nothing: $problem")
        return null
    }
}
