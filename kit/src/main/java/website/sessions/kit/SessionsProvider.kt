package website.sessions.kit

import android.net.Uri
import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import website.sessions.buyer.app.AppContainer
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.app.BuyerEvents
import website.sessions.buyer.app.SignInIntent
import website.sessions.buyer.data.AccountLink
import website.sessions.buyer.ui.account.PendingGiftCardRedeem
import website.sessions.buyer.data.BuyerAppLink
import website.sessions.buyer.data.GiftCardScan
import website.sessions.buyer.data.TicketHandOff
import website.sessions.buyer.data.CurrentUser
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.account.AccountRoutes
import website.sessions.buyer.ui.account.FamilyInviteRoutes
import website.sessions.buyer.ui.account.PurchasesRoutes
import website.sessions.buyer.ui.alerts.AlertRoutes
import website.sessions.buyer.ui.leagues.TeamInviteRoutes
import website.sessions.buyer.ui.reviews.ReviewRoutes
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.ToastCenter
import website.sessions.core.design.ToastLayer

/** Who is signed in to the business through Sessions Kit. */
@Immutable
public data class SessionsUser(
    /** Their Sessions user id. */
    public val id: String,
    /** Their email; null for an account without one (a child on a family account). */
    public val email: String?,
    /** Their name, when they gave one. */
    public val name: String?,
)

/** A place the viewer just took at the business: booked, or on the waitlist. */
@Immutable
public data class SessionsBooking(
    /** The session. */
    public val sessionId: String,
    /** The booking, when the screen that made it knows its id. */
    public val bookingId: String?,
    /** The session's name. */
    public val title: String,
    /** When the session starts. */
    public val startsAt: java.time.Instant?,
    /** True when the place is on the waitlist rather than booked. */
    public val isWaitlisted: Boolean,
)

/** A product the viewer just bought at the business. */
@Immutable
public data class SessionsPurchase(
    /** The product bought. */
    public val productId: String,
    /** Its name. */
    public val productName: String,
)

/**
 * Sessions Kit for the business below a [SessionsProvider], from
 * [LocalSessionsKit]: who's signed in, and the few things a host app does by
 * hand — raise sign-in, sign out, hand in a token of its own, open a Sessions
 * link it was launched with.
 */
@Stable
public class SessionsKit internal constructor(
    private val scope: KitScope,
) {
    /** The business's handle. */
    public val business: String get() = scope.settings.handle

    /** Who is signed in, or null. Compose reads of it recompose when it changes. */
    public val user: SessionsUser? get() = scope.user.value

    /** Raises Sessions' sign-in sheet (an emailed code) over the app. */
    public fun signIn() {
        scope.container.session.requestSignIn(SignInIntent.Account)
    }

    /** Signs out of Sessions here; the server ends the session as soon as it can be reached. */
    public fun signOut() {
        scope.container.session.signOut()
    }

    /**
     * Signs in with a Sessions session token your app already holds (from
     * your own sign-in, as the web embeds' `auth` attribute takes one). The
     * token stays YOURS: the kit sends it as it is and never renews it (a
     * token renews only once, so renewing would burn your copy and sign the
     * person out everywhere). When it expires or the server refuses it, the
     * kit forgets it and shows them signed out — hand in a fresh one. The
     * token already held changes nothing. Null forgets it on this device only:
     * the token and everything kept for it, with no call to the server; your
     * app ends the session itself. A token the kit got from its own sign-in
     * keeps renewing as usual.
     */
    public fun setAuthToken(token: String?) {
        if (token.isNullOrBlank()) scope.container.session.forgetSession() else scope.container.session.adoptToken(token)
    }

    /**
     * Offers Sessions a link your app was opened with. A Sessions link this
     * business's app can show — one of its sessions
     * (`https://go.sessions.website/@<business>/schedule/<id>`), a team or
     * family invite, the account and its pages — opens as a sheet over the
     * app, and true comes back; any other
     * link returns false for your app to handle. A campaign link's tracking
     * (`utm_*`, ad click ids) is kept either way, for the next checkout.
     */
    public fun handle(uri: Uri): Boolean {
        val url = uri.toString()
        val container = scope.container
        container.attribution.capture(url)
        val hosts = listOf(container.environment.host)
        KitLinks.sessionId(url, container.environment.host, scope.settings.handle)?.let { session ->
            // The bands a hand-off quoted (`?tickets=`), for the booking the session opens, as the
            // web's sheet reads them.
            TicketHandOff.offer(url, session)
            scope.presenter.present(Routes.SESSION, KitRoutes.session(session), scope.settings.theme)
            return true
        }
        when (val link = BuyerAppLink.parse(url, hosts)) {
            is BuyerAppLink.TeamInvite -> {
                scope.presenter.present(TeamInviteRoutes.INVITE, Bundle().apply { putString("token", link.token) }, scope.settings.theme)
                return true
            }
            is BuyerAppLink.FamilyInvite -> {
                scope.presenter.present(FamilyInviteRoutes.ACCEPT, Bundle().apply { putString("token", link.token) }, scope.settings.theme)
                return true
            }
            null -> Unit
        }
        // A gift card's QR code (`/@handle/redeem/gift-card/<code>`), this business's only: the
        // account, its Redeem sheet up with the code filled in for the person to confirm.
        GiftCardScan.link(url, hosts)?.let { giftCard ->
            if (!giftCard.business.equals(scope.settings.handle, ignoreCase = true)) return false
            PendingGiftCardRedeem.target.value = PendingGiftCardRedeem.Target(giftCard.business, giftCard.code.orEmpty())
            scope.presenter.present(Routes.ACCOUNT, null, scope.settings.theme)
            return true
        }
        val account = AccountLink.parse(url, hosts) ?: return false
        val business = AccountLink.businessHandle(url, hosts)
        if (business != null && !business.equals(scope.settings.handle, ignoreCase = true)) return false
        val route = when (account) {
            AccountLink.Home -> Routes.ACCOUNT
            AccountLink.Schedule -> Routes.MY_SCHEDULE
            AccountLink.Purchases -> PurchasesRoutes.PURCHASES
            AccountLink.Settings -> Routes.ACCOUNT_SETTINGS
            AccountLink.Reviews -> ReviewRoutes.MY_REVIEWS
            AccountLink.Alerts -> AlertRoutes.MY_ALERTS
        }
        // Everything past the account home is the viewer's own: signed out, the account asks first.
        scope.presenter.present(if (user == null) Routes.ACCOUNT else route, null, scope.settings.theme)
        return true
    }
}

/**
 * The [SessionsKit] for the nearest [SessionsProvider]; null outside one, or
 * when its business isn't a handle (the kit then draws nothing and logs why).
 */
public val LocalSessionsKit: androidx.compose.runtime.ProvidableCompositionLocal<SessionsKit?> =
    staticCompositionLocalOf { null }

/** The kit's state below one provider; null above any. */
internal val LocalKitScope = compositionLocalOf<KitScope?> { null }

/** One provider's business, graph, sheets and listeners. */
internal class KitScope(
    val settings: KitSettings,
    val graph: KitGraph,
    val user: State<SessionsUser?>,
    val events: HostEvents,
) {
    val container: AppContainer get() = graph.container
    val presenter: KitPresenter get() = graph.presenter
    val kit = SessionsKit(this)
}

/**
 * The one sheet a business's elements show over the app — a screen one of
 * them opened, by route, in that element's theme — and the theme the viewer
 * last touched, which the sign-in sheet wears.
 */
@Stable
internal class KitPresenter {
    class Presented(val route: String, val arguments: Bundle?, val theme: SessionsTheme, val key: Long)

    var presented by mutableStateOf<Presented?>(null)
        private set

    /** The theme of the element or sheet last touched; null until one is. */
    var focusTheme by mutableStateOf<SessionsTheme?>(null)
    private var next = 0L

    fun present(route: String, arguments: Bundle?, theme: SessionsTheme) {
        focusTheme = theme
        presented = Presented(route, arguments, theme, next++)
    }

    fun dismiss(key: Long) {
        if (presented?.key == key) presented = null
    }
}

/**
 * Sessions Kit for [business] around [content], the twin of the web's
 * `<sessions-context>`. Put it at your app's root — inside your
 * `MaterialTheme`, which [SessionsTheme.App] reads — and use the Sessions
 * elements anywhere below it.
 *
 * Every argument is optional. [business] (a handle, `@` or not) falls back to
 * an enclosing provider's and then to the manifest's
 * `<meta-data android:name="website.sessions.BUSINESS" android:value="…" />`;
 * a nested provider overrides an outer one for its own content, as nested
 * `<sessions-context>` do. [theme] (default [SessionsTheme.Business]) and
 * [googlePayMerchant] inherit the same way; the latter, also read from
 * `website.sessions.GOOGLE_PAY_MERCHANT`, is the merchant name Google Pay's
 * sheet shows, and turns Google Pay on at checkout (your app must be set up
 * for Google Pay in the Play Console).
 *
 * [onSignIn] runs when someone signs in (not when a kept session resumes),
 * [onBooked] when a booking lands, [onPurchased] when a product checkout
 * completes. Requests go to Sessions' production servers.
 */
@Composable
public fun SessionsProvider(
    business: String? = null,
    theme: SessionsTheme? = null,
    googlePayMerchant: String? = null,
    onSignIn: ((SessionsUser) -> Unit)? = null,
    onBooked: ((SessionsBooking) -> Unit)? = null,
    onPurchased: ((SessionsPurchase) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val outer = LocalKitScope.current
    val manifest = remember(context) { KitManifest.read(context) }
    val settings = KitConfig.resolve(business, theme, googlePayMerchant, outer?.settings, manifest)
    if (settings == null) {
        // No business, or not a handle: logged once; the host's own content still draws.
        content()
        return
    }
    val graph = remember(settings.handle, settings.previewToken) {
        KitRuntime.graph(context, settings.handle, settings.previewToken)
    }
    val container = graph.container
    val phase by container.session.phase.collectAsState()
    val user = rememberUpdatedState((phase as? AppPhase.SignedIn)?.user?.toSessionsUser())

    // Each listener: this provider's, else the enclosing one's.
    val signedIn by rememberUpdatedState(onSignIn ?: outer?.events?.onSignIn)
    val booked by rememberUpdatedState(onBooked ?: outer?.events?.onBooked)
    val purchased by rememberUpdatedState(onPurchased ?: outer?.events?.onPurchased)
    val events = remember {
        HostEvents(
            onSignIn = { signedIn?.invoke(it) },
            onBooked = { booked?.invoke(it) },
            onPurchased = { purchased?.invoke(it) },
        )
    }
    // A sign-in, not a resumed session; heard once per business's graph, by the provider that
    // holds it (not again by one nested inside for the same business).
    if (outer?.graph !== graph) {
        LaunchedEffect(graph) { signInsOf(container.session.phase).collect { events.onSignIn(it) } }
    }

    val scope = remember(settings, graph, events) { KitScope(settings, graph, user, events) }
    // One provider per business draws the sheets: the first one showing it.
    val token = remember { Any() }
    DisposableEffect(graph) {
        graph.sheetHosts.add(token)
        onDispose { graph.sheetHosts.remove(token) }
    }
    val toasts = if (outer == null) remember { ToastCenter() } else LocalToastCenter.current
    CompositionLocalProvider(
        LocalKitScope provides scope,
        LocalSessionsKit provides scope.kit,
        LocalToastCenter provides toasts,
    ) {
        if (outer == null) {
            // Toasts the Sessions screens raise, over the app's content and in the kit's theme.
            Box {
                content()
                KitThemed(scope, theme = null) { ToastLayer(toasts, Modifier.align(Alignment.TopCenter)) }
            }
        } else {
            content()
        }
        if (graph.sheetHosts.firstOrNull() === token) KitSheets(scope)
    }
}

/**
 * Each sign-in in [phases]: signed out, then signed in — not a kept session
 * resuming at launch (launching, then signed in).
 */
internal fun signInsOf(phases: kotlinx.coroutines.flow.Flow<AppPhase>): kotlinx.coroutines.flow.Flow<SessionsUser> =
    kotlinx.coroutines.flow.flow {
        var last: AppPhase? = null
        phases.collect { now ->
            if (now is AppPhase.SignedIn && last is AppPhase.Anonymous) emit(now.user.toSessionsUser())
            last = now
        }
    }

/** The host's listeners, as the buyer screens report to them. */
internal class HostEvents(
    val onSignIn: (SessionsUser) -> Unit,
    val onBooked: (SessionsBooking) -> Unit,
    val onPurchased: (SessionsPurchase) -> Unit,
) : BuyerEvents {
    override fun booked(sessionId: String, bookingId: String?, title: String, startsAt: java.time.Instant?, isWaitlisted: Boolean) =
        onBooked(SessionsBooking(sessionId, bookingId, title, startsAt, isWaitlisted))
    override fun purchased(productId: String, productName: String) = onPurchased(SessionsPurchase(productId, productName))
}

internal fun CurrentUser.toSessionsUser() = SessionsUser(id = id.raw, email = email, name = name)

/**
 * The provider around an element, or — for an element used with none — one
 * made from the manifest, so `SessionsSchedule()` works on its own. Draws
 * nothing when there is no valid business (logged once).
 */
@Composable
internal fun WithKitScope(content: @Composable (KitScope) -> Unit) {
    val scope = LocalKitScope.current
    if (scope != null) {
        content(scope)
    } else {
        SessionsProvider { LocalKitScope.current?.let { content(it) } }
    }
}
