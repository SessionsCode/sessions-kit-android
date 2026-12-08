package website.sessions.buyer.ui.session

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import website.sessions.core.design.sessionsImageLoader
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import website.sessions.buyer.R
import website.sessions.core.design.Avatar
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.SessionsType
import website.sessions.core.design.rememberReduceMotion
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import java.time.Duration
import java.time.Instant
import java.util.Locale

// The session page's facts in one grammar, the web session sheet's `DetailList`
// and the iPhone's `SessionFactList`: a leading icon column as wide as an
// instructor's avatar, so every row's text starts on the edge the names above
// start on; a title and a subdued subtitle; a chevron for a row that goes
// somewhere; inset dividers between rows, and one above and below the group.

/** The leading column: an instructor's avatar, and the slot each fact's icon is centred in. */
internal val SessionDetailLeadingColumn = 40.dp

/** One row of a [SessionFactList]. */
internal data class SessionFact(
    val key: String,
    val icon: ImageVector,
    val title: AnnotatedString,
    val subtitle: String? = null,
    /** Where the row goes; null for a row that only says something. */
    val onClick: (() -> Unit)? = null,
    /** A long press's action: copying the address. */
    val onLongClick: (() -> Unit)? = null,
    /** What a tap does, for TalkBack ("Open in Maps"). */
    val onClickLabel: String? = null,
    /** What a long press does, for TalkBack ("Copy address"). */
    val onLongClickLabel: String? = null,
    /** Read in place of the title and subtitle, when they don't say it alone. */
    val contentDescription: String? = null,
    /** Holds a row's place while the session loads: its text as skeletons. */
    val placeholder: Boolean = false,
    /** Drawn in the leading column in place of the icon: a person's photo. */
    val leading: (@Composable () -> Unit)? = null,
    /** Stands in for the chevron on a row that goes somewhere: a short link in the accent ("View receipt"). */
    val trailingLabel: String? = null,
    /** Stands in for the chevron while the row is finding where to go (a receipt on its way down). */
    val working: Boolean = false,
)

/** A group of fact rows between two dividers. */
@Composable
internal fun SessionFactList(facts: List<SessionFact>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        FactDivider(inset = 0.dp)
        facts.forEachIndexed { index, fact ->
            if (index > 0) FactDivider(inset = SessionDetailLeadingColumn + Spacing.md)
            SessionFactRow(fact)
        }
        FactDivider(inset = 0.dp)
    }
}

@Composable
private fun FactDivider(inset: Dp) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = inset)
            .height(0.5.dp)
            .background(brand.surfacePrimaryText.copy(alpha = 0.12f)),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionFactRow(fact: SessionFact) {
    val brand = LocalBrandTheme.current
    val action = fact.onClick
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (action != null) {
                    Modifier.combinedClickable(
                        role = Role.Button,
                        onClickLabel = fact.onClickLabel,
                        onClick = action,
                        onLongClickLabel = fact.onLongClickLabel,
                        onLongClick = fact.onLongClick,
                    )
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {
                fact.contentDescription?.let { contentDescription = it }
            }
            .heightIn(min = 48.dp)
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(SessionDetailLeadingColumn), contentAlignment = Alignment.Center) {
            fact.leading?.invoke()
                ?: Icon(fact.icon, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (fact.placeholder) {
                SkeletonText(fact.title.length.coerceIn(6, 18), SessionsType.rowTitle)
                fact.subtitle?.let { SkeletonText(it.length.coerceIn(6, 24), SessionsType.rowSubtitle) }
            } else {
                Text(fact.title, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                fact.subtitle?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (fact.working) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        } else if (action != null && !fact.placeholder && fact.trailingLabel != null) {
            Text(fact.trailingLabel, style = SessionsType.rowSubtitle, color = brand.accentText)
        } else if (action != null && !fact.placeholder) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
            )
        }
    }
}

/**
 * "$42.00" over "Per person + tax", "From $25" over "Per ticket", "Included"; or how to pay —
 * the viewer's own pass, led by its tile, over what it has left ("Use your 10-class pass" over
 * "4 left"), or "Passes available" over the drop-in price.
 */
@Composable
internal fun priceFact(label: SessionPriceLabel): SessionFact {
    val subdued = LocalBrandTheme.current.surfacePrimaryTextSubdued
    val plusTax = stringResource(R.string.session_price_plus_tax)
    val title = buildAnnotatedString {
        append(label.text)
        if (label.plusTax) {
            append(" ")
            withStyle(SpanStyle(color = subdued, fontSize = SessionsType.rowSubtitle.fontSize, fontWeight = FontWeight.Normal)) {
                append(plusTax)
            }
        }
    }
    val credit = label.credit
    return SessionFact(
        "price",
        Icons.Outlined.Payments,
        title,
        subtitle = label.subtitle,
        // The viewer's own pass or membership pays: its small card, at the row icons' size, in
        // the price glyph's place — the web's wallet tile.
        // "Passes available" leads with the business's pass card too: the thing the row offers.
        leading = if (credit != null || label.passesForSale) {
            {
                ProductMiniCard(
                    kind = if (credit?.isMembership == true) ProductCardKind.Membership else ProductCardKind.Pass,
                    issuer = currentBusinessIssuer(),
                    size = ProductMiniCardSize.Mark,
                )
            }
        } else {
            null
        },
    )
}

/**
 * "50 minutes", as the web's row says it: the heading above carries the day and
 * the times. Null without an end, or for a length that isn't one sitting.
 */
internal fun durationText(start: Instant?, end: Instant?, locale: Locale): String? {
    if (start == null || end == null) return null
    val length = Duration.between(start, end)
    if (length.isNegative || length.isZero || length >= Duration.ofDays(1)) return null
    val hours = length.toHours().toInt()
    val minutes = length.toMinutesPart()
    val format = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE)
    val parts = buildList {
        if (hours > 0) add(Measure(hours, MeasureUnit.HOUR))
        if (minutes > 0 || hours == 0) add(Measure(minutes, MeasureUnit.MINUTE))
    }
    return format.formatMeasures(*parts.toTypedArray())
}

/**
 * The booked page's About line: start to end and how long, "10:00 PM – 6:00 AM · 8 hours", on the
 * business's clock. Null for a session running a day or more (its heading says its dates).
 */
internal fun bookedTimeLine(start: Instant, end: Instant?, zone: java.time.ZoneId, locale: Locale): String? {
    if (end != null && Duration.between(start, end) >= Duration.ofDays(1)) return null
    return listOfNotNull(timeRangeText(start, end, zone, locale), durationText(start, end, locale)).joinToString(" · ")
}

/** The session's place: tap for Maps, long press to copy the address. */
internal fun placeFact(
    context: Context,
    name: String,
    address: String?,
    copyLabel: String,
    openLabel: String,
    onCopied: () -> Unit,
    onOpen: (() -> Unit)?,
): SessionFact = SessionFact(
    key = "place",
    icon = Icons.Outlined.Place,
    title = AnnotatedString(name),
    subtitle = address,
    onClick = onOpen,
    onClickLabel = openLabel,
    onLongClick = if (onOpen != null && !address.isNullOrBlank()) {
        {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText(copyLabel, "$name, $address"))
            onCopied()
        }
    } else {
        null
    },
    onLongClickLabel = copyLabel,
)

/** The title, large, and when under it: the web's hero text, drawn under the photo. */
@Composable
internal fun SessionHeading(title: String, dateLine: String?, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(title, style = SessionsType.heroTitle, color = brand.surfacePrimaryText, modifier = Modifier.semantics { heading() })
        dateLine?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
    }
}

/**
 * A description clamped to four lines, as the web's `SessionDescriptionPreview`.
 * When the clamp hides text, the last line fades out into a "See more" set on
 * it at the trailing edge, so the cut reads as a cut and the control takes no
 * row of its own. See more opens the rest in place, with "See less" under the
 * whole text, or elsewhere through [onSeeMore]. At a large font scale it isn't
 * clamped; four lines there are a handful of words. iPhone's
 * `SessionDescriptionText`.
 */
@Composable
internal fun SessionDescriptionText(
    text: String,
    /**
     * Keeps See more when the text fits its clamp, as a row of its own under
     * it: for a caller whose full sheet holds more than the text (the web's
     * `alwaysShow`).
     */
    alwaysShowsMore: Boolean = false,
    /** Opens the whole text elsewhere (the details sheet) instead of in place. */
    onSeeMore: (() -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val density = LocalDensity.current
    val clamps = density.fontScale < 1.5f
    val reduceMotion = rememberReduceMotion()
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val cut = clamps && !expanded && layout?.hasVisualOverflow == true
    val showsRow = !cut && (expanded || alwaysShowsMore)
    val toggle = { if (onSeeMore != null) onSeeMore() else expanded = !expanded }
    val textStyle = SessionsType.rowSubtitle.copy(lineHeight = DescriptionLineHeight)
    val actionStyle = textStyle.copy(fontWeight = FontWeight.SemiBold)
    val seeMore = stringResource(R.string.session_see_more)
    // See more's width on the last line, known before it draws, so the fade
    // never lands a frame late.
    val measurer = rememberTextMeasurer()
    val actionWidth = remember(seeMore, actionStyle, density) {
        measurer.measure(seeMore, actionStyle).size.width + with(density) { (DescriptionActionInset * 2).toPx() }
    }
    val fadeWidth = with(density) { DescriptionFadeWidth.toPx() }
    Column(
        Modifier.fillMaxWidth().animateContentSize(if (reduceMotion) tween(SessionsMotion.REDUCED_MS) else SessionsMotion.reveal()),
        horizontalAlignment = Alignment.End,
    ) {
        if (text.isNotEmpty()) {
            Box(Modifier.fillMaxWidth()) {
                Text(
                    text,
                    style = textStyle,
                    color = brand.surfacePrimaryText,
                    maxLines = if (expanded || !clamps) Int.MAX_VALUE else DESCRIPTION_LINES,
                    overflow = TextOverflow.Clip,
                    onTextLayout = { layout = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        // The last line fades out ahead of See more and is clear under it.
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val lines = layout
                            if (!cut || lines == null || lines.lineCount == 0) return@drawWithContent
                            val last = lines.lineCount - 1
                            val top = lines.getLineTop(last)
                            val clearFrom = size.width - actionWidth
                            val fadeFrom = clearFrom - fadeWidth
                            val rtl = layoutDirection == LayoutDirection.Rtl
                            drawRect(
                                Brush.horizontalGradient(
                                    0f to Color.Black,
                                    1f to Color.Transparent,
                                    startX = if (rtl) size.width - fadeFrom else fadeFrom,
                                    endX = if (rtl) size.width - clearFrom else clearFrom,
                                ),
                                topLeft = Offset(0f, top),
                                size = Size(size.width, size.height - top),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                )
                // The plain overload: this sits in a Box, not the Column around it.
                androidx.compose.animation.AnimatedVisibility(
                    cut,
                    enter = fadeIn(tween(SessionsMotion.SWAP_MS)),
                    exit = fadeOut(tween(SessionsMotion.SWAP_MS)),
                    modifier = Modifier.align(Alignment.BottomEnd),
                ) {
                    DescriptionAction(seeMore, actionStyle, Alignment.Bottom, toggle)
                }
            }
        }
        AnimatedVisibility(showsRow, enter = sessionsEnter(), exit = sessionsExit()) {
            DescriptionAction(
                stringResource(if (expanded) R.string.session_see_less else R.string.session_see_more),
                actionStyle,
                Alignment.CenterVertically,
                toggle,
            )
        }
    }
}

/**
 * See more or See less in the accent, with a 48dp target. On the last line it
 * sits on the text's own line and reaches up over the line above for its target.
 */
@Composable
private fun DescriptionAction(label: String, style: androidx.compose.ui.text.TextStyle, edge: Alignment.Vertical, onClick: () -> Unit) {
    Text(
        label,
        style = style,
        color = LocalBrandTheme.current.accentText,
        modifier = Modifier
            // The label's end stays on the text's edge; its press shape reaches past it.
            .offset(x = DescriptionActionInset)
            .clip(LocalBrandTheme.current.radii.roundShape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            // Inside the round clip on both sides: a 48dp pill's ends curve in by its full
            // radius, and a label run up to them lost its last letter ("See mor").
            .padding(horizontal = DescriptionActionInset)
            .wrapContentHeight(edge),
    )
}

private const val DESCRIPTION_LINES = 4
private val DescriptionLineHeight = 23.sp
private val DescriptionFadeWidth = 44.dp

/** See more's room inside its round press shape, each side. */
private val DescriptionActionInset = Spacing.sm

/**
 * What a staff member is on this session, under their name — "Instructor",
 * "Lead instructor", "Host" — the web's `sessionStaffRoleLabel`, gendered from
 * their pronouns where the language agrees ("Intervenante"). Null for a role
 * the page has no word for.
 */
@Composable
internal fun staffRoleLabel(role: String?, pronouns: String?): String? {
    val feminine = isFeminine(pronouns)
    val res = when (role) {
        "instructor.lead" -> if (feminine) R.string.session_staff_role_lead_instructor_feminine else R.string.session_staff_role_lead_instructor
        "instructor" -> if (feminine) R.string.session_staff_role_instructor_feminine else R.string.session_staff_role_instructor
        "practitioner" -> if (feminine) R.string.session_staff_role_practitioner_feminine else R.string.session_staff_role_practitioner
        "host" -> if (feminine) R.string.session_staff_role_host_feminine else R.string.session_staff_role_host
        // The web has no feminine referee; it reads the one word for both.
        "referee" -> R.string.session_staff_role_referee
        "score_keeper" -> if (feminine) R.string.session_staff_role_score_keeper_feminine else R.string.session_staff_role_score_keeper
        else -> return null
    }
    return stringResource(res)
}

/** "she/her", "elle": feminine; a mixed set or anything else isn't — the web's `grammaticalGenderFrom`. */
internal fun isFeminine(pronouns: String?): Boolean {
    if (pronouns == null) return false
    val tokens = java.text.Normalizer.normalize(pronouns, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase(Locale.ROOT)
        .split(Regex("[^a-z]+"))
        .filter { it.isNotEmpty() }
        .toSet()
    val feminine = tokens.any { it in setOf("she", "her", "elle") }
    val masculine = tokens.any { it in setOf("he", "him", "il") }
    return feminine && !masculine
}

/**
 * One instructor: the photo, the name, and under it their role on the session.
 * One tap target — the heart to favourite them is on their sheet.
 */
@Composable
internal fun InstructorChip(
    name: String,
    initials: String,
    imageUrl: String?,
    pronouns: String?,
    role: String?,
    onClick: (() -> Unit)?,
) {
    val brand = LocalBrandTheme.current
    val role = staffRoleLabel(role, pronouns)
    val subtitle = listOfNotNull(pronouns?.takeIf { it.isNotBlank() }, role).joinToString(" · ").takeIf { it.isNotEmpty() }
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(imageUrl = imageUrl, initials = initials, diameter = SessionDetailLeadingColumn)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onClick != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
        }
    }
}

/** An instructor chip's place, while a preview doesn't know who teaches. */
@Composable
internal fun InstructorChipPlaceholder() {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        SkeletonView(Modifier.size(SessionDetailLeadingColumn), brand.radii.roundShape)
        Spacer(Modifier.width(Spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SkeletonText(14, SessionsType.rowTitle)
            SkeletonText(10, SessionsType.rowSubtitle)
        }
    }
}

/** The bar's height, for a photo that runs up under it (Material's small top app bar). */
internal val SessionCoverBarHeight = 64.dp

/**
 * Lays the child out [horizontal] wider on each side than its parent allows, so a photo in a
 * padded column runs to the screen's edges.
 */
internal fun Modifier.bleed(horizontal: Dp): Modifier = layout { measurable, constraints ->
    val extra = (horizontal * 2).roundToPx()
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/**
 * The activity's photo across the top of its page, edge to edge, as the web's session sheet leads
 * with it: a 4:3 crop, taller by [topInset] where it runs up under the bar, the title and when set
 * over a dark fade at its foot. A photo that fails to load leaves the title on the fade.
 */
@Composable
internal fun SessionCover(
    url: String,
    /** Null draws the photo alone: an event's poster, its title laid under it. */
    title: String?,
    dateLine: String?,
    topInset: Dp,
    modifier: Modifier = Modifier,
    /**
     * An event's poster: drawn whole at its own shape, below the bar and its buttons, since its
     * printed date and wordmark run to its top edge. A class's photo keeps the 4:3 crop.
     */
    showsWhole: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    if (showsWhole) {
        // A poster's usual portrait shape until the image says its own.
        var ratio by remember(url) { mutableStateOf<Float?>(null) }
        Box(modifier.fillMaxWidth().padding(top = topInset)) {
            AsyncImage(
                model = url,
                imageLoader = sessionsImageLoader(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onSuccess = { state ->
                    val size = state.painter.intrinsicSize
                    if (size.width > 0f && size.height > 0f) ratio = size.width / size.height
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio ?: (4f / 5f))
                    .background(if (ratio == null) brand.surfaceTertiaryBackground else Color.Transparent),
            )
        }
        return
    }
    Box(
        modifier
            .fillMaxWidth()
            .background(brand.surfaceTertiaryBackground),
    ) {
        Box(Modifier.fillMaxWidth().padding(top = topInset).aspectRatio(4f / 3f))
        AsyncImage(
            model = url,
            imageLoader = sessionsImageLoader(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        // The bar's icons stay legible on a bright photo.
        if (topInset > 0.dp) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(topInset + Spacing.xl)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))),
            )
        }
        if (title != null) Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.35f to Color.Black.copy(alpha = 0.35f),
                        1f to Color.Black.copy(alpha = 0.78f),
                    ),
                )
                .padding(horizontal = Spacing.lg)
                .padding(top = Spacing.xxl * 2, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                title,
                style = SessionsType.coverTitle.copy(shadow = Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 12f)),
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            dateLine?.let { Text(it, style = SessionsType.rowSubtitle, color = Color.White.copy(alpha = 0.88f)) }
        }
    }
}
