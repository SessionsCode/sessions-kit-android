package website.sessions.core.env

import android.content.Context
import android.content.Intent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import website.sessions.core.BuildConfig
import java.net.URI
import java.net.URLDecoder
import java.util.Base64

/**
 * The launch values a debug build keeps between launches, so an app installed
 * over the air (no adb, nothing to pass `--es` extras with) can still be
 * pointed at a PR's preview and signed in as a test owner — the twin of iOS
 * `DebugSettings`.
 *
 * Each value is saved in the `sessions_debug` preferences under [PREVIEW],
 * [BUSINESS] and [SIGN_IN]. A launch that passes any of their extras
 * (`sessionsDebugPreview`, `sessionsDebugBusiness`, `sessionsDebugSignIn`)
 * gets exactly what it passed and nothing saved, so a scripted launch behaves
 * as it always has; only a launch with none of them falls back to the saved
 * values ([launchValue]). The sign-in token is single use: whoever redeems it
 * calls [forgetSignIn] first.
 *
 * Set from the Developer section of Settings ([website.sessions.core.design.DebugSettingsSection]),
 * which takes a pasted setup from the update-devices install page. A release
 * build reads and writes nothing: every call is inert unless `BuildConfig.DEBUG`
 * (the code is compiled in and R8 strips it, unlike iOS's `#if DEBUG`).
 */
object DebugSettings {
    const val PREVIEW = "preview"
    const val BUSINESS = "business"
    const val SIGN_IN = "signIn"

    private const val PREFS = "sessions_debug"

    /** Each saved key's launch extra. */
    private val extras = mapOf(
        PREVIEW to "sessionsDebugPreview",
        BUSINESS to "sessionsDebugBusiness",
        SIGN_IN to "sessionsDebugSignIn",
    )

    /**
     * Pins the apps kept before there was one store (Polls, Cue); cleared
     * with the rest so a Clear really returns the app to production.
     */
    private val legacyPreviewPrefs = listOf("sessions_polls_debug", "sessions_cue_debug")
    private const val LEGACY_PREVIEW = "preview"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The saved value, ignoring any launch extra. */
    fun saved(context: Context, key: String): String? {
        if (!BuildConfig.DEBUG) return null
        return prefs(context).getString(key, null)?.takeIf { it.isNotBlank() }
    }

    /** Saves [value] under [key]; null or blank removes it. */
    fun save(context: Context, key: String, value: String?) {
        if (!BuildConfig.DEBUG) return
        val edit = prefs(context).edit()
        if (value.isNullOrBlank()) edit.remove(key) else edit.putString(key, value.trim())
        edit.apply()
    }

    /** Forgets the saved sign-in token: called as it is redeemed, since the link is single use. */
    fun forgetSignIn(context: Context) = save(context, SIGN_IN, null)

    /**
     * Forgets the saved values of [fields] (the preview's older per-app pins
     * included), leaving the rest: Business's kiosk mode shows only the
     * preview, and its Use production mustn't drop the app's business or sign-in.
     */
    fun clear(context: Context, fields: Set<DebugSettingsField> = DebugSettingsField.all) {
        if (!BuildConfig.DEBUG) return
        val edit = prefs(context).edit()
        for (field in fields) edit.remove(field.key)
        edit.apply()
        if (DebugSettingsField.Preview in fields) {
            for (name in legacyPreviewPrefs) {
                context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE).edit().remove(LEGACY_PREVIEW).apply()
            }
        }
    }

    /**
     * Applies a setup pasted from the install page, a preview link, a bare
     * preview token, or a sign-in link. Returns false when it holds none of
     * them, leaving the saved values as they were.
     */
    fun apply(context: Context, setup: DebugSetup, fields: Set<DebugSettingsField> = DebugSettingsField.all): Boolean {
        if (!BuildConfig.DEBUG) return false
        val kept = setup.kept(fields)
        if (kept.isEmpty) return false
        applyKept(context, kept)
        return true
    }

    /** Whether any of [fields] is saved (what Use production would clear). */
    fun hasSaved(context: Context, fields: Set<DebugSettingsField> = DebugSettingsField.all): Boolean =
        fields.any { saved(context, it.key) != null }

    /** Whether [intent] passes any of the three extras, so saved values sit this launch out. */
    fun launchCarriesSettings(intent: Intent?): Boolean =
        BuildConfig.DEBUG && carries { intent?.getStringExtra(it) }

    /** Whether a launch whose extras [extra] reads passes any of the three. */
    internal fun carries(extra: (String) -> String?): Boolean = extras.values.any { !extra(it).isNullOrBlank() }

    /**
     * The launch rule, over plain values so it can be tested: when the launch
     * passes any of the three extras, exactly [extra]'s value (`none` or
     * absent is no value); otherwise [saved].
     */
    internal fun pick(extra: String, launchExtra: (String) -> String?, saved: () -> String?): String? {
        if (carries(launchExtra)) return launchExtra(extra)?.trim()?.takeIf { it.isNotEmpty() && it != "none" }
        return saved()
    }

    /** Whether [key]'s value this launch came from a launch extra rather than Settings. */
    fun isFromLaunch(context: Context, intent: Intent?, key: String): Boolean =
        launchCarriesSettings(intent) && launchValue(context, intent, extras.getValue(key), key) != null

    private fun applyKept(context: Context, setup: DebugSetup) {
        setup.preview?.let { save(context, PREVIEW, it.takeUnless { token -> token == "none" }) }
        setup.business?.let { save(context, BUSINESS, it.lowercase()) }
        setup.signIn?.let { save(context, SIGN_IN, it) }
    }

    /**
     * The value for this launch: when [intent] passes any of the three extras,
     * exactly the extra [extra] (so `none`, or leaving it out, is no value);
     * otherwise the saved [key]. See the class comment.
     */
    fun launchValue(context: Context, intent: Intent?, extra: String, key: String): String? {
        if (!BuildConfig.DEBUG) return null
        return pick(extra, { intent?.getStringExtra(it) }) { saved(context, key) }
    }

    /**
     * Polls and Cue keep the preview they were launched against, so opening
     * them from the launcher stays on that PR's server. A launch's
     * `sessionsDebugPreview` saves the token, or with `none` forgets it; a
     * launch with none of the three extras uses the saved one, and one that
     * passes only the others gets production (the rule [launchValue] keeps,
     * so the Developer section's Server row agrees). Reads an older pin
     * ([legacyPrefs]) once, so a build from before this store keeps its
     * preview. Pass a null [intent] for a recreated activity: it keeps the pin.
     */
    fun pinLaunchedPreview(context: Context, intent: Intent?, legacyPrefs: String): String? {
        if (!BuildConfig.DEBUG) return null
        val legacy = context.applicationContext.getSharedPreferences(legacyPrefs, Context.MODE_PRIVATE)
        legacy.getString(LEGACY_PREVIEW, null)?.let { old ->
            if (saved(context, PREVIEW) == null) save(context, PREVIEW, old)
            legacy.edit().remove(LEGACY_PREVIEW).apply()
        }
        val passed = intent?.getStringExtra(extras.getValue(PREVIEW))?.trim()?.takeIf { it.isNotEmpty() }
        return when (passed) {
            null -> if (launchCarriesSettings(intent)) null else saved(context, PREVIEW)
            "none" -> null.also { save(context, PREVIEW, null) }
            else -> passed.also { save(context, PREVIEW, it) }
        }
    }
}

/**
 * Which launch values an app reads, so its Developer section shows and saves
 * only those: Go, Blueprint and Business read all three; Polls, Cue and
 * ScoreKeep the preview and sign-in; Kiosk the preview alone.
 */
enum class DebugSettingsField(internal val key: String) {
    Preview(DebugSettings.PREVIEW), Business(DebugSettings.BUSINESS), SignIn(DebugSettings.SIGN_IN);

    companion object {
        val all: Set<DebugSettingsField> = entries.toSet()
    }
}

/**
 * What a pasted setup carries. The install page's Copy button gives
 * `sessions-debug:?preview=<token>&business=<handle>&signIn=<token>`; a PR
 * preview link (`…?debug=<token>`), a bare preview token (`eyJ…`) or a
 * sign-in link (`…/auth/sign-in/redeem/<token>`) works too. Anything else is
 * [isEmpty].
 */
data class DebugSetup(
    val preview: String? = null,
    val business: String? = null,
    val signIn: String? = null,
) {
    val isEmpty: Boolean get() = preview == null && business == null && signIn == null

    /** Only the values an app reads ([fields]): a kiosk never keeps a sign-in it won't redeem. */
    fun kept(fields: Set<DebugSettingsField>): DebugSetup = DebugSetup(
        preview = preview.takeIf { DebugSettingsField.Preview in fields },
        business = business.takeIf { DebugSettingsField.Business in fields },
        signIn = signIn.takeIf { DebugSettingsField.SignIn in fields },
    )

    companion object {
        private const val SIGN_IN_MARKER = "/auth/sign-in/redeem/"

        fun parse(raw: String): DebugSetup {
            val text = raw.trim()
            if (text.isEmpty()) return DebugSetup()
            if (text.startsWith("eyJ") && '/' !in text && '?' !in text) return DebugSetup(preview = text)

            val query = text.substringAfter('?', missingDelimiterValue = "").substringBefore('#')
            val params = query.split('&').mapNotNull { pair ->
                if (pair.isEmpty()) return@mapNotNull null
                val name = decode(pair.substringBefore('='))
                val value = decode(pair.substringAfter('=', missingDelimiterValue = "")).trim()
                name to value
            }
            fun param(name: String) = params.firstOrNull { it.first == name }?.second?.takeIf { it.isNotEmpty() }

            val path = runCatching { URI(text).rawPath }.getOrNull()
                ?: text.substringBefore('?').substringBefore('#')
            val signInFromPath = path.substringAfter(SIGN_IN_MARKER, missingDelimiterValue = "")
                .trim('/')
                .takeIf { path.contains(SIGN_IN_MARKER) && it.isNotEmpty() }
                ?.let(::decode)

            return DebugSetup(
                preview = param("preview") ?: param("debug"),
                business = param("business"),
                signIn = param("signIn") ?: signInFromPath,
            )
        }

        private fun decode(value: String): String =
            runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
    }
}

/**
 * What the Developer section shows about a preview token: the branch its
 * worker serves and when the token stops working ([expiresAt], epoch
 * seconds). Read without checking the signature — the server does that;
 * this is only a label.
 */
data class DebugPreviewLabel(val branch: String, val expiresAt: Long?) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Null when [token] isn't a JWT with a `preview` claim. */
        fun of(token: String): DebugPreviewLabel? {
            val parts = token.split('.')
            if (parts.size != 3) return null
            return runCatching {
                val body = String(Base64.getUrlDecoder().decode(parts[1].trimEnd('=')), Charsets.UTF_8)
                val claims = json.parseToJsonElement(body) as? JsonObject ?: return null
                val branch = (claims["preview"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
                DebugPreviewLabel(branch, (claims["exp"] as? JsonPrimitive)?.longOrNull)
            }.getOrNull()
        }
    }
}
