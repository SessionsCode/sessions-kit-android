package website.sessions.buyer.ui

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import website.sessions.buyer.ui.account.AboutRoutes
import website.sessions.buyer.ui.account.AccountRoutes
import website.sessions.buyer.ui.account.AccountSettingsScreen
import website.sessions.buyer.ui.account.FamilyInviteRoutes
import website.sessions.buyer.ui.account.FamilyInviteScreen
import website.sessions.buyer.ui.account.KeepYourMembershipScreen
import website.sessions.buyer.ui.account.PolicyScreen
import website.sessions.buyer.ui.account.PurchasesRoutes
import website.sessions.buyer.ui.account.PurchasesScreen
import website.sessions.buyer.ui.account.OrdersScreen
import website.sessions.buyer.ui.account.CommunicationScreen
import website.sessions.buyer.ui.account.SignInsScreen
import website.sessions.buyer.ui.alerts.AlertRoutes
import website.sessions.buyer.ui.alerts.MyAlertsScreen
import website.sessions.buyer.ui.appointments.AppointmentBookingScreen
import website.sessions.buyer.ui.appointments.BookingRoutes
import website.sessions.buyer.ui.challenges.ChallengeDetailScreen
import website.sessions.buyer.ui.leagues.FixtureScreen
import website.sessions.buyer.ui.leagues.LeagueRoutes
import website.sessions.buyer.ui.leagues.LeagueScreen
import website.sessions.buyer.ui.leagues.TeamInviteRoutes
import website.sessions.buyer.ui.leagues.TeamInviteScreen
import website.sessions.buyer.ui.leagues.TeamScreen
import website.sessions.buyer.ui.reviews.MyReviewsScreen
import website.sessions.buyer.ui.reviews.ReviewRoutes
import website.sessions.buyer.ui.session.SessionDetailScreen
import website.sessions.buyer.ui.session.SessionPagesScreen
import website.sessions.buyer.ui.sessions.SessionBookingRoutes
import website.sessions.buyer.ui.sessions.SessionBookingScreen
import website.sessions.buyer.ui.showtimes.ProductionScreen
import website.sessions.buyer.ui.showtimes.ShowtimeRoutes

/**
 * One screen a buyer app can push: its route pattern, its arguments, and the
 * screen drawn from an entry's arguments. [buyerDestinationList] lists them
 * once, so an app's nav host ([buyerDestinations]) and Sessions Kit's sheets
 * register the same screens.
 */
class BuyerDestination(
    val route: String,
    val arguments: List<NamedNavArgument> = emptyList(),
    val content: @Composable (arguments: Bundle?, navController: NavController) -> Unit,
)

/**
 * The screens a buyer app pushes on its nav host: a session and its booking,
 * appointments, showtimes, leagues and teams, challenges, the account
 * settings, reviews, alerts, policies, invites and a studio's Keep your membership step. The white label registers
 * them beside its tabs; Sessions Go beside each business page. Screens that
 * are about a business read it from [LocalBusiness].
 *
 * [scope] wraps each screen: the white label leaves it alone (its one
 * business is provided at the root); Go uses it to provide the business the
 * entry belongs to, and that business's brand.
 */
fun NavGraphBuilder.buyerDestinations(
    navController: NavController,
    scope: BuyerScreenScope = { _, content -> content() },
) {
    buyerDestinationList.forEach { destination ->
        composable(destination.route, destination.arguments) { entry ->
            // A session page grows out of the row that opened it (`sessionZoomDestination`).
            ProvideNavAnimatedScope {
                scope(entry) { destination.content(entry.arguments, navController) }
            }
        }
    }
}

/** Every screen [buyerDestinations] registers, in order. */
val buyerDestinationList: List<BuyerDestination> = listOf(
    BuyerDestination(
        Routes.SESSION,
        arguments = listOf(
            navArgument("book") { type = NavType.BoolType; defaultValue = false },
            navArgument("title") { type = NavType.StringType; nullable = true; defaultValue = null },
        ),
    ) { args, navController ->
        SessionDetailScreen(
            args?.getString("id").orEmpty(),
            navController,
            openBookingOnLoad = args?.getBoolean("book") == true,
            title = args?.getString("title"),
        )
    },
    BuyerDestination(Routes.SESSION_PAGES) { args, navController ->
        SessionPagesScreen(args?.getString("id").orEmpty(), navController)
    },
    BuyerDestination(Routes.CHALLENGE) { args, nav -> ChallengeDetailScreen(args?.getString("id").orEmpty(), nav) },
    BuyerDestination(BookingRoutes.BOOKING) { args, nav -> AppointmentBookingScreen(args?.getString("id").orEmpty(), nav) },
    BuyerDestination(ShowtimeRoutes.PRODUCTION) { args, nav -> ProductionScreen(args?.getString("id").orEmpty(), nav) },
    BuyerDestination(SessionBookingRoutes.SESSION) { args, nav -> SessionBookingScreen(args?.getString("id").orEmpty(), nav) },
    BuyerDestination(LeagueRoutes.LEAGUE) { args, nav -> LeagueScreen(args?.getString("id").orEmpty(), nav) },
    BuyerDestination(LeagueRoutes.FIXTURE) { args, nav -> FixtureScreen(args?.getString("id").orEmpty(), nav) },
    BuyerDestination(LeagueRoutes.TEAM) { args, nav -> TeamScreen(args?.getString("id").orEmpty(), nav) },
    BuyerDestination(TeamInviteRoutes.INVITE) { args, nav -> TeamInviteScreen(args?.getString("token").orEmpty(), nav) },
    BuyerDestination(Routes.ACCOUNT_SETTINGS) { _, nav -> AccountSettingsScreen(nav) },
    BuyerDestination(AboutRoutes.POLICY) { args, nav ->
        PolicyScreen(
            slug = args?.getString("slug").orEmpty(),
            label = args?.getString("title").orEmpty(),
            navController = nav,
        )
    },
    BuyerDestination(PurchasesRoutes.PURCHASES) { _, nav -> PurchasesScreen(nav) },
    BuyerDestination(PurchasesRoutes.ORDERS) { _, nav -> OrdersScreen(nav) },
    BuyerDestination(ReviewRoutes.MY_REVIEWS) { _, nav -> MyReviewsScreen(nav) },
    BuyerDestination(AlertRoutes.MY_ALERTS) { _, nav -> MyAlertsScreen(nav) },
    BuyerDestination(AccountRoutes.SIGN_INS) { _, nav -> SignInsScreen(nav) },
    BuyerDestination(AccountRoutes.COMMUNICATION) { _, nav -> CommunicationScreen(nav) },
    BuyerDestination(FamilyInviteRoutes.ACCEPT) { args, nav -> FamilyInviteScreen(args?.getString("token").orEmpty(), nav) },
    BuyerDestination(Routes.KEEP_YOUR_MEMBERSHIP) { _, nav -> KeepYourMembershipScreen(nav) },
)

/** Wraps one buyer screen (see [buyerDestinations]). */
typealias BuyerScreenScope = @Composable (entry: NavBackStackEntry, content: @Composable () -> Unit) -> Unit
