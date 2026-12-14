package website.sessions.buyer.ui.home.blocks

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first
import website.sessions.buyer.R
import website.sessions.buyer.data.ChallengeProgress
import website.sessions.buyer.data.HomeBlockEntry
import website.sessions.buyer.data.HomeBlockKind
import website.sessions.buyer.data.HomePageBlock
import website.sessions.buyer.data.ReviewsBlockConfig
import website.sessions.buyer.data.homeBlockEntries
import website.sessions.buyer.data.resolvedLayout
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.ErrorState
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.LocalSkeletonTint
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandGradientBrush
import website.sessions.core.design.rememberReduceMotion

/**
 * Renders the business's configured home page: the visible blocks in order,
 * each switched on its kind, the Kotlin twin of the swift-core
 * `HomeBlocksView`. Presentation-only — every tap goes through [actions].
 *
 * The host injects what is native to the app: [heroAccessory] (the
 * personalization strip and the leagues / booking entry points, right after
 * the hero), [scheduleContent] for a `schedule` block, and [showtimesContent]
 * for a `showtimes` block. Blocks with nothing to show are left out entirely
 * (see `blockHasContent`); an unknown kind from a newer server renders nothing.
 */
@Composable
fun HomeBlocksContent(
    context: HomeBlockContext,
    actions: HomeBlockActions,
    listState: LazyListState,
    showtimesBlockIds: Set<String>,
    leadForms: Map<String, LeadFormState>,
    /** The lead-capture bot challenge for a signed-out visitor; null when signed in. */
    leadBotChallengeUrl: String?,
    onLeadChange: (blockId: String, LeadFormState) -> Unit,
    onLeadSubmit: (blockId: String) -> Unit,
    /** The viewer's progress per joined challenge id. */
    challengeProgress: Map<String, ChallengeProgress>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    onWriteReview: (() -> Unit)? = null,
    /** "Write a review" / "Update your review" for [onWriteReview]. */
    @StringRes reviewActionLabel: Int? = null,
    /** Anything the host injects under the hero; null leaves no slot, so the blocks keep their spacing. */
    heroAccessory: (@Composable () -> Unit)? = null,
    scheduleContent: @Composable () -> Unit,
    showtimesContent: @Composable (HomePageBlock) -> Unit,
    /** Anything the host adds after the last block (Go's products, challenges, gift card). */
    footer: (@Composable () -> Unit)? = null,
    /**
     * The hero's secondary line (the place switcher and the street), set in
     * the hero's style; null keeps the hero's own location line.
     */
    heroPlaceLine: (@Composable (HeroLineStyle) -> Unit)? = null,
    /** How a brand page's `locationFinder` block draws: the host's picker of its studios. */
    locationFinder: (@Composable (HomePageBlock) -> Unit)? = null,
    /**
     * A page that doesn't lead with a hero opens on a brand cover
     * ([HomeBlockEntry.Cover]); a host computing [homeBlockEntries] itself
     * (for scroll targets) passes the same flag.
     */
    synthesizeCover: Boolean = false,
    /** The room a bar floating over the page's top takes; the leading cover runs under it. */
    coverTopInset: Dp = 0.dp,
    /**
     * How far [heroAccessory] rides up over the foot of the cover it follows
     * (the account card's lip); 0 keeps the usual gap.
     */
    heroAccessoryOverlap: Dp = 0.dp,
    /**
     * The business's mark and the page's scroll: the leading cover becomes a
     * profile header (the photo alone, the mark over its foot, the name and
     * lines on the page), and the hero accessory sits under it in the page's
     * gutter rather than riding up over the cover.
     */
    heroIdentity: HeroIdentity? = null,
) {
    val hasHeroAccessory = heroAccessory != null
    val entries = remember(context.page, showtimesBlockIds, onWriteReview != null, hasHeroAccessory, synthesizeCover) {
        homeBlockEntries(
            context.page,
            showtimesBlockIds,
            canWriteReview = onWriteReview != null,
            hasHeroAccessory = hasHeroAccessory,
            synthesizeCover = synthesizeCover,
        )
    }
    val leadingKey = entries.firstOrNull()?.key
    // Blocks below the fold rise into view once as they scroll up.
    val reveal = remember(listState) { HomeBlockReveal() }
    LaunchedEffect(reveal) {
        // Everything composed by the first frame is the opening screenful.
        withFrameNanos {}
        reveal.opened = true
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(BLOCK_GAP),
    ) {
        items(entries, key = { it.key }) { entry ->
            Box(Modifier.homeBlockRiseIn(entry.key, reveal, listState)) {
                when (entry) {
                    HomeBlockEntry.HeroAccessory -> {
                        val index = entries.indexOf(entry)
                        val followsCover = entries.getOrNull(index - 1).let {
                            it == HomeBlockEntry.Cover || (it is HomeBlockEntry.Block && it.block.kind == HomeBlockKind.Hero)
                        }
                        val rides = followsCover && heroAccessoryOverlap > 0.dp && heroIdentity == null
                        val seat = if (rides) Modifier.ridesOverCover(heroAccessoryOverlap) else Modifier
                        Box(seat.padding(horizontal = Spacing.lg)) { heroAccessory?.invoke() }
                    }
                    HomeBlockEntry.Cover -> BrandCover(
                        context,
                        heroPlaceLine,
                        topInset = coverTopInset,
                        identity = heroIdentity.takeIf { entry.key == leadingKey },
                    )
                    is HomeBlockEntry.Block -> HomeBlock(
                        // Only the cover the page opens on runs up under a floating bar.
                        topInset = if (entry.key == leadingKey) coverTopInset else 0.dp,
                        block = entry.block,
                        context = context,
                        actions = actions,
                        leadForm = leadForms[entry.block.id] ?: LeadFormState(),
                        leadBotChallengeUrl = leadBotChallengeUrl,
                        onLeadChange = { onLeadChange(entry.block.id, it) },
                        onLeadSubmit = { onLeadSubmit(entry.block.id) },
                        challengeProgress = challengeProgress,
                        onWriteReview = onWriteReview,
                        reviewActionLabel = reviewActionLabel,
                        scheduleContent = scheduleContent,
                        showtimesContent = showtimesContent,
                        heroPlaceLine = heroPlaceLine,
                        locationFinder = locationFinder,
                        identity = heroIdentity.takeIf { entry.key == leadingKey },
                    )
                }
            }
        }
        if (footer != null) {
            item(key = "footer") { Box(Modifier.homeBlockRiseIn("footer", reveal, listState)) { footer() } }
        }
    }
}

/**
 * The home page's scroll reveal, the same on web (`HomeBlockScrollReveal`)
 * and iPhone (`HomeBlockRiseIn`): a block that comes into view while the
 * page scrolls fades and rises [REVEAL_RISE] into place over [REVEAL_MS] on
 * the shared ease-out, once. Blocks the page opens on, or that land while it
 * sits still (a data reload), never animate; a revealed block never animates
 * again, even when the lazy list disposes it and composes it afresh on the
 * way back up, because [HomeBlockReveal] outlives its items.
 */
internal class HomeBlockReveal {
    /** Keys of blocks already shown, which never animate again. */
    val revealed = HashSet<Any>()

    /** False until the page's first frame: what composes before it is the opening screenful. */
    var opened = false
    private var batchStart = 0L
    private var index = 0

    /** Blocks that come into view together go [REVEAL_STAGGER_MS] apart, at most three steps. */
    fun nextDelay(): Int {
        val now = SystemClock.uptimeMillis()
        if (now - batchStart > 32) {
            batchStart = now
            index = 0
        } else {
            index++
        }
        return minOf(index, 3) * REVEAL_STAGGER_MS
    }
}

/** Web 14px, iPhone 14pt. */
private val REVEAL_RISE = 14.dp
private const val REVEAL_MS = 360
private const val REVEAL_STAGGER_MS = 50

/** `--qui-motion-ease-out`, as on web and iPhone. */
private val RevealEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
private fun Modifier.homeBlockRiseIn(key: Any, reveal: HomeBlockReveal, listState: LazyListState): Modifier {
    val reduceMotion = rememberReduceMotion()
    // Decided once, without subscribing this item to the scroll state.
    val startShown = remember(key) {
        Snapshot.withoutReadObservation {
            key in reveal.revealed || !reveal.opened || !listState.isScrollInProgress
        }
    }
    val progress = remember(key) { Animatable(if (startShown) 1f else 0f) }
    LaunchedEffect(key) {
        if (startShown) {
            reveal.revealed += key
            return@LaunchedEffect
        }
        // Composed ahead of the viewport (prefetch): wait, hidden, until the
        // block's top edge is actually on screen. The flow reads layout info
        // off the composition, so scrolling never recomposes the item.
        snapshotFlow {
            val info = listState.layoutInfo
            info.visibleItemsInfo.any { it.key == key && it.offset < info.viewportEndOffset - info.afterContentPadding }
        }.first { it }
        reveal.revealed += key
        progress.animateTo(
            1f,
            if (reduceMotion) {
                tween(SessionsMotion.REDUCED_MS)
            } else {
                tween(REVEAL_MS, delayMillis = reveal.nextDelay(), easing = RevealEaseOut)
            },
        )
    }
    // Read in the layer, so each animation frame only redraws: alpha and
    // translation never touch layout.
    return graphicsLayer {
        alpha = progress.value
        if (!reduceMotion) translationY = (1f - progress.value) * REVEAL_RISE.toPx()
    }
}

/** The gap between the page's blocks. */
private val BLOCK_GAP = Spacing.xl

/**
 * Lifts the account card [overlap] up over the foot of the cover above it,
 * seated on a fade from the cover into the page, edge to edge behind it,
 * rather than on the cover's hard bottom edge.
 */
@Composable
private fun Modifier.ridesOverCover(overlap: Dp): Modifier {
    val page = LocalBrandTheme.current.surfaceSecondaryBackground
    return pullUp(BLOCK_GAP + overlap).drawBehind {
        val height = (BLOCK_GAP + overlap).toPx()
        drawRect(
            Brush.verticalGradient(
                0f to page.copy(alpha = 0f),
                0.75f to page.copy(alpha = 0.85f),
                1f to page,
                startY = 0f,
                endY = height,
            ),
            size = Size(size.width, height),
        )
    }
}

/**
 * Draws [by] higher than its slot and gives the space back below, so the
 * content overlaps what's above it (later items draw on top) while the gap
 * under it stays the list's own.
 */
private fun Modifier.pullUp(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val px = by.roundToPx()
    layout(placeable.width, (placeable.height - px).coerceAtLeast(0)) { placeable.place(0, -px) }
}

@Composable
private fun HomeBlock(
    block: HomePageBlock,
    context: HomeBlockContext,
    actions: HomeBlockActions,
    leadForm: LeadFormState,
    leadBotChallengeUrl: String?,
    onLeadChange: (LeadFormState) -> Unit,
    onLeadSubmit: () -> Unit,
    challengeProgress: Map<String, ChallengeProgress>,
    onWriteReview: (() -> Unit)?,
    @StringRes reviewActionLabel: Int?,
    scheduleContent: @Composable () -> Unit,
    showtimesContent: @Composable (HomePageBlock) -> Unit,
    heroPlaceLine: (@Composable (HeroLineStyle) -> Unit)? = null,
    /** Anything the host adds after the last block (Go's products, challenges, gift card). */
    footer: (@Composable () -> Unit)? = null,
    locationFinder: (@Composable (HomePageBlock) -> Unit)? = null,
    topInset: Dp = 0.dp,
    identity: HeroIdentity? = null,
) {
    when (block.kind) {
        HomeBlockKind.Hero -> HeroBlock(block.hero, context, actions.onCta, heroPlaceLine, topInset = topInset, identity = identity)
        HomeBlockKind.Schedule -> scheduleContent()
        HomeBlockKind.Booking -> ScheduleCtaCard(actions.onOpenSchedule)
        HomeBlockKind.Reviews -> ReviewsBlock(
            block.reviews ?: ReviewsBlockConfig(),
            context,
            onWriteReview = onWriteReview,
            writeReviewLabel = reviewActionLabel,
        )
        HomeBlockKind.StaffCarousel -> block.staffCarousel?.let { StaffCarouselBlock(it, context, actions.onSelectStaff) }
        HomeBlockKind.ActivityCarousel -> block.activityCarousel?.let { ActivityCarouselBlock(it, context, actions.onSelectActivity) }
        HomeBlockKind.MediaCarousel -> block.mediaCarousel?.let { MediaCarouselBlock(it, context, actions.onCta) }
        HomeBlockKind.LinksGrid -> block.linksGrid?.let { LinksGridBlock(it, context, actions.onOpenUrl) }
        HomeBlockKind.ProductsGrid -> block.productsGrid?.let { ProductsGridBlock(it, context, actions.onOpenProduct, actions.onOpenProducts) }
        HomeBlockKind.RichText -> block.richText?.let { RichTextBlock(it, context, actions.onCta) }
        HomeBlockKind.CallToAction -> block.callToAction?.let { CallToActionBlock(it, actions.onCta) }
        HomeBlockKind.Faq -> block.faq?.let { FaqBlock(it) }
        HomeBlockKind.Location -> block.location?.let { LocationBlock(it, context, actions.onOpenMaps) }
        HomeBlockKind.LeadCapture -> if (context.page.emailMarketingCollecting) {
            LeadCaptureBlock(
                block.leadCapture ?: website.sessions.buyer.data.LeadCaptureBlockConfig(),
                context,
                leadForm,
                leadBotChallengeUrl,
                onLeadChange,
                onLeadSubmit,
            )
        }
        HomeBlockKind.Video -> block.video?.let { VideoBlock(it, context, actions.onOpenUrl) }
        HomeBlockKind.Stats -> block.stats?.let { StatsBlock(it) }
        HomeBlockKind.Goal -> block.goal?.let { GoalBlock(it) }
        HomeBlockKind.LogoStrip -> block.logoStrip?.let { LogoStripBlock(it, context, actions.onOpenUrl) }
        HomeBlockKind.FeaturedLeague -> block.featuredLeague?.let { FeaturedLeagueBlock(it, actions.onOpenLeague) }
        HomeBlockKind.ChallengeLeaderboard -> block.challengeLeaderboard?.let { config ->
            ChallengeLeaderboardBlock(config, context, config.challenge?.id?.let(challengeProgress::get), actions.onOpenChallenge)
        }
        HomeBlockKind.ChallengesList -> block.challengesList?.let { ChallengesListBlock(it, context, actions.onOpenChallenge) }
        HomeBlockKind.PricingTable -> block.pricingTable?.let { PricingTableBlock(it, context, actions.onOpenProduct) }
        HomeBlockKind.InstagramFeed -> block.instagramFeed?.let { InstagramFeedBlock(it, context, actions.onOpenUrl) }
        HomeBlockKind.Showtimes -> showtimesContent(block)
        HomeBlockKind.FeaturedSession -> block.featuredSession?.let {
            FeaturedEventBlock(it, context, pinnedSession = true, actions.onOpenSession, actions.onOpenProduction)
        }
        HomeBlockKind.FeaturedActivity -> block.featuredActivity?.let {
            FeaturedEventBlock(it, context, pinnedSession = false, actions.onOpenSession, actions.onOpenProduction)
        }
        HomeBlockKind.Highlights -> HighlightsBlock(context, block.highlights.resolvedLayout)
        HomeBlockKind.Amenities -> AmenitiesBlock(context, block.amenities.resolvedLayout)
        HomeBlockKind.Locations -> LocationsBlock(context, actions.onOpenMaps)
        HomeBlockKind.LocationFinder -> locationFinder?.invoke(block)
        HomeBlockKind.Unknown -> Unit
    }
}

/** A titled card standing in for the schedule — the app's Schedule tab is the calendar. */
@Composable
fun ScheduleCtaCard(onOpenSchedule: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(stringResource(R.string.homeblocks_schedule_title))
        SessionsButton(
            stringResource(R.string.homeblocks_view_schedule),
            onClick = onOpenSchedule,
            variant = ButtonVariant.Secondary,
            fullWidth = false,
        )
    }
}

/**
 * The whole home while the page loads, in the loaded page's own rows and
 * gaps: the gradient cover, the account card riding up over its foot (signed
 * in), a carousel section, and a section of tiles.
 */
@Composable
fun HomeBlocksSkeleton(
    modifier: Modifier = Modifier,
    coverTopInset: Dp = 0.dp,
    /**
     * The signed-in viewer's card under the cover, drawn in its own loading
     * state (the host passes it, with the business's name); null when signed out.
     */
    accountCard: (@Composable () -> Unit)? = null,
    /**
     * The page opens on a profile header ([HeroIdentity]): the skeleton draws
     * it in its final geometry from what's known of it ([ProfileHeaderSkeleton];
     * null knows nothing yet), with [origin] to resolve its images.
     */
    profile: ProfileSkeleton? = null,
) {
    val brand = LocalBrandTheme.current
    if (profile != null) {
        Column(modifier.fillMaxSize().clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(BLOCK_GAP)) {
            ProfileHeaderSkeleton(profile.preview, coverTopInset, profile.origin)
            if (accountCard != null) {
                Box(Modifier.padding(horizontal = Spacing.lg)) { accountCard() }
            }
            Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                SkeletonText(characters = 8, style = SessionsType.sectionTitle)
                SkeletonText(characters = 14, style = SessionsType.rowSubtitle)
                repeat(3) { SkeletonView(Modifier.fillMaxWidth().height(72.dp), shape = brand.radii.cardShape) }
            }
        }
        return
    }
    Column(modifier.fillMaxSize().clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(BLOCK_GAP)) {
        // The hero as it draws with no media: the brand's own gradient at the
        // gradient hero's height, its title, line and button drawn in white
        // the way its text is — not a grey slab where the colour will land.
        Box(
            Modifier.fillMaxWidth().height(SKELETON_HERO_HEIGHT + coverTopInset).background(brandGradientBrush()),
            contentAlignment = Alignment.BottomStart,
        ) {
            CompositionLocalProvider(LocalSkeletonTint provides Color.White) {
                Column(
                    Modifier.padding(Spacing.xl).padding(bottom = if (accountCard != null) ACCOUNT_CARD_OVERLAP else 0.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    SkeletonText(characters = 16, style = SessionsType.pageTitle.copy(fontSize = 30.sp))
                    SkeletonText(characters = 30, style = SessionsType.rowSubtitle)
                }
            }
        }
        if (accountCard != null) {
            Box(Modifier.ridesOverCover(ACCOUNT_CARD_OVERLAP).padding(horizontal = Spacing.lg)) { accountCard() }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SkeletonText(characters = 14, style = SessionsType.sectionTitle, modifier = Modifier.padding(horizontal = Spacing.lg))
            Row(Modifier.padding(horizontal = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                repeat(3) { SkeletonView(Modifier.size(width = 150.dp, height = 140.dp), shape = brand.radii.cardShape) }
            }
        }
        FeatureTilesSkeleton()
    }
}

/** What the profile header's skeleton knows: the page's preview (null: nothing yet) and the site's origin. */
class ProfileSkeleton(val preview: website.sessions.buyer.data.BusinessPagePreview?, val origin: String)

/** How far the account card rides up over the cover: the hosts' `heroAccessoryOverlap`. */
val ACCOUNT_CARD_OVERLAP = Spacing.lg

/** The gradient hero's band, as [HeroBlock] draws it without media. */
private val SKELETON_HERO_HEIGHT = 260.dp

/** The page couldn't load: say so plainly and offer a retry. */
@Composable
fun HomeBlocksError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    ErrorState(onRetry = onRetry, modifier = modifier.fillMaxSize())
}
