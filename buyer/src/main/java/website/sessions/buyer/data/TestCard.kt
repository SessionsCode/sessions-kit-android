package website.sessions.buyer.data

import androidx.annotation.StringRes
import website.sessions.buyer.R

/**
 * The named test cards a test-mode checkout offers in place of a card form — the web's
 * `stripeTestCards.ts` and iPhone's `TestCard.swift`, the same cards in the same order, each
 * a Stripe shared test PaymentMethod. `stripeTestCards.native-parity.test.ts` fails if the three
 * tables drift.
 *
 * A business takes card payments in its own Stripe mode, and the server hands every purchase the
 * publishable key of that mode (the server's `stripePublishableKey(env, mode)`),
 * so a test key on what is being bought *is* the web's `CardPaymentOption.mode == 'test'`. A demo
 * business is always in test mode, so it never shows a field for a real card.
 */
/**
 * [brand] is the card's network, a Stripe `card.brand`: drawn as its art on the card row and beside
 * the last four, so picking the Amex turns the row's card into an Amex. Every successful card reads
 * the same [outcome]; its brand tells them apart.
 */
enum class TestCard(val paymentMethod: String, val last4: String, val brand: String, @StringRes val outcome: Int) {
    Success("pm_card_visa", "4242", "visa", R.string.checkout_test_card_success),
    SuccessMastercard("pm_card_mastercard", "4444", "mastercard", R.string.checkout_test_card_success),
    SuccessAmex("pm_card_amex", "8431", "amex", R.string.checkout_test_card_success),
    Declined("pm_card_chargeDeclined", "0002", "visa", R.string.checkout_test_card_declined),
    InsufficientFunds("pm_card_chargeDeclinedInsufficientFunds", "9995", "visa", R.string.checkout_test_card_insufficient_funds),
    AuthenticationRequired("pm_card_authenticationRequired", "3155", "visa", R.string.checkout_test_card_authentication_required),
    ;

    companion object {
        /** The one signal for the Test mode tag, the chooser and confirming without a card form. */
        fun isTestMode(publishableKey: String?): Boolean = publishableKey?.startsWith("pk_test_") == true
    }
}
