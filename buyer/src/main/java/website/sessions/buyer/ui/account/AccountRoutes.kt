package website.sessions.buyer.ui.account

import kotlinx.coroutines.flow.MutableStateFlow

/** The account area's pages beyond the tab itself. */
object AccountRoutes {
    const val SIGN_INS = "account_sign_ins"
    const val COMMUNICATION = "account_communication"
}

/**
 * A family invite link the app was opened with (`MainActivity` sets its
 * token), waiting for the navigation graph to open the accept page.
 */
object PendingFamilyInvite {
    val token = MutableStateFlow<String?>(null)
}
