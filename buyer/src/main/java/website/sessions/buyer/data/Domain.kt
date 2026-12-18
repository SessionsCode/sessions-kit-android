package website.sessions.buyer.data

import website.sessions.core.design.SessionCoverImage
import website.sessions.core.design.SessionLinkCardData
import website.sessions.core.model.AdmissionAge
import website.sessions.core.social.SocialLink
import website.sessions.core.design.BrandTheme
import website.sessions.core.design.PurchaseGift
import website.sessions.core.model.Id
import website.sessions.core.model.MembershipHold
import website.sessions.core.vocabulary.Vocabulary
import java.time.Instant

/**
 * Signed-in user summary (`MeSummary` / account header). [avatarUrl] is the
 * person's photo, absolute, from `MeSummary` only (other reads leave it null).
 */
data class CurrentUser(val id: Id, val name: String?, val email: String?, val avatarUrl: String? = null)

/**
 * Per-business chrome loaded once per handle: identity, brand theme, the
 * platform Stripe key, timezone, public URLs, and capability flags that decide
 * which tabs to show.
 */
data class BusinessChrome(
    val id: Id,
    val handle: String,
    val name: String,
    val timezone: String?,
    /** The ISO currency the business charges in (`localization.currency`). */
    val currency: String = "CAD",
    val goUrl: String?,
    val calendarUrl: String?,
    val googleCalendarUrl: String?,
    val iconUrl: String?,
    /**
     * The platform's publishable key, for the account add-card wallet only. A
     * purchase confirms with the business-mode key carried on what is being
     * bought ([Product.stripePublishableKey], [SessionDetail.cardPublishableKey]).
     */
    val platformStripePublishableKey: String?,
    val brand: BrandTheme,
    val hasProducts: Boolean,
    val hasChallenges: Boolean,
    /** Whether it sells gift cards (`hasGiftCards`); without them the account hides "Redeem a gift card". */
    val hasGiftCards: Boolean = false,
    /** Whether it has discount codes (`hasDiscounts`): checkout's Discount pill shows only then. */
    val hasDiscounts: Boolean = true,
    /** Whether a signed-out buyer can buy a gift card or product as a guest. */
    val guestCheckout: GuestCheckoutPolicy = GuestCheckoutPolicy.Disabled,
    /** Whether checkout adds sales tax on top of its prices (`taxAddedAtCheckout`): a list price reads "+ tax". */
    val taxAddedAtCheckout: Boolean = false,
    /** What the business calls its sessions, staff and people. */
    val vocabulary: Vocabulary = Vocabulary.General,
    /**
     * The brand this business is a franchise of, if any. Sessions Go links up
     * to its page; a white-label app, pinned to its one business, doesn't.
     */
    val organization: OrganizationLink? = null,
)

/**
 * An organization a business belongs to: its name, the handle of its page, and
 * its businesses (the public ones, to a visitor) for the page's place switcher.
 */
data class OrganizationLink(
    val name: String,
    val handle: String,
    val businesses: List<OrganizationPlaceBusiness> = emptyList(),
    /** The visitor's rough place (edge geo-IP), to mark nearby businesses. */
    val near: OrganizationPlaceNear? = null,
)

data class StaffRef(val id: Id, val name: String, val initials: String, val imageUrl: String?)

/** A scheduled session row in the Schedule tab. */
data class ScheduleSession(
    val id: Id,
    val title: String,
    val activityName: String?,
    val description: String?,
    val startAt: Instant,
    val endAt: Instant?,
    val locationName: String?,
    val locationAddress: String?,
    val instructors: List<StaffRef>,
    val costSubunits: Int,
    /** The activity it's a date of, so a preview can tell when the schedule lists others. */
    val activityId: Id? = null,
    /** The activity repeats: the session page offers "All dates". */
    val isRecurring: Boolean = false,
    /** The viewer's own place at it, if they hold or are queued for one. */
    val viewerBooking: ViewerBooking? = null,
    /** Where it's held, for the per-location schedule; null for a session with no location (online). */
    val locationId: Id? = null,
    /** The activity's cover art, when it has one: the row's thumbnail. */
    val cover: SessionCoverImage? = null,
    /** How full it is, for a viewer with no place: the row's Few left / Full tag. */
    val room: ScheduleRoom? = null,
    /** What the viewer's confirmed place holds — spots, guests — for the row's Booked tag. */
    val holding: ScheduleHolding = ScheduleHolding.None,
)

/**
 * What the viewer holds on a session they booked, as the schedule row's Booked tag says it: the
 * spots on a spot map ("Spot 9", "Spots 4, 6, 9"), the party with no map ("You + 2"), else
 * "Booked". The same rule as the web's and the embed's `buildBookedTagLabel`
 * (`packages/internals/source/booking-display.ts`) and iPhone's `ScheduleHolding`.
 */
class ScheduleHolding(spotLabels: List<String>, partySize: Int, val seats: Boolean? = null) {
    /** Every spot the places sit on — the viewer's and each guest's — unique, in natural order. */
    val spotLabels: List<String> = spotLabels.filter { it.isNotEmpty() }.distinct().sortedWith(NaturalOrder)

    /** How many people the places admit: the viewer's party and each guest. */
    val partySize: Int = partySize.coerceAtLeast(1)

    override fun equals(other: Any?) =
        other is ScheduleHolding && other.spotLabels == spotLabels && other.partySize == partySize && other.seats == seats

    override fun hashCode() = listOf(spotLabels, partySize, seats).hashCode()

    companion object {
        /**
         * "2" before "10": digits compare as numbers, the rest as text. Declared before [None],
         * whose constructor sorts with it: a companion initializes in order.
         */
        private val NaturalOrder = Comparator<String> { a, b ->
            val chunk = Regex("\\d+|\\D+")
            val left = chunk.findAll(a).map { it.value }.toList()
            val right = chunk.findAll(b).map { it.value }.toList()
            for (i in 0 until minOf(left.size, right.size)) {
                val x = left[i]
                val y = right[i]
                val order = if (x[0].isDigit() && y[0].isDigit()) {
                    x.toBigInteger().compareTo(y.toBigInteger())
                } else {
                    x.compareTo(y, ignoreCase = true)
                }
                if (order != 0) return@Comparator order
            }
            left.size - right.size
        }

        val None = ScheduleHolding(emptyList(), 1)

        /** The longest run of labels spelled out before the rest become "+N" (the web's budget). */
        const val SPOT_CHARACTERS = 7

        /** "4, 6, 9", or "A4, A6 +1" once the labels run past the budget. */
        fun spotList(labels: List<String>): String {
            var shown = 0
            var length = 0
            for (label in labels) {
                val next = length + (if (shown > 0) 2 else 0) + label.length
                if (shown > 0 && next > SPOT_CHARACTERS) break
                length = next
                shown += 1
            }
            val list = labels.take(shown).joinToString(", ")
            val rest = labels.size - shown
            return if (rest > 0) "$list +$rest" else list
        }
    }
}

/**
 * How full a session is, as a schedule row says it to a viewer with no place
 * on it — the server's summary (`Session.availability`), never a
 * count. The web's "Full" / "Waitlist" / "1 left" / "Few left"; iPhone's
 * `ScheduleRoomState`.
 */
enum class ScheduleRoom {
    /** Sold out, with a waitlist to join. */
    WaitlistOpen,
    /** Sold out, no waitlist. */
    Full,
    LastSpot,
    FewLeft;

    companion object {
        /** Null for an open room or an unknown value. */
        fun of(availability: String?, waitlistEnabled: Boolean): ScheduleRoom? = when (availability) {
            "soldOut" -> if (waitlistEnabled) WaitlistOpen else Full
            "lastSpot" -> LastSpot
            "fewLeft" -> FewLeft
            else -> null
        }
    }
}

/**
 * The sessions that haven't ended by [now] (one with no end, that haven't
 * started): a schedule opens on what's still to come, as on iPhone and the web.
 */
fun List<ScheduleSession>.notEnded(now: Instant): List<ScheduleSession> =
    filter { (it.endAt ?: it.startAt) > now }

/** The viewer's place as a list row knows it: [status] lowercased, and whether a spot is on offer. */
data class ViewerBooking(
    val status: String,
    val waitlistPosition: Int?,
    val offered: Boolean = false,
    /** A confirmed place the door has checked in: the row says "Checked in". */
    val checkedIn: Boolean = false,
)

enum class ProductKind { Pass, Membership, GiftCard, Physical, Other }

data class Product(
    val id: Id,
    val kind: ProductKind,
    val name: String,
    val description: String?,
    val imageUrl: String?,
    /** Business-mode publishable key the checkout for this product confirms with. */
    val stripePublishableKey: String?,
    val priceSubunits: Int,
    val effectivePriceSubunits: Int,
    val sessionCount: Int?,
    val billingInterval: String?,
    val billingCount: Int?,
    val sessionsAccumulate: Boolean,
    val soldOut: Boolean,
    val expiresAfterValue: Int?,
    val expiresAfterUnit: String?,
    /** Whether a relative expiry counts from the buyer's first class (`clockStart: firstSession`) rather than purchase. */
    val expiryCountsFromFirstSession: Boolean = false,
    val fulfillmentInstructions: String?,
    val requiresRecurringConsent: Boolean,
    /** A fixed expiry (`expiration.at`), when the product has one. */
    val expiresAt: Instant? = null,
    /** When sign-up closes (`sale.endsAt`). */
    val saleEndsAt: Instant? = null,
    /** Activities a `selected`-scope product covers, as the server lists them for a storefront; null when it covers everything. */
    val coveredActivities: List<String>? = null,
    /** What members pay (`memberPrices`), in composition order. */
    val memberPrices: List<MemberPrice> = emptyList(),
    /** Purchase-page blocks (contract, signature, acknowledgement, form field), unsorted. */
    val purchaseBlocks: List<PurchaseBlockConfig> = emptyList(),
    /** Whether it can be bought for someone else. */
    val gifting: Gifting = Gifting.Disabled,
    /** The challenges buying this signs the buyer up for — only the visible, public, unfinished ones (`Pass.challenges`). */
    val challenges: List<IncludedChallenge> = emptyList(),
    /** A first-purchase-only intro offer (`purchaseRules.introOffer`); the shop leads with these. */
    val introOffer: Boolean = false,
    /** A membership's minimum commitment in billing intervals; null for none. */
    val minimumBillingIntervals: Int? = null,
    /** Whether the viewer can still buy intro offers here (`Business.viewerEligibleForIntroOffers`). */
    val introOfferEligible: Boolean = true,
    /** The product's photos beyond its featured image, after the sheet's description. */
    val galleryUrls: List<String> = emptyList(),
    /** Every photo of the product, the featured one included: a good's gallery, as the web's sheet shows it. */
    val mediaUrls: List<String> = emptyList(),
) {
    val onSale: Boolean get() = effectivePriceSubunits < priceSubunits

    /**
     * An intro offer the viewer can't buy, having bought here before: still listed, marked
     * "For first-time visitors", and its sheet says why in place of Buy.
     */
    val firstTimeOnly: Boolean get() = introOffer && !introOfferEligible
}

/**
 * [products] with the intro offers moved ahead of the rest, each half kept in
 * the business's order: the web's storefront and checkout lead with them.
 */
fun introOffersFirst(products: List<Product>): List<Product> {
    val (intro, rest) = products.partition { it.introOffer }
    return intro + rest
}

/** Where a kind sits in a storefront list: passes, memberships, gift cards, then the shop. */
fun storefrontRank(kind: ProductKind): Int = when (kind) {
    ProductKind.Pass -> 0
    ProductKind.Membership -> 1
    ProductKind.GiftCard -> 2
    ProductKind.Physical, ProductKind.Other -> 3
}

/**
 * One flat storefront list, as the web lists it and iOS's `ProductOffer.storefrontOrder`: intro
 * offers first, then passes, memberships, gift cards and the shop, each in the business's order.
 */
fun storefrontOrder(products: List<Product>): List<Product> =
    products.sortedBy { if (it.introOffer) -1 else storefrontRank(it.kind) }

/** A challenge a pass or membership comes with: buying it signs the buyer up. */
data class IncludedChallenge(
    val name: String,
    /** Sessions to attend to complete it. */
    val sessionCount: Int,
    val endsAt: Instant,
    /** Its public page. */
    val url: String,
    /**
     * Its board lists members by the names they choose (`leaderboardNameDisplay:
     * ALIAS`), so the checkout offers one.
     */
    val asksForAlias: Boolean = false,
)

enum class MemberPriceMode { Fixed, AmountOff, PercentOff }

/** A member-audience automatic price: cents for fixed/amount-off, a whole percent for percent-off. */
data class MemberPrice(val name: String, val mode: MemberPriceMode, val amount: Int)

data class BusinessLocation(
    val id: Id,
    val name: String,
    val address: String?,
    /** The switcher row's secondary line (the city, else the street). */
    val detail: String? = null,
    /** Its page's URL segment, as the web embed's `location` names it. */
    val slug: String? = null,
)

// region Session detail
/** One ticket type a buyer can pick right now: what one costs all-in, and how many are bought at a time. */
data class QuotableTicket(val amount: Int, val quantityStep: Int = 1) {
    val step: Int get() = maxOf(1, quantityStep)
}

/**
 * The web's `quoteTicketPrices` (`@sessions-internal/core/ticket-price-quote`): the lowest and highest price
 * on offer, leaving out group rates sold in sets whenever a single ticket is on offer — "$36 each, groups of
 * 5" is no single ticket's price. Only when every ticket type is a set does it quote one, [setSize] saying
 * how many it takes. Callers pass only what is on offer, so a sold-out or closed tier never sets the quote.
 */
data class TicketPriceQuote(val min: Int, val max: Int, val setSize: Int?) {
    companion object {
        fun of(tickets: List<QuotableTicket>): TicketPriceQuote? {
            val singles = tickets.filter { it.step == 1 }
            if (singles.isNotEmpty()) {
                return TicketPriceQuote(singles.minOf { it.amount }, singles.maxOf { it.amount }, setSize = null)
            }
            val cheapest = tickets.minWithOrNull(compareBy<QuotableTicket> { it.amount }.thenBy { it.step }) ?: return null
            return TicketPriceQuote(cheapest.amount, tickets.maxOf { it.amount }, setSize = cheapest.step)
        }
    }
}

/**
 * The session's price as the web's `sessionPriceRow` reads it: the cheapest
 * single ticket type on sale ([TicketPriceQuote]), else the current early-bird
 * tier, else the list price.
 */
data class PriceFacts(
    /** The ticket types on sale, each priced per person, a group rate's included. */
    val tickets: List<QuotableTicket>,
    val tierPrice: Int?,
    val listPrice: Int?,
    val taxAddedAtCheckout: Boolean,
    val currency: String,
    /**
     * Whether booking is *called* getting tickets: only a performance's
     * vocabulary sells tickets, so a spin class with Member and Drop-in prices
     * still says "Book". The web's `saysTickets`; copy only.
     */
    val saysTickets: Boolean = true,
    /** What the price is per, the price row's second line ("Per person"). */
    val unit: PriceUnit = PriceUnit.Person,
) {
    /**
     * Whether the session sells tickets — a buyer-picked ticket type on sale in
     * its price list — so its primary action reads "Get tickets", not "Book".
     * The web's `sellsTickets` (`admissions.sellsChosenPrices`).
     */
    val sellsTickets: Boolean get() = tickets.isNotEmpty()

    /** What the price row quotes of [tickets]; null when none is on sale. */
    val ticketQuote: TicketPriceQuote? get() = TicketPriceQuote.of(tickets)

    /** The primary action reads "Get tickets": a performance selling ticket types. */
    val getsTickets: Boolean get() = sellsTickets && saysTickets
}

data class SessionDetail(
    val id: Id,
    val title: String,
    /** The platform Mapbox token (root `services.mapBox.token`), for the booked card's check-in map. */
    val mapboxToken: String? = null,
    /** The activity's type and how many nights it has, which say when this is a one-off. */
    val activityType: String? = null,
    val showtimeCount: Int? = null,
    val description: String?,
    /** The activity's cover photo (`Activity.coverImage`), as the server sends it (it may be host-relative). */
    val coverImageUrl: String? = null,
    /** The cover photo's ThumbHash: the whole blurred picture while the photo loads. */
    val coverThumbHash: String? = null,
    /**
     * A show's upright key art (`Activity.posterImage`), which stands whole in front of
     * [coverImageUrl] blurred in the page's band; as the server sends it (it may be host-relative).
     */
    val posterImageUrl: String? = null,
    val posterThumbHash: String? = null,
    /** What the session costs, for the price row that leads its facts. */
    val price: PriceFacts,
    val status: String?,
    val startAt: Instant,
    val endAt: Instant?,
    val costSubunits: Int,
    val covered: Boolean,
    val goUrl: String?,
    /** The card a messaging app unfurls [goUrl] as, for the Share sheet to draw live. */
    val shareCard: SessionLinkCardData? = null,
    /** The way from this one date to the rest of them, when there are others to go to. */
    val otherDates: SessionOtherDates? = null,
    val location: LocationDetail?,
    val instructors: List<StaffDetail>,
    /** `Session.availability`: open, fewLeft, lastSpot or soldOut. */
    val availability: String?,
    /** When cancelling stops being free (`freeCancellationUntil`): the booked card's timeline step. */
    val freeCancellationUntil: Instant? = null,
    /** What becomes of the booking at a business in test mode: the booked card's "Test booking" step. */
    val testBooking: TestBookingFate? = null,
    /** The door age rule: the minimum age, when checked at the door (`registration.restrictions.age`). */
    val admissionAge: AdmissionAge = AdmissionAge.None,
    val waitlistEnabled: Boolean,
    /** Who performs on this date: its own lineup, else the activity's. */
    val lineup: Lineup? = null,
    /** The `sessions.trailer` link, as a tile. */
    val trailer: VideoLink? = null,
    /** The activity's catalog fields ("Level" → "Intermediate"), as the details sheet's tiles. */
    val metadata: List<MetadataTile> = emptyList(),
    /** The music playlist the business attached with the Music app: a row in the details sheet. */
    val playlist: SessionPlaylist? = null,
    val calendarUrl: String?,
    val googleCalendarUrl: String?,
    val myBooking: MyBooking?,
    /** The places the viewer booked for others, live ones only, oldest first. */
    val guests: List<BookedGuest> = emptyList(),
    val paymentOptions: List<PaymentOption>,
    /** The viewer's own pass or membership that pays, for the price row's "Use your …". */
    val credit: PaymentCredit? = null,
    /** Whether the business sells a pass for this, for the price row's "Passes available". */
    val passesForSale: Boolean = false,
    /**
     * Business-mode publishable key from the session's `CardPaymentOption`, which
     * a checkout for this session (registering, or accepting an offer) confirms
     * with. Null when card payment isn't offered.
     */
    val cardPublishableKey: String?,
    /** A league fixture's session: the page leads with the match (`SessionFixtureCover`). */
    val isLeagueFixture: Boolean = false,
)

/** Who performs, in running order — the web's `LineupData`. */
data class Lineup(val presentation: Presentation, val sets: List<LineupSet>) {
    /** "Lineup" for a concert or club night, "Cast" for theatre (the server's call). */
    enum class Presentation { Lineup, Cast }
}

/** One billed slot: an artist, or several playing b2b. */
data class LineupSet(val id: Id, val headliner: Boolean, val artists: List<LineupArtist>)

/** [imageUrl] is the artist's photo, as the server sends it (it may be host-relative). */
data class LineupArtist(val id: Id, val name: String, val links: List<SocialLink>, val imageUrl: String? = null)

/** Where the rest of a session's dates are. */
sealed interface SessionOtherDates {
    val name: String

    /** "All performances": the production's own screen. */
    data class Performances(val activityId: Id, override val name: String) : SessionOtherDates

    /** "All dates": a repeating class's page, on the web, since the app has no activity page. */
    data class Dates(override val name: String, val url: String) : SessionOtherDates
}

data class LocationDetail(
    val id: Id,
    val name: String,
    val address: String?,
    val latitude: Double?,
    val longitude: Double?,
)

data class StaffDetail(
    val id: Id,
    val name: String,
    val initials: String,
    val pronouns: String?,
    val bio: String?,
    val imageUrl: String?,
    val socialLinks: List<SocialLink>,
    val upcoming: List<StaffSessionRef>,
    /** The assignment's role on the session it came from ("instructor", "host"…). */
    val role: String? = null,
)

data class StaffSessionRef(
    val id: Id,
    val name: String,
    val startAt: Instant,
    val endAt: Instant?,
    val activityName: String?,
)

data class MyBooking(
    val id: Id,
    /** How many places, for the door age rule's wording. */
    val admissions: Int = 1,
    val status: String,
    val waitlistPosition: Int?,
    val offeredAt: Instant?,
    /** When it was booked, for the booked page's "So far". */
    val bookedAt: Instant? = null,
    /** What cancelling would do to the payment, for the confirmation. */
    val cancellationPreview: CancellationPreview? = null,
    val purchaseTotal: Int? = null,
    val fundedByMembership: Boolean = false,
    /** What the buyer paid, for the money row in place of the list price. */
    val payment: BookingPayment? = null,
    /** The booking's confirmation code (`Booking.confirmationCode`), for the status card's chip. */
    val confirmationCode: String? = null,
    /** The held spot's label ("4") on a spot-map class, for the booked card's "Spot 4". */
    val spotLabel: String? = null,
)

/**
 * A place the viewer booked for somebody else on a session — its own booking and order — for the
 * booked card's guest step: who, which spot, what paid and its receipt. The web account booking
 * page's guest rows, and iPhone's `BookedGuest`.
 */
data class BookedGuest(
    /** The guest's own booking id: their check-in code and their booking's own screen. */
    val id: Id,
    /** Null for an unnamed ticket guest, said "Guest 1" or counted in "2 guests". */
    val name: String?,
    val avatarUrl: String? = null,
    /** The spot they hold (`gid://…` or bare), for their face on the booked map. */
    val spotId: Id? = null,
    val spotLabel: String? = null,
    val payment: BookingPayment? = null,
    val confirmationCode: String? = null,
    /**
     * Just booked, before the session's read has [payment]: what the checkout knew paid, for the
     * same payment card ("Card $20", "10-class pass · 3 left").
     */
    val landedPayment: BookedPayment? = null,
    /** Just booked: the order's receipt, for that card's View receipt. */
    val landedReceiptUrl: String? = null,
) {
    /** The receipt the payment card's View receipt opens. */
    val receiptUrl: String? get() = payment?.receiptUrl ?: landedReceiptUrl
}

/**
 * The viewer's own pass or membership that pays for a session: its name, and the credits it has
 * left (null when it doesn't count down).
 */
data class PaymentCredit(val name: String, val remaining: Int?, val isMembership: Boolean = false)

/** What one admission is called — the unit a price is per ("Per person", "Per ticket"). */
enum class PriceUnit { Person, Player, Ticket }

data class PaymentOption(
    val id: String,
    val kind: Kind,
    val title: String,
    val detail: String?,
    val purchaseRef: Id,
) {
    enum class Kind { Membership, GuestPass, Pass }
}
// endregion

// region Account
data class AccountSummary(
    val user: CurrentUser,
    val upcoming: List<AccountBooking>,
    val previous: List<AccountBooking>,
    val purchases: List<Purchase>,
    val challenges: List<ChallengeItem>,
)

data class AccountBooking(
    val id: Id,
    val status: String,
    val sessionId: Id,
    val title: String,
    val startAt: Instant,
    val endAt: Instant?,
    val locationName: String?,
    val handle: String?,
    val locationAddress: String? = null,
    val waitlistPosition: Int? = null,
    /** A confirmed place the door has checked in: the row says "Checked in", as the schedule's does. */
    val checkedIn: Boolean = false,
    /** The activity's About text, and whether it repeats, for the session page's preview. */
    val description: String? = null,
    val isRecurring: Boolean = false,
    val instructors: List<StaffRef> = emptyList(),
    /** A league fixture's two sides, home first; both null otherwise. */
    val homeName: String? = null,
    val awayName: String? = null,
    val homeBadge: TeamBadgeSpec? = null,
    val awayBadge: TeamBadgeSpec? = null,
    /** The activity's cover art, when it has one: the session page's preview. */
    val cover: SessionCoverImage? = null,
    /** The business whose session it is: its mark rides the row's staff photos, or leads alone. */
    val businessName: String? = null,
    val businessIconUrl: String? = null,
) {
    /** A league fixture with both sides: drawn as its two team lines instead of a title. */
    val isFixture: Boolean get() = homeName != null && awayName != null
}

/**
 * Whether a holding is an unlimited pass: a pass with no balance to count down. Read from the
 * holding (its `Entitlement.kind` and `creditsRemaining`), never from the product's current
 * `sessionCount`: an operator can change the product after sale, and passes already sold keep
 * their balance. An unlimited pass always runs out on a date, and covers its holder's own place only.
 */
fun isUnlimitedPass(isPass: Boolean, creditsRemaining: Int?): Boolean = isPass && creditsRemaining == null

data class Purchase(
    val id: Id,
    val status: String,
    val name: String,
    val priceSubunits: Int,
    val sessionsRemaining: Int?,
    val sessionsUsed: Int?,
    val balanceRemainingSubunits: Int?,
    val expiresAt: Instant?,
    val currentPeriodEnd: Instant?,
    val giftCardCode: String?,
    /** A gift card already added to an account (`redeemedBy`): its code is spent as a link. */
    val redeemed: Boolean = false,
    val billingInterval: String?,
    val billingIssueReason: String?,
    val cancellationAt: Instant?,
    val handle: String?,
    /** The business it was bought from, named on Sessions Go's cross-business list. */
    val businessName: String? = null,
    /** The card the next renewal charges ("Visa •••• 4242"). Memberships only. */
    val card: String? = null,
    /** Who it was bought for, when it was a gift (`purchaseItem.gift`). */
    val gift: PurchaseGift? = null,
    /** The product's `__typename`: `Pass`, `Membership`, `GiftCard`, … */
    val productType: String? = null,
    /** A membership's hold, running or still to come; null otherwise. */
    val hold: MembershipHold? = null,
    /** The holding's own kind (`Entitlement.kind`): `pass`, `membership` or `giftCard`. */
    val kind: String? = null,
    /** The product's own art, its card's face. */
    val artUrl: String? = null,
    /** Credits the product opened with; null is unlimited. */
    val totalSessions: Int? = null,
    /** The issuing business's mark and accent, for its card. */
    val businessIconUrl: String? = null,
    val businessAccentHex: String? = null,
    /** When it was bought (`Entitlement.createdAt`): a list row's date when it has no end date. */
    val purchasedAt: Instant? = null,
    /** What the order it was bought on still owes, in subunits; null or 0 when paid in full. */
    val balanceDueSubunits: Int? = null,
) {
    /** An unlimited pass, by what it holds: "Unlimited" in place of a count of sessions left. */
    val isUnlimitedPass: Boolean get() = isUnlimitedPass(kind == "pass", sessionsRemaining)

    /**
     * What its row and detail say it holds, as the web's purchase indicator does: "8 sessions
     * left", a gift card's balance, or on an unlimited pass "Unlimited" until a use is counted,
     * then "3 sessions used". Null when there is nothing to count.
     */
    val holding: PurchaseHolding?
        get() = when {
            sessionsRemaining != null -> PurchaseHolding.Left(sessionsRemaining)
            isUnlimitedPass -> sessionsUsed?.takeIf { it > 0 }?.let { PurchaseHolding.Used(it) } ?: PurchaseHolding.Unlimited
            balanceRemainingSubunits != null -> PurchaseHolding.Balance(balanceRemainingSubunits)
            else -> null
        }

    /**
     * Still usable — what the account's "Active passes" counts, the web's
     * `isUsablePurchase`: a gift card with balance left; a pass or membership
     * in a current status (including one with a payment to sort out); or a
     * cancelled or spent membership whose paid period hasn't ended. An
     * unlimited membership has no credits to count, and still counts.
     */
    fun isUsable(now: Instant = Instant.now()): Boolean = when (productType) {
        "GiftCard" -> (balanceRemainingSubunits ?: 0) > 0
        "Pass", "Membership" -> status in CURRENT_STATUSES ||
            (productType == "Membership" && (status == "exhausted" || status == "cancelled") &&
                currentPeriodEnd?.isAfter(now) == true)
        else -> false
    }

    private companion object {
        val CURRENT_STATUSES = setOf("active", "pastDue", "paymentActionRequired", "unpaid", "incomplete")
    }
}

/** What a purchase holds, before it is worded ([Purchase.holding]). */
sealed interface PurchaseHolding {
    /** Sessions left on a pack or a membership's allowance. */
    data class Left(val count: Int) : PurchaseHolding
    /** An unlimited pass nothing has been counted against yet. */
    data object Unlimited : PurchaseHolding
    /** An unlimited pass, by the sessions it has paid for. */
    data class Used(val count: Int) : PurchaseHolding
    /** A gift card's balance left, in subunits. */
    data class Balance(val subunits: Int) : PurchaseHolding
}

data class PaymentMethod(
    val id: Id,
    val brand: String,
    val last4: String,
    val expiryMonth: Int,
    val expiryYear: Int,
    val isDefault: Boolean,
)
// endregion

// region Challenges
data class ChallengeItem(
    val id: Id,
    val name: String,
    val description: String?,
    val startAt: Instant?,
    val endAt: Instant?,
    val goalSessionCount: Int,
    val active: Boolean,
    val participantCount: Int,
    val progress: ChallengeProgress?,
    val handle: String?,
)

data class ChallengeProgress(
    val completed: Int,
    val remaining: Int,
    val fraction: Float,
    val isComplete: Boolean,
)
// endregion

/** Outcome of a purchase or booking that may require a Stripe step. */
sealed interface CheckoutResult {
    data class Purchased(val purchaseId: Id?, val confirmationCode: String? = null) : CheckoutResult
    data class Booked(val bookingId: Id?, val status: String?, val waitlistPosition: Int?) : CheckoutResult

    /**
     * Money is owed: present Stripe with [clientSecret] on [stripeAccountId] (the
     * connected account the intent was minted on), then fulfil [purchaseId].
     */
    data class NeedsPayment(
        val clientSecret: String,
        val purchaseId: Id,
        val stripeAccountId: String?,
        /** The order's code, for a product's bought view. */
        val confirmationCode: String? = null,
    ) : CheckoutResult
    data class Failed(val message: String) : CheckoutResult
}


/** One catalog field as a labelled tile in the details sheet. iPhone's `SessionDetailContent.MetadataTile`. */
data class MetadataTile(val name: String, val value: String) {
    companion object {
        /** Person-named fields with a value; never a namespaced machine key (`sessions.trailer`) or a link. */
        fun tiles(entries: List<MetadataEntryDto>): List<MetadataTile> = entries.mapNotNull { entry ->
            val name = entry.name.trim()
            val value = entry.values.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
            if (name.isEmpty() || value.isEmpty() || '.' in name || value.startsWith("http")) null else MetadataTile(name, value)
        }
    }
}

/** A music service a playlist lives on: the three the Music app links to. */
enum class MusicService(val raw: String, val displayName: String) {
    Spotify("spotify", "Spotify"),
    AppleMusic("appleMusic", "Apple Music"),
    YouTube("youtube", "YouTube"),
}

/**
 * A session's playlist: the service it is on and its page there. Its name is looked up on the
 * service, so the details sheet reads it on its own rather than holding the page.
 */
data class SessionPlaylist(val service: MusicService, val url: String) {
    companion object {
        /** From the API's `Session.playlist`: null for a service this build doesn't know. */
        fun of(service: String?, url: String?): SessionPlaylist? {
            val known = MusicService.entries.firstOrNull { it.raw == service } ?: return null
            return url?.takeIf { it.startsWith("https://") }?.let { SessionPlaylist(known, it) }
        }
    }
}
