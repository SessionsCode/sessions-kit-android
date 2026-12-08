package website.sessions.core.orders

import website.sessions.core.design.ProductCardKind
import java.time.Instant

/**
 * How an order row reads an order — the port of the web's `OrderListItem` helpers
 * (the web's `OrderListItem`), shared by the buyer apps' Purchases and the
 * Business app's customer page so every client words and draws an order the same way.
 */

/** The words a title is built from: "2× Hoodie", and a locale's list ("A, B"). */
interface OrderTitleCopy {
    fun quantity(quantity: Int, name: String): String
    fun list(items: List<String>): String
}

/** One way an order was paid, as the row draws it. */
sealed interface OrderPaymentMethod {
    data class Card(val brand: String?, val last4: String?) : OrderPaymentMethod
    data class GiftCard(val last4: String?) : OrderPaymentMethod
    data class Entitlement(val id: String, val name: String, val kind: ProductCardKind) : OrderPaymentMethod
    data object InPerson : OrderPaymentMethod
}

/** A problem worth a tag. A row says nothing while all is well. */
enum class OrderTag { BalanceDue, Pending, Cancelled, AwaitingPickup }

/** Which row an order is drawn as. */
enum class OrderRowKind {
    /** Booked a session: led by who runs it (the business's mark on the corner), and when. */
    Session,

    /** Bought something to keep (or anything else): led by the product's small card. */
    Product,
}

/** What a product row leads with. */
sealed interface OrderArtwork {
    data class Product(val product: PurchaseOrder.Product) : OrderArtwork
    data class Activity(val activity: PurchaseOrder.Activity) : OrderArtwork
    data object Business : OrderArtwork
}

/** `Pass`, `Membership`, `GiftCard` → their small card; anything else is [ProductCardKind.Other]. */
fun productCardKind(typename: String?): ProductCardKind = when (typename) {
    "Pass" -> ProductCardKind.Pass
    "Membership" -> ProductCardKind.Membership
    "GiftCard" -> ProductCardKind.GiftCard
    else -> ProductCardKind.Other
}

val PurchaseOrder.placedInstant: Instant?
    get() = runCatching { Instant.parse(placedAt) }.getOrNull()

/**
 * Whose order it is: the buyer's participant there, else (a box-office sale has none) the
 * business behind what it bought.
 */
val PurchaseOrder.business: PurchaseOrder.Business?
    get() = buyer?.participant?.business
        ?: items.firstNotNullOfOrNull { it.product?.business ?: it.activity?.business }

/** The first session the order booked, or null for one that booked none. */
val PurchaseOrder.firstSession: PurchaseOrder.Session?
    get() = items.firstNotNullOfOrNull { it.session }

/**
 * A session order is drawn as a session — unless [productsOnly], a list that asked for
 * `kinds: [product]` and draws each as what it bought.
 */
fun PurchaseOrder.rowKind(productsOnly: Boolean = false): OrderRowKind =
    if (!productsOnly && firstSession != null) OrderRowKind.Session else OrderRowKind.Product

/**
 * The art a product row leads with: the first product's small card, else (a service or a league
 * entry) the activity, else the business's avatar.
 */
val PurchaseOrder.artwork: OrderArtwork
    get() {
        items.firstNotNullOfOrNull { it.product }?.let { return OrderArtwork.Product(it) }
        items.firstNotNullOfOrNull { it.activity }?.let { return OrderArtwork.Activity(it) }
        return OrderArtwork.Business
    }

/**
 * Every way the order was paid, each once, in the order the money came: the cards and gift cards
 * that funded it, then the passes or memberships that covered its lines, then the desk. A
 * write-off or a cancellation's release is not money and is never named.
 */
fun PurchaseOrder.paymentMethods(): List<OrderPaymentMethod> {
    val methods = linkedMapOf<String, OrderPaymentMethod>()
    var inPerson = false
    fundings.filter { it.amount > 0 }.forEach { funding ->
        when (funding.source) {
            "payment" -> {
                val card = funding.payment?.card
                val key = if (card == null) "card" else "card:${card.brand}:${card.last4}"
                methods.putIfAbsent(key, OrderPaymentMethod.Card(card?.brand, card?.last4))
            }
            "giftCard" -> {
                val code = funding.giftCard?.giftCardCode.orEmpty()
                methods.putIfAbsent("giftCard:$code", OrderPaymentMethod.GiftCard(code.takeLast(4).ifEmpty { null }))
            }
            "external" -> inPerson = true
        }
    }
    items.forEach { item ->
        val product = item.fundedBy?.product ?: return@forEach
        val id = product.id?.raw ?: return@forEach
        val name = product.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
        methods.putIfAbsent("entitlement:$id", OrderPaymentMethod.Entitlement(id, name, productCardKind(product.typename)))
    }
    return methods.values.toList() + listOfNotNull(OrderPaymentMethod.InPerson.takeIf { inPerson })
}

/** The distinct shows or classes the order's lines booked, in line order. */
private fun PurchaseOrder.activityNames(): List<String> =
    items.mapNotNull { it.activity?.name?.takeIf(String::isNotBlank) ?: it.session?.activity?.name?.takeIf(String::isNotBlank) }
        .distinct()

private fun PurchaseOrder.itemNames(copy: OrderTitleCopy, lines: List<PurchaseOrder.Item> = items): List<String> =
    lines.map { item ->
        // A rate sold in sets already names its size ("Pair"); "2× Pair" would count twice.
        if (item.quantity > 1 && (item.price?.quantityStep ?: 1) <= 1) copy.quantity(item.quantity, item.name) else item.name
    }

/**
 * What a product row is called: what it bought ("10 Class Package", "2× Hoodie") — its product
 * lines when it has any, else every line.
 */
fun PurchaseOrder.productTitle(copy: OrderTitleCopy): String {
    val products = items.filter { it.kind == "product" || (it.kind == null && it.product != null) }
    return copy.list(itemNames(copy, products.ifEmpty { items }))
}

/** What a session row is called: the show or class it booked, else the session's own name, else its lines. */
fun PurchaseOrder.sessionTitle(copy: OrderTitleCopy): String {
    val activities = activityNames()
    if (activities.isNotEmpty()) return copy.list(activities)
    firstSession?.name?.takeIf(String::isNotBlank)?.let { return it }
    return copy.list(itemNames(copy))
}

/** A physical line the business has not handed over yet. */
val PurchaseOrder.awaitingPickup: Boolean
    get() = status != "cancelled" && items.any { it.fulfillment != null && !it.fulfillment.fulfilled }

/**
 * The tags a row carries — only problems: money still owed (never on a cancelled order, whose
 * balance is no longer asked for), a pending or cancelled order, merchandise not yet picked up.
 */
val PurchaseOrder.tags: List<OrderTag>
    get() = buildList {
        if (balanceDue > 0 && status != "cancelled") add(OrderTag.BalanceDue)
        when (status) {
            "pending" -> add(OrderTag.Pending)
            "cancelled" -> add(OrderTag.Cancelled)
        }
        if (awaitingPickup) add(OrderTag.AwaitingPickup)
    }

/** The receipt, for the row's tap and menu; a pending checkout has none yet. */
val PurchaseOrder.receiptUrl: String?
    get() = receipt?.url?.takeIf { status != "pending" }

/** The Orders screen's Type filter: every order, the ones that booked something, or the ones that bought something. */
enum class OrderKindFilter(
    /** `Me.orders` / `Participant.purchases`'s `kinds` argument; null for every order. */
    val kinds: List<String>?,
) {
    Any(null),
    Bookings(listOf("session", "service")),
    Products(listOf("product")),
    ;

    /** A products list draws every order as what it bought, a booking's among them. */
    val productsOnly: Boolean get() = this == Products
}

/** The Purchases screen's Type filter over what a person holds. */
enum class HeldKindFilter {
    Any,
    Passes,
    Memberships,
    GiftCards,
    ;

    fun matches(kind: ProductCardKind): Boolean = when (this) {
        Any -> true
        Passes -> kind == ProductCardKind.Pass
        Memberships -> kind == ProductCardKind.Membership
        GiftCards -> kind == ProductCardKind.GiftCard
    }
}

/**
 * Whether a held pass, membership or gift card matches the Purchases screen's search: its name,
 * its business's, or a gift card's last four (with or without the dots). Blank matches everything.
 */
fun heldMatches(query: String, name: String, businessName: String?, giftCardCode: String?): Boolean {
    val needle = query.trim().removePrefix("••••").trim()
    if (needle.isEmpty()) return true
    return name.contains(needle, ignoreCase = true) ||
        businessName?.contains(needle, ignoreCase = true) == true ||
        giftCardCode?.takeLast(4)?.contains(needle, ignoreCase = true) == true
}
