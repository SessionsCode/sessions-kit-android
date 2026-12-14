package website.sessions.buyer.ui.home

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import website.sessions.buyer.ui.Routes
import website.sessions.buyer.ui.account.showMySchedule

/**
 * The white label's Home tab: the business's home ([BusinessHomePage], the
 * page Sessions Go draws too), its Schedule and Account in the app's tabs.
 */
@Composable
fun HomeScreen(navController: NavController) {
    fun openTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    BusinessHomePage(
        navController,
        BusinessHomeHost(
            openSchedule = { openTab(Routes.SCHEDULE) },
            openAccount = { openTab(Routes.ACCOUNT) },
            // As Account's Upcoming tile opens them.
            openBookings = { navController.showMySchedule() },
        ),
    )
}
