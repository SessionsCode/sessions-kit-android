package website.sessions.buyer.app

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import website.sessions.buyer.R

/**
 * Why the viewer is being asked to sign in — shown in the sign-in sheet, the
 * way the web's sheet names its purpose ("Sign in to book") and says what it's
 * for. The buttons that raise it keep their own label (Continue, Sign up), so
 * this is the only place that says why. The Kotlin twin of the iOS
 * `SignInPurpose`, with the same copy; [heading] and [reason] resolve it in
 * the person's language.
 */
data class SignInPurpose(
    val kind: Kind,
    val subject: String,
    val business: String?,
    /** For [Kind.Custom]: the heading, and the reason formatted with [subject]. */
    @StringRes val headingRes: Int = 0,
    @StringRes val reasonRes: Int = 0,
) {
    enum class Kind { Book, Join, Buy, Custom }

    @Composable
    fun heading(): String = when (kind) {
        Kind.Book -> stringResource(R.string.signin_purpose_book_heading)
        Kind.Join -> stringResource(R.string.signin_purpose_join_heading)
        Kind.Buy -> stringResource(R.string.signin_purpose_buy_heading)
        Kind.Custom -> stringResource(headingRes)
    }

    @Composable
    fun reason(): String {
        if (kind == Kind.Custom) return stringResource(reasonRes, subject)
        val what = when {
            business.isNullOrBlank() -> subject
            kind == Kind.Buy -> stringResource(R.string.signin_purpose_from, subject, business)
            else -> stringResource(R.string.signin_purpose_with, subject, business)
        }
        return when (kind) {
            Kind.Book -> stringResource(R.string.signin_purpose_book, what)
            Kind.Join -> stringResource(R.string.signin_purpose_join, what)
            Kind.Buy -> stringResource(R.string.signin_purpose_buy, what)
            Kind.Custom -> what
        }
    }

    companion object {
        fun book(what: String, business: String?) = SignInPurpose(Kind.Book, what, business)
        fun join(league: String, business: String?) = SignInPurpose(Kind.Join, league, business)
        fun buy(product: String, business: String?) = SignInPurpose(Kind.Buy, product, business)

        /** A flow with its own copy — accepting a team invite, writing a review. */
        fun custom(@StringRes heading: Int, @StringRes reason: Int, subject: String = "") =
            SignInPurpose(Kind.Custom, subject, null, headingRes = heading, reasonRes = reason)
    }
}
