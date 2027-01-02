package website.sessions.core.env

import android.content.Context
import android.content.Intent
import website.sessions.core.BuildConfig

/**
 * What a debug build was launched with, so it can be opened against a
 * preview deployment, already signed in, without typing anything. Shared
 * by the white-label and Business apps:
 *
 * ```
 * adb shell am start -S -n <application id>/.MainActivity \
 *   --es sessionsDebugPreview <preview token> \
 *   --es sessionsDebugBusiness <business handle> \
 *   --es sessionsDebugSignIn <sign-in link token> \
 *   --es sessionsDebugTab <tab> \          # Business only
 *   --es sessionsDebugOpen <url> \
 *   --es sessionsDebugPasskeyFailure none|failed
 * ```
 *
 * `sessionsDebugOpen` hands a Sessions URL (absolute, or a path such as
 * `/@<handle>/schedule/<id>`) to the app's link router once it has launched,
 * as if a link had been followed: the screen the router reaches for it, or
 * the browser for a shape it doesn't read.
 *
 * `sessionsDebugPasskeyFailure` makes the passkey sheet fail as if the device
 * had none (`none`) or the ceremony broke (`failed`), so the failure callout
 * and its motion can be seen on an emulator, where the sheet only ever offers
 * another device.
 *
 * The extras ride that one launch, so a plain relaunch is the production app
 * again (still signed in) — unless the preview, business or sign-in was saved
 * in Settings → Developer ([DebugSettings]), which is what a launch without
 * those extras then uses. An extra still wins over a saved value, and
 * `sessionsDebugPreview none` opens production for that launch. A release
 * build ignores both.
 */
data class DebugLaunch(
    /** The preview `?debug=` token. */
    val previewToken: String?,
    /** The business handle to open, as if picked in the app. */
    val businessHandle: String?,
    /**
     * The token from a sign-in link URL (the part after
     * `/auth/sign-in/redeem/`), redeemed once at launch.
     */
    val signInLinkToken: String?,
    /** The tab to open on, for an app with tabs to choose (Business). */
    val tab: String? = null,
    /** A URL or host-relative path to open once launched (`sessionsDebugOpen`). */
    val openUrl: String? = null,
) {
    /** [openUrl] made absolute against [host], or null when none was given. */
    fun openUrl(host: String): String? {
        val raw = openUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (raw.startsWith("/")) "https://$host$raw" else raw
    }

    companion object {
        /** See `sessionsDebugPasskeyFailure` above; read by `PasskeyCoordinator`. */
        @Volatile
        var simulatedPasskeyFailure: String? = null
            private set

        /**
         * This launch's values: each extra on [intent], else its saved value
         * ([DebugSettings]). Whoever redeems [signInLinkToken] calls
         * [DebugSettings.forgetSignIn]: the link is single use.
         */
        fun from(context: Context, intent: Intent?): DebugLaunch? {
            if (!BuildConfig.DEBUG) return null
            fun extra(key: String) = intent?.getStringExtra(key)?.takeIf { it.isNotBlank() }
            fun value(key: String, setting: String) = DebugSettings.launchValue(context, intent, key, setting)
            simulatedPasskeyFailure = extra("sessionsDebugPasskeyFailure")
            val launch = DebugLaunch(
                previewToken = value("sessionsDebugPreview", DebugSettings.PREVIEW),
                businessHandle = value("sessionsDebugBusiness", DebugSettings.BUSINESS),
                signInLinkToken = value("sessionsDebugSignIn", DebugSettings.SIGN_IN),
                tab = extra("sessionsDebugTab"),
                openUrl = extra("sessionsDebugOpen"),
            )
            return launch.takeIf { it != DebugLaunch(null, null, null, null, null) }
        }
    }
}
