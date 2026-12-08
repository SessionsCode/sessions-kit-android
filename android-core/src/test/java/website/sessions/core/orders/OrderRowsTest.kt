package website.sessions.core.orders

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import website.sessions.core.design.ProductCardKind
import website.sessions.core.model.Id

/** How an order row reads an order — the same answers as the web's `OrderListItem` helpers. */
class OrderRowsTest {
    private val copy = object : OrderTitleCopy {
        override fun quantity(quantity: Int, name: String) = "$quantity× $name"
        override fun list(items: List<String>) = items.joinToString(", ")
    }

    private fun order(
        status: String = "completed",
        balanceDue: Int = 0,
        fundings: List<PurchaseOrder.Funding> = emptyList(),
        items: List<PurchaseOrder.Item>,
    ) = PurchaseOrder(
        id = Id("order_1"),
        status = status,
        total = 4500,
        balanceDue = balanceDue,
        placedAt = "2026-12-03T15:00:00Z",
        receipt = PurchaseOrder.Receipt("/receipts/order_1.pdf"),
        fundings = fundings,
        items = items,
    )

    private val pass = PurchaseOrder.Item(
        kind = "product",
        name = "10 Class Package",
        product = PurchaseOrder.Product(typename = "Pass", id = Id("pass_1"), name = "10 Class Package"),
    )
    private val hoodie = PurchaseOrder.Item(
        kind = "product",
        name = "Hoodie",
        quantity = 2,
        fulfillment = PurchaseOrder.Fulfillment(fulfilled = false),
        product = PurchaseOrder.Product(typename = "PhysicalProduct", id = Id("hoodie"), name = "Hoodie"),
    )
    private val yoga = PurchaseOrder.Item(
        kind = "session",
        name = "Drop-in",
        activity = PurchaseOrder.Activity(Id("act_1"), "Hot Yoga"),
        session = PurchaseOrder.Session(Id("sess_1"), startAt = "2026-12-04T13:00:00Z"),
        fundedBy = PurchaseOrder.FundedBy(PurchaseOrder.Product(typename = "Membership", id = Id("mem_1"), name = "Unlimited")),
    )

    @Test
    fun productTitleNamesWhatWasBoughtWithQuantities() {
        assertEquals("10 Class Package, 2× Hoodie", order(items = listOf(pass, hoodie)).productTitle(copy))
    }

    @Test
    fun productTitleSkipsTheSessionLinesOfAMixedOrder() {
        assertEquals("2× Hoodie", order(items = listOf(yoga, hoodie)).productTitle(copy))
    }

    @Test
    fun aRateSoldInSetsIsNotCountedTwice() {
        val pair = hoodie.copy(name = "Pair", price = PurchaseOrder.Price(quantityStep = 2), fulfillment = null)
        assertEquals("Pair", order(items = listOf(pair)).productTitle(copy))
    }

    @Test
    fun sessionTitleIsTheClassElseTheSessionsName() {
        assertEquals("Hot Yoga", order(items = listOf(yoga.copy(name = "Last Call", quantity = 2))).sessionTitle(copy))
        val unnamed = yoga.copy(activity = null, session = PurchaseOrder.Session(Id("sess_2"), name = "Open Gym"))
        assertEquals("Open Gym", order(items = listOf(unnamed)).sessionTitle(copy))
    }

    @Test
    fun theOrdersTypeFilterAsksForBookingsOrProducts() {
        assertNull(OrderKindFilter.Any.kinds)
        assertEquals(listOf("session", "service"), OrderKindFilter.Bookings.kinds)
        assertEquals(listOf("product"), OrderKindFilter.Products.kinds)
        assertEquals(true, OrderKindFilter.Products.productsOnly)
        assertEquals(false, OrderKindFilter.Bookings.productsOnly)
    }

    @Test
    fun thePurchasesTypeFilterMatchesItsKind() {
        assertEquals(true, HeldKindFilter.Any.matches(ProductCardKind.GiftCard))
        assertEquals(true, HeldKindFilter.Passes.matches(ProductCardKind.Pass))
        assertEquals(false, HeldKindFilter.Passes.matches(ProductCardKind.Membership))
        assertEquals(true, HeldKindFilter.GiftCards.matches(ProductCardKind.GiftCard))
    }

    @Test
    fun purchasesSearchNameBusinessAndAGiftCardsLastFour() {
        assertEquals(true, heldMatches("  ", "10 Class Package", null, null))
        assertEquals(true, heldMatches("class", "10 Class Package", null, null))
        assertEquals(true, heldMatches("harbour", "Unlimited", "Harbour Yoga Downtown", null))
        assertEquals(true, heldMatches("abcd", "Gift card", null, "GIFT-1234-ABCD"))
        assertEquals(true, heldMatches("•••• ABCD", "Gift card", null, "GIFT-1234-ABCD"))
        // Only the last four, as the row shows it: the rest of the code is not searched.
        assertEquals(false, heldMatches("1234", "Gift card", null, "GIFT-1234-ABCD"))
        assertEquals(false, heldMatches("pilates", "10 Class Package", "Harbour Yoga Downtown", null))
    }

    @Test
    fun anOrderThatBookedASessionIsASessionRowExceptOnAProductsList() {
        assertEquals(OrderRowKind.Session, order(items = listOf(yoga)).rowKind())
        assertEquals(OrderRowKind.Product, order(items = listOf(yoga)).rowKind(productsOnly = true))
        assertEquals(OrderRowKind.Product, order(items = listOf(pass)).rowKind())
    }

    @Test
    fun paymentMethodsInTheOrderTheMoneyCameEachOnce() {
        val paid = order(
            items = listOf(yoga, pass),
            fundings = listOf(
                PurchaseOrder.Funding("payment", 3000, PurchaseOrder.Payment(PurchaseOrder.Card("visa", "4242"))),
                PurchaseOrder.Funding("payment", 500, PurchaseOrder.Payment(PurchaseOrder.Card("visa", "4242"))),
                PurchaseOrder.Funding("giftCard", 1000, giftCard = PurchaseOrder.GiftCard("GIFT-ABCD-1234")),
                PurchaseOrder.Funding("external", 500),
                // A write-off is not money.
                PurchaseOrder.Funding("writeOff", 200),
                PurchaseOrder.Funding("payment", 0, PurchaseOrder.Payment(PurchaseOrder.Card("amex", "0005"))),
            ),
        )
        assertEquals(
            listOf(
                OrderPaymentMethod.Card("visa", "4242"),
                OrderPaymentMethod.GiftCard("1234"),
                OrderPaymentMethod.Entitlement("mem_1", "Unlimited", ProductCardKind.Membership),
                OrderPaymentMethod.InPerson,
            ),
            paid.paymentMethods(),
        )
    }

    @Test
    fun onlyProblemsAreTagged() {
        assertEquals(emptyList<OrderTag>(), order(items = listOf(pass)).tags)
        assertEquals(listOf(OrderTag.BalanceDue), order(balanceDue = 4500, items = listOf(pass)).tags)
        assertEquals(listOf(OrderTag.Pending), order(status = "pending", items = listOf(pass)).tags)
        // A cancelled order's balance is no longer asked for, nor its pickup.
        assertEquals(listOf(OrderTag.Cancelled), order(status = "cancelled", balanceDue = 4500, items = listOf(hoodie)).tags)
        assertEquals(listOf(OrderTag.AwaitingPickup), order(items = listOf(hoodie)).tags)
    }

    @Test
    fun aPendingCheckoutHasNoReceipt() {
        assertEquals("/receipts/order_1.pdf", order(items = listOf(pass)).receiptUrl)
        assertNull(order(status = "pending", items = listOf(pass)).receiptUrl)
    }

    @Test
    fun artworkLeadsWithTheFirstProduct() {
        assertEquals(OrderArtwork.Product(pass.product!!), order(items = listOf(yoga, pass)).artwork)
        assertEquals(OrderArtwork.Business, order(items = listOf(PurchaseOrder.Item(kind = "fee", name = "Late cancel"))).artwork)
        assertEquals(ProductCardKind.GiftCard, productCardKind("GiftCard"))
        assertEquals(ProductCardKind.Other, productCardKind("PhysicalProduct"))
    }

    @Test
    fun decodesTheDocumentsShape() {
        val json = Json { ignoreUnknownKeys = true }
        val decoded = json.decodeFromString(
            PurchaseOrderConnection.serializer(),
            """
            {"pageInfo":{"endCursor":"c1","hasNextPage":true},"nodes":[{"id":"o1","status":"completed","total":100,
             "balanceDue":0,"currency":"cad","placedAt":"2026-12-03T15:00:00Z","receipt":null,
             "buyer":{"participant":{"business":{"id":"b1","name":"Harbour Yoga Downtown","brand":{"icon":null,"colors":{"accent":{"value":"#FF0066"}}}}}},
             "fundings":[{"id":"f1","source":"payment","amount":100,"payment":{"id":"p1","card":{"brand":"visa","last4":"4242"}},"giftCard":null}],
             "items":[{"id":"i1","kind":"product","name":"Hoodie","quantity":1,"price":null,"fulfillment":{"fulfilled":true},
               "activity":null,"product":{"__typename":"PhysicalProduct","id":"pp","name":"Hoodie","featuredImage":null,"business":null},
               "fundedBy":null,"session":null}]}]}
            """.trimIndent(),
        )
        assertEquals("c1", decoded.pageInfo.endCursor)
        assertEquals("Harbour Yoga Downtown", decoded.nodes.single().business?.name)
        assertEquals(listOf(OrderPaymentMethod.Card("visa", "4242")), decoded.nodes.single().paymentMethods())
    }
}
