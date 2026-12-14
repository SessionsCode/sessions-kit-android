package website.sessions.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.data.Product
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.account.AccountPart
import website.sessions.buyer.ui.account.AccountPartKind
import website.sessions.buyer.ui.account.AccountScreen
import website.sessions.buyer.ui.account.PurchasesRoutes
import website.sessions.buyer.ui.appointments.BookingSection
import website.sessions.buyer.ui.home.BusinessHomeAccountCard
import website.sessions.buyer.ui.home.HomeAccountCardActions
import website.sessions.buyer.ui.home.HomeViewModel
import website.sessions.buyer.ui.products.ProductDetailSheet
import website.sessions.buyer.ui.products.ProductsScreen
import website.sessions.buyer.ui.products.guestCheckoutFor
import website.sessions.buyer.ui.rememberViewModel
import website.sessions.buyer.ui.schedule.ScheduleScreen
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.ScheduleViewMode
import website.sessions.core.design.Spacing
import website.sessions.core.design.initials
import website.sessions.core.util.rethrowIfCancellation
import java.time.Instant

/** The view [SessionsSchedule] opens on; a view the viewer picks after that is kept on the device. */
public enum class SessionsScheduleView {
    /** The viewer's last pick, else the list. */
    Auto,

    /** Upcoming sessions under day headings. */
    List,

    /** A week at a time. */
    Week,

    /** A month at a time. */
    Month,
}

/**
 * An element: the provider around it (or one from the manifest), its theme,
 * and its screen on a nav host of its own.
 */
@Composable
private fun KitElement(
    modifier: Modifier,
    theme: SessionsTheme?,
    content: @Composable (KitScope, androidx.navigation.NavController) -> Unit,
) {
    WithKitScope { scope ->
        val look = theme ?: scope.settings.theme
        KitThemed(scope, look) {
            KitElementHost(scope, look, modifier) { nav -> content(scope, nav) }
        }
    }
}

/**
 * The business's schedule — the twin of `<sessions-schedule>`: its upcoming
 * sessions as a list, a week or a month, with My bookings and Filters, and its
 * leagues and bookable services where it has them. Tapping a session opens
 * its sheet (booking, spot picker, forms, checkout) over your screen; your
 * navigation never moves. It scrolls by itself: give it the height to fill.
 *
 * [view] is the view to open on until the viewer picks another. [location]
 * opens it on one of the business's locations, by its page slug (the
 * `<slug>` of `go.sessions.website/@business/locations/<slug>`, as the web
 * embed's `location`).
 */
@Composable
public fun SessionsSchedule(
    view: SessionsScheduleView = SessionsScheduleView.Auto,
    location: String? = null,
    modifier: Modifier = Modifier,
    theme: SessionsTheme? = null,
) {
    KitElement(modifier, theme) { _, nav ->
        ScheduleScreen(
            nav,
            defaultMode = when (view) {
                SessionsScheduleView.Auto -> null
                SessionsScheduleView.List -> ScheduleViewMode.List
                SessionsScheduleView.Week -> ScheduleViewMode.Week
                SessionsScheduleView.Month -> ScheduleViewMode.Month
            },
            modeKey = KitRoutes.scheduleModeKey(),
            initialLocation = location,
            // Inside the host's own screen: the search field and filter sheet, no floating
            // button or full-screen search (as the iOS element keeps its bar search).
            searchButton = false,
        )
    }
}

/**
 * The services the business takes appointments for — the twin of
 * `<sessions-appointments>`. Picking one opens its booking (times, add-ons,
 * checkout) in a sheet over your screen.
 */
@Composable
public fun SessionsAppointments(modifier: Modifier = Modifier, theme: SessionsTheme? = null) {
    KitElement(modifier, theme) { scope, nav ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg)) {
            BookingSection(scope.settings.handle, nav)
        }
    }
}

/**
 * What the business sells — the twin of `<sessions-products>`: its passes,
 * memberships, gift cards and goods on its price board. A product opens in a
 * sheet with its terms and checkout. It scrolls by itself.
 */
@Composable
public fun SessionsProducts(modifier: Modifier = Modifier, theme: SessionsTheme? = null) {
    KitElement(modifier, theme) { _, nav -> ProductsScreen(nav) }
}

/**
 * One product's sheet — the twin of `<sessions-product-sheet>`: its price,
 * terms and checkout, over your screen, for [product] (its id). [onDismiss]
 * runs when it closes; drop it from composition then.
 */
@Composable
public fun SessionsProductSheet(product: String, onDismiss: () -> Unit, theme: SessionsTheme? = null) {
    WithKitScope { scope ->
        val loaded by produceState<Product?>(null, scope, product) {
            value = try {
                scope.container.repository.businessData(scope.settings.handle).products.firstOrNull { it.id.raw == product }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                null
            }
            if (value == null) {
                android.util.Log.w("SessionsKit", "No product \"$product\" at ${scope.settings.handle}")
                onDismiss()
            }
        }
        val chrome by scope.container.session.chrome.collectAsState()
        loaded?.let { item ->
            val look = theme ?: scope.settings.theme
            // A sign-in raised in it wears its theme.
            LaunchedEffect(look) { scope.presenter.focusTheme = look }
            KitThemed(scope, look) {
                ProductDetailSheet(
                    product = item,
                    onDismiss = onDismiss,
                    guestCheckout = guestCheckoutFor(item, chrome),
                    onBook = { scope.presenter.present(Routes.SCHEDULE, null, look) },
                )
            }
        }
    }
}

/**
 * A session's sheet — the twin of `<sessions-sheet session>`: the session,
 * then booking, spot picker, forms and checkout, over your screen, for
 * [session] (its id). [onDismiss] runs when it closes.
 */
@Composable
public fun SessionsSheet(session: String, onDismiss: () -> Unit, theme: SessionsTheme? = null) {
    WithKitScope { scope ->
        val look = theme ?: scope.settings.theme
        KitThemed(scope, look) {
            KitRouteSheet(scope, look, Routes.SESSION, KitRoutes.session(session), onDismissed = onDismiss)
        }
    }
}

/**
 * An appointment's booking sheet — the twin of `<sessions-sheet activity start>`:
 * the bookable [activity] (its id), opened on the time starting at [start] when
 * that time is open. Its length is the service the viewer picks, so there is
 * no `end`. [onDismiss] runs when it closes.
 */
@Composable
public fun SessionsSheet(
    activity: String,
    start: Instant? = null,
    onDismiss: () -> Unit,
    theme: SessionsTheme? = null,
) {
    WithKitScope { scope ->
        val look = theme ?: scope.settings.theme
        KitThemed(scope, look) {
            KitRouteSheet(scope, look, KitRoutes.APPOINTMENT, KitRoutes.appointment(activity, start), onDismissed = onDismiss)
        }
    }
}

/**
 * The viewer's account at the business — the twin of `<sessions-account>`:
 * "You at <business>", their upcoming bookings, passes, teams and the
 * account's pages; signed out, a sign-in prompt. It scrolls by itself.
 */
@Composable
public fun SessionsAccount(modifier: Modifier = Modifier, theme: SessionsTheme? = null) {
    KitElement(modifier, theme) { _, nav ->
        AccountScreen(
            nav,
            onShowMySchedule = { nav.navigate(Routes.MY_SCHEDULE) },
            showsDeveloperSettings = false,
            listsUpcoming = true,
        )
    }
}

/**
 * For your top bar — the twin of `<sessions-account-menu>`: the viewer's
 * photo (or initials), opening their account in a sheet; signed out, a
 * "Sign in" button raising Sessions' sign-in. Drawn in your app's own
 * Material theme, as the bar around it is.
 */
@Composable
public fun SessionsAccountButton(modifier: Modifier = Modifier) {
    WithKitScope { scope ->
        val phase by scope.container.session.phase.collectAsState()
        val user = (phase as? AppPhase.SignedIn)?.user
        when {
            user != null -> {
                val label = stringResource(R.string.sessions_kit_account)
                IconButton(
                    onClick = { scope.presenter.present(Routes.ACCOUNT, null, scope.settings.theme) },
                    modifier = modifier.semantics { contentDescription = label },
                ) {
                    KitThemed(scope, theme = null) {
                        Avatar(imageUrl = user.avatarUrl, initials = initials(user.name ?: user.email.orEmpty()), diameter = AVATAR)
                    }
                }
            }
            phase is AppPhase.Anonymous -> TextButton(onClick = { scope.kit.signIn() }, modifier = modifier) {
                Text(stringResource(R.string.sessions_kit_sign_in))
            }
            else -> {
                // Still finding out who's signed in: the avatar's place, shimmering, in the button's room.
                val label = stringResource(R.string.sessions_kit_account_loading)
                Box(
                    modifier.size(48.dp).semantics { contentDescription = label },
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    KitThemed(scope, theme = null) {
                        SkeletonView(Modifier.size(AVATAR), LocalBrandTheme.current.radii.roundShape)
                    }
                }
            }
        }
    }
}

/** The account button's photo, as Material's top-bar avatar. */
private val AVATAR = 32.dp

/**
 * "You at <business>" — the twin of `<sessions-account-card>`: the signed-in
 * viewer's card from the business's home page, with their next place, the
 * pass they'd use next and their challenge or milestone. Draws nothing signed
 * out. Its links open in a sheet.
 */
@Composable
public fun SessionsMemberCard(modifier: Modifier = Modifier, theme: SessionsTheme? = null) {
    WithKitScope { scope ->
        val phase by scope.container.session.phase.collectAsState()
        val user = (phase as? AppPhase.SignedIn)?.user ?: return@WithKitScope
        val look = theme ?: scope.settings.theme
        KitThemed(scope, look) {
            KitElementHost(scope, look, modifier) { nav ->
                val chrome by scope.container.session.chrome.collectAsState()
                val home = rememberViewModel { HomeViewModel(scope.container.repository, scope.container.homeBlocks, scope.container.locationSelections) }
                val account by home.homeAccount.collectAsState()
                val businessId = chrome?.id
                LaunchedEffect(businessId, user.id) { if (businessId != null) home.loadHomeAccount(businessId) }
                BusinessHomeAccountCard(
                    status = account,
                    businessName = chrome?.name.orEmpty(),
                    iconUrl = chrome?.iconUrl,
                    timezone = chrome?.timezone,
                    currency = chrome?.currency ?: "USD",
                    actions = HomeAccountCardActions(
                        onOpenAccount = { nav.navigate(Routes.ACCOUNT) },
                        onOpenSchedule = { nav.navigate(Routes.SCHEDULE) },
                        onOpenSession = { booking -> nav.navigate(Routes.session(booking.sessionId.raw, title = booking.title)) },
                        onOpenPurchases = { nav.navigate(PurchasesRoutes.PURCHASES) },
                        onOpenProducts = { nav.navigate(Routes.PRODUCTS) },
                        onOpenChallenge = { id -> nav.navigate(Routes.challenge(id.raw)) },
                        onOpenBookings = { nav.navigate(Routes.MY_SCHEDULE) },
                        onOpenSettings = { nav.navigate(Routes.ACCOUNT_SETTINGS) },
                        onSignOut = { scope.kit.signOut() },
                    ),
                )
            }
        }
    }
}

/**
 * The viewer's upcoming bookings at the business — the twin of
 * `<sessions-reservations>`; signed out, a sign-in prompt. Sized to its
 * content: put it in your own scrolling column.
 */
@Composable
public fun SessionsReservations(modifier: Modifier = Modifier, theme: SessionsTheme? = null) {
    KitElement(modifier, theme) { _, nav -> AccountPart(AccountPartKind.Upcoming, nav) }
}

/**
 * The passes, memberships and gift cards the viewer holds at the business —
 * the twin of `<sessions-active-products>`; each opens its details in a sheet.
 * Signed out, a sign-in prompt. Sized to its content.
 */
@Composable
public fun SessionsPasses(modifier: Modifier = Modifier, theme: SessionsTheme? = null) {
    KitElement(modifier, theme) { _, nav -> AccountPart(AccountPartKind.Passes, nav) }
}
