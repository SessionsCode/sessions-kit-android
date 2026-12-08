package website.sessions.buyer.ui.products

import android.content.res.Resources
import android.icu.text.ListFormatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.ConfigurationCompat
import website.sessions.buyer.R
import website.sessions.buyer.data.ProductTermsStrings
import java.util.Locale

/** [ProductTermsStrings] in the person's language, for `productTermsRows(…, strings = …)`. */
@Composable
fun localizedProductTermsStrings(): ProductTermsStrings {
    val resources = LocalContext.current.resources
    val configuration = LocalConfiguration.current
    val locale = ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    return remember(resources, configuration) { ResourceTermsStrings(resources, locale) }
}

private class ResourceTermsStrings(private val res: Resources, private val locale: Locale) : ProductTermsStrings {
    override val challenge: String = res.getString(R.string.terms_challenge)
    override fun challengeDetail(sessions: Int, endsOn: String) =
        res.getQuantityString(R.plurals.terms_challenge_detail, sessions, sessions, endsOn)
    override val expiry: String = res.getString(R.string.terms_expiry)
    override val saleEnds: String = res.getString(R.string.terms_sale_ends)
    override val goodFor: String = res.getString(R.string.terms_good_for)
    override val guests: String = res.getString(R.string.terms_guests)
    override val guestsValue: String = res.getString(R.string.terms_guests_value)
    override fun afterPurchase(duration: String) = res.getString(R.string.terms_after_purchase, duration)
    override fun afterFirstSession(duration: String) = res.getString(R.string.terms_after_first_session, duration)
    override fun duration(value: Int, unit: String?): String {
        val id = when (unit) {
            "months" -> R.plurals.terms_months
            "weeks" -> R.plurals.terms_weeks
            else -> R.plurals.terms_days
        }
        return res.getQuantityString(id, value, value)
    }
    override fun amountOff(amount: String) = res.getString(R.string.terms_amount_off, amount)
    override fun percentOff(percent: Int) = res.getString(R.string.terms_percent_off, percent)
    override fun joinAnd(items: List<String>): String = ListFormatter.getInstance(locale).format(items)
}
