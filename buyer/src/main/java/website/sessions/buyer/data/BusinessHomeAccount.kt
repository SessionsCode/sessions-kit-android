package website.sessions.buyer.data

import website.sessions.core.model.MembershipHold
import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import website.sessions.core.design.SessionCoverImage
import website.sessions.core.model.Id
import java.time.Instant
import java.time.ZoneId

/**
 * The signed-in viewer's own summary at one business, behind the home page's
 * "You at <business>" card ([GraphQlDocuments.HOME_ACCOUNT]): who they are,
 * their next place there, what they hold to spend, and the milestone in the
 * card's corner. The web's `BusinessHomeAccountCard` and iPhone's
 * `HomeAccountSummary` read the same document the same way.
 */
data class BusinessHomeAccount(
    val person: HomeAccountPerson,
    /** The places they hold here, soonest first; cancelled and unscheduled ones are left out. */
    val upcoming: List<HomeAccountBooking>,
    /**
     * What they hold to spend, the one they would book with next first:
     * memberships, then passes, then gift cards. Merchandise never shows.
     */
    val entitlements: List<HomeAccountEntitlement>,
    /** The pass band shows when they hold something or the business sells something. */
    val showsPassBand: Boolean,
    /** Null for a business people don't practise at (a theatre, a salon). */
    val milestone: HomeAccountMilestone?,
    /** The nights the viewer holds a place on (the waitlist isn't one): a featured one offers their tickets. */
    val heldSessionIds: Set<Id> = emptySet(),
    /** Who is signed in: their goal here is kept under their id. */
    val userId: Id? = null,
    /** The business: with [userId], what their goal here is kept under. */
    val businessId: Id? = null,
    /**
     * Their next lifetime milestone, even while [milestone] shows a challenge:
     * what the milestone sheet draws. Null where people don't practise.
     */
    val lifetime: HomeAccountMilestone? = null,
    /** Their confirmed places here, past and upcoming, by start: what a goal's period counts. */
    val goalPlaces: List<GoalPlace> = emptyList(),
) {
    /**
     * The corner's milestone with their own [goal] in: a live challenge first,
     * then the goal (this week's or month's places toward it), then the next
     * lifetime milestone. The web's `BuyerAccountCard` order.
     */
    fun milestone(goal: AttendanceGoal?, zone: ZoneId, now: Instant = Instant.now()): HomeAccountMilestone? {
        val base = milestone ?: return null
        if (base.source is HomeAccountMilestone.Source.Challenge || goal == null) return base
        return HomeAccountMilestone(
            HomeAccountMilestone.Source.Goal(goal.cadence),
            done = countInGoalPeriod(goalPlaces, goal.cadence, zone, now),
            target = goal.count,
        )
    }

    /** Their next place here. */
    val next: HomeAccountBooking? get() = upcoming.firstOrNull()

    /** Neither a pass nor a milestone: the card has no foot. */
    val showsFooter: Boolean get() = showsPassBand || milestone != null
}

data class HomeAccountPerson(val name: String, val avatarUrl: String?)

/** What the buyer holds on a place, drawn as small neutral chips. */
sealed interface HomeAccountChip {
    /** A seat they picked ("B4", or "Spot 12" for a bare number). */
    data class Spot(val label: String) : HomeAccountChip
    /** The seats past the first two. */
    data class More(val count: Int) : HomeAccountChip
    /** Unnamed admissions: "2 tickets". */
    data class Tickets(val count: Int) : HomeAccountChip
    data object Waitlisted : HomeAccountChip
}

/** The card's next place. */
data class HomeAccountBooking(
    val id: Id,
    val sessionId: Id,
    /** The session's own name, else its activity's. */
    val title: String,
    val startAt: Instant,
    val chips: List<HomeAccountChip>,
    /** The session's instructor (else its first staff member): their face and name after the time. */
    val instructor: String?,
    /** The instructor's photo. */
    val instructorPhotoUrl: String? = null,
    /** The activity's cover art: the row's thumbnail. */
    val cover: SessionCoverImage?,
)

enum class HomeEntitlementKind { Pass, Membership, GiftCard }

/** One pass, membership or gift card. */
data class HomeAccountEntitlement(
    val id: Id,
    val kind: HomeEntitlementKind,
    val name: String,
    val creditsRemaining: Int?,
    /** The product's session count as it is now: null or 0 is an unlimited membership (a pass reads its holding). */
    val sessionCount: Int?,
    /** A gift card's balance left, in subunits. */
    val balanceRemaining: Int?,
    val expiresAt: Instant?,
    val currentPeriodEnd: Instant?,
    /** When a membership set to cancel ends. */
    val cancelsAt: Instant?,
    /** Its last renewal was declined: it leads the wallet and says so instead of its count. */
    val billingIssue: Boolean = false,
    /** A membership's hold, running or still to come; null otherwise. */
    val hold: MembershipHold? = null,
    /** The product's featured image: the wallet-card art. */
    val image: SessionCoverImage?,
) {
    /**
     * An unlimited pass: no count, and never used up while it lasts. Read from what it holds, not
     * the product's [sessionCount], which may have changed since it was sold.
     */
    val isUnlimitedPass: Boolean get() = isUnlimitedPass(kind == HomeEntitlementKind.Pass, creditsRemaining)

    /**
     * A class pack, or a membership with an allowance: what is left of how many. A pass still
     * holding credits whose product has since gone unlimited counts against what it holds.
     */
    val counted: Pair<Int, Int>?
        get() {
            if (kind == HomeEntitlementKind.GiftCard) return null
            val left = creditsRemaining ?: return null
            val total = sessionCount?.takeIf { it > 0 }
                ?: (if (kind == HomeEntitlementKind.Pass) maxOf(1, left) else return null)
            return maxOf(0, left) to maxOf(total, left)
        }

    /**
     * Whether "3 of 5" says anything about [counted]: only while the balance is within the
     * pass's own size. Past it (credits added, or several packs pooled) or with no size at all,
     * "4 left, 4 of 4" would only confuse, so the tile says just "4 left".
     */
    val countIsOfTotal: Boolean
        get() {
            val left = counted?.first ?: return false
            val size = sessionCount?.takeIf { it > 0 } ?: return false
            return left <= size
        }
}

/**
 * The milestone corner: a live challenge here, else their own goal (kept on
 * this device, [AttendanceGoalStore]), else the next lifetime attendance
 * milestone.
 */
data class HomeAccountMilestone(
    val source: Source,
    val done: Int,
    val target: Int,
) {
    sealed interface Source {
        data class Challenge(val id: Id, val name: String, val accentColor: String?) : Source
        data object Lifetime : Source
        /** Their own goal: this week's or this month's places toward it. */
        data class Goal(val cadence: GoalCadence) : Source
    }

    val complete: Boolean get() = target > 0 && done >= target
    val fraction: Float get() = if (target > 0) (done.toFloat() / target).coerceIn(0f, 1f) else 0f
    val toGo: Int get() = maxOf(0, target - done)
    /** Past the target the count stops at it ("3 of 3") and the extra rides beside it. */
    val shown: Int get() = minOf(done, target)
    val extra: Int get() = if (complete) done - target else 0
}

/** Lifetime attended-session counts that earn a milestone: the web's `SESSION_MILESTONES`. */
val SessionMilestones = listOf(1, 5, 10, 25, 50, 100, 250, 500, 1000)

/** Seat chips before the rest fold into "+N". */
private const val MAX_SPOT_CHIPS = 2

/**
 * Whether people come back to a business to practise — a studio, a gym, a
 * club — rather than a theatre or a salon, where "12 of 25" means nothing.
 * The web's `practisesHere` (`BusinessHomeAccountCard.tsx`).
 */
object PracticeActivities {
    /**
     * Every activity type in the web catalogue's fitness, mind & body, combat,
     * team, racket, water, outdoor and winter categories
     * (the web's `ActivityType`).
     * `practiceActivities.native-parity.test.ts` holds this list to it.
     */
    val types: Set<String> = setOf(
        // Team
        "football.american", "football.australian", "baseball", "basketball", "volleyball.beach",
        "bowling", "cricket", "curling", "handball", "hockey", "lacrosse", "rugby", "soccer",
        "softball", "ultimate", "volleyball", "water_polo",
        // Racket
        "badminton", "tennis.paddle", "pickleball", "racquetball", "squash", "tennis.table", "tennis",
        // Water
        "canoeing", "kayaking", "swimming.open_water", "paddle_boarding", "rowing", "surfing", "swimming",
        // Outdoor
        "archery", "bouldering", "climbing", "cycling", "equestrian", "fishing", "golf", "hiking",
        "cycling.mountain", "running", "skateboarding", "running.trail", "walking",
        // Winter
        "skiing.cross_country", "skiing.downhill", "ice_skating", "snowboarding", "snowshoeing",
        // Combat
        "boxing", "fencing", "judo", "karate", "kickboxing", "martial_arts", "martial_arts.mixed", "wrestling",
        // Fitness
        "core_training", "cross_training", "elliptical", "flexibility", "functional_strength_training",
        "hiit", "jump_rope", "mixed_cardio", "cycling.indoor", "stair_climbing", "strength_training",
        // Mind & body
        "barre", "dance.cardio", "dance", "pilates.mat", "mind_and_body", "pilates.reformer",
        "dance.social", "tai_chi", "yoga",
    )

    /** Any activity type the owner chose is a practice; a business that chose none counts when it runs classes. */
    fun practisedAt(activityTypes: List<String>, structures: List<String>): Boolean =
        if (activityTypes.isNotEmpty()) activityTypes.any { it in types } else "class" in structures
}

// region Wire

@Serializable internal data class HomeAccountVars(val business: String)

@Serializable internal data class HomeAccountData(
    val business: HomeAccountBusinessDto? = null,
    val me: HomeAccountMeDto? = null,
)

@Serializable internal data class HomeAccountBusinessDto(
    val activityTypes: List<String> = emptyList(),
    val structures: List<String> = emptyList(),
    val hasPasses: Boolean = false,
    val hasMemberships: Boolean = false,
    val hasGiftCards: Boolean = false,
    val hasPhysicalProducts: Boolean = false,
)

@Serializable internal data class HomeAccountMeDto(
    val user: HomeAccountUserDto? = null,
    val upcoming: HomeAccountBookingConn = HomeAccountBookingConn(),
    val recent: HomeAccountRecentConn = HomeAccountRecentConn(),
    val entitlements: List<HomeAccountEntitlementDto> = emptyList(),
    val challengeRegistrations: HomeAccountRegistrationConn = HomeAccountRegistrationConn(),
)

@Serializable internal data class HomeAccountUserDto(
    val id: Id? = null,
    val name: PersonNameDto? = null,
    val email: String? = null,
    val avatar: ImageUrlDto? = null,
)

@Serializable internal data class HomeAccountBookingConn(val nodes: List<HomeAccountBookingDto> = emptyList())

@Serializable internal data class HomeAccountParticipantDto(val attendedSessionCount: Int = 0)

@Serializable internal data class HomeAccountRecentConn(val nodes: List<HomeAccountRecentDto> = emptyList())

/** A place behind them: its status and start for a goal's period, its participant for the lifetime count. */
@Serializable internal data class HomeAccountRecentDto(
    val id: Id,
    val status: String,
    val participant: HomeAccountParticipantDto? = null,
    val session: HomeAccountRecentSessionDto? = null,
)

@Serializable internal data class HomeAccountRecentSessionDto(val id: Id, @Contextual val startAt: Instant? = null)

@Serializable internal data class HomeAccountBookingDto(
    val id: Id,
    val status: String,
    val admissions: Int = 1,
    val participant: HomeAccountParticipantDto? = null,
    val spot: HomeAccountSpotDto? = null,
    val tickets: List<HomeAccountTicketDto> = emptyList(),
    val activity: HomeAccountActivityDto? = null,
    val session: HomeAccountSessionDto? = null,
)

@Serializable internal data class HomeAccountSpotDto(val label: String? = null)

@Serializable internal data class HomeAccountTicketDto(val spot: HomeAccountSpotDto? = null)

@Serializable internal data class HomeAccountActivityDto(val id: Id? = null, val name: String? = null, val coverImage: ImageUrlDto? = null)

@Serializable internal data class HomeAccountSessionDto(
    val id: Id,
    val name: String? = null,
    @Contextual val startAt: Instant,
    @Contextual val endAt: Instant? = null,
    val staff: List<HomeAccountStaffDto> = emptyList(),
)

@Serializable internal data class HomeAccountStaffDto(val role: String? = null, val staffMember: HomeAccountStaffMemberDto? = null)

@Serializable internal data class HomeAccountStaffMemberDto(val name: PersonNameDto? = null, val profileImage: ImageUrlDto? = null)

@Serializable internal data class HomeAccountEntitlementDto(
    val id: Id,
    val kind: String? = null,
    val status: String? = null,
    val creditsRemaining: Int? = null,
    val balanceRemaining: Int? = null,
    @Contextual val expiresAt: Instant? = null,
    @Contextual val currentPeriodEnd: Instant? = null,
    val owner: HomeAccountParticipantDto? = null,
    val hold: HoldDto? = null,
    val subscription: HomeAccountSubscriptionDto? = null,
    val product: HomeAccountProductDto? = null,
)

@Serializable internal data class HomeAccountSubscriptionDto(
    @Contextual val cancelsAt: Instant? = null,
    val billingIssue: String? = null,
)

@Serializable internal data class HomeAccountProductDto(
    @SerialName("__typename") val typename: String? = null,
    val name: String? = null,
    val sessionCount: Int? = null,
    val featuredImage: ImageUrlDto? = null,
)

@Serializable internal data class HomeAccountRegistrationConn(val nodes: List<HomeAccountRegistrationDto> = emptyList())

@Serializable internal data class HomeAccountRegistrationDto(
    @Contextual val completedAt: Instant? = null,
    val participant: HomeAccountRegistrationParticipantDto,
    val challenge: HomeAccountChallengeDto,
    val progress: HomeAccountProgressDto,
)

@Serializable internal data class HomeAccountRegistrationParticipantDto(
    val attendedSessionCount: Int = 0,
    val business: HomeAccountIdDto? = null,
)

@Serializable internal data class HomeAccountIdDto(val id: Id)

@Serializable internal data class HomeAccountChallengeDto(
    val id: Id,
    val name: String,
    @Contextual val startAt: Instant? = null,
    @Contextual val endAt: Instant? = null,
    val sessionCount: Int,
    val accentColor: String? = null,
)

@Serializable internal data class HomeAccountProgressDto(
    val completedSessionCount: Int = 0,
    val completed: Boolean = false,
)

/** The card's model, decoded the way the web's card reads the same document. */
internal fun HomeAccountData.toHomeAccount(business: Id, now: Instant = Instant.now()): BusinessHomeAccount {
    val me = this.me ?: error("Not signed in")
    val entitlements = me.entitlements
        .mapNotNull { it.toEntitlement() }
        // A declined renewal leads: it is the one thing here that needs them.
        .sortedBy {
            if (it.billingIssue) {
                -1
            } else {
                when (it.kind) {
                    HomeEntitlementKind.Membership -> 0
                    HomeEntitlementKind.Pass -> 1
                    HomeEntitlementKind.GiftCard -> 2
                }
            }
        }
    val info = this.business
    val sells = info != null && (info.hasPasses || info.hasMemberships || info.hasGiftCards || info.hasPhysicalProducts)
    val practises = PracticeActivities.practisedAt(info?.activityTypes.orEmpty(), info?.structures.orEmpty())
    val lifetime = if (practises) me.lifetimeMilestone() else null
    return BusinessHomeAccount(
        person = HomeAccountPerson(
            name = me.user?.name?.full?.takeIf { it.isNotBlank() } ?: me.user?.email.orEmpty(),
            avatarUrl = me.user?.avatar?.url,
        ),
        upcoming = me.upcoming.nodes.mapNotNull { it.toBooking() },
        entitlements = entitlements,
        showsPassBand = entitlements.isNotEmpty() || sells,
        milestone = if (practises) me.liveChallenge(business, now) ?: lifetime else null,
        heldSessionIds = me.upcoming.nodes
            .filter { it.status != "cancelled" && it.status != "waitlisted" && it.status != "offered" }
            .mapNotNull { it.session?.id }
            .toSet(),
        userId = me.user?.id,
        businessId = business,
        lifetime = lifetime,
        goalPlaces = me.upcoming.nodes.mapNotNull { node ->
            node.session?.startAt?.let { GoalPlace(node.id, node.status, it) }
        } + me.recent.nodes.mapNotNull { node ->
            node.session?.startAt?.let { GoalPlace(node.id, node.status, it) }
        },
    )
}

private fun HomeAccountBookingDto.toBooking(): HomeAccountBooking? {
    if (status == "cancelled") return null
    val session = session ?: return null
    val title = session.name?.takeIf { it.isNotBlank() } ?: activity?.name?.takeIf { it.isNotBlank() } ?: return null
    val instructor = session.staff.firstOrNull { it.role == "instructor" } ?: session.staff.firstOrNull()
    return HomeAccountBooking(
        id = id,
        sessionId = session.id,
        title = title,
        startAt = session.startAt,
        chips = chips(),
        instructor = instructor?.staffMember?.name?.full?.takeIf { it.isNotBlank() },
        instructorPhotoUrl = instructor?.staffMember?.profileImage?.url,
        cover = SessionCoverImage.of(activity?.coverImage?.url, activity?.coverImage?.thumbhash),
    )
}

/** Each seat they picked (two, then "+N"), or a ticket count when the seats are unnamed, or that they are waitlisted. */
internal fun HomeAccountBookingDto.chips(): List<HomeAccountChip> {
    if (status == "waitlisted" || status == "offered") return listOf(HomeAccountChip.Waitlisted)
    val labels = tickets.mapNotNull { it.spot?.label?.takeIf(String::isNotBlank) }.toMutableList()
    if (labels.isEmpty()) spot?.label?.takeIf(String::isNotBlank)?.let(labels::add)
    if (labels.isNotEmpty()) {
        val chips: MutableList<HomeAccountChip> = labels.take(MAX_SPOT_CHIPS).map { HomeAccountChip.Spot(it) }.toMutableList()
        if (labels.size > MAX_SPOT_CHIPS) chips += HomeAccountChip.More(labels.size - MAX_SPOT_CHIPS)
        return chips
    }
    val count = maxOf(admissions, tickets.size)
    return if (count > 1) listOf(HomeAccountChip.Tickets(count)) else emptyList()
}

private fun HomeAccountEntitlementDto.toEntitlement(): HomeAccountEntitlement? {
    if (product?.typename == "PhysicalProduct") return null
    val kind = when (kind ?: product?.typename) {
        "Pass", "pass" -> HomeEntitlementKind.Pass
        "Membership", "membership" -> HomeEntitlementKind.Membership
        "GiftCard", "giftCard" -> HomeEntitlementKind.GiftCard
        else -> return null
    }
    val name = product?.name?.takeIf { it.isNotBlank() } ?: return null
    return HomeAccountEntitlement(
        id = id,
        kind = kind,
        name = name,
        creditsRemaining = creditsRemaining,
        sessionCount = product.sessionCount,
        balanceRemaining = balanceRemaining,
        expiresAt = expiresAt,
        currentPeriodEnd = currentPeriodEnd,
        cancelsAt = subscription?.cancelsAt,
        billingIssue = subscription?.billingIssue != null,
        hold = hold?.toHold(),
        image = SessionCoverImage.of(product.featuredImage?.url, product.featuredImage?.thumbhash),
    )
}

/** The challenge they are in here that is running and unfinished — the one ending soonest. */
private fun HomeAccountMeDto.liveChallenge(business: Id, now: Instant): HomeAccountMilestone? {
    val live = challengeRegistrations.nodes.filter {
        it.participant.business?.id == business &&
            it.completedAt == null &&
            !it.progress.completed &&
            (it.challenge.endAt?.isAfter(now) ?: true) &&
            (it.challenge.startAt?.let { start -> !start.isAfter(now) } ?: true)
    }
    val soonest = live.minByOrNull { it.challenge.endAt ?: Instant.MAX } ?: return null
    return HomeAccountMilestone(
        source = HomeAccountMilestone.Source.Challenge(soonest.challenge.id, soonest.challenge.name, soonest.challenge.accentColor),
        done = soonest.progress.completedSessionCount,
        target = soonest.challenge.sessionCount,
    )
}

/**
 * Their next attendance milestone here, counted as the account page counts
 * it: the highest lifetime total across the participant records their passes,
 * bookings (upcoming and past, so a lapsed regular holding nothing still
 * counts) and challenges carry.
 */
private fun HomeAccountMeDto.lifetimeMilestone(): HomeAccountMilestone? {
    val count = listOf(
        entitlements.maxOfOrNull { it.owner?.attendedSessionCount ?: 0 } ?: 0,
        upcoming.nodes.maxOfOrNull { it.participant?.attendedSessionCount ?: 0 } ?: 0,
        recent.nodes.maxOfOrNull { it.participant?.attendedSessionCount ?: 0 } ?: 0,
        challengeRegistrations.nodes.maxOfOrNull { it.participant.attendedSessionCount } ?: 0,
    ).max()
    val next = SessionMilestones.firstOrNull { it > count } ?: return null
    return HomeAccountMilestone(HomeAccountMilestone.Source.Lifetime, done = count, target = next)
}

// endregion
