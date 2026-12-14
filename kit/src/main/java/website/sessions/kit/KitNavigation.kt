package website.sessions.kit

import android.os.Bundle
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestinationBuilder
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.NavType
import androidx.navigation.Navigator
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.get
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import website.sessions.buyer.app.AppPhase
import website.sessions.buyer.ui.LocalScreenChrome
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.ScreenChrome
import website.sessions.buyer.ui.account.AccountScreen
import website.sessions.buyer.ui.account.AccountScheduleScreen
import website.sessions.buyer.ui.appointments.AppointmentBookingScreen
import website.sessions.buyer.ui.auth.SignInSheet
import website.sessions.buyer.ui.buyerDestinationList
import website.sessions.buyer.ui.products.ProductsScreen
import website.sessions.buyer.ui.schedule.ScheduleScreen
import website.sessions.core.design.LocalBackClosesSheet
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.ToastCenter
import website.sessions.core.design.ToastLayer
import website.sessions.core.design.brandSheetShape
import java.time.Instant

/**
 * How the kit keeps every Sessions screen off the host's navigation: an
 * element draws its one screen on a nav host of its own, and every screen that
 * screen would push — a session, a league, the account settings — is caught
 * by [PresentNavigator] and opens in a sheet over the app instead
 * ([KitRouteSheet]), which stacks whatever is pushed from there.
 */
internal object KitRoutes {
    /** An element's own screen. */
    const val ELEMENT = "sessions-kit/element"

    /** A sheet's empty first entry: the sheet opens its screen over it, and closes when it's back on it. */
    const val SHEET_ROOT = "sessions-kit/root"

    /** `SessionsSheet(activity, start)`: an appointment's booking, opened on a chosen slot. */
    const val APPOINTMENT = "sessions-kit/appointment/{id}?start={start}"

    /** Where the schedule's List / Week / Month pick is kept: per business and environment. */
    @Composable
    fun scheduleModeKey(): String = website.sessions.buyer.app.Deps.current.build.storageName("schedule")

    fun appointment(activity: String, start: Instant?) = Bundle().apply {
        putString("id", activity)
        putString("start", start?.toString())
    }

    fun session(id: String) = Bundle().apply {
        putString("id", id)
        putBoolean("book", false)
    }
}

/** A screen the kit's sheets push: the buyer apps' own ([buyerDestinationList]) and the kit's few. */
internal class KitDestination(
    val route: String,
    val arguments: List<NamedNavArgument> = emptyList(),
    val content: @Composable (arguments: Bundle?, navController: NavController) -> Unit,
)

internal val kitDestinations: List<KitDestination> by lazy {
    buyerDestinationList.map { KitDestination(it.route, it.arguments, it.content) } + listOf(
        KitDestination(Routes.SCHEDULE) { _, nav ->
            ScheduleScreen(nav, onBack = { nav.popBackStack() }, modeKey = KitRoutes.scheduleModeKey(), searchButton = false)
        },
        KitDestination(Routes.MY_SCHEDULE) { _, nav -> AccountScheduleScreen(nav) },
        KitDestination(Routes.PRODUCTS) { _, nav -> ProductsScreen(nav, onBack = { nav.popBackStack() }) },
        KitDestination(Routes.ACCOUNT) { _, nav ->
            AccountScreen(
                nav,
                onBack = { nav.popBackStack() },
                onShowMySchedule = { nav.navigate(Routes.MY_SCHEDULE) },
                showsDeveloperSettings = false,
                listsUpcoming = true,
            )
        },
        KitDestination(
            KitRoutes.APPOINTMENT,
            listOf(navArgument("start") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { args, nav ->
            AppointmentBookingScreen(
                args?.getString("id").orEmpty(),
                nav,
                initialStart = args?.getString("start")?.let { runCatching { Instant.parse(it) }.getOrNull() },
            )
        },
    )
}

/** Routes a buyer screen may go to that a business's app has nothing for (its home tab, developer settings). */
internal val ignoredRoutes = listOf(Routes.HOME, Routes.SETTINGS)

/**
 * A navigator that never pushes: [onPresent] gets each route navigated to,
 * with its arguments, and the nav host stays where it was.
 */
@Navigator.Name("sessions-kit-present")
internal class PresentNavigator : Navigator<PresentNavigator.Destination>() {
    var onPresent: (route: String, arguments: Bundle?) -> Unit = { _, _ -> }

    class Destination(navigator: Navigator<out NavDestination>) : NavDestination(navigator)

    override fun createDestination(): Destination = Destination(this)

    override fun navigate(entries: List<NavBackStackEntry>, navOptions: NavOptions?, navigatorExtras: Extras?) {
        entries.forEach { entry -> entry.destination.route?.let { onPresent(it, entry.arguments) } }
    }
}

/** Registers [route] on a [PresentNavigator]: going there presents it instead. */
internal fun NavGraphBuilder.presenting(route: String, arguments: List<NamedNavArgument> = emptyList()) {
    destination(
        NavDestinationBuilder(provider[PresentNavigator::class], route).apply {
            arguments.forEach { argument(it.name, it.argument) }
        },
    )
}

/**
 * An element's one screen ([content]) on a nav host of its own, without its
 * top bar (the host's bar is the bar), where every screen it would push opens
 * in the business's sheet instead — in the element's [theme].
 */
@Composable
internal fun KitElementHost(scope: KitScope, theme: SessionsTheme, modifier: Modifier, content: @Composable (NavController) -> Unit) {
    val navigator = remember { PresentNavigator() }
    navigator.onPresent = { route, args -> if (route !in ignoredRoutes) scope.presenter.present(route, args, theme) }
    val nav = rememberNavController(navigator)
    CompositionLocalProvider(LocalScreenChrome provides ScreenChrome.Embedded) {
        NavHost(
            navController = nav,
            startDestination = KitRoutes.ELEMENT,
            modifier = modifier.focusesTheme(scope.presenter, theme),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
        ) {
            composable(KitRoutes.ELEMENT) { content(nav) }
            kitDestinations.forEach { presenting(it.route, it.arguments) }
            ignoredRoutes.forEach { presenting(it) }
        }
    }
}

/**
 * Notes [theme] as the one the viewer is using whenever a touch lands here,
 * without taking the touch: a sign-in a tap raises wears the theme of what
 * was tapped.
 */
internal fun Modifier.focusesTheme(presenter: KitPresenter, theme: SessionsTheme): Modifier = pointerInput(presenter, theme) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.any { it.pressed && !it.previousPressed }) presenter.focusTheme = theme
        }
    }
}

/**
 * The sheets a business shows over the app: the screen an element opened
 * ([KitPresenter]), in that element's theme, and Sessions' sign-in, raised by
 * any screen that needs it, in the theme of what the viewer last touched.
 * Drawn by one provider per business, so two elements raise one sheet.
 */
@Composable
internal fun KitSheets(scope: KitScope) {
    val presented = scope.presenter.presented
    if (presented != null) {
        KitThemed(scope, presented.theme) {
            androidx.compose.runtime.key(presented.key) {
                KitRouteSheet(scope, presented.theme, presented.route, presented.arguments, onDismissed = { scope.presenter.dismiss(presented.key) })
            }
        }
    }
    // Raised last, so it stands over a sheet that asked for it.
    val pending by scope.container.session.pendingSignIn.collectAsState()
    pending?.let { intent ->
        KitThemed(scope, scope.presenter.focusTheme ?: scope.settings.theme) {
            SignInSheet(intent = intent, onDismiss = { scope.container.session.dismissSignIn() })
        }
    }
}

/**
 * [route] in a sheet over the app, with everything it pushes stacked inside
 * it (each with its back arrow; the first screen's back is the sheet's X).
 * Toasts raised in it draw in it, and one still up as it closes carries on
 * over the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KitRouteSheet(scope: KitScope, theme: SessionsTheme, route: String, arguments: Bundle?, onDismissed: () -> Unit) {
    val brand = LocalBrandTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutines = rememberCoroutineScope()
    val appToasts = LocalToastCenter.current
    val toasts = remember { ToastCenter() }
    DisposableEffect(Unit) { onDispose { toasts.current?.let(appToasts::show) } }
    val close: () -> Unit = {
        coroutines.launch { sheetState.hide() }.invokeOnCompletion { onDismissed() }
    }
    SessionsModalBottomSheet(
        onDismissRequest = onDismissed,
        sheetState = sheetState,
        containerColor = brand.surfaceSecondaryBackground,
        shape = brandSheetShape(),
    ) {
        val navigator = remember { PresentNavigator() }
        val nav = rememberNavController(navigator)
        var opened by rememberSaveable { mutableStateOf(false) }
        var firstEntry by rememberSaveable { mutableStateOf<String?>(null) }
        // A sign-in raised in here wears this sheet's theme.
        LaunchedEffect(theme) { scope.presenter.focusTheme = theme }
        CompositionLocalProvider(LocalScreenChrome provides ScreenChrome.Bar, LocalToastCenter provides toasts) {
            Box(Modifier.fillMaxSize().focusesTheme(scope.presenter, theme)) {
                NavHost(
                    navController = nav,
                    startDestination = KitRoutes.SHEET_ROOT,
                    modifier = Modifier.fillMaxSize(),
                    // The sheet's first screen arrives with the sheet; the ones it pushes slide in.
                    enterTransition = {
                        if (initialState.destination.route == KitRoutes.SHEET_ROOT) EnterTransition.None
                        else slideInHorizontally(tween(PUSH_MS)) { it / 4 } + fadeIn(tween(PUSH_MS))
                    },
                    exitTransition = { slideOutHorizontally(tween(PUSH_MS)) { -it / 8 } + fadeOut(tween(PUSH_MS)) },
                    popEnterTransition = {
                        if (targetState.destination.route == KitRoutes.SHEET_ROOT) EnterTransition.None
                        else slideInHorizontally(tween(PUSH_MS)) { -it / 8 } + fadeIn(tween(PUSH_MS))
                    },
                    popExitTransition = {
                        // Back past the first screen closes the sheet: the screen leaves with it.
                        if (targetState.destination.route == KitRoutes.SHEET_ROOT) ExitTransition.KeepUntilTransitionsFinished
                        else slideOutHorizontally(tween(PUSH_MS)) { it / 4 } + fadeOut(tween(PUSH_MS))
                    },
                ) {
                    composable(KitRoutes.SHEET_ROOT) {
                        LaunchedEffect(Unit) {
                            if (!opened) {
                                opened = true
                                val destination = nav.graph.findNode(route) ?: return@LaunchedEffect onDismissed()
                                nav.navigate(destination.id, arguments)
                                firstEntry = nav.currentBackStackEntry?.id
                            } else {
                                close()
                            }
                        }
                    }
                    kitDestinations.forEach { destination ->
                        composable(destination.route, destination.arguments) { entry ->
                            CompositionLocalProvider(LocalBackClosesSheet provides (entry.id == firstEntry)) {
                                destination.content(entry.arguments, nav)
                            }
                        }
                    }
                    ignoredRoutes.forEach { presenting(it) }
                }
                ToastLayer(toasts, Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

private const val PUSH_MS = 280

/** Whether [phase] has someone signed in. */
internal val AppPhase.isSignedIn: Boolean get() = this is AppPhase.SignedIn
