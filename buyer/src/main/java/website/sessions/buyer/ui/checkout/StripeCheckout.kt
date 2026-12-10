package website.sessions.buyer.ui.checkout

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.stripe.android.PaymentConfiguration
import com.stripe.android.model.ConfirmPaymentIntentParams
import com.stripe.android.model.ConfirmSetupIntentParams
import com.stripe.android.payments.paymentlauncher.PaymentResult
import com.stripe.android.payments.paymentlauncher.rememberPaymentLauncher
import com.stripe.android.paymentsheet.PaymentSheet
import com.stripe.android.paymentsheet.PaymentSheetResult
import com.stripe.android.paymentsheet.rememberPaymentSheet
import website.sessions.buyer.data.TestCard
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Google Pay in Stripe's payment sheet, offered when a host turns it on:
 * Sessions Kit's `googlePayMerchant`. The apps offer none. [merchantName] is
 * what Google Pay's sheet shows; the country is the business's, from its
 * currency.
 */
data class GooglePayOption(val merchantName: String)

/** The [GooglePayOption] below here; null offers card payment only. */
val LocalGooglePay = androidx.compose.runtime.staticCompositionLocalOf<GooglePayOption?> { null }

/**
 * The ISO country a Google Pay sheet is set up for, from the charge's
 * [currencyCode]: the country a single-country currency names (CAD → CA,
 * USD → US); [fallback] (the device's region) for one several share (EUR).
 */
internal fun googlePayCountry(currencyCode: String?, fallback: String): String {
    val code = currencyCode?.uppercase().orEmpty()
    if (code.length != 3 || code == "EUR" || code == "XAF" || code == "XOF" || code == "XCD") return fallback
    return code.take(2)
}

/** Result of a Stripe sheet presentation. */
sealed interface CheckoutOutcome {
    data object Completed : CheckoutOutcome
    data object Canceled : CheckoutOutcome
    /** [message] is user-facing copy (already localized), or null for the caller's fallback. */
    data class Failed(val message: String?) : CheckoutOutcome
}

/**
 * Thin wrapper over Stripe's [PaymentSheet]. A single sheet is registered for
 * the screen; [present] stashes a per-call continuation so the shared result
 * callback can route the outcome back to the right caller.
 *
 * A purchase is a direct charge on the business's connected account, so it is
 * presented with the business-mode key carried on what is being bought and the
 * `stripeAccountId` the checkout minted its intent on. Only the add-card wallet
 * uses the platform key, with no connected account.
 *
 * Under a **test** key (every demo business — see [TestCard]) a purchase never
 * shows a card form: the intent is confirmed with the test card the buyer
 * chose in the checkout's Payment section, through Stripe's payment launcher,
 * which also runs the authentication challenge for "Requires authentication".
 */
class StripeCheckout internal constructor(private val context: Context) {
    /** The composition's latest sheet; a recomposition may hand back a new one mid-payment. */
    internal lateinit var sheet: PaymentSheet

    /** Google Pay, when the host offers it ([LocalGooglePay]). */
    internal var googlePay: GooglePayOption? = null

    /** The business's currency ([website.sessions.buyer.ui.LocalBusiness]), Google Pay's default. */
    internal var businessCurrency: String? = null

    private var pending: ((CheckoutOutcome) -> Unit)? = null

    /**
     * True while Stripe's own payment sheet stands over the checkout — never under a test key,
     * whose test card confirms without one. A checkout's progress line steps aside meanwhile: the
     * buyer is in Stripe's sheet, choosing, not waiting on ours. iPhone's
     * `VerticalsHost.isPresentingPayment`.
     */
    var isPresentingPayment by mutableStateOf(false)
        private set

    /** A test-card confirm waiting for the launcher keyed on its key and account. */
    internal class TestConfirm(
        val publishableKey: String,
        val stripeAccountId: String?,
        val clientSecret: String,
        val paymentMethod: String,
        val isSetupIntent: Boolean,
    )

    internal var testConfirm by mutableStateOf<TestConfirm?>(null)

    /** The key and account the payment launcher is built with — the last test confirm's. */
    internal var launcherKey by mutableStateOf("pk_test_unset" to (null as String?))

    fun present(
        clientSecret: String,
        publishableKey: String,
        merchantName: String,
        stripeAccountId: String? = null,
        isSetupIntent: Boolean = false,
        /**
         * The test card a test-mode purchase pays with. A payment under a test
         * key always confirms with one (the success card when none is given);
         * a SetupIntent only when one is given, so the add-card wallet — the
         * platform key, which is a test key until the platform goes live —
         * keeps its card form.
         */
        testCard: TestCard? = null,
        /** The charge's currency, which sets Google Pay's country; null leaves it to the device's region. */
        currencyCode: String? = null,
        onOutcome: (CheckoutOutcome) -> Unit,
    ) {
        pending = onOutcome
        val card = testCardToConfirm(publishableKey, isSetupIntent, testCard)
        if (card != null) {
            launcherKey = publishableKey to stripeAccountId
            testConfirm = TestConfirm(publishableKey, stripeAccountId, clientSecret, card.paymentMethod, isSetupIntent)
            return
        }
        // Global, so every presentation sets both: a null account here also
        // clears the one a previous checkout left behind.
        PaymentConfiguration.init(context, publishableKey, stripeAccountId)
        val wallet = googlePay
        val config = if (wallet == null || isSetupIntent) {
            PaymentSheet.Configuration(merchantDisplayName = merchantName)
        } else {
            PaymentSheet.Configuration(
                merchantDisplayName = wallet.merchantName.ifBlank { merchantName },
                googlePay = PaymentSheet.GooglePayConfiguration(
                    environment = if (TestCard.isTestMode(publishableKey)) {
                        PaymentSheet.GooglePayConfiguration.Environment.Test
                    } else {
                        PaymentSheet.GooglePayConfiguration.Environment.Production
                    },
                    countryCode = googlePayCountry(currencyCode ?: businessCurrency, java.util.Locale.getDefault().country.ifBlank { "US" }),
                    currencyCode = currencyCode ?: businessCurrency,
                ),
            )
        }
        isPresentingPayment = true
        if (isSetupIntent) {
            sheet.presentWithSetupIntent(clientSecret, config)
        } else {
            sheet.presentWithPaymentIntent(clientSecret, config)
        }
    }

    internal fun deliver(outcome: CheckoutOutcome) {
        isPresentingPayment = false
        pending?.invoke(outcome)
        pending = null
    }

    /**
     * [present] as a suspending call, for flows that run the mint → pay →
     * complete sequence in one coroutine (the league, appointment and showtime
     * checkouts).
     */
    suspend fun awaitPayment(
        clientSecret: String,
        publishableKey: String,
        merchantName: String,
        stripeAccountId: String?,
        testCard: TestCard? = null,
    ): CheckoutOutcome =
        suspendCancellableCoroutine { continuation ->
            present(clientSecret, publishableKey, merchantName, stripeAccountId, testCard = testCard) { outcome ->
                if (continuation.isActive) continuation.resume(outcome)
            }
        }
}

/** Remember a [StripeCheckout] bound to this composable's PaymentSheet. */
@Composable
fun rememberStripeCheckout(): StripeCheckout {
    val context = LocalContext.current
    // One for the composable's life: a payment is presented on it and answered on it, whatever
    // recomposes in between. `rememberPaymentSheet` can return a new sheet each time.
    val checkout = remember(context) { StripeCheckout(context) }
    checkout.googlePay = LocalGooglePay.current
    checkout.businessCurrency = website.sessions.buyer.ui.LocalBusiness.current.chrome?.currency
    checkout.sheet = rememberPaymentSheet { result ->
        checkout.deliver(
            when (result) {
                is PaymentSheetResult.Completed -> CheckoutOutcome.Completed
                is PaymentSheetResult.Canceled -> CheckoutOutcome.Canceled
                // The sheet shows card declines itself; what reaches here is a
                // technical failure, so callers show their localized fallback
                // (`common_payment_failed`) rather than the SDK's raw text.
                is PaymentSheetResult.Failed -> CheckoutOutcome.Failed(null)
            },
        )
    }
    // Test mode: the launcher re-keys on the purchase's key and connected
    // account (it rebuilds when they change), then the confirm waiting on it runs.
    val (key, account) = checkout.launcherKey
    val launcher = rememberPaymentLauncher(publishableKey = key, stripeAccountId = account) { result ->
        checkout.deliver(
            when (result) {
                is PaymentResult.Completed -> CheckoutOutcome.Completed
                is PaymentResult.Canceled -> CheckoutOutcome.Canceled
                // A test card's decline is the point of choosing it: show
                // Stripe's own sentence ("Your card was declined."), as the web does.
                is PaymentResult.Failed -> CheckoutOutcome.Failed(result.throwable.message?.takeIf { it.isNotBlank() })
            },
        )
    }
    val currentLauncher by rememberUpdatedState(launcher)
    val confirm = checkout.testConfirm
    LaunchedEffect(confirm, key, account) {
        if (confirm == null || confirm.publishableKey != key || confirm.stripeAccountId != account) return@LaunchedEffect
        checkout.testConfirm = null
        if (confirm.isSetupIntent) {
            currentLauncher.confirm(ConfirmSetupIntentParams.create(confirm.paymentMethod, confirm.clientSecret))
        } else {
            currentLauncher.confirm(ConfirmPaymentIntentParams.createWithPaymentMethodId(confirm.paymentMethod, confirm.clientSecret))
        }
    }
    return checkout
}

/**
 * The test card a presentation confirms with instead of showing Stripe's card form, or null for the
 * form: a payment under a test key always confirms with one (the success card when none was
 * chosen); a SetupIntent only when the caller names one, so the add-card wallet keeps its form.
 */
internal fun testCardToConfirm(publishableKey: String, isSetupIntent: Boolean, testCard: TestCard?): TestCard? = when {
    !TestCard.isTestMode(publishableKey) -> null
    isSetupIntent -> testCard
    else -> testCard ?: TestCard.Success
}
