package website.sessions.buyer.ui.session

import android.icu.text.ListFormatter
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import coil.compose.AsyncImage
import website.sessions.buyer.R
import website.sessions.buyer.ui.booking.SessionAlertOffer
import website.sessions.buyer.ui.booking.label
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsModalBottomSheet
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.design.ThumbHashImage
import website.sessions.core.design.brandSheetShape
import website.sessions.core.design.initials
import website.sessions.core.design.sessionsImageLoader
import website.sessions.core.design.skeletonShimmer

// The session page's chrome, the Android twin of iPhone's (#6769): the photo
// edge to edge under the bar, the business's mark riding its foot, the title
// with the day and who leads it, and a bar that holds only its buttons until
// the title has scrolled under it, when the page's own surface fills in behind
// it and a pill names the session. Scrolling, the photo drifts, softens and
// dims; pulled, it stretches; the words lift off before they reach the bar.
// Under reduced motion only the fades remain.

/** The business mark's size in the heading. */
internal val SessionMarkSize = 52.dp

/** The mark's soft shadow: the platform's own elevation shadow, as a raised surface casts. */
internal val SessionMarkElevation = 6.dp

/** The ring of page surface around the mark, where it rides the photo's foot. */
internal val SessionMarkRing = 3.dp

/** How far the title climbs while it fades under the bar: short, so it has gone by the time the pill names it. */
internal val SessionHeadingFadeSpan = 56.dp

/** The gap under the bar where the words start to fade. */
private val SessionHeadingFadeGap = 16.dp

/** Extra scroll on a short page past the photo, so the title can always reach the bar. */
internal val SessionHeadingRunway = 32.dp

/** Each "More like this" row's face: an instructor's photo, the business's mark. */
internal val SessionMoreFaceSize = 28.dp

/**
 * How far words under a cover have gone under the bar: 0 while their top sits [gapPx] clear of
 * the bar's foot ([barBottomPx]), 1 once they have climbed their own height (at most [spanPx]).
 * The bar takes the title over at half. iPhone's `coverWordsFadeProgress`.
 */
internal fun coverWordsFadeProgress(topPx: Float, heightPx: Float, barBottomPx: Float, spanPx: Float, gapPx: Float, trailingPx: Float = 0f): Float {
    val start = barBottomPx + gapPx
    val span = minOf(maxOf(heightPx, 1f), spanPx) + maxOf(trailingPx, 0f)
    return ((start - topPx) / span).coerceIn(0f, 1f)
}

/**
 * [now] (a part's [coverWordsFadeProgress] as the page sits) measured from [atRest] (its progress
 * before any scroll) instead of from nothing: whole while the page rests, gone at the same point
 * as before. A part that rests fully past the fade goes as soon as the page [scrolled].
 */
internal fun coverWordsFadeFromRest(now: Float, atRest: Float, scrolled: Boolean): Float {
    if (atRest <= 0f) return now
    if (atRest >= 1f) return if (scrolled) 1f else 0f
    return ((now - atRest) / (1f - atRest)).coerceIn(0f, 1f)
}

/**
 * The page's scroll, read by the parts that move with it: where each part sits in the scroll
 * content, so its fade can be worked out from the scroll offset in the draw phase alone.
 */
@Stable
internal class SessionScrollEffects(
    /** The scroll offset, px. */
    val scrolled: () -> Int,
    /** How far a pull has stretched the photo, px (0 under reduced motion). */
    val pull: () -> Float,
    /** The bar's foot, from the screen's top, px. */
    val barBottomPx: Float,
    /** The fade's span and gap, px. */
    val spanPx: Float,
    val gapPx: Float,
    /** Whether the parts move as well as fade (false under reduced motion). */
    val moves: Boolean,
    val density: Density,
) {
    /** The scroll content's coordinates, which the parts measure themselves against. */
    var content: LayoutCoordinates? = null

    /** The title block's top and height in the scroll content, px. */
    var titleTop by mutableFloatStateOf(Float.NaN)
    var titleHeight by mutableFloatStateOf(0f)

    /**
     * [coverWordsFadeProgress] for a part at [top] in the content, [height] tall. [trailingPx] stretches the fade past the part's own height, so it leaves with what is under it.
     */
    fun progress(top: Float, height: Float, trailingPx: Float = 0f): Float {
        if (top.isNaN()) return 0f
        // Where it sits before any scroll: a part that already rests near the bar (the mark, on a
        // page with no photo to push it down) fades from there, never sitting faded at rest.
        val now = coverWordsFadeProgress(top - scrolled() + pull(), height, barBottomPx, spanPx, gapPx, trailingPx)
        val atRest = coverWordsFadeProgress(top, height, barBottomPx, spanPx, gapPx, trailingPx)
        return coverWordsFadeFromRest(now, atRest, scrolled = scrolled() > 0)
    }

    /** The title block's own progress: the bar takes over at half. */
    fun titleProgress(): Float = progress(titleTop, titleHeight)
}

/**
 * The page's [SessionScrollEffects]: [barBottom] is the bar's foot from the screen's top (0 for a
 * page under a host's own bar, where the words fade as they leave the top), [pull] how far a
 * refresh pull has stretched the photo.
 */
@Composable
internal fun rememberSessionScrollEffects(
    scroll: ScrollState,
    barBottom: Dp,
    reduceMotion: Boolean,
    pull: () -> Float = { 0f },
): SessionScrollEffects {
    val density = LocalDensity.current
    return remember(scroll, barBottom, reduceMotion, density) {
        with(density) {
            SessionScrollEffects(
                scrolled = { scroll.value },
                pull = pull,
                barBottomPx = barBottom.toPx(),
                spanPx = SessionHeadingFadeSpan.toPx(),
                gapPx = SessionHeadingFadeGap.toPx(),
                moves = !reduceMotion,
                density = density,
            )
        }
    }
}

/** Where [node] sits in the scroll content: its top, px. */
private fun SessionScrollEffects.topOf(node: LayoutCoordinates): Float =
    content?.takeIf { it.isAttached && node.isAttached }?.localPositionOf(node, Offset.Zero)?.y ?: Float.NaN

/**
 * The words lifting off as they near the bar: they fade, and (unless reduced motion) soften,
 * shrink a touch and sink, gone by the time their top reaches it. [onPlaced] hears where the part
 * sits, for the title block's handoff; [extraAlpha] multiplies in (the handoff's last fade).
 */
internal fun Modifier.coverWordsScrollFade(
    effects: SessionScrollEffects?,
    extraAlpha: () -> Float = { 1f },
    /**
     * How much further than its own height it takes to fade: the mark over the title starts to go
     * as it reaches the bar but leaves with the title, never ahead of it.
     */
    trailing: Dp = 0.dp,
    onPlaced: ((top: Float, height: Float) -> Unit)? = null,
): Modifier {
    if (effects == null) return this
    return composed {
        // Where the part sits in the scroll content, kept across recompositions. It only changes
        // when the page lays out again, not as it scrolls, so it is heard on placement.
        val placed = remember { floatArrayOf(Float.NaN, 0f) }
        fadeLayer(effects, placed, extraAlpha, trailing, onPlaced)
    }
}

private fun Modifier.fadeLayer(
    effects: SessionScrollEffects,
    placed: FloatArray,
    extraAlpha: () -> Float,
    trailing: Dp,
    onPlaced: ((top: Float, height: Float) -> Unit)?,
): Modifier =
    this
        .onPlaced { node ->
            placed[0] = effects.topOf(node)
            placed[1] = node.size.height.toFloat()
            onPlaced?.invoke(placed[0], placed[1])
        }
        .graphicsLayer {
            val progress = effects.progress(placed[0], placed[1], trailing.toPx())
            alpha = (1f - progress) * extraAlpha()
            if (effects.moves) {
                val scale = 1f - progress * 0.04f
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 1f)
                translationY = progress * 24.dp.toPx()
                blur(progress * 6.dp.toPx())
            }
        }

/** A Gaussian blur of [radius] px, where the platform has one (API 31+); nothing below. */
private fun GraphicsLayerScope.blur(radius: Float) {
    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) blurEffect(radius) else null
}

/**
 * A blur of [radius] px rounded to the whole pixel, made once per radius: a scroll asks for the same
 * few radii frame after frame, so no new effect object per frame. Null below half a pixel.
 */
private fun blurEffect(radius: Float): BlurEffect? {
    val px = radius.roundToInt()
    if (px <= 0) return null
    return BlurEffects.getOrPut(px) { BlurEffect(px.toFloat(), px.toFloat(), TileMode.Clamp) }
}

private val BlurEffects = HashMap<Int, BlurEffect>()

/** A rectangle open at the top: clips the photo's sides and foot while letting a pull grow it past its top. */
private object OpenTopShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(0f, -100_000f, size.width, size.height))
}

/** Width ÷ height of the session page's photo band on a phone: `COVER_ASPECT`, what covers are uploaded at. */
internal const val SESSION_COVER_ASPECT = 3f / 2f

/** The band from [SessionCoverWideFrom] wide (a tablet, a phone on its side): `COVER_WIDE_ASPECT`. */
internal const val SESSION_COVER_WIDE_ASPECT = 16f / 9f

/** From this width the band takes [SESSION_COVER_WIDE_ASPECT], as iPhone's `SessionCoverBand` does. */
internal val SessionCoverWideFrom = 600.dp

/** The least photo a band shows below the bar, whatever its width. */
internal val SessionCoverMinimumClear = 120.dp

/**
 * The height of the session page's photo band for [width]: [SESSION_COVER_ASPECT] of it (16:9 from
 * 600dp), [topInset] included, never leaving less than 120dp of photo below the bar. For the band
 * and for anything that makes room for it (the page's scroll runway). iPhone's `SessionCoverBand`.
 */
internal fun sessionCoverBandHeight(width: Dp, topInset: Dp): Dp {
    val aspect = if (width >= SessionCoverWideFrom) SESSION_COVER_WIDE_ASPECT else SESSION_COVER_ASPECT
    return maxOf(width / aspect, topInset + SessionCoverMinimumClear)
}

/** Sizes the band to [sessionCoverBandHeight] of the width it is given (which must be bounded). */
internal fun Modifier.sessionCoverBand(topInset: Dp): Modifier = layout { measurable, constraints ->
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val height = sessionCoverBandHeight(width.toDp(), topInset).roundToPx()
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(width, height) { placeable.place(0, 0) }
}

/**
 * The activity's photo across the top of its page, edge to edge: a 3:2 band of the page's width,
 * measured *with* the [topInset] it runs up under (the status bar and the bar), so a cover
 * uploaded at 3:2 shows whole with the bar's buttons floating on its top ([sessionCoverBand]). While it loads: the whole ThumbHash picture,
 * then the row's smaller copy ([placeholderUrl]) if the row had one, then the full photo, each
 * over the last so nothing moves. With no [url] (a page opened from an id alone) the band holds
 * the photo's place. Pulled, it grows up from its foot; scrolled, it drifts at a little over half
 * the page's speed, softens and dims, as a layer behind the page. A show with key art and no photo
 * shows the key art blurred ([keyArt]). iPhone's `SessionPhotoCover`.
 */
@Composable
internal fun SessionPhotoBand(
    url: String?,
    placeholderUrl: String?,
    thumbHash: String?,
    topInset: Dp,
    effects: SessionScrollEffects?,
    modifier: Modifier = Modifier,
    /**
     * A show's one-sheet, the band's mark ([PosterMark]): with no [url] the band is the one-sheet
     * itself, blurred ([PosterCoverArt]), never the one-sheet cropped into the wide band.
     */
    keyArt: CoverArtImage? = null,
) {
    val brand = LocalBrandTheme.current
    val hashImage = remember(thumbHash) { ThumbHashImage.image(thumbHash) }
    var bandHeight by remember { mutableFloatStateOf(1f) }
    Box(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics {}
            .onPlaced { bandHeight = it.size.height.toFloat().coerceAtLeast(1f) }
            // Open at the top, so a pull can grow it past its own edge.
            .graphicsLayer {
                clip = true
                shape = OpenTopShape
            },
    ) {
        Box(Modifier.fillMaxWidth().sessionCoverBand(topInset))
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    if (effects == null) return@graphicsLayer
                    val pull = effects.pull()
                    if (pull > 0f) {
                        // Grows up from its foot to meet the screen's top.
                        val scale = (bandHeight + pull) / bandHeight
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    } else if (effects.moves) {
                        val scrolled = effects.scrolled().toFloat()
                        val progress = (scrolled / bandHeight).coerceIn(0f, 1f)
                        translationY = scrolled * 0.4f
                        blur(progress * 10.dp.toPx())
                    }
                }
                .drawWithContent {
                    drawContent()
                    // Dims as it goes, ~12% at most.
                    val scrolled = effects?.scrolled()?.toFloat() ?: 0f
                    val progress = (scrolled / bandHeight).coerceIn(0f, 1f)
                    if (progress > 0f && effects?.moves == true) drawRect(Color.Black.copy(alpha = progress * 0.12f))
                },
        ) {
            when {
                // A show with no production photo: its one-sheet, blurred; the sharp copy is the
                // band's mark.
                keyArt != null && url == null -> PosterCoverArt(poster = keyArt)
                // A page opened from an id alone: whether there's a photo is the session's to say.
                url == null && placeholderUrl == null && thumbHash == null ->
                    Box(Modifier.fillMaxSize().background(brand.surfaceTertiaryBackground).skeletonShimmer())
                else -> {
                    val average = remember(thumbHash) { website.sessions.core.design.ThumbHash.averageColor(thumbHash) }
                    Box(Modifier.fillMaxSize().background(average ?: brand.surfaceTertiaryBackground))
                    hashImage?.let {
                        Image(
                            BitmapPainter(it, filterQuality = FilterQuality.Low),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    placeholderUrl?.takeIf { it != url }?.let {
                        AsyncImage(
                            model = it,
                            imageLoader = sessionsImageLoader(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    url?.let {
                        AsyncImage(
                            model = it,
                            imageLoader = sessionsImageLoader(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The business's mark: its logo on a rounded square, ringed in the page's surface with a soft
 * shadow, as it rides the photo's foot on its home page's profile header.
 */
@Composable
internal fun SessionBusinessMark(name: String, iconUrl: String?, modifier: Modifier = Modifier, size: Dp = SessionMarkSize) {
    val brand = LocalBrandTheme.current
    val corner = minOf(size * 0.28f, brand.radii.round) + SessionMarkRing
    Box(
        modifier
            .shadow(SessionMarkElevation, RoundedCornerShape(corner), clip = false)
            .background(brand.surfaceSecondaryBackground, RoundedCornerShape(corner))
            .padding(SessionMarkRing)
            .semantics { contentDescription = name },
    ) {
        Avatar(imageUrl = iconUrl, initials = initials(name), diameter = size, brandFill = true, rounded = true)
    }
}

/** The business's mark at a "More like this" row's face size. */
@Composable
internal fun SessionMoreMark(name: String, iconUrl: String?) {
    Avatar(imageUrl = iconUrl, initials = initials(name), diameter = SessionMoreFaceSize, brandFill = true, rounded = true)
}

/**
 * Lays the mark out so its centre sits on the edge above it: drawn [lift] higher than its slot,
 * which gives that much of its height back to the page, so the title under it doesn't drop.
 */
internal fun Modifier.liftedBy(lift: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val px = lift.roundToPx()
    layout(placeable.width, (placeable.height - px).coerceAtLeast(0)) { placeable.place(0, -px) }
}

/** One person on the staff chip and in the Staff sheet. */
internal data class SessionStaffPerson(
    val key: String,
    val name: String,
    val initials: String,
    val imageUrl: String?,
    /** "Instructor", "Host" — said with the name, as the chip has no room to show it. */
    val role: String?,
    /** The start of their bio and their next sessions, for the chip's press-and-hold peek. */
    val bio: String? = null,
    val upcoming: List<website.sessions.buyer.data.StaffSessionRef> = emptyList(),
)

/** The names as the locale lists them: "Noor Haddad and Priya Anand". */
@Composable
internal fun listedNames(names: List<String>): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(names, locale) { ListFormatter.getInstance(locale).format(names) }
}

/** The faces shown before the rest go unshown: two overlap cleanly. */
private const val STAFF_CHIP_FACES = 2
private val StaffChipFace = 18.dp

/**
 * Who leads a session, as one small chip beside its day: their faces overlapping and their names
 * ("Noor Haddad", "Noor Haddad and Priya Anand"), a chevron, on a light neutral capsule. Drawn
 * ~30dp tall; the touch target is the platform's full 48dp. One person opens their profile,
 * several the Staff sheet. Null [onClick] (a preview) draws it without acting.
 * iPhone's `SessionStaffCompactChip`.
 */
@Composable
internal fun SessionStaffCompactChip(people: List<SessionStaffPerson>, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val names = listedNames(people.map { it.name })
    val spoken = listedNames(people.map { person -> listOfNotNull(person.name, person.role).joinToString(", ") })
    val openLabel = stringResource(if (people.size > 1) R.string.session_staff_chip_open_all else R.string.session_staff_chip_hint)
    Row(
        modifier
            // Drawn 24dp tall, no taller than the date line beside it, and laid
            // out at that height so the line stays close under the title. A tap
            // still lands across Material's 48dp: Compose widens a clickable's
            // touch bounds to the minimum touch target on its own.
            .clip(CircleShape)
            .background(brand.surfacePrimaryText.copy(alpha = 0.06f))
            .then(if (onClick != null) Modifier.clickable(onClickLabel = openLabel, onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (onClick != null) onClick(label = openLabel) { onClick(); true }
            }
            .padding(start = 3.dp, end = Spacing.sm, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(-StaffChipFace / 3)) {
            people.take(STAFF_CHIP_FACES).forEach { person ->
                Avatar(
                    imageUrl = person.imageUrl,
                    initials = person.initials,
                    diameter = StaffChipFace,
                    colorSeed = person.name,
                    modifier = Modifier.border(1.5.dp, brand.surfaceSecondaryBackground, CircleShape),
                )
            }
        }
        Text(
            names,
            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = brand.surfacePrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = brand.surfacePrimaryTextSubdued,
            modifier = Modifier.size(12.dp),
        )
    }
}

/** The chip's place while a preview doesn't know who leads the session. */
@Composable
internal fun SessionStaffCompactChipPlaceholder() {
    val brand = LocalBrandTheme.current
    Row(
        Modifier.padding(start = 3.dp, end = Spacing.sm, top = 3.dp, bottom = 3.dp).clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SkeletonView(Modifier.size(StaffChipFace), brand.radii.roundShape)
        SkeletonText(11, SessionsType.caption)
    }
}

/**
 * Everyone who leads a session, from its staff chip when there's more than one: each with their
 * photo, name and role, each opening their profile. iPhone's `SessionStaffListSheet`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SessionStaffListSheet(people: List<SessionStaffPerson>, onOpen: (SessionStaffPerson) -> Unit, onDismiss: () -> Unit) {
    val brand = LocalBrandTheme.current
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
                .padding(bottom = Spacing.xl),
        ) {
            Text(
                stringResource(R.string.session_staff_list_title),
                style = SessionsType.sectionTitle,
                color = brand.surfacePrimaryText,
                modifier = Modifier
                    .padding(horizontal = Spacing.lg)
                    .padding(bottom = Spacing.sm)
                    .semantics { heading() },
            )
            people.forEach { person ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(person) }
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(imageUrl = person.imageUrl, initials = person.initials, diameter = 40.dp, colorSeed = person.name)
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(person.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                        person.role?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
                }
            }
        }
    }
}

/**
 * The session page's bar. While the title is on screen it is nothing but its buttons (back, and
 * Share as its one action) with a soft wash of the page's surface behind the status bar, so the
 * clock reads on any photo. Once the title has gone under it ([takesOver]) the page's surface
 * fills in behind it, opaque to the bar's foot and easing out just below, and the pill comes in:
 * the business's mark, the session's title and "Thu, Dec 10 · 7:00 PM". Where the host gives the
 * business's own nav, the pill opens it, the session marked under Schedule; elsewhere it only
 * names the page. The buttons are one size
 * and look in both states, so nothing jumps as the bar takes over.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SessionPageBar(
    statusBarInset: Dp,
    takesOver: Boolean,
    overPhoto: Boolean,
    reduceMotion: Boolean,
    onBack: () -> Unit,
    onShare: (() -> Unit)?,
    backLabel: String,
    /** Share's label, when there is a Share. */
    shareLabel: String = "",
    pill: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** The leading button's glyph: back on a page, the close X on a sheet (the product sheet). */
    navigationIcon: ImageVector = SessionBackIcon,
    /** What fills in behind the bar: the page's surface, or a sheet's own. */
    surface: Color = LocalBrandTheme.current.surfaceSecondaryBackground,
    /** "Notify me about new sessions", for the ⋯ menu beside Share. */
    alertOffer: SessionAlertOffer? = null,
) {
    val brand = LocalBrandTheme.current
    val solid by animateFloatAsState(
        if (takesOver) 1f else 0f,
        tween(if (reduceMotion) SessionsMotion.REDUCED_MS else 250),
        label = "session-bar-solid",
    )
    val fadeBelow = Spacing.md
    // Drawn over the page, but read first: back and Share before the page's own content.
    Box(
        modifier
            .fillMaxWidth()
            .semantics {
                isTraversalGroup = true
                traversalIndex = -1f
            },
    ) {
        // The page's surface, opaque to the bar's foot and easing out under it.
        Box(Modifier.matchParentSize().graphicsLayer { alpha = solid }.background(surface))
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .offset(y = fadeBelow)
                .fillMaxWidth()
                .height(fadeBelow)
                .graphicsLayer { alpha = solid }
                .background(Brush.verticalGradient(listOf(surface, surface.copy(alpha = 0f)))),
        )
        // Over the photo, only a wash behind the clock.
        if (overPhoto) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(statusBarInset + Spacing.lg)
                    .graphicsLayer { alpha = 1f - solid }
                    .background(Brush.verticalGradient(listOf(surface.copy(alpha = 0.7f), surface.copy(alpha = 0f)))),
            )
        }
        TopAppBar(
            title = {
                AnimatedVisibility(
                    visible = takesOver,
                    enter = fadeIn(tween(if (reduceMotion) SessionsMotion.REDUCED_MS else 220)) +
                        if (reduceMotion) fadeIn(tween(0)) else slideInVertically(tween(220)) { it / 3 },
                    exit = fadeOut(tween(if (reduceMotion) SessionsMotion.REDUCED_MS else 160)) +
                        if (reduceMotion) fadeOut(tween(0)) else slideOutVertically(tween(160)) { it / 3 },
                ) { pill() }
            },
            navigationIcon = {
                SessionBarButton(navigationIcon, backLabel, onBack)
            },
            actions = {
                alertOffer?.let { SessionMoreMenu(it, onShare, shareLabel) }
                if (onShare != null) SessionBarButton(SessionShareIcon, shareLabel, onShare)
            },
            windowInsets = WindowInsets(top = statusBarInset),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                titleContentColor = brand.surfacePrimaryText,
                navigationIconContentColor = brand.surfacePrimaryText,
                actionIconContentColor = brand.surfacePrimaryText,
            ),
        )
    }
}

/**
 * A session page's ⋯ menu, in the order of every ⋯ menu (AGENTS.md "Action menus"): Do — "Notify
 * me about new sessions" — then Elsewhere — Share. Drawn only while it holds more than the Share
 * button beside it, so a session with nothing else to offer keeps one button. The web session
 * sheet's ⋯ and the iPhone page's lead with the same item.
 */
@Composable
internal fun SessionMoreMenu(offer: SessionAlertOffer, onShare: (() -> Unit)?, shareLabel: String) {
    if (!offer.offered) return
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    Box {
        SessionBarButton(Icons.Filled.MoreVert, stringResource(R.string.common_more_actions)) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = brand.surfaceTertiaryBackground) {
            DropdownMenuItem(
                text = { Text(offer.label(), style = SessionsType.rowTitle, color = brand.surfacePrimaryText) },
                leadingIcon = {
                    Icon(
                        if (offer.setChannels != null) Icons.Filled.NotificationsActive else Icons.Outlined.Notifications,
                        contentDescription = null,
                        tint = brand.surfacePrimaryText,
                    )
                },
                onClick = {
                    open = false
                    offer.open()
                },
            )
            if (onShare != null) {
                HorizontalDivider(color = brand.surfacePrimaryBorder.copy(alpha = 0.6f))
                DropdownMenuItem(
                    text = { Text(shareLabel, style = SessionsType.rowTitle, color = brand.surfacePrimaryText) },
                    leadingIcon = { Icon(SessionShareIcon, contentDescription = null, tint = brand.surfacePrimaryText) },
                    onClick = {
                        open = false
                        onShare()
                    },
                )
            }
        }
    }
}

private val SessionBackIcon: ImageVector get() = Icons.AutoMirrored.Filled.ArrowBack
private val SessionShareIcon: ImageVector get() = Icons.Outlined.Share

/** A bar button on a round backing of the page's surface: one size over the photo and on the bar. */
@Composable
internal fun SessionBarButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    IconButton(onClick = onClick) {
        Box(
            Modifier
                .size(SessionBarButtonSize)
                .clip(CircleShape)
                .background(brand.surfacePrimaryBackground.copy(alpha = 0.82f))
                .border(0.5.dp, brand.surfacePrimaryText.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = brand.surfacePrimaryText, modifier = Modifier.size(SessionBarIconSize))
        }
    }
}

/**
 * The bar buttons' drawn size: Material 3's 40dp icon-button container, inside its 48dp target, as a
 * top app bar's buttons are — the iPhone card's 44pt glass buttons' counterpart.
 */
private val SessionBarButtonSize = 40.dp

/** A top app bar icon's size. */
private val SessionBarIconSize = 24.dp

/**
 * The bar's pill once the title has gone: the business's mark, the session's title and its day and
 * time under it. TalkBack reads the business with them, as the page's heading.
 */
@Composable
internal fun SessionBarPill(
    businessName: String?,
    iconUrl: String?,
    title: String,
    whenLine: String?,
    /** In place of the business's avatar: the product sheet's small card. */
    mark: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    // The business once: not again when the line under the title already names it ("Membership
    // for TREMBLE Ottawa").
    val spokenBusiness = businessName?.takeUnless { whenLine?.contains(it) == true }
    val spoken = listOfNotNull(spokenBusiness, title, whenLine).joinToString(", ")
    Row(
        Modifier.clearAndSetSemantics {
            contentDescription = spoken
            heading()
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark != null) {
            mark()
            Spacer(Modifier.width(Spacing.sm + 2.dp))
        } else if (businessName != null) {
            Avatar(imageUrl = iconUrl, initials = initials(businessName), diameter = 30.dp, brandFill = true, rounded = true)
            Spacer(Modifier.width(Spacing.sm + 2.dp))
        }
        Column {
            Text(title, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            whenLine?.let {
                Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
