package website.sessions.buyer.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import website.sessions.core.graphql.EmptyVariables
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.OperationError
import website.sessions.core.graphql.execute
import website.sessions.core.model.EntityRef
import website.sessions.core.model.Id
import java.time.Instant

/**
 * Documents for writing, updating and deleting a review, transcribed from the
 * web's `BusinessPublicReviewsViewerQuery`, `AccountReviewsPageQuery` and the
 * `AddReview` / `UpdateReview` / `DeleteReview` mutations (the same documents
 * as the iOS `ReviewOperations.swift`).
 */
internal object ReviewDocuments {
    const val VIEWER_NAME = "BusinessReviewsViewer"
    val VIEWER = """
        query BusinessReviewsViewer(${'$'}handle: String!) {
          business(handle: ${'$'}handle) {
            id
            name
            brand { icon { url thumbhash } }
            viewerCanReview
            viewerReview { id rating body language }
          }
        }
    """

    const val MINE_NAME = "MyReviews"
    val MINE = """
        query MyReviews {
          me {
            user {
              id
              reviews {
                id
                rating
                body
                language
                status
                createdAt
                business {
                  id
                  handle
                  name
                  brand { icon { url thumbhash } }
                }
                staff {
                  id
                  name { full }
                  profileImage { url thumbhash }
                }
                response { body at }
              }
            }
          }
        }
    """

    const val ADD_NAME = "AddReview"
    val ADD = """
        mutation AddReview(
          ${'$'}target: ReviewTargetInput!
          ${'$'}session: EntityRef
          ${'$'}rating: Int!
          ${'$'}body: String
          ${'$'}language: String
        ) {
          addReview(
            target: ${'$'}target
            session: ${'$'}session
            rating: ${'$'}rating
            body: ${'$'}body
            language: ${'$'}language
          ) {
            review {
              id
              rating
              body
              language
              status
            }
            errors {
              field
              message
            }
          }
        }
    """

    const val UPDATE_NAME = "UpdateReview"
    val UPDATE = """
        mutation UpdateReview(
          ${'$'}review: EntityRef!
          ${'$'}rating: Int!
          ${'$'}body: String
          ${'$'}language: String
        ) {
          updateReview(
            review: ${'$'}review
            rating: ${'$'}rating
            body: ${'$'}body
            language: ${'$'}language
          ) {
            review {
              id
              rating
              body
              language
            }
            errors {
              field
              message
            }
          }
        }
    """

    const val DELETE_NAME = "DeleteReview"
    val DELETE = """
        mutation DeleteReview(${'$'}review: EntityRef!) {
          deleteReview(review: ${'$'}review) {
            deletedReviewId
            errors {
              field
              message
            }
          }
        }
    """
}

/** The viewer's existing review of a target, which puts the sheet into update mode. */
data class ExistingReview(val id: Id, val rating: Int, val body: String?, val language: String?)

/** One thing the viewer can review — a business or a staff member — the web's `ReviewTarget`. */
data class ReviewTarget(
    val kind: Kind,
    val id: Id,
    val name: String,
    /** The staff member's photo, or the business's icon. */
    val imageUrl: String?,
    /** The business a staff member works at, for "Ana at Studio North". */
    val businessName: String?,
    val existingReview: ExistingReview?,
) {
    enum class Kind { Business, Staff }
}

/** The viewer's way into the sheet for one business. Null when there's none. */
sealed interface ReviewEntry {
    data object Write : ReviewEntry
    data class Update(val review: ExistingReview) : ReviewEntry
}

/** What the viewer may do about one business's reviews, plus its sheet header. */
data class ReviewViewer(val target: ReviewTarget, val entry: ReviewEntry?)

/** One of the buyer's own reviews. */
data class MyReview(
    val id: Id,
    val rating: Int,
    val body: String?,
    val language: String?,
    val status: String,
    val createdAt: Instant,
    val businessHandle: String?,
    val businessName: String,
    val staffName: String?,
    val response: String?,
    val target: ReviewTarget,
) {
    val targetName: String get() = staffName ?: businessName
}

/** A review write the server refused, carrying its (localized) reason. */
class ReviewRefused(message: String) : Exception(message)

@Serializable internal data class ReviewImageDto(val url: String? = null, val thumbhash: String? = null)

@Serializable internal data class ReviewBrandDto(val icon: ReviewImageDto? = null)

@Serializable internal data class ViewerReviewDto(val id: Id, val rating: Int, val body: String? = null, val language: String? = null)

@Serializable internal data class ReviewsViewerBusinessDto(
    val id: Id,
    val name: String,
    val brand: ReviewBrandDto? = null,
    val viewerCanReview: Boolean = false,
    val viewerReview: ViewerReviewDto? = null,
)

@Serializable internal data class ReviewsViewerData(val business: ReviewsViewerBusinessDto? = null)

@Serializable private data class ReviewsHandleVars(val handle: String)

@Serializable internal data class MyReviewBusinessDto(val id: Id, val handle: String? = null, val name: String, val brand: ReviewBrandDto? = null)

@Serializable internal data class MyReviewStaffNameDto(val full: String)

@Serializable internal data class MyReviewStaffDto(val id: Id, val name: MyReviewStaffNameDto, val profileImage: ReviewImageDto? = null)

@Serializable internal data class MyReviewResponseDto(val body: String)

@Serializable internal data class MyReviewDto(
    val id: Id,
    val rating: Int,
    val body: String? = null,
    val language: String? = null,
    val status: String = "published",
    @Contextual val createdAt: Instant,
    val business: MyReviewBusinessDto,
    val staff: MyReviewStaffDto? = null,
    val response: MyReviewResponseDto? = null,
)

@Serializable internal data class MyReviewsUserDto(val id: Id, val reviews: List<MyReviewDto> = emptyList())

@Serializable internal data class MyReviewsMeDto(val user: MyReviewsUserDto? = null)

@Serializable internal data class MyReviewsData(val me: MyReviewsMeDto? = null)

/** Exactly one of [business] or [staff]; the other is left out of the JSON. */
@Serializable internal data class ReviewTargetInput(val business: EntityRef? = null, val staff: EntityRef? = null)

@Serializable private data class AddReviewVars(
    val target: ReviewTargetInput,
    val session: EntityRef?,
    val rating: Int,
    val body: String?,
    val language: String?,
)

@Serializable private data class UpdateReviewVars(
    val review: EntityRef,
    val rating: Int,
    val body: String?,
    val language: String?,
)

@Serializable private data class DeleteReviewVars(val review: EntityRef)

@Serializable internal data class ReviewIdDto(val id: Id)

@Serializable internal data class ReviewPayloadDto(val review: ReviewIdDto? = null, val errors: List<OperationError> = emptyList())

@Serializable internal data class AddReviewData(val addReview: ReviewPayloadDto)

@Serializable internal data class UpdateReviewData(val updateReview: ReviewPayloadDto)

@Serializable internal data class DeleteReviewPayloadDto(val deletedReviewId: Id? = null, val errors: List<OperationError> = emptyList())

@Serializable internal data class DeleteReviewData(val deleteReview: DeleteReviewPayloadDto)

/** Write, update and delete reviews, and read what the viewer has written. */
class ReviewsRepository(private val client: GraphQlClient) {

    private val _changes = MutableStateFlow(0)

    /**
     * Bumped after every review published, updated or deleted, so whatever
     * shows one (a home reviews block, the "My reviews" list) can refetch.
     */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    /** The viewer's review state for one business; null when the business isn't found. */
    suspend fun viewer(handle: String): ReviewViewer? {
        val data: ReviewsViewerData = client.execute(ReviewDocuments.VIEWER_NAME, ReviewDocuments.VIEWER, ReviewsHandleVars(handle))
        val business = data.business ?: return null
        val existing = business.viewerReview?.let { ExistingReview(it.id, it.rating, it.body, it.language) }
        val entry = when {
            existing != null -> ReviewEntry.Update(existing)
            business.viewerCanReview -> ReviewEntry.Write
            else -> null
        }
        return ReviewViewer(
            target = ReviewTarget(
                kind = ReviewTarget.Kind.Business,
                id = business.id,
                name = business.name,
                imageUrl = business.brand?.icon?.url,
                businessName = null,
                existingReview = existing,
            ),
            entry = entry,
        )
    }

    /** Every review the buyer wrote, newest first; only [businessHandle]'s when given. */
    suspend fun mine(businessHandle: String?): List<MyReview> {
        val data: MyReviewsData = client.execute(ReviewDocuments.MINE_NAME, ReviewDocuments.MINE, EmptyVariables())
        return data.me?.user?.reviews.orEmpty()
            .filter { businessHandle == null || it.business.handle == businessHandle }
            .map { review ->
                val staff = review.staff
                MyReview(
                    id = review.id,
                    rating = review.rating,
                    body = review.body,
                    language = review.language,
                    status = review.status,
                    createdAt = review.createdAt,
                    businessHandle = review.business.handle,
                    businessName = review.business.name,
                    staffName = staff?.name?.full,
                    response = review.response?.body,
                    target = ReviewTarget(
                        kind = if (staff != null) ReviewTarget.Kind.Staff else ReviewTarget.Kind.Business,
                        id = staff?.id ?: review.business.id,
                        name = staff?.name?.full ?: review.business.name,
                        imageUrl = if (staff != null) staff.profileImage?.url else review.business.brand?.icon?.url,
                        businessName = review.business.name,
                        existingReview = ExistingReview(review.id, review.rating, review.body, review.language),
                    ),
                )
            }
    }

    /** Publishes a new review; throws [ReviewRefused] with the server's reason. */
    suspend fun add(target: ReviewTarget, sessionId: Id?, rating: Int, body: String?, language: String?) {
        val ref = EntityRef(target.id)
        val data: AddReviewData = client.execute(
            ReviewDocuments.ADD_NAME,
            ReviewDocuments.ADD,
            AddReviewVars(
                target = if (target.kind == ReviewTarget.Kind.Staff) ReviewTargetInput(staff = ref) else ReviewTargetInput(business = ref),
                session = sessionId?.let(::EntityRef),
                rating = rating,
                body = body,
                language = language,
            ),
        )
        data.addReview.errors.firstOrNull()?.let { throw ReviewRefused(it.message) }
        _changes.value += 1
    }

    /** Updates the viewer's review; throws [ReviewRefused] with the server's reason. */
    suspend fun update(reviewId: Id, rating: Int, body: String?, language: String?) {
        val data: UpdateReviewData = client.execute(
            ReviewDocuments.UPDATE_NAME,
            ReviewDocuments.UPDATE,
            UpdateReviewVars(EntityRef(reviewId), rating, body, language),
        )
        data.updateReview.errors.firstOrNull()?.let { throw ReviewRefused(it.message) }
        _changes.value += 1
    }

    /** Deletes the viewer's review; throws [ReviewRefused] with the server's reason. */
    suspend fun delete(reviewId: Id) {
        val data: DeleteReviewData = client.execute(ReviewDocuments.DELETE_NAME, ReviewDocuments.DELETE, DeleteReviewVars(EntityRef(reviewId)))
        data.deleteReview.errors.firstOrNull()?.let { throw ReviewRefused(it.message) }
        _changes.value += 1
    }
}
