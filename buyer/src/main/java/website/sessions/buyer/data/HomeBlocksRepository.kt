package website.sessions.buyer.data

import kotlinx.serialization.Serializable
import website.sessions.core.social.SocialLink
import website.sessions.core.social.SocialLinks
import website.sessions.core.graphql.GraphQlClient
import website.sessions.core.graphql.GraphQlConnection
import website.sessions.core.graphql.cached
import website.sessions.core.graphql.execute
import website.sessions.buyer.ui.account.AboutTags

// region Domain

/** A staff member a `staffCarousel` references by id. */
data class HomeStaffMember(val id: String, val name: String, val bio: String?, val imageUrl: String?)

/** An activity an `activityCarousel` references by id. */
data class HomeActivity(val id: String, val name: String, val description: String?, val coverImageUrl: String?)

/** One review card for the `reviews` block. */
data class HomeReview(
    val id: String,
    val authorName: String,
    val authorAvatarUrl: String?,
    val rating: Int,
    val body: String?,
    /** The business's public reply, when it wrote one. */
    val response: String?,
)

/**
 * What happens to the test bookings at a business in test mode, which its Test mode sheet says:
 * `BusinessStripe.testRecordClearing`, the rule `sessions-tempo`'s `testMode.clear` follows. The
 * web's `testModeClearingOf`, iOS's `TestModeClearing`.
 */
enum class TestModeClearing {
    /** An agent sandbox or end-to-end fixture, deleted whole a day or two after it was made. */
    Deleted,

    /**
     * Nothing clears them: a sample, or a business that has never started payments setup (it may
     * only run free classes, for real).
     */
    Kept,

    /**
     * A customer's own business that has started payments setup: test bookings, sign-ups and
     * purchases are cleared a week after they're made.
     */
    Cleared,
    ;

    companion object {
        /**
         * From `BusinessStripe.testRecordClearing` as the wire sends it. An answer without it says the
         * records stay, which the job never breaks.
         */
        fun of(testRecordClearing: String?): TestModeClearing = when (testRecordClearing) {
            "deleted" -> Deleted
            "cleared" -> Cleared
            else -> Kept
        }
    }
}

/**
 * The profile header's self-explaining tag: an example business, a sample (shown to its own team),
 * a private business (only its team and the people it lets in reach it), or a business whose
 * payments are in test mode. An example wins (it is always in test mode, and "Example" says more),
 * then a sample, then private (whose sheet says when its payments are in test mode too); none, no
 * tag. iOS's `HomeStatusTag`.
 */
enum class HomeStatusTag {
    Demo,
    Sample,
    Private,
    TestMode,
    ;

    companion object {
        fun of(isDemo: Boolean, isSample: Boolean = false, isPrivate: Boolean = false, isTestMode: Boolean): HomeStatusTag? = when {
            isDemo -> Demo
            isSample -> Sample
            isPrivate -> Private
            isTestMode -> TestMode
            else -> null
        }

        /** `Business.kind` as the wire sends it: a demo is a `showcase`. */
        fun isDemo(kind: String?): Boolean = kind == "showcase"

        /** `Business.kind` as the wire sends it: a sample is a `sample` (read as `standard` outside its team). */
        fun isSample(kind: String?): Boolean = kind == "sample"

        /** `BusinessPublicChannel.privacy` as the wire sends it: `private` or `public`. */
        fun isPrivate(privacy: String?): Boolean = privacy == "private"

        /** `BusinessStripe.paymentsMode` as the wire sends it. */
        fun isTestMode(paymentsMode: String?): Boolean = paymentsMode == "test"

        /**
         * Whether the viewer (the businesses they work at; null signed out)
         * is on [businessId]'s team: the Test mode sheet adds how to go live
         * for them, as the web's public page does.
         */
        fun viewerIsOnTeam(viewerBusinessIds: List<String>?, businessId: String?): Boolean =
            businessId != null && viewerBusinessIds?.contains(businessId) == true
    }
}

/**
 * The business's configured home page plus the live records the blocks read.
 * [blocks] is what the server sent (hidden ones included); render
 * [renderedBlocks].
 */
data class HomePage(
    val businessName: String,
    val primaryLocationName: String?,
    val currencyCode: String,
    /** The business's customer phone number, offered on its location card. */
    val phone: String? = null,
    val blocks: List<HomePageBlock>,
    val staff: List<HomeStaffMember>,
    val activities: List<HomeActivity>,
    /** Empty when the business has no reviews — the block then renders nothing. */
    val reviews: List<HomeReview>,
    val reviewCount: Int,
    val reviewAverage: Double?,
    val socialLinks: List<SocialLink>,
    /** Whether the lead-capture block can record a subscription at all. */
    val emailMarketingCollecting: Boolean,
    val emailMarketingDescriptor: String?,
    /** The platform Mapbox token (root `services.mapBox.token`), for the location block's map. */
    val mapboxToken: String? = null,
    /** `channels.public.locationPages`: the business turned per-location pages on. */
    val locationPages: Boolean = false,
    /** Every location, the primary flagged, for the switcher and a following location block. */
    val locations: List<PublicLocation> = emptyList(),
    /**
     * The location the buyer picked in the switcher, or null for "All
     * locations". Set with [atLocation]; ignored while [hasLocationPages] is false.
     */
    val selectedLocationId: String? = null,
    /** `Business.highlights`, known values only, in the business's order (the `highlights` block). */
    val highlights: List<AboutTag> = emptyList(),
    /** `Business.amenities`, known values only (the `amenities` block). */
    val amenities: List<AboutTag> = emptyList(),
    /** The visible policies, in the business's order: Home's footer links. */
    val policies: List<PolicyLink> = emptyList(),
    /** The business's public page on the web (`url.go`), linked from Home's footer. */
    val publicPageUrl: String? = null,
    /** `Business.kind` is `showcase`: an example business, where nothing is charged. */
    val isDemo: Boolean = false,
    /** `Business.kind` is `sample`: built to hand to its owner. Only its team reads it as one. */
    val isSample: Boolean = false,
    /**
     * `Business.stripe.paymentsMode` is `test`. Everyone sees the tag, as everyone sees "Demo": a
     * customer sent a test-mode link has to know that what they book isn't real.
     */
    val isTestMode: Boolean = false,
    /**
     * `Business.channels.public.privacy` is `private`: only its team, and the people it lets in,
     * can open it, so whoever is looking has been let in and the tag says why nobody else can.
     */
    val isPrivate: Boolean = false,
    /** The viewer is on the business's team: the Test mode sheet adds how to go live, Private's how to go public. */
    val viewerIsOnTeam: Boolean = false,
    /** What happens to the business's test bookings, which its Test mode sheet says. */
    val testModeClearing: TestModeClearing = TestModeClearing.Kept,
) {
    /** The profile header's tag beside the mark, which explains itself in a sheet (the web's `HeroHelpTag`). */
    val statusTag: HomeStatusTag?
        get() = HomeStatusTag.of(isDemo = isDemo, isSample = isSample, isPrivate = isPrivate, isTestMode = isTestMode)

    /**
     * The locations the `locations` block lists: on a location's page only
     * that one (the switcher already says there are others), else every one.
     */
    val coveredLocations: List<PublicLocation>
        get() = currentLocation?.let(::listOf) ?: locations

    /** Per-location pages are on and there are two or more locations: the switcher shows. */
    val hasLocationPages: Boolean
        get() = locationPagesActive(locationPages, locations)

    /** The selected location; null on "All locations" and while per-location pages are off. */
    val currentLocation: PublicLocation?
        get() = currentPublicLocation(locationPages, locations, selectedLocationId)

    /** The name the hero's location line shows: the selected location, else the primary (else the first). */
    val heroLocationName: String?
        get() = featuredPublicLocation(currentLocation, locations)?.name?.takeIf { it.isNotBlank() }
            ?: primaryLocationName

    /**
     * The street beside the place in the hero's switcher line, as the web's
     * `Hero` place line. At a selected location, its street's first part
     * ("100 Harbour St"), else its full address. A business with one page
     * for all of it (a brand's single-studio franchise, whose switcher lists
     * the brand's other businesses) keeps its primary location's address, as
     * a hero without a switcher does, unless the operator wrote a
     * subheadline. Null on the all-locations page of a business with
     * per-location pages.
     */
    val heroStreet: String?
        get() {
            currentLocation?.let { return streetLine(it.street) ?: it.address.takeIf { address -> address.isNotBlank() } }
            if (hasLocationPages) return null
            val subheadline = renderedBlocks.firstOrNull { it.kind == HomeBlockKind.Hero }?.hero?.subheadline
            if (!subheadline.isNullOrEmpty()) return null
            return featuredPublicLocation(null, locations)?.address?.trim()?.takeIf { it.isNotBlank() }
        }

    /** This page as the buyer sees it at [locationId] (null: all locations). */
    fun atLocation(locationId: String?): HomePage =
        if (locationId == selectedLocationId) this else copy(selectedLocationId = locationId)

    /**
     * The visible blocks in order or, for a business that never configured
     * the builder, the web's default page: hero → schedule → reviews. On
     * per-location pages, a block scoped to other locations is left out and a
     * location block left on the primary follows the selected location.
     */
    val renderedBlocks: List<HomePageBlock>
        get() {
            val rendered = renderedBlocks(blocks)
            val active = hasLocationPages
            if (!active) return rendered
            val current = currentLocation
            return rendered
                .filter { blockShowsAtLocation(it, current?.id, active) }
                .map { followCurrentLocation(it, current) }
        }

    companion object {
        fun renderedBlocks(blocks: List<HomePageBlock>): List<HomePageBlock> {
            val visible = blocks.filter { it.visible }
            if (visible.isNotEmpty()) return visible
            return listOf(
                HomePageBlock(id = "hero", kind = HomeBlockKind.Hero),
                HomePageBlock(id = "schedule", kind = HomeBlockKind.Schedule),
                HomePageBlock(id = "reviews", kind = HomeBlockKind.Reviews, reviews = ReviewsBlockConfig()),
            )
        }
    }
}

/** What a lead-capture submission came back with. */
sealed interface LeadSubscribeResult {
    data object Subscribed : LeadSubscribeResult

    /** [message] is the server's own wording when it gave one. */
    data class Failed(val message: String?) : LeadSubscribeResult
}

// endregion

// region Wire

@Serializable internal data class HomeImageRefDto(val url: String? = null, val thumbhash: String? = null)

@Serializable internal data class HomeStaffNameDto(val full: String = "")

@Serializable internal data class HomeStaffDto(
    val id: String,
    val name: HomeStaffNameDto = HomeStaffNameDto(),
    val bio: String? = null,
    val profileImage: HomeImageRefDto? = null,
)

@Serializable internal data class HomeActivityDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val coverImage: HomeImageRefDto? = null,
)

@Serializable internal data class HomeReviewAuthorDto(val name: String = "", val avatar: HomeImageRefDto? = null)

@Serializable internal data class HomeReviewResponseDto(val body: String? = null)

@Serializable internal data class HomeReviewDto(
    val id: String,
    val rating: Int = 0,
    val body: String? = null,
    val author: HomeReviewAuthorDto = HomeReviewAuthorDto(),
    val response: HomeReviewResponseDto? = null,
)

@Serializable internal data class HomeReviewSummaryDto(val count: Int = 0, val average: Double? = null)

@Serializable internal data class HomeLocationDto(
    val id: String = "",
    val name: String? = null,
    val slug: String = "",
    val isPrimary: Boolean = false,
    val address: String? = null,
    val addressStreet: String? = null,
    val addressCity: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val description: String? = null,
    val hours: List<WeeklyHoursDay>? = null,
)

@Serializable internal data class HomeCurrencyDto(val currency: String? = null)

@Serializable internal data class HomeEmailMarketingDto(val collecting: Boolean = false, val descriptor: String? = null)

@Serializable internal data class HomePublicChannelDto(
    val homePageBlocks: List<HomePageBlock> = emptyList(),
    val locationPages: Boolean = false,
    /** `private` or `public`; optional so a kept answer from before it still decodes. */
    val privacy: String? = null,
)

@Serializable internal data class HomeChannelsDto(val public: HomePublicChannelDto? = null)

@Serializable internal data class HomeContactDto(val phone: String? = null)

@Serializable internal data class HomeStripeDto(
    val paymentsMode: String? = null,
    /** What the Test mode sheet says happens to test bookings: `deleted`, `cleared`, `kept`. */
    val testRecordClearing: String? = null,
)

@Serializable internal data class HomeBusinessDto(
    val id: String? = null,
    val name: String = "",
    val localization: HomeCurrencyDto = HomeCurrencyDto(),
    val contact: HomeContactDto? = null,
    val emailMarketing: HomeEmailMarketingDto = HomeEmailMarketingDto(),
    /** `showcase` for a live demo; optional so a kept answer from before it still decodes. */
    val kind: String? = null,
    val stripe: HomeStripeDto? = null,
    val channels: HomeChannelsDto? = null,
    val staffMembers: GraphQlConnection<HomeStaffDto> = GraphQlConnection(),
    val activities: GraphQlConnection<HomeActivityDto> = GraphQlConnection(),
    val reviewSummary: HomeReviewSummaryDto = HomeReviewSummaryDto(),
    val reviews: GraphQlConnection<HomeReviewDto> = GraphQlConnection(),
    val metadata: List<MetadataEntryDto> = emptyList(),
    val locations: GraphQlConnection<HomeLocationDto> = GraphQlConnection(),
    val highlights: List<String> = emptyList(),
    val amenities: List<String> = emptyList(),
    val calendar: HomeCalendarDto? = null,
    val url: HomeUrlDto? = null,
    val policies: PoliciesDto = PoliciesDto(),
)

@Serializable internal data class HomeCalendarDto(val url: String? = null, val googleUrl: String? = null)

@Serializable internal data class HomeUrlDto(val go: String? = null)

@Serializable internal data class HomeBlocksPageData(
    val business: HomeBusinessDto? = null,
    val services: HomeServicesDto? = null,
    /** Null signed out. */
    val me: HomeViewerDto? = null,
)

@Serializable internal data class HomeViewerDto(val businesses: List<HomeViewerBusinessDto> = emptyList())

@Serializable internal data class HomeViewerBusinessDto(val id: String)

@Serializable internal data class HomeMapBoxDto(val token: String? = null)

@Serializable internal data class HomeServicesDto(val mapBox: HomeMapBoxDto? = null)

@Serializable private data class HomeBlocksHandleVars(val handle: String)

@Serializable private data class SubscribeVars(val email: String, val name: String?, val botChallengeToken: String?)

@Serializable internal data class SubscribeErrorDto(val field: String? = null, val message: String = "")

@Serializable internal data class SubscribeResultDto(val subscribed: Boolean = false, val errors: List<SubscribeErrorDto> = emptyList())

@Serializable internal data class SubscribeData(val subscribeToMarketingEmails: SubscribeResultDto? = null)

// endregion

/**
 * Loads the home page blocks for the app's business, and records a
 * lead-capture subscription. The subscription is business-scoped on the
 * server (`context.business` is pinned to the page's own handle), so it goes
 * to that business's `/@handle/api/graphql` through [businessClient].
 */
class HomeBlocksRepository(
    private val client: GraphQlClient,
    private val businessClient: (handle: String) -> GraphQlClient,
) {
    suspend fun page(handle: String): HomePage =
        client.execute<HomeBlocksHandleVars, HomeBlocksPageData>(
            HomeBlocksDocuments.PAGE_NAME,
            HomeBlocksDocuments.PAGE,
            HomeBlocksHandleVars(handle),
            cacheResponse = true,
        ).toPage()

    /**
     * The page [page] last loaded for [handle], from the response cache — what
     * Home draws at once on a later launch while the fresh page loads.
     */
    fun cachedPage(handle: String): HomePage? =
        client.cached<HomeBlocksHandleVars, HomeBlocksPageData>(HomeBlocksDocuments.PAGE_NAME, HomeBlocksHandleVars(handle))
            ?.let { runCatching { it.toPage() }.getOrNull() }

    private fun HomeBlocksPageData.toPage(): HomePage {
        val business = this.business ?: error("Business not found")
        val page = business.toDomain()
        return page.copy(
            mapboxToken = services?.mapBox?.token?.takeIf { it.isNotBlank() },
            // Everyone sees "Test mode", as on the web; the team also gets how to go live.
            viewerIsOnTeam = HomeStatusTag.viewerIsOnTeam(me?.businesses?.map { it.id }, business.id),
        )
    }

    suspend fun subscribe(handle: String, email: String, name: String?, botChallengeToken: String?): LeadSubscribeResult {
        val data: SubscribeData = businessClient(handle).execute(
            HomeBlocksDocuments.SUBSCRIBE_NAME,
            HomeBlocksDocuments.SUBSCRIBE,
            SubscribeVars(email = email, name = name, botChallengeToken = botChallengeToken),
        )
        val result = data.subscribeToMarketingEmails ?: return LeadSubscribeResult.Failed(null)
        result.errors.firstOrNull()?.let { return LeadSubscribeResult.Failed(it.message.takeIf { m -> m.isNotBlank() }) }
        return if (result.subscribed) LeadSubscribeResult.Subscribed else LeadSubscribeResult.Failed(null)
    }
}

internal fun HomeBusinessDto.toDomain(): HomePage = HomePage(
    businessName = name,
    primaryLocationName = (locations.nodes.firstOrNull { it.isPrimary } ?: locations.nodes.firstOrNull())
        ?.name?.takeIf { it.isNotBlank() },
    currencyCode = localization.currency?.takeIf { it.isNotBlank() } ?: "USD",
    phone = contact?.phone?.takeIf { it.isNotBlank() },
    blocks = channels?.public?.homePageBlocks.orEmpty(),
    staff = staffMembers.nodes.map { HomeStaffMember(it.id, it.name.full, it.bio, it.profileImage?.url) },
    activities = activities.nodes.map { HomeActivity(it.id, it.name, it.description, it.coverImage?.url) },
    reviews = if (reviewSummary.count > 0) {
        reviews.nodes.map {
            HomeReview(
                id = it.id,
                authorName = it.author.name,
                authorAvatarUrl = it.author.avatar?.url,
                rating = it.rating,
                body = it.body?.takeIf { body -> body.isNotBlank() },
                response = it.response?.body?.takeIf { body -> body.isNotBlank() },
            )
        }
    } else {
        emptyList()
    },
    reviewCount = reviewSummary.count,
    reviewAverage = reviewSummary.average,
    socialLinks = homeSocialLinks(metadata),
    emailMarketingCollecting = emailMarketing.collecting,
    emailMarketingDescriptor = emailMarketing.descriptor?.takeIf { it.isNotBlank() },
    isDemo = HomeStatusTag.isDemo(kind),
    isSample = HomeStatusTag.isSample(kind),
    isTestMode = HomeStatusTag.isTestMode(stripe?.paymentsMode),
    isPrivate = HomeStatusTag.isPrivate(channels?.public?.privacy),
    testModeClearing = TestModeClearing.of(stripe?.testRecordClearing),
    locationPages = channels?.public?.locationPages ?: false,
    highlights = AboutMapping.tags(highlights, AboutTags.highlights),
    amenities = AboutMapping.tags(amenities, AboutTags.amenities),
    policies = AboutMapping.links(policies.blocks),
    publicPageUrl = url?.go?.takeIf { it.isNotBlank() },
    locations = locations.nodes.filter { it.id.isNotBlank() }.map {
        PublicLocation(
            id = it.id,
            name = it.name.orEmpty(),
            slug = it.slug,
            address = it.address.orEmpty(),
            city = it.addressCity,
            street = it.addressStreet,
            latitude = it.latitude,
            longitude = it.longitude,
            description = it.description,
            hours = it.hours,
            isPrimary = it.isPrimary,
        )
    },
)

/**
 * `sessions.social.*` metadata → social links. Metadata stores handles and
 * paths, so the URL comes from the shared port of the web's `socialLinkHref`.
 */
internal fun homeSocialLinks(metadata: List<MetadataEntryDto>): List<SocialLink> =
    SocialLinks.items(metadata.map { it.name to it.values })
