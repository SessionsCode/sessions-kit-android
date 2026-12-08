package website.sessions.core.orders

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlPageInfo
import website.sessions.core.model.Id

/**
 * One order — one checkout — as every orders list reads it: the buyer's Purchases (`me.orders`)
 * and a customer's in the Business app (`participant.purchases`). Both documents select the same
 * fields, the web's `OrderListItemOrder`:
 *
 * ```graphql
 * id status total balanceDue currency placedAt receipt { url }
 * buyer { participant { business { id name brand { icon { url thumbhash } colors { accent { value } } } } } }
 * fundings { id source amount payment { id card { brand last4 } } giftCard { id giftCardCode } }
 * items {
 *   id kind name quantity price { quantityStep } fulfillment { fulfilled }
 *   activity { id name business { … } }
 *   product { __typename id name featuredImage { url thumbhash } business { … } }
 *   fundedBy { id product { __typename id name } }
 *   session { id name startAt location { id name } activity { id name }
 *             staff { id staffMember { id name { full } profileImage { url thumbhash } } } }
 * }
 * ```
 */
@Serializable
data class PurchaseOrder(
    val id: Id,
    /** `pending`, `completed` or `cancelled`. */
    val status: String = "completed",
    val total: Int = 0,
    val balanceDue: Int = 0,
    val currency: String = "CAD",
    /** ISO 8601. */
    val placedAt: String,
    val receipt: Receipt? = null,
    val buyer: Buyer? = null,
    val fundings: List<Funding> = emptyList(),
    val items: List<Item> = emptyList(),
) {
    @Serializable data class Receipt(val url: String)
    @Serializable data class Image(val url: String? = null, val thumbhash: String? = null)
    @Serializable data class Buyer(val participant: Participant? = null)
    @Serializable data class Participant(val business: Business? = null)
    @Serializable data class Business(val id: Id, val name: String, val brand: Brand? = null)
    @Serializable data class Brand(val icon: Image? = null, val colors: Colors? = null)
    @Serializable data class Colors(val accent: Accent? = null)
    @Serializable data class Accent(val value: String? = null)

    @Serializable
    data class Funding(
        val source: String,
        val amount: Int = 0,
        val payment: Payment? = null,
        val giftCard: GiftCard? = null,
    )
    @Serializable data class Payment(val card: Card? = null)
    @Serializable data class Card(val brand: String? = null, val last4: String? = null)
    @Serializable data class GiftCard(val giftCardCode: String? = null)

    @Serializable
    data class Item(
        /** `session`, `product`, `service`, `entry`, `fee`… */
        val kind: String? = null,
        val name: String,
        val quantity: Int = 1,
        val price: Price? = null,
        val fulfillment: Fulfillment? = null,
        val activity: Activity? = null,
        val product: Product? = null,
        val fundedBy: FundedBy? = null,
        val session: Session? = null,
    )
    @Serializable data class Price(val quantityStep: Int = 1)
    @Serializable data class Fulfillment(val fulfilled: Boolean = false)
    @Serializable data class Activity(val id: Id? = null, val name: String? = null, val business: Business? = null)

    @Serializable
    data class Product(
        @SerialName("__typename") val typename: String? = null,
        val id: Id? = null,
        val name: String? = null,
        val featuredImage: Image? = null,
        val business: Business? = null,
    )
    @Serializable data class FundedBy(val product: Product? = null)

    @Serializable
    data class Session(
        val id: Id,
        val name: String? = null,
        /** ISO 8601. */
        val startAt: String? = null,
        val location: Location? = null,
        val activity: Activity? = null,
        val staff: List<Staff> = emptyList(),
    )
    @Serializable data class Location(val name: String? = null)
    @Serializable data class Staff(val staffMember: StaffMember? = null)
    @Serializable data class StaffMember(val name: PersonName? = null, val profileImage: Image? = null)
    @Serializable data class PersonName(val full: String? = null)
}

/** One page of a `PurchaseConnection`. */
@Serializable
data class PurchaseOrderConnection(
    val pageInfo: GraphQlPageInfo = GraphQlPageInfo(),
    val nodes: List<PurchaseOrder> = emptyList(),
)
