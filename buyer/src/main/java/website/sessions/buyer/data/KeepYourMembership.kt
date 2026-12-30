package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.Id
import java.time.Instant

/**
 * A member's move to Sessions at one studio (`keepYourMembership`): the memberships that move,
 * when Sessions first charges each, and the card that will pay. Null from the server when nothing
 * on the viewer's account moves with the business. The web's `KeepYourMembershipPageModel` and
 * iPhone read the same documents.
 */
data class KeepYourMembership(
    val businessName: String,
    val sourcePlatform: SourcePlatform,
    /** The card on file at the studio; null when none moved over. */
    val card: Card?,
    val memberships: List<Membership>,
) {
    enum class SourcePlatform { Mindbody, MarianaTek, Other }

    data class Card(
        val brand: String?,
        val last4: String?,
        val expMonth: Int?,
        val expYear: Int?,
        /** It passed its $0 check and can be billed. */
        val verified: Boolean,
        /** The check ran and the card was refused. */
        val refused: Boolean,
    )

    data class Membership(
        val id: Id,
        val name: String,
        /** The first charge on Sessions: the member's own next bill date. */
        val firstChargeAt: Instant?,
        /** In minor units of [currency]. */
        val amount: Int?,
        val currency: String?,
        /** Billing has already moved to Sessions. */
        val onSessions: Boolean,
    )

    /** What the card step leads with. */
    enum class Lead { Keep, Update, Add }

    val lead: Lead
        get() = when {
            card == null -> Lead.Add
            card.refused -> Lead.Update
            else -> Lead.Keep
        }

    /** The earliest first charge among the memberships still to move: the done state's date. */
    val firstCharge: Instant?
        get() = memberships.filter { !it.onSessions }.mapNotNull { it.firstChargeAt }.minOrNull()
}

/** The SetupIntent a new card is collected against, on the studio's own Stripe account. */
data class KeepYourMembershipCardIntent(
    val clientSecret: String,
    val stripeAccountId: String?,
    val publishableKey: String,
) {
    /** `seti_123_secret_abc` → `seti_123`: a SetupIntent's id leads its secret. */
    val setupIntentId: String
        get() = setupIntentIdFrom(clientSecret)

    companion object {
        fun setupIntentIdFrom(clientSecret: String): String {
            val index = clientSecret.indexOf("_secret_")
            return if (index == -1) clientSecret else clientSecret.substring(0, index)
        }
    }
}

/** The documents, as the web's `keep-your-membership/graphql`. */
internal object KeepYourMembershipDocuments {
    // Repeated per document, as the web's are: documents can't share a fragment.
    private const val KEEP_YOUR_MEMBERSHIP_FIELDS = """
        businessName
        sourcePlatform
        card { brand last4 expMonth expYear verified refused }
        memberships { id name firstChargeAt amount currency onSessions }
    """

    const val QUERY_NAME = "KeepYourMembership"
    val QUERY = """
        query KeepYourMembership(${'$'}business: ID!) {
          keepYourMembership(business: ${'$'}business) {
            $KEEP_YOUR_MEMBERSHIP_FIELDS
          }
        }
    """

    const val PREPARE_NAME = "PrepareKeepYourMembershipCard"
    val PREPARE = """
        mutation PrepareKeepYourMembershipCard(${'$'}business: ID!) {
          prepareKeepYourMembershipCard(business: ${'$'}business) {
            clientSecret
            stripeAccountId
            publishableKey
            errors { field message }
          }
        }
    """

    const val COMPLETE_NAME = "CompleteKeepYourMembershipCard"
    val COMPLETE = """
        mutation CompleteKeepYourMembershipCard(${'$'}business: ID!, ${'$'}setupIntent: ID!) {
          completeKeepYourMembershipCard(business: ${'$'}business, setupIntent: ${'$'}setupIntent) {
            keepYourMembership {
              $KEEP_YOUR_MEMBERSHIP_FIELDS
            }
            errors { field message }
          }
        }
    """
}

@Serializable private data class KeepBusinessVars(val business: String)
@Serializable private data class KeepCompleteVars(val business: String, val setupIntent: String)

@Serializable internal data class KeepYourMembershipDto(
    val businessName: String,
    val sourcePlatform: String,
    val card: KeepYourMembershipCardDto? = null,
    val memberships: List<KeepYourMembershipMembershipDto> = emptyList(),
) {
    fun toDomain() = KeepYourMembership(
        businessName = businessName,
        sourcePlatform = when (sourcePlatform) {
            "mindbody" -> KeepYourMembership.SourcePlatform.Mindbody
            "marianatek" -> KeepYourMembership.SourcePlatform.MarianaTek
            else -> KeepYourMembership.SourcePlatform.Other
        },
        card = card?.let { KeepYourMembership.Card(it.brand, it.last4, it.expMonth, it.expYear, it.verified, it.refused) },
        memberships = memberships.map {
            KeepYourMembership.Membership(
                id = Id(it.id),
                name = it.name,
                firstChargeAt = it.firstChargeAt?.let { iso -> runCatching { Instant.parse(iso) }.getOrNull() },
                amount = it.amount,
                currency = it.currency,
                onSessions = it.onSessions,
            )
        },
    )
}

@Serializable internal data class KeepYourMembershipCardDto(
    val brand: String? = null,
    val last4: String? = null,
    val expMonth: Int? = null,
    val expYear: Int? = null,
    val verified: Boolean = false,
    val refused: Boolean = false,
)

@Serializable internal data class KeepYourMembershipMembershipDto(
    val id: String,
    val name: String,
    val firstChargeAt: String? = null,
    val amount: Int? = null,
    val currency: String? = null,
    val onSessions: Boolean = false,
)

@Serializable private data class KeepYourMembershipData(val keepYourMembership: KeepYourMembershipDto? = null)

@Serializable private data class PrepareKeepCardData(val prepareKeepYourMembershipCard: PrepareKeepCardPayload)
@Serializable private data class PrepareKeepCardPayload(
    val clientSecret: String? = null,
    val stripeAccountId: String? = null,
    val publishableKey: String? = null,
    val errors: List<OperationError> = emptyList(),
)

@Serializable private data class CompleteKeepCardData(val completeKeepYourMembershipCard: CompleteKeepCardPayload)
@Serializable private data class CompleteKeepCardPayload(
    val keepYourMembership: KeepYourMembershipDto? = null,
    val errors: List<OperationError> = emptyList(),
)

/**
 * The Keep your membership step's reads and writes, on the public API. Keeping the card that moved
 * over is a confirmation only (it is already on file at the studio), so it sends nothing; a
 * different card is a SetupIntent on the studio's account ([prepareCard]) that [completeCard]
 * then puts on file.
 */
class KeepYourMembershipRepository(private val client: GraphQlClient) {
    /** The viewer's move at [business], or null when nothing on their account moves with it. */
    suspend fun load(business: Id): KeepYourMembership? {
        val data: KeepYourMembershipData = client.execute(
            KeepYourMembershipDocuments.QUERY_NAME, KeepYourMembershipDocuments.QUERY, KeepBusinessVars(business.raw),
        )
        return data.keepYourMembership?.toDomain()
    }

    /** The SetupIntent to collect a new card against; throws [OperationException] when refused. */
    suspend fun prepareCard(business: Id): KeepYourMembershipCardIntent {
        val data: PrepareKeepCardData = client.execute(
            KeepYourMembershipDocuments.PREPARE_NAME, KeepYourMembershipDocuments.PREPARE, KeepBusinessVars(business.raw),
        )
        val payload = data.prepareKeepYourMembershipCard
        if (payload.errors.isNotEmpty()) throw OperationException(payload.errors)
        val secret = payload.clientSecret ?: error("No SetupIntent")
        val key = payload.publishableKey ?: error("No publishable key")
        return KeepYourMembershipCardIntent(secret, payload.stripeAccountId, key)
    }

    /** Puts the card Stripe confirmed on file; the move as it now stands (null if the server sent none). */
    suspend fun completeCard(business: Id, setupIntentId: String): KeepYourMembership? {
        val data: CompleteKeepCardData = client.execute(
            KeepYourMembershipDocuments.COMPLETE_NAME,
            KeepYourMembershipDocuments.COMPLETE,
            KeepCompleteVars(business.raw, setupIntentId),
        )
        val payload = data.completeKeepYourMembershipCard
        if (payload.errors.isNotEmpty()) throw OperationException(payload.errors)
        return payload.keepYourMembership?.toDomain()
    }
}
