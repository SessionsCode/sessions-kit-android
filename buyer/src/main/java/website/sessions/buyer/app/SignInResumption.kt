package website.sessions.buyer.app

/**
 * Carries what a viewer pressed before they were asked to sign in — "Book",
 * "Sign up" — across the sign-in sheet, and runs it once they have, so they
 * land in that checkout rather than back where they started. The Kotlin
 * counterpart of the iOS `SignInResumption`, with the same contract.
 *
 * Two things have to be true first, in either order: the sign-in has resolved
 * (the user has loaded) and the sheet has been dismissed. A sheet dismissed
 * without a sign-in drops the action.
 */
class SignInResumption {
    private var action: (() -> Unit)? = null
    private var started = false
    private var resolved: Boolean? = null
    private var dismissed = false

    /** The sheet is being raised for [action] (null: nothing to resume). */
    fun begin(action: (() -> Unit)?) {
        this.action = action
        started = false
        resolved = null
        dismissed = false
    }

    /** A sign-in went through; the dismissal that follows isn't a cancel. */
    fun signInStarted() {
        started = true
    }

    /** The user finished loading — [signedIn] false if that failed. */
    fun signInResolved(signedIn: Boolean) {
        resolved = signedIn
        resumeIfReady()
    }

    /** The sheet was dismissed. */
    fun sheetDismissed() {
        if (!started) {
            action = null
            return
        }
        dismissed = true
        resumeIfReady()
    }

    private fun resumeIfReady() {
        val signedIn = resolved ?: return
        if (!dismissed) return
        val pending = action
        action = null
        started = false
        if (signedIn) pending?.invoke()
    }
}
