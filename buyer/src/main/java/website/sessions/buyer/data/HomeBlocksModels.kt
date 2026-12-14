package website.sessions.buyer.data

import kotlinx.serialization.Contextual
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant

// Decodable mirror of the `HomePageBlock` GraphQL contract
// (`protocol/core/shared.graphql`), the Kotlin twin of the swift-core
// `SessionsHomeBlocks/HomePageBlock.swift`.
//
// Every enum decodes an unrecognized value to its `Unknown` case instead of
// throwing (Swift's `ForwardCompatibleEnum`), so a server that ships a new
// block kind, CTA target or product kind never breaks an older app: the block
// (or field) is simply skipped or rendered in its neutral form. Every field
// carries a default for the same reason — a selection that predates a field
// still decodes.

// region Forward-compatible enums

/** A `String`-backed enum whose wire value is [wire]. */
interface WireEnum {
    val wire: String
}

/**
 * Decodes a [WireEnum] by its wire value, falling back to [unknown] for any
 * value this build doesn't know.
 */
open class ForwardCompatibleEnumSerializer<E>(
    serialName: String,
    private val values: List<E>,
    private val unknown: E,
) : KSerializer<E> where E : Enum<E>, E : WireEnum {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(serialName, PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): E = parse(decoder.decodeString())

    override fun serialize(encoder: Encoder, value: E) = encoder.encodeString(value.wire)

    fun parse(raw: String?): E = values.firstOrNull { it != unknown && it.wire == raw } ?: unknown
}

@Serializable(with = HomeBlockKind.Serializer::class)
enum class HomeBlockKind(override val wire: String) : WireEnum {
    Hero("hero"),
    Schedule("schedule"),
    Reviews("reviews"),
    Booking("booking"),
    StaffCarousel("staffCarousel"),
    ActivityCarousel("activityCarousel"),
    MediaCarousel("mediaCarousel"),
    LinksGrid("linksGrid"),
    ProductsGrid("productsGrid"),
    RichText("richText"),
    CallToAction("callToAction"),
    Faq("faq"),
    Location("location"),
    LeadCapture("leadCapture"),
    Video("video"),
    Stats("stats"),
    LogoStrip("logoStrip"),
    FeaturedLeague("featuredLeague"),
    ChallengeLeaderboard("challengeLeaderboard"),
    ChallengesList("challengesList"),
    PricingTable("pricingTable"),
    InstagramFeed("instagramFeed"),
    Showtimes("showtimes"),
    Goal("goal"),
    FeaturedSession("featuredSession"),
    FeaturedActivity("featuredActivity"),
    /** The business's highlights as tiles; no config, hidden when it has none. */
    Highlights("highlights"),
    /** The business's amenities as tiles; no config, hidden when it has none. */
    Amenities("amenities"),
    /** Every location the page covers as a card (map, address, description, hours); no config. */
    Locations("locations"),
    /** A brand's location finder: only on an organization's page; the host draws it. */
    LocationFinder("locationFinder"),
    Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HomeBlockKind>("HomeBlockKind", HomeBlockKind.entries, HomeBlockKind.Unknown)
}

@Serializable(with = HeroTextTheme.Serializer::class)
enum class HeroTextTheme(override val wire: String) : WireEnum {
    Auto("auto"), Light("light"), Dark("dark"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HeroTextTheme>("HeroTextTheme", HeroTextTheme.entries, HeroTextTheme.Unknown)
}

@Serializable(with = HeroScrimLevel.Serializer::class)
enum class HeroScrimLevel(override val wire: String) : WireEnum {
    None("none"), Light("light"), Medium("medium"), Heavy("heavy"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HeroScrimLevel>("HeroScrimLevel", HeroScrimLevel.entries, HeroScrimLevel.Unknown)
}

/** A local backdrop behind the hero's text block, on top of the band-wide scrim. */
@Serializable(with = HeroTextBackdrop.Serializer::class)
enum class HeroTextBackdrop(override val wire: String) : WireEnum {
    None("none"), Wash("wash"), Panel("panel"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HeroTextBackdrop>("HeroTextBackdrop", HeroTextBackdrop.entries, HeroTextBackdrop.Unknown)
}

@Serializable(with = HeroBackgroundKind.Serializer::class)
enum class HeroBackgroundKind(override val wire: String) : WireEnum {
    Gradient("gradient"), Image("image"), Video("video"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HeroBackgroundKind>("HeroBackgroundKind", HeroBackgroundKind.entries, HeroBackgroundKind.Unknown)
}

@Serializable(with = HeroAlignX.Serializer::class)
enum class HeroAlignX(override val wire: String) : WireEnum {
    Start("left"), Center("center"), End("right"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HeroAlignX>("HeroAlignX", HeroAlignX.entries, HeroAlignX.Unknown)
}

@Serializable(with = HeroAlignY.Serializer::class)
enum class HeroAlignY(override val wire: String) : WireEnum {
    Top("top"), Middle("middle"), Bottom("bottom"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HeroAlignY>("HeroAlignY", HeroAlignY.entries, HeroAlignY.Unknown)
}

@Serializable(with = HeroCtaVariant.Serializer::class)
enum class HeroCtaVariant(override val wire: String) : WireEnum {
    Primary("primary"), Secondary("secondary"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HeroCtaVariant>("HeroCtaVariant", HeroCtaVariant.entries, HeroCtaVariant.Unknown)
}

/**
 * Which call to action draws filled: the first the operator marked primary,
 * and only that one. Two or three filled buttons compete with each other and
 * with the account card under them, so a later "primary" draws as a
 * secondary. -1 when none is. The web's `heroCtaStrongIndex`.
 */
fun List<HeroCta>.strongIndex(): Int = indexOfFirst { it.variant == HeroCtaVariant.Primary }

/** Where a CTA (hero, rich text, banner, media slide) leads. */
@Serializable(with = HeroCtaTargetKind.Serializer::class)
enum class HeroCtaTargetKind(override val wire: String) : WireEnum {
    Schedule("schedule"),
    ScheduleToday("scheduleToday"),
    Products("products"),
    SignUp("signUp"),
    Url("url"),
    Activity("activity"),
    Block("block"),
    Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HeroCtaTargetKind>("HeroCtaTargetKind", HeroCtaTargetKind.entries, HeroCtaTargetKind.Unknown)
}

@Serializable(with = ScheduleView.Serializer::class)
enum class ScheduleView(override val wire: String) : WireEnum {
    Day("DAY"), Week("WEEK"), Month("MONTH"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<ScheduleView>("ScheduleView", ScheduleView.entries, ScheduleView.Unknown)
}

@Serializable(with = HomeProductKind.Serializer::class)
enum class HomeProductKind(override val wire: String) : WireEnum {
    Pass("pass"), Membership("membership"), GiftCard("giftCard"), PhysicalProduct("physicalProduct"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HomeProductKind>("HomeProductKind", HomeProductKind.entries, HomeProductKind.Unknown)
}

@Serializable(with = BillingIntervalUnit.Serializer::class)
enum class BillingIntervalUnit(override val wire: String) : WireEnum {
    Weeks("weeks"), Months("months"), Years("years"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<BillingIntervalUnit>("BillingIntervalUnit", BillingIntervalUnit.entries, BillingIntervalUnit.Unknown)
}

@Serializable(with = RichTextImageSide.Serializer::class)
enum class RichTextImageSide(override val wire: String) : WireEnum {
    Start("start"), End("end"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<RichTextImageSide>("RichTextImageSide", RichTextImageSide.entries, RichTextImageSide.Unknown)
}

@Serializable(with = InstagramFeedLayout.Serializer::class)
enum class InstagramFeedLayout(override val wire: String) : WireEnum {
    Grid("grid"), Row("row"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<InstagramFeedLayout>("InstagramFeedLayout", InstagramFeedLayout.entries, InstagramFeedLayout.Unknown)
}

@Serializable(with = WeekDay.Serializer::class)
enum class WeekDay(override val wire: String) : WireEnum {
    Monday("monday"),
    Tuesday("tuesday"),
    Wednesday("wednesday"),
    Thursday("thursday"),
    Friday("friday"),
    Saturday("saturday"),
    Sunday("sunday"),
    Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<WeekDay>("WeekDay", WeekDay.entries, WeekDay.Unknown)
}

// endregion

// region Block

@Serializable
data class HomePageBlock(
    val id: String,
    val kind: HomeBlockKind = HomeBlockKind.Unknown,
    val visible: Boolean = true,
    val staffIds: List<String> = emptyList(),
    /**
     * The locations this block shows at on per-location pages
     * (`BusinessPublicChannel.locationPages`); empty shows it everywhere.
     * See [blockShowsAtLocation].
     */
    val locations: List<HomeBlockLocationRef> = emptyList(),
    val hero: HeroBlockConfig? = null,
    val staffCarousel: CarouselBlockConfig? = null,
    val activityCarousel: CarouselBlockConfig? = null,
    val schedule: ScheduleBlockConfig? = null,
    val reviews: ReviewsBlockConfig? = null,
    val mediaCarousel: MediaCarouselBlockConfig? = null,
    val linksGrid: LinksGridBlockConfig? = null,
    val productsGrid: ProductsGridBlockConfig? = null,
    val richText: RichTextBlockConfig? = null,
    val callToAction: CallToActionBlockConfig? = null,
    val faq: FaqBlockConfig? = null,
    val location: LocationBlockConfig? = null,
    val leadCapture: LeadCaptureBlockConfig? = null,
    val video: VideoBlockConfig? = null,
    val stats: StatsBlockConfig? = null,
    val logoStrip: LogoStripBlockConfig? = null,
    val featuredLeague: FeaturedLeagueBlockConfig? = null,
    val challengeLeaderboard: ChallengeLeaderboardBlockConfig? = null,
    val challengesList: ChallengesListBlockConfig? = null,
    val pricingTable: PricingTableBlockConfig? = null,
    val instagramFeed: InstagramFeedBlockConfig? = null,
    val goal: GoalBlockConfig? = null,
    val featuredSession: FeaturedEventBlockConfig? = null,
    val featuredActivity: FeaturedEventBlockConfig? = null,
    val locationFinder: LocationFinderBlockConfig? = null,
    /** A highlights block's layout; null for other kinds (and an older selection: tiles). */
    val highlights: DetailsBlockConfig? = null,
    /** An amenities block's layout; null for other kinds. */
    val amenities: DetailsBlockConfig? = null,
)

/** `HomeBlockDetailsLayout`: how a highlights or amenities block lays out its items. */
@Serializable(with = HomeBlockDetailsLayout.Serializer::class)
enum class HomeBlockDetailsLayout(override val wire: String) : WireEnum {
    /** A grid of cards, the emoji in a tinted well over the label. */
    Tiles("tiles"),
    /** A tight wrapping row of pill chips, emoji and label on one line. */
    Compact("compact"),
    Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<HomeBlockDetailsLayout>(
        "HomeBlockDetailsLayout",
        HomeBlockDetailsLayout.entries,
        HomeBlockDetailsLayout.Unknown,
    )
}

/** A highlights or amenities block's config: only its layout (the items are the business's own). */
@Serializable
data class DetailsBlockConfig(val layout: HomeBlockDetailsLayout = HomeBlockDetailsLayout.Tiles)

/** The layout to draw: compact only when the block asks for it; tiles otherwise. */
val DetailsBlockConfig?.resolvedLayout: HomeBlockDetailsLayout
    get() = if (this?.layout == HomeBlockDetailsLayout.Compact) HomeBlockDetailsLayout.Compact else HomeBlockDetailsLayout.Tiles

/** A brand page's location finder: only its heading (null: "Find a location"). */
@Serializable
data class LocationFinderBlockConfig(val title: String? = null)

// endregion

// region Shared media

@Serializable
data class HomeBlockImage(
    /** Root-relative (uploaded) or absolute; resolve with [HomeAssets.resolve]. */
    val url: String,
    val thumbhash: String? = null,
    val aspectRatio: Double? = null,
    /** Average relative luminance (0–1) for an `auto` hero text colour. */
    val brightness: Double? = null,
)

@Serializable
data class HomeBlockVideo(
    val url: String,
    val contentType: String? = null,
    val aspectRatio: Double? = null,
    val poster: HomeBlockImage? = null,
)

// endregion

// region Hero

@Serializable
data class HeroBackground(
    val kind: HeroBackgroundKind = HeroBackgroundKind.Gradient,
    val image: HomeBlockImage? = null,
    val video: HomeBlockVideo? = null,
)

@Serializable
data class HeroAlign(val x: HeroAlignX = HeroAlignX.Start, val y: HeroAlignY = HeroAlignY.Bottom)

@Serializable
data class HeroBlockConfig(
    val background: HeroBackground = HeroBackground(),
    val textTheme: HeroTextTheme = HeroTextTheme.Auto,
    val scrim: HeroScrimLevel = HeroScrimLevel.None,
    /** Null for a selection that predates the field; see [resolvedTextBackdrop]. */
    val textBackdrop: HeroTextBackdrop? = null,
    val align: HeroAlign = HeroAlign(),
    val headline: String? = null,
    val subheadline: String? = null,
    val ctas: List<HeroCta> = emptyList(),
) {
    val hasMedia: Boolean
        get() = background.kind == HeroBackgroundKind.Image || background.kind == HeroBackgroundKind.Video

    /**
     * Resolves `auto` from the backdrop's sampled brightness, like the web
     * `resolveHeroTextTheme` (brightness > 0.6 → dark text). Light when the
     * brightness is unknown (the gradient, or an unsampled image).
     */
    val resolvedTextIsDark: Boolean
        get() = when (textTheme) {
            HeroTextTheme.Dark -> true
            HeroTextTheme.Light, HeroTextTheme.Unknown -> false
            HeroTextTheme.Auto -> {
                val brightness = when (background.kind) {
                    HeroBackgroundKind.Image -> background.image?.brightness
                    HeroBackgroundKind.Video -> background.video?.poster?.brightness
                    else -> null
                }
                brightness != null && brightness > 0.6
            }
        }

    /**
     * The text backdrop to paint: media defaults to `wash` (a band scrim alone
     * can't carry legibility over a busy photo), the brand gradient to `none`.
     * An unrecognized value degrades to the default rather than to nothing.
     */
    val resolvedTextBackdrop: HeroTextBackdrop
        get() {
            if (!hasMedia) return HeroTextBackdrop.None
            return when (textBackdrop) {
                HeroTextBackdrop.None -> HeroTextBackdrop.None
                HeroTextBackdrop.Panel -> HeroTextBackdrop.Panel
                else -> HeroTextBackdrop.Wash
            }
        }
}

@Serializable
data class HeroCta(
    val label: String,
    val variant: HeroCtaVariant = HeroCtaVariant.Primary,
    val targetKind: HeroCtaTargetKind = HeroCtaTargetKind.Unknown,
    /** `url`: the href. `activity`: the Activity id. `block`: the target block id. */
    val targetValue: String? = null,
)

// endregion

// region Carousels, schedule, reviews

@Serializable
data class CarouselBlockConfig(
    val title: String? = null,
    val items: List<CarouselItem> = emptyList(),
    /** Cards visible at once; null = the default card width. */
    val columns: Int? = null,
)

@Serializable
data class CarouselItem(val id: String, val blurb: String? = null)

@Serializable
data class ScheduleBlockConfig(val defaultView: ScheduleView? = null)

@Serializable
data class ReviewsBlockConfig(val title: String? = null, val maxCount: Int? = null)

// endregion

// region Media, links, products

@Serializable
data class MediaCarouselBlockConfig(val title: String? = null, val items: List<MediaCarouselItem> = emptyList())

@Serializable
data class MediaCarouselItem(
    val image: HomeBlockImage? = null,
    val heading: String? = null,
    val subheading: String? = null,
    /** Where the slide points; null opens the lightbox instead. */
    val linkKind: HeroCtaTargetKind? = null,
    val linkValue: String? = null,
)

@Serializable
data class LinksGridBlockConfig(
    val title: String? = null,
    val items: List<LinkGridItem> = emptyList(),
    val showSocialLinks: Boolean = false,
)

@Serializable
data class LinkGridItem(
    val icon: HomeBlockImage? = null,
    val heading: String,
    val subheading: String? = null,
    val url: String,
)

@Serializable
data class BillingCycleConfig(val interval: BillingIntervalUnit = BillingIntervalUnit.Unknown, val count: Int = 1)

/** How a products grid heads each product kind's section (SDL `ProductsGridHeadingStyle`). */
@Serializable(with = ProductsGridHeadingStyle.Serializer::class)
enum class ProductsGridHeadingStyle(override val wire: String) : WireEnum {
    Standard("standard"), Display("display"), Unknown("");

    object Serializer : ForwardCompatibleEnumSerializer<ProductsGridHeadingStyle>("ProductsGridHeadingStyle", ProductsGridHeadingStyle.entries, ProductsGridHeadingStyle.Unknown)
}

@Serializable
data class ProductsGridBlockConfig(
    val title: String? = null,
    /** Anything but [ProductsGridHeadingStyle.Display] draws the standard heading. */
    val headingStyle: ProductsGridHeadingStyle = ProductsGridHeadingStyle.Standard,
    val items: List<ProductsGridItem> = emptyList(),
    /**
     * Every intro offer, including those [items] leaves out for a buyer who has
     * bought here before. Empty on a server that predates the field.
     */
    val introOffers: List<ProductsGridItem> = emptyList(),
    /** Photos for the shop's section headings, in section order; fewer than the sections means plain headings. */
    val sectionImages: List<HomeBlockImage> = emptyList(),
)

/** How long a pass or membership stays usable: a duration after purchase, or a fixed date. */
@Serializable
data class ProductExpirationConfig(val after: ProductDurationConfig? = null, @Contextual val at: Instant? = null)

/** `Duration { value unit }`; the unit is `days` / `weeks` / `months` / `years` (and the clock units). */
@Serializable
data class ProductDurationConfig(val value: Int, val unit: String)

@Serializable
data class ProductsGridItem(
    val id: String,
    val name: String,
    val kind: HomeProductKind = HomeProductKind.Unknown,
    val priceCents: Int = 0,
    /** Null on a selection that predates the field; then the list price applies. */
    val effectivePriceCents: Int? = null,
    val introOffer: Boolean = false,
    val sessionCount: Int? = null,
    val billingCycle: BillingCycleConfig? = null,
    /** A membership's minimum commitment in billing intervals; null for none and for other kinds. */
    val minimumBillingIntervals: Int? = null,
    /** Null when it never expires, and for gift cards and physical products. */
    val expiration: ProductExpirationConfig? = null,
    val soldOut: Boolean = false,
    val featuredImage: HomeBlockImage? = null,
)

// endregion

// region Text blocks

@Serializable
data class RichTextBlockConfig(
    val title: String? = null,
    /** Markdown; null or empty renders nothing. */
    val body: String? = null,
    val image: HomeBlockImage? = null,
    val imageSide: RichTextImageSide = RichTextImageSide.End,
    val cta: HeroCta? = null,
)

@Serializable
data class CallToActionBlockConfig(
    /** Null or empty renders nothing. */
    val heading: String? = null,
    val body: String? = null,
    val cta: HeroCta? = null,
    /** A past instant hides the countdown; the banner still renders. */
    @Contextual val countdownTo: Instant? = null,
)

@Serializable
data class FaqBlockConfig(val title: String? = null, val items: List<FaqItem> = emptyList())

/** One question; [answer] is markdown. */
@Serializable
data class FaqItem(val question: String, val answer: String = "")

@Serializable
data class StatsBlockConfig(val title: String? = null, val items: List<StatsItem> = emptyList())

@Serializable
data class StatsItem(val value: String, val label: String = "")

/**
 * Live progress toward a headcount target ("42 of 60 riders"). The
 * server sends only the count and the target, never who signed up.
 */
@Serializable
data class GoalBlockConfig(
    val heading: String? = null,
    val subheading: String? = null,
    val target: Int = 1,
    val current: Int = 0,
    /** What is counted ("riders"); null reads the default "booked". */
    val unitLabel: String? = null,
    val showPercent: Boolean = true,
)

// endregion

// region Location, lead capture, video

@Serializable
data class LocationBlockConfig(
    val title: String? = null,
    /** Replaces [HomeBlockLocation.description] when set. */
    val blurb: String? = null,
    val showMap: Boolean = true,
    val location: HomeBlockLocation? = null,
    /**
     * False when the block shows the primary location by default: on a
     * location's page it shows that location instead. True (also when an
     * older cached page has no value) keeps the operator's location.
     */
    val pinned: Boolean = true,
)

/** A location a block is scoped to (`HomePageBlock.locations { id }`). */
@Serializable
data class HomeBlockLocationRef(val id: String)

@Serializable
data class HomeBlockLocation(
    val id: String,
    val name: String,
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val description: String? = null,
    val hours: List<WeeklyHoursDay>? = null,
)

@Serializable
data class WeeklyHoursDay(val day: WeekDay = WeekDay.Unknown, val ranges: List<WeeklyHoursRange> = emptyList())

/** `"HH:mm"` open/close, a `"24:00"` close meaning midnight. */
@Serializable
data class WeeklyHoursRange(val open: String, val close: String)

@Serializable
data class LeadCaptureBlockConfig(
    val title: String? = null,
    val body: String? = null,
    val buttonLabel: String? = null,
    val successMessage: String? = null,
)

@Serializable
data class VideoBlockConfig(
    val title: String? = null,
    val caption: String? = null,
    /** An uploaded clip; mutually exclusive with [embedUrl]. */
    val video: HomeBlockVideo? = null,
    /** Canonical YouTube (nocookie) / Vimeo player URL. */
    val embedUrl: String? = null,
)

// endregion

// region Logos, Instagram

@Serializable
data class LogoStripBlockConfig(val title: String? = null, val items: List<LogoStripItem> = emptyList())

@Serializable
data class LogoStripItem(val image: HomeBlockImage? = null, val url: String? = null, val label: String? = null)

@Serializable
data class InstagramFeedBlockConfig(
    val title: String? = null,
    val layout: InstagramFeedLayout = InstagramFeedLayout.Grid,
    val username: String? = null,
    val items: List<InstagramFeedItem> = emptyList(),
)

@Serializable
data class InstagramFeedItem(val image: HomeBlockImage, val permalink: String, val caption: String? = null)

// endregion

// region League, challenges, pricing

@Serializable
data class FeaturedLeagueBlockConfig(
    val title: String? = null,
    /** Replaces [HomeBlockLeague.description] when set. */
    val blurb: String? = null,
    val showStandings: Boolean = false,
    val league: HomeBlockLeague? = null,
)

/**
 * One event pinned to the home page — a `featuredSession` (one showtime) or
 * `featuredActivity` (an activity's run) block. A null [event] renders nothing.
 */
@Serializable
data class FeaturedEventBlockConfig(
    /** Eyebrow over the event's name; null shows none. */
    val title: String? = null,
    /** Replaces the event's synopsis when set. */
    val blurb: String? = null,
    val sessionId: String? = null,
    val activityId: String? = null,
    val event: ProductionDto? = null,
)

@Serializable
data class HomeBlockLeague(
    /** The league's `Activity` id — what the league screen opens. */
    val id: String,
    val name: String,
    val description: String? = null,
    @Contextual val startDate: Instant? = null,
    @Contextual val endDate: Instant? = null,
    val registrationOpen: Boolean = false,
    @Contextual val registrationClosesAt: Instant? = null,
    val spotsRemaining: Int? = null,
    val standings: List<HomeBlockLeagueStanding> = emptyList(),
)

@Serializable
data class HomeBlockLeagueStanding(
    val teamName: String,
    val wins: Int = 0,
    val losses: Int = 0,
    val played: Int = 0,
    /** Shared by teams the tiebreakers cannot separate; 0 from an older server. */
    val rank: Int = 0,
    val draws: Int = 0,
    val points: Int = 0,
)

@Serializable
data class ChallengeLeaderboardBlockConfig(
    val title: String? = null,
    val maxCount: Int? = null,
    val challenge: HomeBlockChallenge? = null,
)

@Serializable
data class HomeBlockChallenge(
    val id: String,
    val name: String,
    val description: String? = null,
    @Contextual val startAt: Instant? = null,
    @Contextual val endAt: Instant? = null,
    val sessionCount: Int = 0,
    val registrationCount: Int = 0,
    val accentColor: String? = null,
    val secondaryColor: String? = null,
    val coverImage: HomeBlockImage? = null,
    val entries: List<HomeBlockChallengeEntry> = emptyList(),
)

@Serializable
data class HomeBlockChallengeEntry(
    val rank: Int,
    val displayName: String,
    val completedSessionCount: Int = 0,
    val completed: Boolean = false,
    /** An un-aliased row on an alias board — render the localized label. */
    val anonymous: Boolean = false,
    val isViewer: Boolean = false,
)

@Serializable
data class ChallengesListBlockConfig(
    val title: String? = null,
    val maxCount: Int? = null,
    val items: List<HomeBlockChallenge> = emptyList(),
)

@Serializable
data class PricingTableBlockConfig(
    val title: String? = null,
    val columns: List<PricingTableColumn> = emptyList(),
    val features: List<PricingTableFeature> = emptyList(),
)

@Serializable
data class PricingTableColumn(
    /** The `Pass` / `Membership` id — the product the column's CTA opens. */
    val id: String,
    val name: String,
    val kind: HomeProductKind = HomeProductKind.Unknown,
    val priceCents: Int = 0,
    val effectivePriceCents: Int? = null,
    val introOffer: Boolean = false,
    val sessionCount: Int? = null,
    val billingCycle: BillingCycleConfig? = null,
    /** How long a pass lasts once bought ("Use within 30 days"); null when it never expires. */
    val expiration: ProductExpirationConfig? = null,
    val highlight: Boolean = false,
    val blurb: String? = null,
) {
    /** A pass's time limit, as the price board reads it; an unlimited pass always has one. */
    val validity: ShopValidity?
        get() = expiration?.takeIf { kind == HomeProductKind.Pass }?.let { ShopValidity(it.after?.value, it.after?.unit, it.at) }
}

@Serializable
data class PricingTableFeature(val label: String, val cells: List<PricingTableCell> = emptyList())

@Serializable
data class PricingTableCell(val included: Boolean = false, val text: String? = null)

// endregion
