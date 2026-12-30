package website.sessions.buyer.data

import website.sessions.core.design.SessionCoverImage
import website.sessions.core.design.SessionLinkCardData
import website.sessions.core.design.SessionLinkCardImage
import website.sessions.core.design.SessionLinkCardInstructor
import website.sessions.core.design.initials
import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.PurchaseGift
import website.sessions.core.design.BrandToken
import website.sessions.core.graphql.OperationError
import website.sessions.core.model.AdmissionAge
import website.sessions.core.model.BookingBill
import website.sessions.core.model.Id
import website.sessions.core.model.SeatAdditionBill
import website.sessions.core.model.MembershipHold
import website.sessions.core.social.SocialLink
import website.sessions.core.social.SocialLinks
import java.time.Instant
import website.sessions.core.vocabulary.Vocabulary
import website.sessions.core.vocabulary.VocabularyTerm

// region Reusable wire fragments
@Serializable internal data class UserDto(val id: Id, val name: PersonNameDto? = null, val email: String? = null)

/** `PersonName` — only `full` is public, and only `full` is rendered. */
@Serializable internal data class PersonNameDto(val full: String)

/** One `MetadataEntry`: a namespaced key and its ordered values. */
@Serializable data class MetadataEntryDto(val name: String, val values: List<String> = emptyList())

@Serializable internal data class LocalizationDto(val timezone: String? = null, val currency: String? = null)
@Serializable internal data class GoUrlDto(val go: String? = null)
@Serializable internal data class CalendarDto(val url: String? = null, val googleUrl: String? = null)
@Serializable internal data class ImageUrlDto(val url: String? = null, val thumbhash: String? = null)
@Serializable internal data class IdConnNode(val id: Id)
@Serializable internal data class IdConn(val nodes: List<IdConnNode> = emptyList())
@Serializable internal data class CheckoutDto(val clientSecret: String, val stripeAccountId: String? = null)
@Serializable internal data class BusinessHandleDto(val handle: String? = null, val name: String? = null)

@Serializable
internal data class BrandDto(
    val colorScheme: String? = null,
    val theming: List<BrandToken> = emptyList(),
    val icon: ImageUrlDto? = null,
)

internal fun BrandDto?.toBrandTheme(): BrandTheme {
    val scheme = if (this?.colorScheme == "dark") BrandColorScheme.Dark else BrandColorScheme.Light
    return BrandTheme(scheme, this?.theming ?: emptyList())
}
// endregion

// region MeSummary
@Serializable internal data class MeSummaryData(val me: MeUserWrap? = null)
@Serializable internal data class MeUserWrap(val user: MeSummaryUserDto? = null)
@Serializable internal data class MeSummaryUserDto(
    val id: Id,
    val name: PersonNameDto? = null,
    val email: String? = null,
    val avatar: ImageDto? = null,
)
// endregion

// region Chrome
@Serializable internal data class ChromeData(
    val services: ServicesDto? = null,
    val inferredLocation: InferredLocationDto? = null,
    val business: ChromeBusinessDto? = null,
)
@Serializable internal data class ServicesDto(val stripe: StripeDto? = null, val botChallenge: BotChallengeDto? = null)
@Serializable internal data class StripeDto(val publishableKey: String? = null)
@Serializable internal data class ChromeBusinessDto(
    val id: Id,
    val handle: String,
    val name: String,
    val guestCheckoutEnabled: Boolean = false,
    val taxAddedAtCheckout: Boolean = false,
    val hasGiftCards: Boolean = false,
    /** Null on an answer kept from before it was asked: checkout then offers a discount code. */
    val hasDiscounts: Boolean? = null,
    val structures: List<String> = emptyList(),
    val activityTypes: List<String> = emptyList(),
    val localization: LocalizationDto? = null,
    val url: GoUrlDto? = null,
    val calendar: CalendarDto? = null,
    val brand: BrandDto? = null,
    val products: IdConn? = null,
    val challenges: IdConn? = null,
    val organization: ChromeOrganizationDto? = null,
)
@Serializable internal data class InferredLocationDto(val country: String? = null, val region: String? = null)
@Serializable internal data class ChromeOrganizationDto(
    val name: String,
    val handle: String,
    val businesses: List<ChromeOrganizationBusinessDto> = emptyList(),
)
@Serializable internal data class ChromeOrganizationBusinessDto(
    val id: Id,
    val name: String,
    val handle: String,
    val brand: ChromeOrganizationBrandDto? = null,
    val locations: ChromeOrganizationLocationsDto = ChromeOrganizationLocationsDto(),
)
@Serializable internal data class ChromeOrganizationBrandDto(val icon: ChromeOrganizationIconDto? = null)
@Serializable internal data class ChromeOrganizationIconDto(val url: String? = null)
@Serializable internal data class ChromeOrganizationLocationsDto(
    val totalCount: Int? = null,
    val edges: List<ChromeOrganizationEdgeDto> = emptyList(),
)
@Serializable internal data class ChromeOrganizationEdgeDto(val node: ChromeOrganizationLocationDto)
@Serializable internal data class ChromeOrganizationLocationDto(
    val addressCity: String? = null,
    val addressRegion: String? = null,
    val addressRegionName: String? = null,
    val addressCountry: String? = null,
)
// endregion

// region Business (schedule + products + locations)
@Serializable internal data class BusinessQueryData(val business: BusinessDto? = null)
@Serializable internal data class BusinessDto(
    val id: Id,
    val handle: String,
    val name: String,
    val localization: LocalizationDto? = null,
    val url: GoUrlDto? = null,
    val calendar: CalendarDto? = null,
    val brand: BrandDto? = null,
    val sessions: List<SessionRowDto> = emptyList(),
    val products: ProductConn? = null,
    val locations: LocationConn? = null,
    val channels: BusinessChannelsDto? = null,
    /** Whether the viewer can still buy intro offers here (none bought from the business yet). */
    val viewerEligibleForIntroOffers: Boolean = true,
    /** Photos for the shop's section headings, in section order (`shopSectionImages`). */
    val shopSectionImages: List<HomeBlockImage> = emptyList(),
    /** How the shop's section headings look: the home products block's style (`shopHeadingStyle`). */
    val shopHeadingStyle: ProductsGridHeadingStyle = ProductsGridHeadingStyle.Standard,
)
@Serializable internal data class BusinessChannelsDto(val public: BusinessPublicChannelDto? = null)
@Serializable internal data class BusinessPublicChannelDto(val locationPages: Boolean = false)
@Serializable internal data class ProductConn(val nodes: List<ProductDto> = emptyList())
@Serializable internal data class LocationConn(val nodes: List<LocationDto> = emptyList())

@Serializable internal data class SessionRowDto(
    val id: Id,
    /** Null for a session with no name of its own — it goes by its activity's. */
    val name: String? = null,
    @Contextual val startAt: Instant,
    @Contextual val endAt: Instant? = null,
    val cost: Int = 0,
    val activity: ActivityLiteDto? = null,
    val registration: DivisionRegistrationDto? = null,
    val location: LocationLiteDto? = null,
    val staff: List<StaffWrapDto> = emptyList(),
    /** `open`, `fewLeft`, `lastSpot` or `soldOut`: the row's room tag. */
    val availability: String? = null,
    /** The viewer's held place; a queued or offered one is [myWaitlistBooking]. */
    val myBooking: RowBookingDto? = null,
    val myWaitlistBooking: RowBookingDto? = null,
    /** Guests the viewer booked: one person each, maybe on a spot. */
    val myGuestBookings: List<RowGuestBookingDto> = emptyList(),
) {
    /** What the viewer's confirmed place holds, for the row's Booked tag. */
    val holding: ScheduleHolding
        get() {
            val booking = myBooking ?: return ScheduleHolding.None
            return ScheduleHolding(
                spotLabels = booking.spotLabels + myGuestBookings.mapNotNull { it.spot?.label },
                partySize = (booking.admissions ?: 1).coerceAtLeast(1) + myGuestBookings.size,
                seats = activity?.type?.let { Vocabulary.activityIsPerformance(it) },
            )
        }

    /**
     * The web's `hidesFromPublicCalendar`: a league's fixtures live on the
     * league page, and only a game individuals can still sign up for (a
     * drop-in) shows on the schedule.
     */
    val isHiddenLeagueFixture: Boolean
        get() = activity?.structure == "league" &&
            (registration?.status != "open" || registration?.restrictions?.individuals?.allowed != true)
}
@Serializable internal data class ActivityLiteDto(
    val id: Id,
    val name: String? = null,
    val description: String? = null,
    val structure: String? = null,
    /** The activity's type ("performance.theater"): a performance's spots are seats. */
    val type: String? = null,
    val isRecurring: Boolean = false,
    /** The activity's cover art: the schedule row's thumbnail. */
    val coverImage: ImageUrlDto? = null,
)
/** A list row's view of the viewer's place: enough for the session page's card to pick its state. */
@Serializable internal data class RowBookingDto(
    val id: Id,
    val status: String,
    val waitlistPosition: Int? = null,
    @Contextual val offeredAt: Instant? = null,
    /** Set once the door has checked the party in. */
    @Contextual val checkedInAt: Instant? = null,
    /** How many people the party admits. */
    val admissions: Int? = null,
    val spot: RowSpotDto? = null,
    /** Each of a party's tickets, with its own spot on a map. */
    val tickets: List<RowTicketDto> = emptyList(),
) {
    /** Its spots: each ticket's, else the booking's one. */
    val spotLabels: List<String>
        get() = tickets.mapNotNull { it.spot?.label }.ifEmpty { listOfNotNull(spot?.label) }

    fun toViewerBooking() = ViewerBooking(
        status.lowercase(),
        waitlistPosition,
        offered = offeredAt != null,
        checkedIn = checkedInAt != null,
    )
}
@Serializable internal data class RowSpotDto(val label: String? = null)
@Serializable internal data class RowTicketDto(val spot: RowSpotDto? = null)
@Serializable internal data class RowGuestBookingDto(val id: Id, val spot: RowSpotDto? = null)
@Serializable internal data class LocationLiteDto(val id: Id, val name: String? = null, val address: String? = null)
@Serializable internal data class StaffWrapDto(val staffMember: StaffMemberLiteDto? = null)
@Serializable internal data class StaffMemberLiteDto(
    val id: Id,
    val name: PersonNameDto,
    val initials: String? = null,
    val profileImage: ImageUrlDto? = null,
)

internal fun StaffMemberLiteDto.toStaffRef() = StaffRef(id, name.full, initials ?: initials(name.full), profileImage?.url)

internal fun SessionRowDto.toSchedule() = ScheduleSession(
    id = id,
    title = name ?: activity?.name.orEmpty(),
    activityName = activity?.name,
    description = activity?.description,
    startAt = startAt,
    endAt = endAt,
    locationName = location?.name,
    locationAddress = location?.address,
    instructors = staff.mapNotNull { it.staffMember }.map { it.toStaffRef() },
    costSubunits = cost,
    activityId = activity?.id,
    isRecurring = activity?.isRecurring ?: false,
    viewerBooking = (myBooking ?: myWaitlistBooking)?.toViewerBooking()?.takeIf { it.status != "cancelled" },
    locationId = location?.id,
    cover = SessionCoverImage.of(activity?.coverImage?.url, activity?.coverImage?.thumbhash),
    room = ScheduleRoom.of(availability, waitlistEnabled = registration?.waitlist?.enabled ?: false),
    holding = holding,
)

@Serializable internal data class ProductDto(
    @SerialName("__typename") val typename: String? = null,
    val id: Id,
    val name: String,
    val price: Int = 0,
    val effectivePrice: Int = 0,
    val visibility: String? = null,
    val description: String? = null,
    val stripePublishableKey: String? = null,
    val featuredImage: ImageUrlDto? = null,
    /** Its photos (`media`), the sheet's gallery after the featured one. */
    val media: List<ImageUrlDto>? = null,
    val purchasePageBlocks: List<PurchaseBlockDto> = emptyList(),
    val purchaseRules: PurchaseRulesDto? = null,
    val sessionCount: Int? = null,
    val expiration: ExpirationDto? = null,
    val clockStart: String? = null,
    val billingCycle: BillingCycleDto? = null,
    val minimumBillingIntervals: Int? = null,
    val sessionsAccumulate: Boolean? = null,
    val soldOut: Boolean? = null,
    val fulfillmentInstructions: String? = null,
    val sale: SaleDto? = null,
    val coveredActivities: List<CoveredActivityDto>? = null,
    val memberPrices: List<MemberPriceDto> = emptyList(),
    val challenges: List<IncludedChallengeDto> = emptyList(),
)
@Serializable internal data class PurchaseRulesDto(val gifting: String? = null, val introOffer: Boolean = false)
@Serializable internal data class SaleDto(@Contextual val endsAt: Instant? = null)
@Serializable internal data class IncludedChallengeDto(
    val id: Id,
    val name: String,
    val sessionCount: Int,
    @Contextual val endAt: Instant,
    val url: ResourceUrlDto,
    val leaderboardEnabled: Boolean = false,
    val leaderboardNameDisplay: String? = null,
)
@Serializable internal data class ResourceUrlDto(val go: String)
@Serializable internal data class CoveredActivityDto(val id: Id, val name: String)
@Serializable internal data class MemberPriceDto(
    val id: Id,
    val name: String,
    val amountMode: String? = null,
    val amount: Int = 0,
)
@Serializable internal data class PurchaseBlockDto(
    val id: Id,
    val kind: String? = null,
    val order: Int? = null,
    val required: Boolean = false,
    val config: JsonElement? = null,
)
@Serializable internal data class ExpirationDto(
    val after: ExpirationAfterDto? = null,
    @Contextual val at: Instant? = null,
)
@Serializable internal data class ExpirationAfterDto(val value: Int? = null, val unit: String? = null)
@Serializable internal data class BillingCycleDto(val interval: String? = null, val count: Int? = null)

internal fun ProductDto.toProduct(): Product {
    val kind = when (typename) {
        "Pass" -> ProductKind.Pass
        "Membership" -> ProductKind.Membership
        "GiftCard" -> ProductKind.GiftCard
        "PhysicalProduct" -> ProductKind.Physical
        else -> ProductKind.Other
    }
    return Product(
        id = id,
        kind = kind,
        name = name,
        description = description,
        imageUrl = featuredImage?.url,
        // Sized copies of one upload differ only in their query.
        galleryUrls = (media ?: emptyList()).mapNotNull { it.url }
            .filter { url -> url.substringBefore('?') != featuredImage?.url?.substringBefore('?') },
        mediaUrls = (media ?: emptyList()).mapNotNull { it.url },
        stripePublishableKey = stripePublishableKey,
        priceSubunits = price,
        effectivePriceSubunits = effectivePrice,
        sessionCount = sessionCount,
        billingInterval = billingCycle?.interval,
        billingCount = billingCycle?.count,
        minimumBillingIntervals = minimumBillingIntervals,
        introOffer = purchaseRules?.introOffer ?: false,
        sessionsAccumulate = sessionsAccumulate ?: false,
        soldOut = soldOut ?: false,
        expiresAfterValue = expiration?.after?.value,
        expiresAfterUnit = expiration?.after?.unit,
        expiryCountsFromFirstSession = clockStart == "firstSession",
        fulfillmentInstructions = fulfillmentInstructions,
        requiresRecurringConsent = kind == ProductKind.Membership && billingCycle != null,
        expiresAt = expiration?.at,
        saleEndsAt = sale?.endsAt,
        // The server sends only public activities and live member prices, so
        // nothing staff-only reaches the app.
        coveredActivities = coveredActivities?.map { it.name },
        memberPrices = memberPrices.mapNotNull { price ->
            val mode = when (price.amountMode) {
                "fixed" -> MemberPriceMode.Fixed
                "amountOff" -> MemberPriceMode.AmountOff
                "percentOff" -> MemberPriceMode.PercentOff
                else -> return@mapNotNull null
            }
            MemberPrice(price.name, mode, price.amount)
        },
        purchaseBlocks = purchasePageBlocks.map { it.toConfig() },
        gifting = Gifting.from(purchaseRules?.gifting),
        challenges = challenges.map {
            IncludedChallenge(
                it.name,
                it.sessionCount,
                it.endAt,
                it.url.go,
                asksForAlias = it.leaderboardEnabled && it.leaderboardNameDisplay == "ALIAS",
            )
        },
    )
}

@Serializable internal data class LocationDto(
    val id: Id,
    val name: String,
    /** Its page's URL segment (`/@handle/locations/<slug>`): Sessions Kit's `location`. */
    val slug: String? = null,
    val address: String? = null,
    val addressStreet: String? = null,
    val addressLine2: String? = null,
    val addressCity: String? = null,
    val addressRegion: String? = null,
    val addressPostalCode: String? = null,
    val addressCountry: String? = null,
)
// endregion

// region Session detail
@Serializable internal data class SessionDetailData(
    val services: HomeServicesDto? = null,
    val session: SessionDetailDto? = null,
)
@Serializable internal data class SessionDetailDto(
    val id: Id,
    /** Null when the session takes its activity's name. */
    val name: String? = null,
    val status: String? = null,
    @Contextual val startAt: Instant,
    @Contextual val endAt: Instant? = null,
    val cost: Int = 0,
    /** The admission bands on sale, for the price row's "From $25". */
    val prices: List<DetailPriceDto> = emptyList(),
    val url: GoUrlDto? = null,
    val activity: DetailActivityDto? = null,
    val location: DetailLocationDto? = null,
    val staff: List<DetailStaffDto> = emptyList(),
    val myBooking: MyBookingDto? = null,
    /** A queued or offered place, which `myBooking` leaves out. */
    val myWaitlistBooking: MyBookingDto? = null,
    /** The places the viewer booked for somebody else, each its own booking and order. */
    val myGuestBookings: List<GuestBookingDto> = emptyList(),
    val paymentResolution: PaymentResolutionDto? = null,
    val availability: String? = null,
    /** When cancelling stops being free; null when it never is (or the policy has no window). */
    @Contextual val freeCancellationUntil: Instant? = null,
    val calendar: CalendarDto? = null,
    val registration: DetailRegistrationDto? = null,
    val lineup: BillingLineupDto? = null,
    val metadata: List<MetadataEntryDto> = emptyList(),
    /** The Music app's playlist; its name comes on its own (`SessionPlaylistName`). */
    val playlist: SessionPlaylistDto? = null,
    /** The session's league fixture, when it is one. */
    val match: DetailMatchDto? = null,
)

@Serializable internal data class SessionPlaylistDto(
    val service: String? = null,
    val url: String? = null,
    val name: String? = null,
)
@Serializable internal data class SessionPlaylistNameData(val session: SessionPlaylistNameSessionDto? = null)
@Serializable internal data class SessionPlaylistNameSessionDto(val playlist: SessionPlaylistDto? = null)

/** A session's league fixture: just enough to know both sides are drawn. */
@Serializable internal data class DetailMatchDto(
    val homeCompetitor: DetailCompetitorDto? = null,
    val awayCompetitor: DetailCompetitorDto? = null,
)
@Serializable internal data class DetailCompetitorDto(val id: Id)
@Serializable data class BillingLineupDto(val presentation: String = "lineup", val sets: List<LineupSetDto> = emptyList())
@Serializable data class LineupSetDto(val id: Id, val headliner: Boolean = false, val artists: List<LineupArtistDto> = emptyList())
@Serializable data class LineupArtistImageDto(val url: String, val thumbhash: String? = null)
@Serializable data class LineupArtistDto(
    val id: Id,
    val name: String,
    val image: LineupArtistImageDto? = null,
    val metadata: List<MetadataEntryDto> = emptyList(),
)

internal fun BillingLineupDto.toBillingLineup() = Lineup(
    presentation = if (presentation == "cast") Lineup.Presentation.Cast else Lineup.Presentation.Lineup,
    sets = sets.map { set ->
        LineupSet(set.id, set.headliner, set.artists.map { LineupArtist(it.id, it.name, it.metadata.socialLinks(), it.image?.url) })
    },
)
@Serializable internal data class WaitlistFlagDto(val enabled: Boolean = false)
@Serializable internal data class DetailRegistrationDto(
    val waitlist: WaitlistFlagDto = WaitlistFlagDto(),
    val restrictions: DetailRestrictionsDto? = null,
)

/** A session's `registration { restrictions { age { minimumAge checkedAtDoor } } }`: the door age rule. */
@Serializable internal data class DetailRestrictionsDto(val age: DoorAgeDto? = null)
@Serializable internal data class DoorAgeDto(val minimumAge: Int? = null, val checkedAtDoor: Boolean = false)

@Serializable internal data class DetailActivityDto(
    val id: Id,
    val name: String? = null,
    val showtimeCount: Int? = null,
    val description: String? = null,
    val price: Int? = null,
    /** `ActivityType`: only a performance's booking is called "Get tickets". */
    val type: String? = null,
    /** `ActivityStructure`: with [type], what one admission is called. */
    val structure: String? = null,
    val isRecurring: Boolean = false,
    val url: GoUrlDto? = null,
    val individualRegistrationPriceTiers: List<DetailPriceTierDto> = emptyList(),
    val business: DetailBusinessDto? = null,
    val coverImage: DetailArtworkDto? = null,
    /** Portrait key art: whole in the page's band, and on the Share sheet's card. */
    val posterImage: DetailArtworkDto? = null,
)

/** An activity picture with its pixel size; [cardUrl] is sized for the Share sheet's card where the page doesn't load it. */
@Serializable internal data class DetailArtworkDto(
    val url: String? = null,
    val thumbhash: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val cardUrl: String? = null,
)

/** The business's brand, for the Share sheet's card: its scheme, its `--sessions-*` tokens and its icon. */
@Serializable internal data class DetailBrandDto(
    val colorScheme: String? = null,
    val theming: List<BrandToken> = emptyList(),
    val icon: ImageUrlDto? = null,
)
@Serializable internal data class DetailPriceDto(
    val selection: String,
    val onSale: Boolean,
    val effectiveAmount: Int,
    /** How many are bought at a time; `1` for a single ticket. */
    val quantityStep: Int = 1,
)
@Serializable internal data class DetailPriceTierDto(val priceCents: Int)
@Serializable internal data class DetailBusinessDto(
    val name: String? = null,
    val handle: String? = null,
    val taxAddedAtCheckout: Boolean = false,
    val localization: DetailLocalizationDto? = null,
    val brand: DetailBrandDto? = null,
    val stripe: BusinessStripeClearingDto? = null,
)

/** `BusinessStripe.testRecordClearing` as the wire sends it: `cleared`, `kept` or `deleted`. */
@Serializable internal data class BusinessStripeClearingDto(val testRecordClearing: String? = null)
@Serializable internal data class DetailLocalizationDto(val currency: String, val timezone: String? = null)
@Serializable internal data class DetailLocationDto(
    val id: Id,
    val name: String,
    val address: String? = null,
    val addressCity: String? = null,
    val addressRegion: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
)
@Serializable internal data class DetailStaffDto(
    val id: Id? = null,
    val role: String? = null,
    val staffMember: DetailStaffMemberDto? = null,
)
@Serializable internal data class DetailStaffMemberDto(
    val id: Id,
    val name: PersonNameDto,
    val initials: String? = null,
    val pronouns: String? = null,
    val bio: String? = null,
    val profileImage: ImageUrlDto? = null,
    val metadata: List<MetadataEntryDto> = emptyList(),
    val sessions: StaffSessionsConn? = null,
)
@Serializable internal data class StaffSessionsConn(val nodes: List<StaffSessionNodeDto> = emptyList())
@Serializable internal data class StaffSessionNodeDto(
    val id: Id,
    /** Null when the session takes its activity's name. */
    val name: String? = null,
    @Contextual val startAt: Instant,
    @Contextual val endAt: Instant? = null,
    val activity: ActivityLiteDto? = null,
)
@Serializable internal data class MyBookingDto(
    val id: Id,
    val admissions: Int = 1,
    val status: String,
    val waitlistPosition: Int? = null,
    @Contextual val offeredAt: Instant? = null,
    /** When it was booked, for "So far"; the waitlist booking doesn't ask. */
    @Contextual val createdAt: Instant? = null,
    val cancellationPreview: CancellationPreviewDto? = null,
    /**
     * This booking's own money paid and refunded: on a basket of classes, its lines' share, not
     * the whole order's. Null where it isn't asked (the waitlist booking).
     */
    val paidAmount: Int? = null,
    val refundedAmount: Int? = null,
    val items: List<BookingItemDto> = emptyList(),
    val purchase: PurchaseTotalDto? = null,
    /** Places a party added and paid for later; the waitlist booking doesn't ask. */
    val laterPurchases: List<PurchaseTotalDto> = emptyList(),
    /** The code the buyer reads out at the desk; null while it can't be read (a waitlist place). */
    val confirmationCode: String? = null,
    /** The held spot on a spot-map class; null without one. */
    val spot: SpotRefDto? = null,
)
/** A place the viewer booked for somebody else on the session. */
@Serializable internal data class GuestBookingDto(
    val id: Id,
    val status: String,
    @Contextual val createdAt: Instant? = null,
    val confirmationCode: String? = null,
    val participant: GuestParticipantDto? = null,
    val spot: SpotRefDto? = null,
    /** The place's own money, not the whole order's. */
    val paidAmount: Int? = null,
    val refundedAmount: Int? = null,
    val items: List<BookingItemDto> = emptyList(),
    val purchase: PurchaseTotalDto? = null,
) {
    /** What paid for the guest's place, read as the viewer's own booking's is. */
    fun payment(): BookingPayment = MyBookingDto(
        id = id,
        status = status,
        paidAmount = paidAmount,
        refundedAmount = refundedAmount,
        items = items,
        purchase = purchase,
    ).payment()
}
@Serializable internal data class GuestParticipantDto(val id: Id, val name: String? = null, val avatar: GuestAvatarDto? = null)
@Serializable internal data class GuestAvatarDto(val url: String? = null, val thumbhash: String? = null)

@Serializable data class RefundCardDto(val brand: String? = null, val last4: String? = null)
/** One `refundBreakdown` share; the card and gift card say which one, so two charges to one card read as one refund. */
@Serializable data class RefundRowDto(
    val amount: Int = 0,
    val source: String = "",
    val card: RefundCardDto? = null,
    val giftCardCode: String? = null,
)
@Serializable data class CancellationPreviewDto(
    val refundAmount: Int = 0,
    val penaltyAmount: Int = 0,
    val billedFeeAmount: Int = 0,
    val forfeitedCredits: Int = 0,
    val withinWindow: Boolean = false,
    val restoredCredits: Int = 0,
    val refundBreakdown: List<RefundRowDto> = emptyList(),
)

/**
 * The one reading of a `cancellationPreview`, for the session screen and the white label's
 * AppFunctions alike (public, with its DTOs, for that app module).
 */
fun CancellationPreviewDto.toModel() = CancellationPreview(
    refundAmount = refundAmount,
    penaltyAmount = penaltyAmount,
    billedFeeAmount = billedFeeAmount,
    forfeitedCredits = forfeitedCredits,
    withinWindow = withinWindow,
    restoredCredits = restoredCredits,
    restoresGiftCard = refundBreakdown.any { row -> row.source == "giftCard" && row.amount > 0 },
    refundSources = CancellationPreview.refundSources(
        refundBreakdown.map { row -> RefundShare(row.amount, row.source, row.card?.brand, row.card?.last4, row.giftCardCode) },
    ),
)
@Serializable internal data class FundedProductDto(val name: String? = null, val featuredImage: FundedProductImageDto? = null)
@Serializable internal data class FundedProductImageDto(val url: String? = null)
@Serializable internal data class PaidCardDto(val brand: String, val last4: String, val wallet: String? = null, val amount: Int = 0)
@Serializable internal data class FundedByDto(val id: Id, val kind: String, val product: FundedProductDto? = null)
@Serializable internal data class BookingItemDto(val id: Id, val fundedBy: FundedByDto? = null)
@Serializable internal data class FundingDto(val source: String = "", val amount: Int = 0)
@Serializable internal data class RefundAmountDto(val amount: Int = 0)

/** An order behind a booking; the money fields are absent where only the total is asked. */
@Serializable internal data class PurchaseTotalDto(
    val id: Id,
    val status: String? = null,
    val total: Int = 0,
    val balanceDue: Int = 0,
    val fundings: List<FundingDto> = emptyList(),
    val refunds: List<RefundAmountDto> = emptyList(),
    /** The cards that paid (`Purchase.cards`), for the payment card's "Visa •••• 4242". */
    val cards: List<PaidCardDto> = emptyList(),
    /** Its receipt, host-relative; asked only on the held place. */
    val receipt: ReceiptUrlDto? = null,
    /** The bill, asked only on the held place; null lines where it wasn't asked. */
    val discountTotal: Int = 0,
    val taxTotal: Int = 0,
    val tipTotal: Int = 0,
    val donationTotal: Int = 0,
    val taxBreakdown: List<BillTaxLineDto> = emptyList(),
    val items: List<BillItemDto>? = null,
)
@Serializable internal data class ReceiptUrlDto(val url: String)
@Serializable internal data class BillTaxLineDto(val jurisdiction: String, val amount: Int = 0, val ratePartsPerMillion: Int = 0)
@Serializable internal data class BillItemPriceDto(val quantityStep: Int? = null)
@Serializable internal data class BillItemSessionDto(val id: String)
@Serializable internal data class BillItemDto(
    val id: String,
    val name: String = "",
    val quantity: Int = 1,
    val unitAmount: Int = 0,
    val feeAmount: Int = 0,
    val feeName: String? = null,
    val entitlementCreditAmount: Int = 0,
    val price: BillItemPriceDto? = null,
    val session: BillItemSessionDto? = null,
)

/** What paid for the booking: every order's money, and the pass or membership a line was settled with. */
internal fun MyBookingDto.payment(sessionId: String? = null): BookingPayment = BookingPayment.of(
    orders = (listOfNotNull(purchase) + laterPurchases).map { order ->
        BookingPayment.Order(
            total = order.total,
            balanceDue = order.balanceDue,
            fundings = order.fundings.map { it.source to it.amount },
            refunded = order.refunds.sumOf { it.amount },
            cards = order.cards.map { PaidCard(it.brand, it.last4, it.wallet, it.amount) },
        )
    },
    credit = items.firstNotNullOfOrNull { it.fundedBy }?.let { funded ->
        val art = funded.product?.featuredImage?.url
        when (funded.kind) {
            "membership" -> BookingPayment.Credit(BookingPayment.Credit.Kind.Membership, funded.product?.name, art, funded.id)
            "pass" -> BookingPayment.Credit(BookingPayment.Credit.Kind.Pass, funded.product?.name, art, funded.id)
            else -> null
        }
    },
    hasItems = items.isNotEmpty(),
    // The receipt to open beside "Paid $X": the booking's own order's, else the first later one's.
    // A pending checkout has nothing to receipt.
    receiptUrl = (listOfNotNull(purchase) + laterPurchases).firstOrNull { it.status != "pending" && it.receipt != null }?.receipt?.url,
    // The bill, only for the viewer's own booking ([sessionId]): the web's account booking page
    // draws it, a guest's place doesn't. An order read without its lines has none to draw.
    billOrders = if (sessionId == null) emptyList() else (listOfNotNull(purchase) + laterPurchases).mapNotNull { order ->
        val lines = order.items ?: return@mapNotNull null
        BookingBill.Order(
            total = order.total,
            discountTotal = order.discountTotal,
            taxTotal = order.taxTotal,
            tipTotal = order.tipTotal,
            donationTotal = order.donationTotal,
            taxBreakdown = order.taxBreakdown.map { SeatAdditionBill.TaxLine(it.jurisdiction, it.amount, it.ratePartsPerMillion) },
            items = lines.map {
                BookingBill.Order.Item(
                    id = it.id,
                    name = it.name,
                    quantity = it.quantity,
                    unitAmount = it.unitAmount,
                    feeAmount = it.feeAmount,
                    feeName = it.feeName,
                    entitlementCreditAmount = it.entitlementCreditAmount,
                    quantityStep = it.price?.quantityStep ?: 1,
                    sessionId = it.session?.id,
                )
            },
        )
    },
    sessionId = sessionId,
    paid = paidAmount,
    refunded = refundedAmount,
)
@Serializable internal data class PaymentResolutionDto(
    val covered: Boolean = false,
    val cost: Int = 0,
    val passesForSale: Boolean = false,
    val options: List<PaymentOptionDto> = emptyList(),
) {
    /** The viewer's own pass or membership that pays, first in the server's order. */
    fun credit(): PaymentCredit? = options.firstNotNullOfOrNull { option ->
        val product = when (option.typename) {
            "PassPaymentOption" -> option.pass
            "MembershipPaymentOption" -> option.membership
            else -> null
        }
        product?.name?.trim()?.takeIf { it.isNotEmpty() }?.let {
            PaymentCredit(it, option.purchase?.sessionsRemaining, isMembership = option.typename == "MembershipPaymentOption")
        }
    }

    /** A pass to buy here: said by the server, or offered to buy. */
    fun sellsPasses(): Boolean = passesForSale || options.any { it.typename == "BuyPassPaymentOption" }
}
@Serializable internal data class PaymentOptionDto(
    @SerialName("__typename") val typename: String? = null,
    val purchase: PaymentPurchaseDto? = null,
    val membership: NamedCountDto? = null,
    val pass: NamedCountDto? = null,
    /** Set on `CardPaymentOption` only. */
    val stripePublishableKey: String? = null,
)
@Serializable internal data class PaymentPurchaseDto(
    val id: Id,
    val sessionsRemaining: Int? = null,
    val sessionsUsed: Int? = null,
    val guestSessionsRemaining: Int? = null,
)
@Serializable internal data class NamedCountDto(val id: Id, val name: String? = null, val sessionCount: Int? = null)

/** A show's whole run, or a repeating class's page; the web's `slots.productionLink`. */
private fun DetailActivityDto.otherDates(): SessionOtherDates? {
    val name = name.orEmpty()
    val go = url?.go?.takeIf { it.isNotBlank() }
    return when {
        // A one-off has no other nights to go to.
        type != null && Vocabulary.activitySaysTickets(type) ->
            if (showtimeCount != null && showtimeCount <= 1) null else SessionOtherDates.Performances(id, name)
        isRecurring && go != null -> SessionOtherDates.Dates(name, go)
        else -> null
    }
}

/** What one admission of an activity is called, the unit its price is per: the web's `admission`. */
internal fun priceUnit(type: String?, structure: String?): PriceUnit =
    when (Vocabulary.resolve(listOfNotNull(structure), listOfNotNull(type)).admission) {
        VocabularyTerm.Ticket -> PriceUnit.Ticket
        VocabularyTerm.Player -> PriceUnit.Player
        else -> PriceUnit.Person
    }

internal fun SessionDetailDto.toDetail(): SessionDetail {
    return SessionDetail(
        id = id,
        activityType = activity?.type,
        showtimeCount = activity?.showtimeCount,
        title = name ?: activity?.name.orEmpty(),
        description = activity?.description,
        coverImageUrl = activity?.coverImage?.url,
        coverThumbHash = activity?.coverImage?.thumbhash,
        posterImageUrl = activity?.posterImage?.url,
        posterThumbHash = activity?.posterImage?.thumbhash,
        price = PriceFacts(
            // Each priced per person; a group rate only counts when nothing is sold singly.
            tickets = prices.filter { it.selection == "chosen" && it.onSale }.map { QuotableTicket(it.effectiveAmount, it.quantityStep) },
            tierPrice = activity?.individualRegistrationPriceTiers?.firstOrNull()?.priceCents,
            listPrice = activity?.price ?: cost,
            taxAddedAtCheckout = activity?.business?.taxAddedAtCheckout ?: false,
            currency = activity?.business?.localization?.currency ?: "CAD",
            saysTickets = Vocabulary.activitySaysTickets(activity?.type),
            unit = priceUnit(activity?.type, activity?.structure),
        ),
        status = status,
        startAt = startAt,
        endAt = endAt,
        costSubunits = paymentResolution?.cost ?: cost,
        covered = paymentResolution?.covered ?: false,
        goUrl = url?.go,
        shareCard = shareCard(),
        otherDates = activity?.otherDates(),
        location = location?.let { LocationDetail(it.id, it.name, it.address, it.latitude, it.longitude) },
        instructors = staff.mapNotNull { assignment -> assignment.staffMember?.toStaffDetail(assignment.role) },
        availability = availability,
        freeCancellationUntil = freeCancellationUntil,
        testBooking = TestBookingFate.of(activity?.business?.stripe?.testRecordClearing),
        admissionAge = registration?.restrictions?.age.let { AdmissionAge.of(it?.minimumAge, it?.checkedAtDoor == true) },
        waitlistEnabled = registration?.waitlist?.enabled ?: false,
        lineup = lineup?.toBillingLineup()?.takeIf { it.sets.isNotEmpty() },
        trailer = VideoLink.trailer(metadata),
        metadata = MetadataTile.tiles(metadata),
        playlist = playlist?.let { SessionPlaylist.of(it.service, it.url) },
        calendarUrl = calendar?.url,
        googleCalendarUrl = calendar?.googleUrl,
        isLeagueFixture = match?.homeCompetitor != null && match.awayCompetitor != null,
        // `myBooking` is a held place; a queued or offered one is `myWaitlistBooking`.
        myBooking = (myBooking ?: myWaitlistBooking)?.let {
            MyBooking(
                id = it.id,
                admissions = it.admissions,
                status = it.status,
                waitlistPosition = it.waitlistPosition,
                offeredAt = it.offeredAt,
                bookedAt = it.createdAt,
                cancellationPreview = it.cancellationPreview?.toModel(),
                purchaseTotal = it.purchase?.total,
                fundedByMembership = it.items.any { item -> item.fundedBy?.kind == "membership" },
                payment = it.payment(sessionId = id.toString()),
                confirmationCode = it.confirmationCode?.takeIf { code -> code.isNotBlank() },
                spotLabel = it.spot?.label?.takeIf { label -> label.isNotBlank() },
            )
        },
        // A guest with no name is an unnamed ticket, counted in the "Added" step's "2 guests"; a
        // cancelled one has no place left to show.
        guests = myGuestBookings.mapNotNull { guest ->
            if (guest.status == "cancelled") return@mapNotNull null
            BookedGuest(
                id = guest.id,
                name = guest.participant?.name?.takeIf { it.isNotBlank() },
                avatarUrl = guest.participant?.avatar?.url,
                spotId = guest.spot?.id,
                spotLabel = guest.spot?.label?.takeIf { it.isNotBlank() },
                payment = guest.payment(),
                confirmationCode = guest.confirmationCode?.takeIf { it.isNotBlank() },
            )
        },
        paymentOptions = paymentResolution?.options.orEmpty().mapNotNull { it.toPaymentOption() },
        credit = paymentResolution?.credit(),
        passesForSale = paymentResolution?.sellsPasses() ?: false,
        cardPublishableKey = paymentResolution?.options.orEmpty()
            .firstOrNull { it.typename == "CardPaymentOption" }?.stripePublishableKey,
    )
}

/**
 * The session's link-preview card, worked out as the og-image worker works it
 * out: the business's brand icon, name and handle, the session's name (else
 * its activity's), its date, time and venue in the business's language and on
 * its clock, its staff, and the activity's artwork. Null until the business is
 * known.
 */
private fun SessionDetailDto.shareCard(): SessionLinkCardData? {
    val business = activity?.business ?: return null
    val businessName = business.name ?: return null
    // The cover, staff photos and icon are the files the page itself loads, so the card's are cache hits.
    fun DetailArtworkDto.cardImage(url: String?) = url?.let { SessionLinkCardImage(it, width, height) }
    return SessionLinkCardData.of(
        businessName = businessName,
        handle = business.handle,
        iconUrl = business.brand?.icon?.url,
        brandTokens = business.brand?.theming.orEmpty(),
        brandDark = business.brand?.colorScheme == "dark",
        title = name?.trim()?.takeIf { it.isNotEmpty() } ?: activity.name?.trim().orEmpty(),
        startAt = startAt,
        endAt = endAt,
        timeZone = business.localization?.timezone,
        // The reader's language: a business's own is staff-only.
        locale = java.util.Locale.getDefault().language,
        locationName = location?.name,
        locationCity = location?.addressCity,
        locationRegion = location?.addressRegion,
        instructors = staff.mapNotNull { assignment ->
            assignment.staffMember?.let { SessionLinkCardInstructor(it.name.full, it.profileImage?.url) }
        },
        poster = activity.posterImage?.let { it.cardImage(it.cardUrl) },
        cover = activity.coverImage?.let { it.cardImage(it.url) },
    )
}

private fun DetailStaffMemberDto.toStaffDetail(role: String?) = StaffDetail(
    id = id,
    role = role,
    name = name.full,
    initials = initials ?: initials(name.full),
    pronouns = pronouns,
    bio = bio,
    imageUrl = profileImage?.url,
    socialLinks = metadata.socialLinks(),
    upcoming = sessions?.nodes.orEmpty().map {
        StaffSessionRef(it.id, it.name ?: it.activity?.name.orEmpty(), it.startAt, it.endAt, it.activity?.name)
    },
)

private fun PaymentOptionDto.toPaymentOption(): PaymentOption? {
    val purchaseId = purchase?.id ?: return null
    return when (typename) {
        "MembershipPaymentOption" -> PaymentOption(
            id = purchaseId.raw,
            kind = PaymentOption.Kind.Membership,
            title = membership?.name ?: "Membership",
            detail = sessionsDetail(purchase.sessionsRemaining, membership?.sessionCount),
            purchaseRef = purchaseId,
        )
        "MembershipGuestPassPaymentOption" -> PaymentOption(
            id = purchaseId.raw,
            kind = PaymentOption.Kind.GuestPass,
            title = membership?.name ?: "Guest pass",
            detail = purchase.guestSessionsRemaining?.let { "$it guest sessions left" },
            purchaseRef = purchaseId,
        )
        "PassPaymentOption" -> PaymentOption(
            id = purchaseId.raw,
            kind = PaymentOption.Kind.Pass,
            title = pass?.name ?: "Pass",
            detail = sessionsDetail(purchase.sessionsRemaining, pass?.sessionCount),
            purchaseRef = purchaseId,
        )
        else -> null
    }
}

private fun sessionsDetail(remaining: Int?, total: Int?): String? = when {
    // More left than one pass holds (stacked credits) reads as the count alone.
    remaining != null && total != null && remaining <= total -> "$remaining of $total sessions"
    remaining != null -> "$remaining sessions left"
    else -> null
}

/**
 * Social links stored as `sessions.social.*` metadata: handles and paths, not
 * URLs, linked through the shared port of the web's `socialLinkHref`
 * ([SocialLinks]) — in the web catalog's order, every value, with the display
 * text the web staff bio shows.
 */
internal fun List<MetadataEntryDto>.socialLinks(): List<SocialLink> =
    SocialLinks.items(map { it.name to it.values })

// endregion

// region Account
@Serializable internal data class AccountData(val me: AccountMeDto? = null)
@Serializable internal data class AccountMeDto(
    val user: UserDto,
    val purchases: List<PurchaseDto> = emptyList(),
    val upcomingBookings: BookingConn = BookingConn(),
    val previousBookings: BookingConn = BookingConn(),
    val challengeRegistrations: ChallengeRegConn = ChallengeRegConn(),
)
@Serializable internal data class BookingConn(val nodes: List<AccountBookingDto> = emptyList())
@Serializable internal data class ChallengeRegConn(val nodes: List<ChallengeRegistrationDto> = emptyList())

@Serializable internal data class PurchaseDto(
    val id: Id,
    /** `Entitlement.kind`: `pass`, `membership` or `giftCard`. */
    val kind: String? = null,
    val status: String,
    val sessionsRemaining: Int? = null,
    val sessionsUsed: Int? = null,
    val balanceRemaining: Int? = null,
    @Contextual val expiresAt: Instant? = null,
    @Contextual val currentPeriodEnd: Instant? = null,
    val giftCardCode: String? = null,
    val subscriptionCancellation: CancellationDto? = null,
    val billingIssue: BillingIssueDto? = null,
    val subscriptionCard: SubscriptionCardDto? = null,
    val product: PurchaseProductDto? = null,
    val participant: ParticipantDto? = null,
    val purchaseItem: PurchaseItemGiftDto? = null,
    val hold: HoldDto? = null,
    @Contextual val createdAt: Instant? = null,
    /** A gift card's redeemer, once it has been added to an account. */
    val redeemedBy: RedeemedByDto? = null,
)
@Serializable internal data class RedeemedByDto(val id: Id)
/** A membership's hold (`Entitlement.hold`); `until` is exclusive, null for open-ended. */
@Serializable internal data class HoldDto(@Contextual val from: Instant, @Contextual val until: Instant? = null) {
    fun toHold() = MembershipHold(from, until)
}
/** The line an entitlement was bought on, for its gift (null unless bought for someone else). */
@Serializable internal data class PurchaseItemGiftDto(
    val id: Id? = null,
    val gift: GiftDto? = null,
    /** The order it was bought on, for what it still owes. */
    val purchase: PurchaseBalanceDto? = null,
)
@Serializable internal data class PurchaseBalanceDto(val balanceDue: Int = 0)
@Serializable internal data class GiftDto(
    val id: Id,
    val recipientName: String,
    val recipientEmail: String,
    val message: String? = null,
    @Contextual val scheduledSendAt: Instant? = null,
    @Contextual val sentAt: Instant? = null,
    @Contextual val claimedAt: Instant? = null,
    val keptByBuyer: Boolean = false,
    val awaitingClaim: Boolean = false,
) {
    fun toGift() = PurchaseGift(
        id = id,
        recipientName = recipientName,
        recipientEmail = recipientEmail,
        message = message,
        scheduledSendAt = scheduledSendAt,
        sentAt = sentAt,
        claimedAt = claimedAt,
        keptByBuyer = keptByBuyer,
        awaitingClaim = awaitingClaim,
    )
}
@Serializable internal data class CancellationDto(@Contextual val at: Instant? = null)
@Serializable internal data class BillingIssueDto(val reason: String? = null)
@Serializable internal data class SubscriptionCardDto(val card: CardDto? = null)
@Serializable internal data class CardDto(val brand: String? = null, val last4: String? = null)
@Serializable internal data class PurchaseProductDto(
    @SerialName("__typename") val typename: String? = null,
    val name: String? = null,
    val price: Int = 0,
    val billingCycle: BillingCycleDto? = null,
    val featuredImage: ImageUrlDto? = null,
    val sessionCount: Int? = null,
)
@Serializable internal data class ParticipantDto(val business: PurchaseBusinessDto? = null)
@Serializable internal data class PurchaseBusinessDto(val handle: String? = null, val name: String? = null, val brand: PurchaseBrandDto? = null)
@Serializable internal data class PurchaseBrandDto(val icon: ImageUrlDto? = null, val colors: PurchaseBrandColorsDto? = null)
@Serializable internal data class PurchaseBrandColorsDto(val accent: PurchaseAccentDto? = null)
@Serializable internal data class PurchaseAccentDto(val value: String? = null)

internal fun PurchaseDto.toPurchase() = Purchase(
    id = id,
    status = status,
    name = product?.name ?: "Purchase",
    priceSubunits = product?.price ?: 0,
    sessionsRemaining = sessionsRemaining,
    sessionsUsed = sessionsUsed,
    balanceRemainingSubunits = balanceRemaining,
    expiresAt = expiresAt,
    currentPeriodEnd = currentPeriodEnd,
    giftCardCode = giftCardCode,
    redeemed = redeemedBy != null,
    billingInterval = product?.billingCycle?.interval,
    billingIssueReason = billingIssue?.reason,
    cancellationAt = subscriptionCancellation?.at,
    handle = participant?.business?.handle,
    businessName = participant?.business?.name,
    card = subscriptionCard?.card?.let { card ->
        // "Visa •••• 4242", the form the saved-cards list uses.
        val brand = card.brand?.replaceFirstChar { it.uppercase() } ?: "Card"
        if (card.last4 == null) brand else "$brand •••• ${card.last4}"
    },
    gift = purchaseItem?.gift?.toGift(),
    productType = product?.typename,
    hold = hold?.toHold(),
    kind = kind,
    artUrl = product?.featuredImage?.url,
    totalSessions = product?.sessionCount,
    businessIconUrl = participant?.business?.brand?.icon?.url,
    businessAccentHex = participant?.business?.brand?.colors?.accent?.value,
    purchasedAt = createdAt,
    balanceDueSubunits = purchaseItem?.purchase?.balanceDue,
)

@Serializable internal data class AccountBookingDto(
    val id: Id,
    val status: String,
    val waitlistPosition: Int? = null,
    /** Set once the door has checked the party in. */
    @Contextual val checkedInAt: Instant? = null,
    val session: AccountSessionDto? = null,
)
@Serializable internal data class AccountSessionDto(
    val id: Id,
    /** Null when the session takes its activity's name. */
    val name: String? = null,
    @Contextual val startAt: Instant,
    @Contextual val endAt: Instant? = null,
    val activity: AccountActivityDto? = null,
    val location: LocationLiteDto? = null,
    val staff: List<StaffWrapDto> = emptyList(),
    /** A league fixture's sides; null for any other session. */
    val match: AccountMatchDto? = null,
)
@Serializable internal data class AccountMatchDto(
    val id: Id,
    val homeCompetitor: CompetitorDto? = null,
    val awayCompetitor: CompetitorDto? = null,
)
@Serializable internal data class AccountActivityDto(
    val id: Id,
    val name: String? = null,
    val description: String? = null,
    val isRecurring: Boolean = false,
    /** The cover art the schedule's rows lead with. */
    val coverImage: ImageUrlDto? = null,
    val business: AccountBusinessDto? = null,
)
@Serializable internal data class AccountBusinessDto(
    val id: Id? = null,
    val handle: String? = null,
    val name: String? = null,
    val brand: AccountBusinessBrandDto? = null,
)
@Serializable internal data class AccountBusinessBrandDto(val icon: ImageUrlDto? = null)

internal fun AccountBookingDto.toAccountBooking(): AccountBooking? {
    val session = this.session ?: return null
    return AccountBooking(
        id = id,
        status = status,
        sessionId = session.id,
        title = session.name ?: session.activity?.name.orEmpty(),
        startAt = session.startAt,
        endAt = session.endAt,
        locationName = session.location?.name,
        locationAddress = session.location?.address,
        handle = session.activity?.business?.handle,
        waitlistPosition = waitlistPosition,
        checkedIn = checkedInAt != null,
        description = session.activity?.description,
        isRecurring = session.activity?.isRecurring ?: false,
        instructors = session.staff.mapNotNull { it.staffMember }.map { it.toStaffRef() },
        homeName = session.match?.homeCompetitor?.name?.takeIf { it.isNotBlank() },
        awayName = session.match?.awayCompetitor?.name?.takeIf { it.isNotBlank() },
        homeBadge = session.match?.homeCompetitor?.let(TeamBadgeSpec::of),
        awayBadge = session.match?.awayCompetitor?.let(TeamBadgeSpec::of),
        cover = SessionCoverImage.of(session.activity?.coverImage?.url, session.activity?.coverImage?.thumbhash),
        businessName = session.activity?.business?.name?.takeIf { it.isNotBlank() },
        businessIconUrl = session.activity?.business?.brand?.icon?.url,
    )
}

@Serializable internal data class ChallengeRegistrationDto(
    val id: Id,
    val challenge: ChallengeNodeDto? = null,
    val progress: ProgressDto? = null,
)
@Serializable internal data class ChallengeNodeDto(
    val id: Id,
    val name: String = "",
    val description: String? = null,
    @Contextual val startAt: Instant? = null,
    @Contextual val endAt: Instant? = null,
    val sessionCount: Int = 0,
    val active: Boolean = false,
    val registrationCount: Int = 0,
    val business: BusinessHandleDto? = null,
)
@Serializable internal data class ProgressDto(
    val completedSessionCount: Int = 0,
    val remainingSessionCount: Int = 0,
    val percentComplete: Double = 0.0,
    val completed: Boolean = false,
)

internal fun ProgressDto.toProgress() = ChallengeProgress(
    completed = completedSessionCount,
    remaining = remainingSessionCount,
    // `percentComplete` is already 0–1 (completed / goal, capped at 1).
    fraction = percentComplete.toFloat().coerceIn(0f, 1f),
    isComplete = completed,
)

internal fun ChallengeRegistrationDto.toChallengeItem(): ChallengeItem? {
    val c = challenge ?: return null
    return ChallengeItem(
        id = c.id,
        name = c.name,
        description = c.description,
        startAt = c.startAt,
        endAt = c.endAt,
        goalSessionCount = c.sessionCount,
        active = c.active,
        participantCount = c.registrationCount,
        progress = progress?.toProgress(),
        handle = c.business?.handle,
    )
}
// endregion

// region Settings
@Serializable internal data class SettingsData(val me: SettingsMeDto? = null)
@Serializable internal data class SettingsMeDto(
    val user: UserDto,
    val paymentMethods: List<PaymentMethodDto> = emptyList(),
)
@Serializable internal data class PaymentMethodDto(
    val id: Id,
    val brand: String = "",
    val last4: String = "",
    val expiryMonth: Int = 0,
    val expiryYear: Int = 0,
    val isDefault: Boolean = false,
)
// endregion

// region Challenges query
@Serializable internal data class ChallengesData(
    val business: ChallengesBusinessDto? = null,
    val me: ChallengesMeDto? = null,
)
@Serializable internal data class ChallengesBusinessDto(val id: Id? = null, val challenges: ChallengeConn = ChallengeConn())
@Serializable internal data class ChallengeConn(val nodes: List<ChallengeNodeDto> = emptyList())
@Serializable internal data class ChallengesMeDto(val challengeRegistrations: ChallengeRegConn = ChallengeRegConn())
// endregion

// region Mutation payloads
/** A commerce `CheckoutResult`, shared by `checkout` and `acceptBookingOffer`. */
@Serializable internal data class CheckoutPayload(
    val purchase: PurchaseLite? = null,
    val checkoutSession: CheckoutDto? = null,
    val errors: List<OperationError> = emptyList(),
)
@Serializable internal data class PurchaseLite(
    val id: Id? = null,
    val status: String? = null,
    /**
     * The order's code, for a bought product's payment card (its ⋮ copies it): the product mint
     * and its completion ask for it, as iPhone's `ProductCheckoutMutation` does.
     */
    val confirmationCode: String? = null,
    val bookings: List<BookingLite> = emptyList(),
)
@Serializable internal data class BookingLite(
    val id: Id? = null,
    val status: String? = null,
    val waitlistPosition: Int? = null,
)

/**
 * A free or fully credit-funded basket comes back completed with no `checkoutSession`; anything
 * owing carries both, and the purchase is what `completeCheckout` fulfils after Stripe confirms.
 */
internal fun CheckoutPayload.toCheckoutResult(): CheckoutResult {
    errors.firstOrNull()?.let { return CheckoutResult.Failed(it.message) }
    val purchase = purchase ?: return CheckoutResult.Failed("")
    val purchaseId = purchase.id ?: return CheckoutResult.Failed("")
    val session = checkoutSession ?: return purchase.toCompleted()
    return CheckoutResult.NeedsPayment(session.clientSecret, purchaseId, session.stripeAccountId, purchase.shownCode)
}

/** A purchase that booked places reads as a booking; otherwise as a purchase, with its code. */
internal fun PurchaseLite.toCompleted(): CheckoutResult {
    val booking = bookings.firstOrNull()
        ?: return CheckoutResult.Purchased(id, shownCode)
    return CheckoutResult.Booked(booking.id, booking.status, booking.waitlistPosition)
}

/** The code to show, never a blank one. */
private val PurchaseLite.shownCode: String? get() = confirmationCode?.takeIf { it.isNotBlank() }

@Serializable internal data class CheckoutData(val checkout: CheckoutPayload)

@Serializable internal data class AcceptOfferData(val acceptBookingOffer: CheckoutPayload)

@Serializable internal data class CancelData(val cancelBooking: CancelBookingPayload)
@Serializable internal data class CancelBookingPayload(
    val booking: BookingLite? = null,
    val errors: List<OperationError> = emptyList(),
)

@Serializable internal data class JoinChallengeData(val registerForChallenge: JoinChallengePayload)
@Serializable internal data class JoinChallengePayload(
    val registration: JoinChallengeReg? = null,
    val errors: List<OperationError> = emptyList(),
)
@Serializable internal data class JoinChallengeReg(val id: Id? = null, val progress: ProgressDto? = null)

@Serializable internal data class CompleteData(val completePurchase: CompletePayload)
@Serializable internal data class CompletePayload(
    val purchase: PurchaseLite? = null,
    val errors: List<OperationError> = emptyList(),
)

@Serializable internal data class SubscriptionData(val cancelMembershipSubscription: PurchaseStatusPayload)
@Serializable internal data class ResumeData(val resumeMembershipSubscription: PurchaseStatusPayload)
@Serializable internal data class PurchaseStatusPayload(
    val purchase: PurchaseLite? = null,
    val errors: List<OperationError> = emptyList(),
)

@Serializable internal data class ResendGiftData(val resendGiftEmail: GiftActionPayload)
@Serializable internal data class KeepGiftData(val keepGift: GiftActionPayload)
@Serializable internal data class GiftActionPayload(val errors: List<OperationError> = emptyList())
@Serializable internal data class ResendGiftVars(val gift: String, val recipientEmail: String?)
@Serializable internal data class KeepGiftVars(val gift: String)

@Serializable internal data class CardUpdateData(val prepareSubscriptionCardUpdate: CardUpdatePayload)
@Serializable internal data class CardUpdatePayload(
    val cardUpdate: CardUpdateIntent? = null,
    val errors: List<OperationError> = emptyList(),
)

/**
 * The SetupIntent to collect the new card against. `stripeAccountId` and
 * `publishableKey` both come from the server because the subscription lives on
 * the business's connected account, which nothing on the account screen knows.
 */
@Serializable internal data class CardUpdateIntent(
    val id: String,
    val clientSecret: String,
    val stripeAccountId: String,
    val publishableKey: String,
)

@Serializable internal data class CompleteCardUpdateData(
    val completeSubscriptionCardUpdate: PurchaseStatusPayload,
)

@Serializable internal data class SetupIntentData(val createPaymentMethodSetupIntent: SetupIntentPayload)
@Serializable internal data class SetupIntentPayload(
    val setupIntent: SetupIntentInner? = null,
    val errors: List<OperationError> = emptyList(),
)
@Serializable internal data class SetupIntentInner(val clientSecret: String? = null)

@Serializable internal data class RecordPmData(val recordPaymentMethodAttached: ErrorsOnly)
@Serializable internal data class SetDefaultData(val setDefaultPaymentMethod: ErrorsOnly)
@Serializable internal data class RemovePmData(val removePaymentMethod: ErrorsOnly)
@Serializable internal data class DeleteData(val deleteAccount: ErrorsOnly)

@Serializable internal data class ErrorsOnly(
    val ok: Boolean? = null,
    val errors: List<OperationError> = emptyList(),
)
// endregion

