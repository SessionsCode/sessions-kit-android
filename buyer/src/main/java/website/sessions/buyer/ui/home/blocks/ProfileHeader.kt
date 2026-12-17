package website.sessions.buyer.ui.home.blocks

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlinx.coroutines.flow.distinctUntilChanged
import website.sessions.buyer.R
import website.sessions.buyer.data.BusinessPagePreview
import website.sessions.buyer.data.HeroBackgroundKind
import website.sessions.buyer.data.HeroBlockConfig
import website.sessions.buyer.data.HeroCta
import website.sessions.buyer.data.HomeAssets
import website.sessions.buyer.data.HomeStatusTag
import website.sessions.buyer.data.TestModeClearing
import website.sessions.buyer.data.profileTagline
import website.sessions.buyer.data.repeatsName
import website.sessions.buyer.data.strongIndex
import website.sessions.buyer.ui.home.BusinessNavMenuAnchor
import website.sessions.buyer.ui.home.BusinessNavPage
import website.sessions.buyer.ui.home.LocalBusinessNav
import website.sessions.core.design.Avatar
import website.sessions.core.design.ConfirmIllustration
import website.sessions.core.design.ConfirmIllustrationKind
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.ThumbHash
import website.sessions.core.design.brandGradientBrush
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.initials
import website.sessions.core.design.rememberReduceMotion

/**
 * The business's mark for the page's opening cover, and the host's hooks into
 * the page's scroll. Given to [HomeBlocksContent], it turns the leading cover
 * into a profile header: the photo alone on top, the mark riding over its
 * foot, and the name, lines and calls to action on the page below. iOS's
 * `HeroIdentity` (`HomeBlocksView.heroIdentity`).
 */
class HeroIdentity(
    val iconUrl: String?,
    val iconThumbHash: String? = null,
    /** The status bar and top app bar's height over the cover, which it runs up under. */
    val barInset: Dp,
    /**
     * How far the page has scrolled past the cover's top, in px; read in the
     * draw phase, so scrolling never recomposes. Large once the cover has gone.
     */
    val scrolled: () -> Int,
    /** How far the page is pulled down past its top (pull to refresh), 0 to 1 and past. */
    val pull: () -> Float = { 0f },
    /**
     * Told whether the business's name has started under the bar: the bar's
     * title comes in as it goes, so the reveal is done by the time the name
     * has gone, and never before it reaches the bar.
     */
    val onNameUnderBar: (Boolean) -> Unit = {},
    /** Picking Home again in the name's menu: back up to the header. */
    val onReselect: (() -> Unit)? = null,
    /** The host's control beside the mark, after the demo or test mode tag (Go's heart). */
    val corner: (@Composable () -> Unit)? = null,
)

/** The mark's size; [nameTop] measures from it. */
val PROFILE_MARK_SIZE = 76.dp

/** The gap between the mark and the name under it. */
private val MARK_NAME_GAP = 6.dp

/** The profile header's photo band: a wide one, or a shorter one for the brand's gradient, which has nothing to show. */
fun profileCoverHeight(hasMedia: Boolean, barInset: Dp): Dp = (if (hasMedia) 250.dp else 140.dp) + barInset

/**
 * The page's opening cover as a profile header. The photo (or the brand's
 * gradient) runs edge to edge under the bars with no words on it; as the
 * page scrolls it drifts at a little under half speed, softening as it goes,
 * and pulled down it eases in. The words scroll with the page, solid, until
 * they reach the bar, then fade (and soften, Android 12+) as they pass under
 * it, gone as their foot goes under. With animations off the photo holds
 * still and the words only fade.
 */
@Composable
internal fun ProfileHeader(
    config: HeroBlockConfig?,
    context: HomeBlockContext,
    identity: HeroIdentity,
    onCta: (HeroCta) -> Unit,
    placeLine: (@Composable (HeroLineStyle) -> Unit)?,
) {
    val brand = LocalBrandTheme.current
    val density = LocalDensity.current
    val reduceMotion = rememberReduceMotion()
    val hasMedia = config?.hasMedia == true
    val coverHeight = profileCoverHeight(hasMedia, identity.barInset)
    val coverPx = with(density) { coverHeight.toPx() }
    val barPx = with(density) { identity.barInset.toPx() }
    val halfMarkPx = with(density) { (PROFILE_MARK_SIZE / 2).toPx() }
    val nameTopPx = with(density) { (PROFILE_MARK_SIZE + MARK_NAME_GAP).toPx() }
    var wordsHeight by remember { mutableIntStateOf(0) }
    val scrolled = rememberUpdatedState(identity.scrolled)
    val report = rememberUpdatedState(identity.onNameUnderBar)

    // The words' top on screen: the cover's foot, less the mark's half, less the scroll.
    fun wordsTop(): Float = coverPx - halfMarkPx - scrolled.value().toFloat()

    LaunchedEffect(coverPx, barPx) {
        snapshotFlow { wordsTop() + nameTopPx < barPx }
            .distinctUntilChanged()
            .collect { report.value(it) }
    }

    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(coverHeight).clipToBounds()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (reduceMotion) return@graphicsLayer
                        val past = scrolled.value().toFloat().coerceIn(0f, size.height)
                        val progress = (past / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        // A layer behind the page: it drifts, softens and dims as it goes.
                        translationY = past * 0.4f
                        val zoom = 1f + identity.pull().coerceIn(0f, 1.5f) * 0.08f
                        scaleX = zoom
                        scaleY = zoom
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && progress > 0.02f) {
                            val radius = 10.dp.toPx() * progress
                            BlurEffect(radius, radius, TileMode.Clamp)
                        } else {
                            null
                        }
                    },
            ) {
                when (config?.background?.kind) {
                    HeroBackgroundKind.Image -> CoverImage(context.asset(config?.background?.image?.url), config?.background?.image?.thumbhash)
                    HeroBackgroundKind.Video -> CoverImage(context.asset(config?.background?.video?.poster?.url), config?.background?.video?.poster?.thumbhash)
                    else -> Box(Modifier.fillMaxSize().background(brandGradientBrush()))
                }
                // Dims a touch as it scrolls away, as iOS's brightness does.
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = if (reduceMotion) 0f else (scrolled.value().toFloat() / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f) * 0.12f
                        }
                        .background(Color.Black),
                )
            }
        }

        val placeStyle = HeroLineStyle(
            darkText = brand.colorScheme == website.sessions.core.design.BrandColorScheme.Light,
            horizontalAlignment = Alignment.Start,
            shadow = null,
            ink = brand.surfacePrimaryText,
        )
        Column(
            Modifier
                .riseOver(PROFILE_MARK_SIZE / 2)
                .padding(horizontal = Spacing.lg)
                .widthIn(max = 560.dp)
                .onSizeChanged { wordsHeight = it.height }
                .graphicsLayer {
                    val progress = ((barPx - wordsTop()) / wordsHeight.coerceAtLeast(1)).coerceIn(0f, 1f)
                    // Eased: the part still below the bar stays readable while the top goes under.
                    val fade = progress * progress
                    alpha = 1f - fade
                    renderEffect = if (!reduceMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && fade > 0.02f) {
                        val radius = 4.dp.toPx() * fade
                        BlurEffect(radius, radius, TileMode.Decal)
                    } else {
                        null
                    }
                },
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MARK_NAME_GAP)) {
                // The demo or test mode tag and the host's control (Go's heart) beside the mark,
                // level with its foot (on the page, clear of the photo), as on the web.
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileMark(context.page.businessName, identity.iconUrl, identity.iconThumbHash)
                    val tag = context.page.statusTag
                    if (tag != null || identity.corner != null) {
                        Row(
                            Modifier.padding(bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            tag?.let {
                                ProfileStatusTag(
                                    it,
                                    clearing = context.page.testModeClearing,
                                    isTestMode = context.page.isTestMode,
                                    viewerIsOnTeam = context.page.viewerIsOnTeam,
                                )
                            }
                            identity.corner?.invoke()
                        }
                    }
                }
                ProfileName(context.page.businessName, identity.onReselect)
            }
            profileTagline(config?.headline, context.page.businessName)?.let { tagline ->
                Text(tagline, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            }
            // A page with places to switch between: the line names the place;
            // an operator's subheadline still leads, above it.
            val subheadline = config?.subheadline?.takeIf { it.isNotEmpty() }
                ?: if (placeLine == null) {
                    // The location's name, unless it only repeats the business's.
                    context.page.heroLocationName?.takeUnless { repeatsName(it, context.page.businessName) }
                } else {
                    null
                }
            subheadline?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
            placeLine?.invoke(placeStyle)
            val ctas = config?.ctas.orEmpty().take(3)
            if (ctas.isNotEmpty()) ProfileCtaRow(ctas, onCta)
        }
    }
}

/**
 * The profile header's "Example", "Sample", "Private" or "Test mode" tag: a soft pill in the brand's
 * accent led by its mark, opening a sheet that says what it means. The web's `HeroHelpTag`, iOS's
 * `HeroStatusTagButton`.
 */
@Composable
private fun ProfileStatusTag(
    tag: HomeStatusTag,
    clearing: TestModeClearing,
    isTestMode: Boolean,
    viewerIsOnTeam: Boolean,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    var explaining by remember { mutableStateOf(false) }
    val label = stringResource(
        when (tag) {
            HomeStatusTag.Demo -> R.string.homeblocks_status_demo_label
            HomeStatusTag.Sample -> R.string.homeblocks_status_sample_label
            HomeStatusTag.Private -> R.string.homeblocks_status_private_label
            HomeStatusTag.TestMode -> R.string.homeblocks_status_testmode_label
        },
    )
    // Every tag leads with its mark: an example's eye ("look around"), a sample's key (handed to its
    // owner), a private business's closed eye (out of sight), test mode's flask (checkout's too).
    val mark = when (tag) {
        HomeStatusTag.Demo -> Icons.Outlined.Visibility
        HomeStatusTag.Sample -> Icons.Outlined.Key
        HomeStatusTag.Private -> Icons.Outlined.VisibilityOff
        HomeStatusTag.TestMode -> Icons.Outlined.Science
    }
    val description = stringResource(R.string.homeblocks_status_help_a11y, label)
    // A 12% tint all but vanishes on a near-black page; a touch more keeps it reading as a pill.
    val tint = if (brand.colorScheme == website.sessions.core.design.BrandColorScheme.Dark) 0.18f else 0.12f
    Row(
        modifier
            // Compose widens a small clickable's touch area to 48dp in hit testing, so the pill keeps its size.
            .clip(CircleShape)
            .clickable(role = Role.Button) { explaining = true }
            .semantics(mergeDescendants = true) { contentDescription = description }
            .background(brand.accent.copy(alpha = tint))
            .heightIn(min = 30.dp)
            .padding(start = 10.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(mark, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(14.dp))
        Text(label, style = SessionsType.captionStrong, color = brand.accentText, maxLines = 1)
    }
    if (explaining) ProfileStatusSheet(tag, clearing, isTestMode, viewerIsOnTeam, onDismiss = { explaining = false })
}

/**
 * What the tag means: the shared spot illustration on a soft band in the brand's accent, a line
 * saying what the tag is, then its points, each led by its icon on a soft tile — the shape of
 * checkout's Test mode explainer, iOS's `HeroStatusTagSheet` and the web's `HeroHelpTag` sheet. A
 * throwaway test business says it is deleted after a day, a business that set up payments that
 * its test bookings are cleared after a week, and any other that they stay (`testRecordClearing`).
 * A private business that is also in test mode says so, as its tag outranks Test mode's.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileStatusSheet(
    tag: HomeStatusTag,
    clearing: TestModeClearing,
    isTestMode: Boolean,
    viewerIsOnTeam: Boolean,
    onDismiss: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val bandTint = if (brand.colorScheme == website.sessions.core.design.BrandColorScheme.Dark) 0.18f else 0.12f
    val points: List<Pair<ImageVector, Int>> = when (tag) {
        HomeStatusTag.Demo -> listOf(
            Icons.Outlined.ConfirmationNumber to R.string.homeblocks_status_demo_free,
            Icons.Outlined.Schedule to R.string.homeblocks_status_demo_cleared,
            Icons.Outlined.Person to R.string.homeblocks_status_demo_account,
        )
        HomeStatusTag.Sample -> listOf(
            Icons.Outlined.Group to R.string.homeblocks_status_sample_team,
            Icons.Outlined.Settings to R.string.homeblocks_status_sample_change,
            Icons.Outlined.Key to R.string.homeblocks_status_sample_keys,
        )
        HomeStatusTag.Private -> listOfNotNull(
            Icons.Outlined.Search to R.string.homeblocks_status_private_hidden,
            (Icons.Outlined.Science to R.string.homeblocks_status_private_test_mode).takeIf { isTestMode },
            // How to go public is for the team, who can act on it.
            (Icons.Outlined.Settings to R.string.homeblocks_status_private_go_public).takeIf { viewerIsOnTeam },
            // Its one tag hides Test mode's, so it carries how to go live too.
            (Icons.Outlined.AccountBalanceWallet to R.string.homeblocks_status_testmode_go_live)
                .takeIf { viewerIsOnTeam && isTestMode },
        )
        // Test mode covers every way to pay, not just cards: a wallet leads.
        HomeStatusTag.TestMode -> listOfNotNull(
            Icons.Outlined.AccountBalanceWallet to R.string.homeblocks_status_testmode_no_charge,
            when (clearing) {
                TestModeClearing.Deleted -> Icons.Outlined.Delete to R.string.homeblocks_status_testmode_throwaway
                TestModeClearing.Kept -> Icons.Outlined.Schedule to R.string.homeblocks_status_testmode_kept
                TestModeClearing.Cleared -> Icons.Outlined.Schedule to R.string.homeblocks_status_testmode_cleared
            },
            // How to go live is for the team, who can act on it.
            (Icons.Outlined.Settings to R.string.homeblocks_status_testmode_go_live).takeIf { viewerIsOnTeam },
        )
    }
    // Risen to its content, never half way: half way hid the last point under the gesture bar.
    SessionsModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = brand.surfacePrimaryBackground,
        shape = brandSheetShape(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(brand.radii.card))
                    .background(brand.accent.copy(alpha = bandTint))
                    .padding(vertical = Spacing.md),
                contentAlignment = Alignment.Center,
            ) {
                ConfirmIllustration(
                    when (tag) {
                        HomeStatusTag.Demo -> ConfirmIllustrationKind.Demo
                        HomeStatusTag.Sample -> ConfirmIllustrationKind.Sample
                        HomeStatusTag.Private -> ConfirmIllustrationKind.PrivateBusiness
                        HomeStatusTag.TestMode -> ConfirmIllustrationKind.TestMode
                    },
                    width = 136.dp,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(
                        when (tag) {
                            HomeStatusTag.Demo -> R.string.homeblocks_status_demo_title
                            HomeStatusTag.Sample -> R.string.homeblocks_status_sample_title
                            HomeStatusTag.Private -> R.string.homeblocks_status_private_title
                            HomeStatusTag.TestMode -> R.string.homeblocks_status_testmode_title
                        },
                    ),
                    style = SessionsType.sectionTitle,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(
                        when (tag) {
                            HomeStatusTag.Demo -> R.string.homeblocks_status_demo_body
                            HomeStatusTag.Sample -> R.string.homeblocks_status_sample_body
                            HomeStatusTag.Private -> R.string.homeblocks_status_private_body
                            HomeStatusTag.TestMode -> R.string.homeblocks_status_testmode_body
                        },
                    ),
                    style = SessionsType.rowSubtitle,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
            points.forEach { (icon, text) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(brand.radii.nested.smShape)
                            .background(brand.accent.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(22.dp))
                    }
                    Text(stringResource(text), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** The cover's photo, its ThumbHash colour under it while it loads. */
@Composable
private fun CoverImage(url: String?, thumbhash: String?) {
    val tone = remember(thumbhash) { ThumbHash.averageColor(thumbhash) }
    Box(Modifier.fillMaxSize().then(if (tone != null) Modifier.background(tone) else Modifier)) {
        BlockImage(url, Modifier.fillMaxSize(), placeholder = tone == null)
    }
}

/** The business's mark, ringed in the page's colour so it cuts out of the photo's foot. */
@Composable
internal fun ProfileMark(name: String, iconUrl: String?, thumbHash: String?) {
    val brand = LocalBrandTheme.current
    val shape = RoundedCornerShape(minOf(PROFILE_MARK_SIZE * 0.28f, brand.radii.round))
    Box(
        Modifier
            .shadow(14.dp, shape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.18f))
            .clearAndSetSemantics { },
    ) {
        Avatar(
            imageUrl = iconUrl,
            initials = initials(name),
            diameter = PROFILE_MARK_SIZE,
            brandFill = true,
            rounded = true,
            thumbHash = thumbHash,
        )
        // The ring over the mark's edge, as iOS strokes it inside.
        Box(Modifier.size(PROFILE_MARK_SIZE).border(BorderStroke(4.dp, brand.surfaceSecondaryBackground), shape))
    }
}

/**
 * The business's name at the page's largest size. Where the host has a
 * business nav it is a button with a chevron that opens the business's pages,
 * so they're a tap away from the top of its home (Go has no tabs for them).
 */
@Composable
private fun ProfileName(name: String, onReselect: (() -> Unit)?) {
    val brand = LocalBrandTheme.current
    val nav = LocalBusinessNav.current
    val style = SessionsType.coverTitle.copy(letterSpacing = (-0.02).em)
    if (nav == null) {
        Text(name, style = style, color = brand.surfacePrimaryText, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
        return
    }
    val hint = stringResource(R.string.businessnav_hint)
    BusinessNavMenuAnchor(nav, BusinessNavPage.Home, onReselect = onReselect) { expanded, toggle ->
        Row(
            Modifier
                .clip(brand.radii.nested.smShape)
                .clickable(onClickLabel = hint, role = Role.Button, onClick = toggle)
                .semantics(mergeDescendants = true) {
                    heading()
                    contentDescription = name
                    if (expanded) collapse { toggle(); true } else expand { toggle(); true }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, style = style, color = brand.surfacePrimaryText, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.padding(start = Spacing.xs).size(26.dp).rotate(if (expanded) 180f else 0f),
            )
        }
    }
}

/**
 * The calls to action on the page: one solid accent button (the first marked
 * primary), the rest outlined in the page's ink. On a phone, one column, each
 * button the content's full width, lined up with the account card under the
 * header; wider, a row that wraps.
 */
@Composable
private fun ProfileCtaRow(ctas: List<HeroCta>, onCta: (HeroCta) -> Unit) {
    val strong = ctas.strongIndex()
    HeroCtaLayout(ctas.size, Modifier.padding(top = Spacing.xs)) { index, fill ->
        val cta = ctas[index]
        ProfileCtaChip(cta.label, index == strong, onClick = { onCta(cta) }, fill = fill)
    }
}

@Composable
private fun ProfileCtaChip(label: String, primary: Boolean, onClick: (() -> Unit)?, fill: Boolean, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Box(
        modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = HERO_CTA_MIN_HEIGHT)
            .clip(brand.radii.roundShape)
            .background(if (primary) brand.accent else brand.surfacePrimaryBackground)
            .then(if (primary) Modifier else Modifier.border(BorderStroke(1.dp, brand.surfacePrimaryBorder), brand.radii.roundShape))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm + 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = SessionsType.rowTitleStrong,
            color = if (primary) brand.accentOn else brand.surfacePrimaryText,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The profile header while the page loads, in the loaded one's geometry: the
 * cover's band at its real height (the photo, its ThumbHash colour under it,
 * else the brand's gradient), the mark riding over its foot, then the name,
 * lines and buttons. Whatever [preview] knows draws for real (a saved page
 * knows everything; a list row its name, mark and cover); the rest draws as
 * skeleton bars, so nothing moves when the page lands.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileHeaderSkeleton(preview: BusinessPagePreview?, barInset: Dp, origin: String) {
    val brand = LocalBrandTheme.current
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(profileCoverHeight(preview?.cover != null, barInset)).clipToBounds()) {
            val cover = preview?.cover
            when {
                cover != null -> CoverImage(HomeAssets.resolve(cover.url, origin), cover.thumbhash)
                preview != null -> Box(Modifier.fillMaxSize().background(brandGradientBrush()))
                else -> SkeletonView(Modifier.fillMaxSize(), shape = androidx.compose.ui.graphics.RectangleShape)
            }
        }
        Column(
            Modifier.riseOver(PROFILE_MARK_SIZE / 2).padding(horizontal = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MARK_NAME_GAP)) {
                if (preview != null) {
                    ProfileMark(preview.name, preview.iconUrl?.let { HomeAssets.resolve(it, origin) }, preview.iconThumbHash)
                } else {
                    val shape = RoundedCornerShape(minOf(PROFILE_MARK_SIZE * 0.28f, brand.radii.round))
                    Box(Modifier.border(BorderStroke(4.dp, brand.surfaceSecondaryBackground), shape)) {
                        SkeletonView(Modifier.size(PROFILE_MARK_SIZE), shape = shape)
                    }
                }
                val name = preview?.name?.takeIf { it.isNotBlank() }
                if (name != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = SessionsType.coverTitle.copy(letterSpacing = (-0.02).em), color = brand.surfacePrimaryText, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.padding(start = Spacing.xs).size(26.dp))
                    }
                } else {
                    SkeletonText(characters = 14, style = SessionsType.coverTitle)
                }
            }
            if (preview != null && preview.knowsText) {
                preview.tagline?.let { Text(it, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText) }
                preview.subheadline?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
                if (preview.ctas.isNotEmpty()) {
                    // Dimmed until the page can act on them.
                    val shown = preview.ctas.take(3)
                    // Inert placeholders: TalkBack reads the buttons once, when they land.
                    HeroCtaLayout(shown.size, Modifier.padding(top = Spacing.xs).graphicsLayer { alpha = 0.6f }.clearAndSetSemantics {}) { index, fill ->
                        ProfileCtaChip(shown[index].label, shown[index].primary, onClick = null, fill = fill)
                    }
                }
            } else {
                SkeletonText(characters = 34, style = SessionsType.rowSubtitle, lines = 2)
            }
        }
    }
}

/**
 * Draws [by] higher than its slot and gives the space back below, so the
 * words ride up over the cover's foot (drawn after it, so on top).
 */
private fun Modifier.riseOver(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val px = by.roundToPx()
    layout(placeable.width, (placeable.height - px).coerceAtLeast(0)) { placeable.place(0, -px) }
}
