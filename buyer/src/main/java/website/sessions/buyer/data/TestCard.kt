package website.sessions.buyer.data

import androidx.annotation.StringRes
import website.sessions.buyer.R

/**
 * The named test cards a test-mode checkout offers in place of a card form — the web's
 * `stripeTestCards.ts` and iPhone's `TestCard.swift`, the same four outcomes in the same order, each
 * a Stripe shared test PaymentMethod. `stripeTestCards.native-parity.test.ts` fails if the three
 * tables drift.
 *
 * A business takes card payments in its own Stripe mode, and the server hands every purchase the
 * publishable key of that mode (the server's `stripePublishableKey(env, mode)`),
 * so a test key on what is being bought *is* the web's `CardPaymentOption.mode == 'test'`. A demo
 * business is always in test mode, so it never shows a field for a real card.
 */
enum class TestCard(val paymentMethod: String, val last4: String, @StringRes val outcome: Int) {
    Success("pm_card_visa", "4242", R.string.checkout_test_card_success),
    Declined("pm_card_chargeDeclined", "0002", R.string.checkout_test_card_declined),
    InsufficientFunds("pm_card_chargeDeclinedInsufficientFunds", "9995", R.string.checkout_test_card_insufficient_funds),
    AuthenticationRequired("pm_card_authenticationRequired", "3155", R.string.checkout_test_card_authentication_required),
    ;

    /** "Visa •••• 4242" — every shared test card is a Visa. */
    val cardLine: String get() = "Visa •••• $last4"

    companion object {
        /** The one signal for the Test mode tag, the chooser and confirming without a card form. */
        fun isTestMode(publishableKey: String?): Boolean = publishableKey?.startsWith("pk_test_") == true
    }
}
