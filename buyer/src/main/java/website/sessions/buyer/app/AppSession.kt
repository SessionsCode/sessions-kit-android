package website.sessions.buyer.app

import androidx.compose.ui.graphics.toArgb
import website.sessions.core.push.PushAudience
import website.sessions.core.util.UiText
import website.sessions.core.util.rethrowIfCancellation
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import website.sessions.core.graphql.GraphQlException
import website.sessions.buyer.data.BusinessChrome
import website.sessions.buyer.data.CurrentUser

/** Top-level lifecycle phase, mirroring the iOS `AppSession.Phase`. */
sealed interface AppPhase {
    data object Launching : AppPhase
    data object Anonymous : AppPhase
    data class SignedIn(val user: CurrentUser) : AppPhase
}

/** Why a sign-in sheet was raised, so we can resume the gated action after. */
sealed interface SignInIntent {
    data object Browse : SignInIntent
    data object Account : SignInIntent
    data class Register(val sessionId: String, val handle: String, val title: String) : SignInIntent
    /** A purchase flow's own reason, which the sheet shows. */
    data class Purpose(val purpose: SignInPurpose) : SignInIntent

    /**
     * A guest's account, from the offer on their confirmation
     * ([GuestAccountOffer]): a create-account code has already gone to
     * [email], so the sheet opens on its code step in create-account mode
     * for that address, never on a form asking again for what the guest
     * typed a minute ago. [sendError] is why the code didn't go: the sheet
     * then opens on the create-account form with the reason. An address that
     * already has an account got a sign-in code instead; the sheet is the
     * same either way. [businessName] is who they paid, for the sheet's
     * "…to continue with" line and its mark.
     */
    data class CreateAccount(
        val email: String,
        val name: String?,
        val businessName: String?,
        val businessIconUrl: String?,
        val sendError: UiText? = null,
    ) : SignInIntent
}

/**
 * Process-wide auth + selected-business state, the Kotlin counterpart to the
 * iOS `AppSession`. Exposes immutable [StateFlow]s the Compose tree observes,
 * and owns the side effects (restore, sign-in, business switch, sign-out).
 *
 * The selected business ([handle], [chrome]) is the white label's pinned one.
 * Sessions Go ([AppContainer.pinsBusiness] off) has none: [chrome] stays null,
 * push registers for every business, and each business page provides its own
 * [website.sessions.buyer.ui.LocalBusiness].
 */
class AppSession(
    private val container: AppContainer,
    context: Context,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = appContext.getSharedPreferences(container.build.storageName("sessions_app"), Context.MODE_PRIVATE)

    private val _phase = MutableStateFlow<AppPhase>(AppPhase.Launching)
    val phase: StateFlow<AppPhase> = _phase.asStateFlow()

    private val _handle = MutableStateFlow(
        container.build.pinnedBusinessHandle
            ?: prefs.getString(KEY_HANDLE, DEFAULT_HANDLE)
            ?: DEFAULT_HANDLE,
    )
    val handle: StateFlow<String> = _handle.asStateFlow()

    /**
     * Seeded from the last chrome kept for the pinned business, so its brand
     * draws from the first frame instead of flashing in once it loads.
     */
    private val _chrome = MutableStateFlow(
        if (container.pinsBusiness) container.repository.cachedBusinessChrome(_handle.value) else null,
    )
    val chrome: StateFlow<BusinessChrome?> = _chrome.asStateFlow()

    private val _pendingSignIn = MutableStateFlow<SignInIntent?>(null)
    val pendingSignIn: StateFlow<SignInIntent?> = _pendingSignIn.asStateFlow()

    val currentUser: CurrentUser? get() = (_phase.value as? AppPhase.SignedIn)?.user

    /**
     * The platform's own Stripe key (root `services.stripe`), for the account's
     * add-card wallet in Sessions Go, which has no business chrome to carry
     * it. Never for a purchase: a business's charges use its own key.
     */
    private val _platformStripeKey = MutableStateFlow<String?>(null)
    val platformStripeKey: StateFlow<String?> = _platformStripeKey.asStateFlow()

    private val pinsBusiness get() = container.pinsBusiness

    /**
     * Cold-start: restore the token (if any) and load the business chrome.
     * [debugSignInLink] is a debug launch's sign-in link token
     * ([website.sessions.core.env.DebugLaunch]), redeemed first.
     */
    fun bootstrap(debugSignInLink: String? = null) {
        // A sign-out made offline last time still needs the server to end it.
        scope.launch { container.authClient.settleOwedSignOuts() }
        scope.launch {
            if (debugSignInLink != null) {
                // Single use: a saved one (Settings → Developer) is forgotten once tried.
                website.sessions.core.env.DebugSettings.forgetSignIn(appContext)
                runCatching { container.authClient.redeemAgentSandboxSignInLink(debugSignInLink) }
                    .onFailure { android.util.Log.w("DebugLaunch", "Sign-in link refused", it) }
            }
            // The brand loads beside `me`, not ahead of it.
            launch { if (pinsBusiness) loadChrome(_handle.value) else loadPlatformKey() }
            val stored = container.authClient.current()
            if (stored == null) {
                // No session kept: signed out, with nothing to ask the server.
                _phase.value = AppPhase.Anonymous
                return@launch
            }
            // The viewer last seen with this session draws at once — no
            // launch spinner — while `me` confirms (or corrects) it.
            container.repository.cachedMeSummary(container.origin)
                ?.takeIf { it.id == stored.userId }
                ?.let { _phase.value = AppPhase.SignedIn(it) }
            _phase.value = try {
                container.repository.meSummary(container.origin)?.let { AppPhase.SignedIn(it) } ?: AppPhase.Anonymous
            } catch (e: GraphQlException.Unauthorized) {
                container.authClient.signOut()
                // The session ended elsewhere: signed out, so the widget empties too.
                runCatching { website.sessions.buyer.ui.widget.BookingSurfaces.signedOut(appContext) }.onFailure { it.rethrowIfCancellation() }
                AppPhase.Anonymous
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                // Offline: keep the cached viewer rather than signing them out on screen.
                _phase.value.takeIf { it is AppPhase.SignedIn } ?: AppPhase.Anonymous
            }
            registerPushIfAllowed()
        }
    }

    /**
     * Re-registers this install's push token for the pinned business — or,
     * in Sessions Go, for every business the viewer books with — once the
     * viewer has allowed notifications (the account settings ask). A no-op on
     * a build with no Firebase project.
     */
    fun registerPushIfAllowed() {
        if (currentUser == null || !container.push.notificationsAllowed()) return
        scope.launch { container.push.register(pushBusinessHandle, PushAudience.BUYER, mutedCategories = null) }
    }

    /** The business push registers for: the pinned one, or none in Go. */
    val pushBusinessHandle: String? get() = if (pinsBusiness) _handle.value else null

    fun selectBusiness(handle: String) {
        val cleaned = handle.trim().trim('/').lowercase()
        if (cleaned.isEmpty() || cleaned == _handle.value) return
        prefs.edit().putString(KEY_HANDLE, cleaned).apply()
        _handle.value = cleaned
        _chrome.value = container.repository.cachedBusinessChrome(cleaned)
        scope.launch { loadChrome(cleaned) }
        registerPushIfAllowed()
    }

    /** What the viewer pressed before signing in; see [SignInResumption]. */
    private val resumption = SignInResumption()

    /** Raises the sign-in sheet, then runs [then] once the viewer is signed in. */
    fun requestSignIn(intent: SignInIntent, then: (() -> Unit)? = null) {
        resumption.begin(then)
        _pendingSignIn.value = intent
    }

    /**
     * Runs [action] for a signed-in viewer — straight away, or after the
     * sign-in sheet for one who isn't. The gate every purchase flow puts in
     * front of its checkout: sign in *before* the price and payment form, and
     * land in it afterwards with the selection intact.
     */
    fun whenSignedIn(intent: SignInIntent = SignInIntent.Browse, action: () -> Unit) {
        if (currentUser != null) action() else requestSignIn(intent, action)
    }

    fun dismissSignIn() {
        resumption.sheetDismissed()
        _pendingSignIn.value = null
    }

    /** Called after a successful sign-in to refresh the user + clear the sheet. */
    fun handleSignIn() {
        resumption.signInStarted()
        scope.launch {
            runCatching { container.repository.meSummary(container.origin) }.getOrNull()?.let {
                _phase.value = AppPhase.SignedIn(it)
            }
            _pendingSignIn.value = null
            resumption.signInResolved(signedIn = currentUser != null)
            registerPushIfAllowed()
        }
    }

    init {
        // A host-owned token (Sessions Kit's `setAuthToken`) that lapsed or was refused is
        // forgotten by the auth client: signed out on screen too.
        container.authClient.onHostSessionForgotten = { _phase.value = AppPhase.Anonymous }
    }

    /**
     * Signs in with a Sessions token the host already holds — Sessions Kit's
     * `setAuthToken`, the embeds' `auth` attribute — as a host-owned session
     * (see [website.sessions.core.auth.AuthClient.adoptToken]), and loads who
     * it is. The token already held changes nothing; one the server refuses
     * leaves the viewer signed out.
     */
    fun adoptToken(token: String) {
        scope.launch {
            val adopted = try {
                container.authClient.adoptToken(token)
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                null
            } ?: return@launch
            _phase.value = try {
                container.repository.meSummary(container.origin)?.let { AppPhase.SignedIn(it) } ?: AppPhase.Anonymous
            } catch (e: GraphQlException.Unauthorized) {
                AppPhase.Anonymous
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                _phase.value
            }
            registerPushIfAllowed()
        }
    }

    /**
     * Forgets the session on this device only — the token and every kept
     * answer, no server call: Sessions Kit's `setAuthToken(null)`.
     */
    fun forgetSession() {
        _phase.value = AppPhase.Anonymous
        scope.launch { container.authClient.forgetLocally() }
    }

    /** Re-reads the viewer after their name or email changed in settings. */
    fun refreshUser() {
        scope.launch {
            runCatching { container.repository.meSummary(container.origin) }.getOrNull()?.let {
                _phase.value = AppPhase.SignedIn(it)
            }
        }
    }

    fun signOut() {
        // Signed out on screen straight away; ending the session on the
        // server is a network round-trip that mustn't hold up the UI.
        _phase.value = AppPhase.Anonymous
        scope.launch {
            // Nothing of the account stays on the Home Screen: the next-booking widget empties.
            // Every buyer app (Go, Blueprint) signs out through here.
            runCatching { website.sessions.buyer.ui.widget.BookingSurfaces.signedOut(appContext) }.onFailure { it.rethrowIfCancellation() }
            container.push.unregister()
            container.authClient.signOut()
        }
    }

    private suspend fun loadPlatformKey() {
        runCatching { container.repository.platformStripeKey() }.getOrNull()?.let {
            _platformStripeKey.value = it
        }
    }

    private suspend fun loadChrome(handle: String) {
        runCatching { container.repository.businessChrome(handle) }.getOrNull()?.let {
            _chrome.value = it
            // The widget wears the business with nothing booked too.
            runCatching {
                website.sessions.buyer.ui.widget.BookingSurfaces.appBrand(
                    appContext,
                    name = it.name,
                    handle = it.handle,
                    accent = it.brand.accent.toArgb(),
                    onAccent = it.brand.accentOn.toArgb(),
                    iconUrl = it.iconUrl?.let { url -> if (url.startsWith("/")) container.origin + url else url },
                )
            }.onFailure { e -> e.rethrowIfCancellation() }
        }
    }

    private companion object {
        const val KEY_HANDLE = "business_handle"
        // A per-vertical demo business: public on production and in every
        // local seed, so a signed-out first launch has a schedule to show.
        const val DEFAULT_HANDLE = "pulse-strength-demo"
    }
}
