package website.sessions.buyer.data

import website.sessions.core.util.rethrowIfCancellation
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.OperationError
import website.sessions.core.model.Id

/** Everything one product checkout sends, for the mint and the preview alike. */
data class ProductPurchaseRequest(
    val productId: Id,
    val discountCode: String? = null,
    val giftCardCode: String? = null,
    val recurringConsentAccepted: Boolean? = null,
    val buyer: BuyerInput? = null,
    val formData: List<Pair<String, String>>? = null,
    val gift: GiftRecipient? = null,
    /**
     * The buyer's name for the alias boards of the challenges the product signs
     * them up for. Never with a [gift].
     */
    val leaderboardAlias: String? = null,
    /** The quote the buyer read, so they're charged the tax they saw. */
    val taxCalculationId: String? = null,
)

/** The calls a product checkout makes; [SessionsRepository] in the app, a fake in tests. */
interface ProductCheckoutApi {
    suspend fun purchase(request: ProductPurchaseRequest): CheckoutResult
    suspend fun complete(purchaseId: Id): CheckoutResult
    suspend fun preview(request: ProductPurchaseRequest): ProductPreviewResult
}

fun SessionsRepository.productCheckoutApi(): ProductCheckoutApi = object : ProductCheckoutApi {
    override suspend fun purchase(request: ProductPurchaseRequest) = purchaseProduct(request)
    override suspend fun complete(purchaseId: Id) = completeCheckout(purchaseId)
    override suspend fun preview(request: ProductPurchaseRequest) = previewProduct(request)
}

/**
 * The mint → Stripe → complete round trip for one product sheet, holding the
 * one piece of state that keeps a buyer from being charged twice: a purchase
 * whose card Stripe confirmed but whose `completePurchase` failed. While that
 * is set, Buy only completes it — it never mints (and charges) again. The iOS
 * sheet's `paidPurchase` / `paidButIncomplete`.
 */
class ProductCheckout(private val api: ProductCheckoutApi) {
    var paidPurchaseId: Id? = null
        private set

    /** Buy: completes a paid purchase if there is one, else mints a new order. */
    suspend fun start(request: ProductPurchaseRequest): CheckoutResult {
        paidPurchaseId?.let { return completeAfterPayment(it) }
        return api.purchase(request)
    }

    /** Fulfils [purchaseId] once Stripe confirmed it; on failure, remembers it as paid. */
    suspend fun completeAfterPayment(purchaseId: Id): CheckoutResult {
        try {
            val result = api.complete(purchaseId)
            paidPurchaseId = null
            return result
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            paidPurchaseId = purchaseId
            throw e
        }
    }
}

/** What the buyer will pay, from `previewCheckout`. */
data class ProductPreview(
    val subtotal: Int,
    val discount: Int,
    val tax: Int,
    /** [tax] by jurisdiction, as the receipt splits it; empty when there is none to show. */
    val taxLines: List<CheckoutTaxLine> = emptyList(),
    val total: Int,
    /** The applied gift card's credit, taken off the total. */
    val giftCard: Int,
    val taxCalculationId: String?,
    val discountApplied: Boolean,
) {
    /** What the card is charged. */
    val amountDue: Int get() = (total - giftCard).coerceAtLeast(0)

    /**
     * Whether a gift card or discount took today's charge below what renews. Either comes off a
     * membership's first period alone, so its checkout then says today's amount without "/month"
     * and names the renewal on the bar's recurring line instead (the web's `primaryActionPayAmount`).
     */
    val reducesTodaysCharge: Boolean get() = discount > 0 || giftCard > 0
}

/** A preview, with the field errors the server answered a bad code with. */
data class ProductPreviewResult(val preview: ProductPreview, val errors: List<OperationError>) {
    fun message(field: String): String? =
        errors.firstOrNull { it.field?.lastOrNull() == field }?.message
}

@Serializable internal data class PreviewProductData(val previewCheckout: PreviewProductDto)
@Serializable internal data class PreviewProductDto(
    val subtotal: Int = 0,
    val discountTotal: Int = 0,
    val taxTotal: Int = 0,
    val taxBreakdown: List<CheckoutTaxLine> = emptyList(),
    val total: Int = 0,
    val taxCalculationId: String? = null,
    val applied: List<AppliedCreditDto> = emptyList(),
    val errors: List<OperationError> = emptyList(),
) {
    fun toResult(): ProductPreviewResult {
        fun credit(kind: String) = applied.firstOrNull { it.kind == kind }?.amount ?: 0
        return ProductPreviewResult(
            ProductPreview(
                subtotal = subtotal,
                discount = discountTotal,
                tax = taxTotal,
                taxLines = taxBreakdown,
                total = total,
                giftCard = credit("giftCard"),
                taxCalculationId = taxCalculationId,
                discountApplied = credit("discountCode") > 0 || discountTotal > 0,
            ),
            errors,
        )
    }
}
@Serializable internal data class AppliedCreditDto(val kind: String, val amount: Int = 0)

internal object ProductCheckoutDocuments {
    const val PREVIEW_NAME = "PreviewProductCheckout"

    /**
     * Prices a product basket without minting anything — the web's
     * `PreviewProductCheckout`, with the same input `checkout` takes, so the
     * summary and the charge are worked out by one function on the server.
     */
    val PREVIEW = """
        query PreviewProductCheckout(
          ${'$'}items: [CheckoutItemInput!]!
          ${'$'}buyer: BuyerInput
          ${'$'}discountCode: String
          ${'$'}giftCardCode: String
        ) {
          previewCheckout(
            items: ${'$'}items
            buyer: ${'$'}buyer
            discountCode: ${'$'}discountCode
            giftCardCode: ${'$'}giftCardCode
          ) {
            subtotal discountTotal taxTotal taxBreakdown { jurisdiction amount } total taxCalculationId
            applied { kind amount }
            errors { field message }
          }
        }
    """
}
