package website.sessions.core.design

import android.content.Context
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import website.sessions.core.design.SessionLinkCardLayout.CARD_HEIGHT
import website.sessions.core.design.SessionLinkCardLayout.CARD_PADDING
import website.sessions.core.design.SessionLinkCardLayout.CARD_WIDTH
import website.sessions.core.design.SessionLinkCardLayout.POSTER_GAP

/**
 * A session's link-preview card, drawn live: the same layout the og-image
 * worker screenshots (`renderSessionCard` in `packages/core/link-preview-card.ts`),
 * so the Share sheet shows the card a message will carry rather than a stand-in
 * while a PNG is made. The web's `SessionLinkPreviewCard`.
 *
 * It is laid out in the card's own 1200 × 630 space — a density where one dp is
 * one of the card's pixels — and so scales to whatever width it is given, at
 * the 1200:630 ratio. Its words and layout show at once; its pictures (logo,
 * artwork, staff photos) are held back until they have all loaded, for at most
 * [MAX_PICTURE_WAIT_MS], then fade in together. [prefetchSessionLinkCard] loads
 * them ahead of time, so a warmed card is whole as the sheet opens. Hidden from
 * TalkBack: the bubble's caption names the link.
 */
@Composable
fun SessionLinkCard(card: SessionLinkCardData, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(CARD_WIDTH.toFloat() / CARD_HEIGHT)
            .clipToBounds()
            .clearAndSetSemantics {},
    ) {
        val scale = constraints.maxWidth.toFloat() / CARD_WIDTH
        if (scale > 0f) {
            CompositionLocalProvider(LocalDensity provides Density(scale, fontScale = 1f)) {
                CardSurface(card)
            }
        }
    }
}

/** Loads [card]'s pictures into the image cache, so its card draws them in its first frames. */
fun prefetchSessionLinkCard(context: Context, card: SessionLinkCardData) {
    val loader = SessionsImageLoader.get(context)
    card.images.distinct().forEach { url -> loader.enqueue(ImageRequest.Builder(context).data(url).build()) }
}

/**
 * The longest a drawn card holds its pictures back: warmed, they load in a few
 * frames; on a slow first visit each shows as it arrives.
 */
private const val MAX_PICTURE_WAIT_MS = 300L

/** The card's own colours: the brand's, or white on near-black over artwork, as `.card[data-cover]`. */
private class CardColors(brand: BrandTheme, overArt: Boolean) {
    val text = if (overArt) Color.White else brand.surfacePrimaryText
    val background = if (overArt) Color(0xFF0D0D10) else brand.surfacePrimaryBackground
    val accent = brand.accent
    val accentOn = BrandTheme.parseHex(brand.value("--sessions-color-accent-on")) ?: Color.White
    val secondaryBackground = BrandTheme.parseHex(brand.value("--sessions-color-surface-secondary-background")) ?: Color(0xFFE5E5E5)
    val secondaryText = BrandTheme.parseHex(brand.value("--sessions-color-surface-secondary-text")) ?: Color(0xFF333333)

    /** `--sessions-brand-gradient`: from → their midpoint at the balance → to, at the angle. */
    val gradient: Brush = run {
        val from = BrandTheme.parseHex(brand.value("--sessions-brand-gradient-from")) ?: return@run SolidColor(accent)
        val to = BrandTheme.parseHex(brand.value("--sessions-brand-gradient-to")) ?: return@run SolidColor(from)
        val balance = ((brand.gradientBalance ?: 50.0).coerceIn(0.0, 100.0) / 100).toFloat()
        val mid = Color((from.red + to.red) / 2, (from.green + to.green) / 2, (from.blue + to.blue) / 2)
        CssLinearGradientBrush(listOf(from, mid, to), listOf(0f, balance, 1f), brand.gradientAngle ?: 135.0)
    }

    /** `--sessions-card-border-radius`, in px, for the logo. */
    val logoRadius: Float = brand.value("--sessions-card-border-radius")
        ?.trim()?.takeIf { it.endsWith("px") || it.toDoubleOrNull() != null }
        ?.let { BrandMonogram.parseLeadingNumber(it) }?.toFloat() ?: 16f

    /** `--sessions-heading-weight`, 700 when the brand sets none. */
    val headingWeight: FontWeight = BrandMonogram.parseLeadingNumber(brand.value("--sessions-heading-weight"))
        ?.toInt()?.coerceIn(100, 900)?.let { FontWeight(it) } ?: FontWeight.Bold
}

/**
 * The pictures a card waits on, by slot: revealed once every one has settled
 * (loaded or failed), or the wait has run out.
 */
private class PictureGate(private val slots: Set<String>) {
    private val settled = mutableStateMapOf<String, Boolean>()
    var timedOut by mutableStateOf(false)
    val revealed: Boolean get() = timedOut || slots.all { settled[it] == true }

    fun onState(slot: String): (AsyncImagePainter.State) -> Unit = { state ->
        if (state is AsyncImagePainter.State.Success || state is AsyncImagePainter.State.Error) settled[slot] = true
    }
}

@Composable
private fun CardSurface(card: SessionLinkCardData) {
    // The business's own brand, as the message's card wears it; the screen's only when the
    // session didn't carry one.
    val screenBrand = LocalBrandTheme.current
    val brand = remember(card.brandTokens, card.brandDark, screenBrand) {
        if (card.brandTokens.isEmpty()) {
            screenBrand
        } else {
            BrandTheme(if (card.brandDark) BrandColorScheme.Dark else BrandColorScheme.Light, card.brandTokens)
        }
    }
    val art = card.art
    val colors = remember(brand, art != null) { CardColors(brand, overArt = art != null) }
    val metrics = remember(card) { SessionLinkCardMetrics.of(card) }
    val poster = art as? SessionLinkCardArt.Poster
    val body = LocalSessionsFontFamily.current
    val heading = LocalSessionsHeadingFontFamily.current ?: body
    val context = LocalContext.current
    val loader = sessionsImageLoader()

    val shown = card.instructors.take(metrics.shownInstructors)
    val slots = remember(card) {
        buildSet {
            if (card.iconUrl != null) add("logo")
            when (art) {
                is SessionLinkCardArt.Cover -> add("cover")
                is SessionLinkCardArt.Poster -> { add("wash"); add("poster") }
                null -> Unit
            }
            shown.forEachIndexed { index, instructor -> if (instructor.avatarUrl != null) add("avatar$index") }
        }
    }
    val gate = remember(card) { PictureGate(slots) }
    LaunchedEffect(gate) {
        delay(MAX_PICTURE_WAIT_MS)
        gate.timedOut = true
    }
    val reduceMotion = rememberReduceMotion()
    val pictures by animateFloatAsState(
        targetValue = if (gate.revealed) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 160),
        label = "cardPictures",
    )
    val faded = Modifier.graphicsLayer { alpha = pictures }

    fun request(url: String, washed: Boolean = false) = ImageRequest.Builder(context).data(url).apply {
        // Without a blur (before Android 12), a tiny decode stretched over the card softens it instead.
        if (washed && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) size(24)
    }.build()

    Box(
        Modifier
            .requiredSize(CARD_WIDTH.dp, CARD_HEIGHT.dp)
            .clipToBounds()
            .drawBehind {
                drawRect(colors.background)
                // radial-gradient(120% 140% at 100% 0%, accent 22%, transparent 60%)
                val rx = size.width * 1.2f
                val ry = size.height * 1.4f
                scale(scaleX = 1f, scaleY = ry / rx, pivot = Offset(size.width, 0f)) {
                    drawRect(
                        Brush.radialGradient(
                            0f to colors.accent.copy(alpha = 0.22f),
                            0.6f to colors.accent.copy(alpha = 0f),
                            center = Offset(size.width, 0f),
                            radius = rx,
                        ),
                        size = Size(size.width, size.height * rx / ry),
                    )
                }
            },
    ) {
        when (art) {
            is SessionLinkCardArt.Cover -> {
                AsyncImage(
                    model = request(art.url),
                    imageLoader = loader,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onState = gate.onState("cover"),
                    modifier = Modifier.fillMaxSize().then(faded),
                )
                Scrim(colors)
            }
            is SessionLinkCardArt.Poster -> {
                // The poster itself, blurred, saturated, dimmed and over-scaled: the card takes the
                // art's own colour without any of it cropped to the frame.
                AsyncImage(
                    model = request(art.url, washed = true),
                    imageLoader = loader,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = WASH_FILTER,
                    onState = gate.onState("wash"),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = pictures
                            scaleX = 1.2f
                            scaleY = 1.2f
                        }
                        .blur(36.dp, BlurredEdgeTreatment.Unbounded),
                )
                Scrim(colors)
            }
            null -> Unit
        }

        // The accent bar, above the artwork, with a hairline in the text colour.
        Box(
            Modifier
                .fillMaxWidth()
                .height(12.dp)
                .background(colors.gradient)
                .drawBehind {
                    drawRect(
                        colors.text.copy(alpha = 0.14f),
                        topLeft = Offset(0f, size.height - 1.dp.toPx()),
                        size = Size(size.width, 1.dp.toPx()),
                    )
                },
        )

        if (poster != null) {
            val box = poster.size
            AsyncImage(
                model = request(poster.url),
                imageLoader = loader,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                onState = gate.onState("poster"),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = CARD_PADDING.dp)
                    .size(box.width.dp, box.height.dp)
                    .then(faded)
                    .drawBehind {
                        // box-shadow: 0 24px 60px rgba(0,0,0,.55), 0 0 0 1px rgba(255,255,255,.14)
                        drawIntoCanvas { canvas ->
                            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.BLACK
                                setShadowLayer(
                                    // CSS blurs to a standard deviation of half its radius; Android's
                                    // radius is about 1.73 × its deviation.
                                    30.dp.toPx() * 1.732f,
                                    0f,
                                    24.dp.toPx(),
                                    Color.Black.copy(alpha = 0.55f).toArgb(),
                                )
                            }
                            canvas.nativeCanvas.drawRect(0f, 0f, this.size.width, this.size.height, paint)
                        }
                        val ring = 1.dp.toPx()
                        drawRect(
                            Color.White.copy(alpha = 0.14f),
                            topLeft = Offset(-ring / 2, -ring / 2),
                            size = Size(this.size.width + ring, this.size.height + ring),
                            style = Stroke(ring),
                        )
                    },
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(
                    start = CARD_PADDING.dp,
                    top = CARD_PADDING.dp,
                    bottom = CARD_PADDING.dp,
                    end = (CARD_PADDING + (poster?.let { it.size.width + POSTER_GAP } ?: 0)).dp,
                ),
        ) {
            // The business: its logo (or initial on the brand gradient) and name.
            Row(
                Modifier.height(SessionLinkCardLayout.SESSION_HEADER_HEIGHT.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                val logoShape = RoundedCornerShape(colors.logoRadius.dp)
                if (card.iconUrl != null) {
                    AsyncImage(
                        model = request(card.iconUrl),
                        imageLoader = loader,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onState = gate.onState("logo"),
                        modifier = Modifier
                            .size(72.dp)
                            .then(faded)
                            .outerRing(colors.text.copy(alpha = 0.12f), colors.logoRadius)
                            .clip(logoShape),
                    )
                } else {
                    Box(
                        Modifier
                            .size(72.dp)
                            .outerRing(colors.text.copy(alpha = 0.12f), colors.logoRadius)
                            .clip(logoShape)
                            .background(colors.gradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        CardText(card.initial, 36, FontWeight.Bold, colors.accentOn, body)
                    }
                }
                CardText(
                    card.businessName,
                    30,
                    FontWeight.SemiBold,
                    colors.text.copy(alpha = 0.72f),
                    body,
                    letterSpacing = 0.01f,
                    ellipsis = true,
                )
            }

            // The lede: the title, then when and where. Over a cover it sits low, where the scrim
            // is darkest; otherwise it centres.
            val overCover = art is SessionLinkCardArt.Cover
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(
                        top = SessionLinkCardLayout.SESSION_LEDE_PADDING_TOP.dp,
                        bottom = when (art) {
                            is SessionLinkCardArt.Cover -> 28.dp
                            is SessionLinkCardArt.Poster -> 0.dp
                            null -> SessionLinkCardLayout.SESSION_LEDE_PADDING_BOTTOM.dp
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(
                    SessionLinkCardLayout.SESSION_TITLE_META_GAP.dp,
                    if (overCover) Alignment.Bottom else Alignment.CenterVertically,
                ),
            ) {
                Text(
                    card.title,
                    style = TextStyle(
                        fontFamily = heading,
                        fontWeight = colors.headingWeight,
                        fontSize = metrics.titleSize.sp,
                        lineHeight = SessionLinkCardLayout.HEADING_LINE_HEIGHT.em,
                        letterSpacing = (-0.02).em,
                        color = colors.text,
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (metrics.whenLine.isNotEmpty() || card.locationLine.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (metrics.whenLine.isNotEmpty()) {
                            CardText(metrics.whenLine, metrics.whenSize, FontWeight.SemiBold, colors.text, body, letterSpacing = -0.01f)
                        }
                        if (card.locationLine.isNotEmpty()) {
                            CardText(card.locationLine, 30, FontWeight.Medium, colors.text.copy(alpha = 0.7f), body, ellipsis = true)
                        }
                    }
                }
            }

            // The bottom band: who leads it, then the link and the Sessions badge.
            Column(verticalArrangement = Arrangement.spacedBy(36.dp)) {
                if (card.instructors.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-16).dp)) {
                            shown.forEachIndexed { index, instructor ->
                                if (instructor.avatarUrl != null) {
                                    Box(
                                        Modifier
                                            .size(64.dp)
                                            .then(faded)
                                            .clip(CircleShape)
                                            .background(colors.background)
                                            .padding(3.dp)
                                            .clip(CircleShape),
                                    ) {
                                        AsyncImage(
                                            model = request(instructor.avatarUrl),
                                            imageLoader = loader,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            onState = gate.onState("avatar$index"),
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                } else {
                                    AvatarChip(instructor.initial, colors.gradient, colors.accentOn, colors.background, 26, body)
                                }
                            }
                            if (metrics.instructorOverflow > 0) {
                                AvatarChip(
                                    "+${metrics.instructorOverflow}",
                                    SolidColor(colors.secondaryBackground),
                                    colors.secondaryText,
                                    colors.background,
                                    24,
                                    body,
                                )
                            }
                        }
                        CardText(metrics.instructorNames, metrics.instructorNamesSize, FontWeight.Normal, colors.text, body, ellipsis = true)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val url = metrics.footerUrl
                    if (url != null) {
                        Box(Modifier.weight(1f)) {
                            CardText(url, metrics.footerUrlSize, FontWeight.Medium, colors.text.copy(alpha = 0.62f), body, letterSpacing = -0.01f, ellipsis = true)
                        }
                        Spacer(Modifier.size(24.dp))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        SessionsMarkGlyph(colors.text, Modifier.size(40.dp))
                        CardText("Sessions", 24, FontWeight.SemiBold, colors.text.copy(alpha = 0.62f), body)
                    }
                }
            }
        }
    }
}

/** `saturate(1.25) brightness(0.85)`: the poster wash's filter, short of its blur. */
private val WASH_FILTER: ColorFilter = run {
    val s = 1.25f
    val b = 0.85f
    // The CSS / SVG saturate matrix, each row scaled by the brightness.
    val values = floatArrayOf(
        (0.213f + 0.787f * s) * b, (0.715f - 0.715f * s) * b, (0.072f - 0.072f * s) * b, 0f, 0f,
        (0.213f - 0.213f * s) * b, (0.715f + 0.285f * s) * b, (0.072f - 0.072f * s) * b, 0f, 0f,
        (0.213f - 0.213f * s) * b, (0.715f - 0.715f * s) * b, (0.072f + 0.928f * s) * b, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
    ColorFilter.colorMatrix(ColorMatrix(values))
}

/** Legibility over the artwork: bottom-heavy near-black, under a brand-accent wash from the left. */
@Composable
private fun Scrim(colors: CardColors) {
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.horizontalGradient(
                        0f to colors.accent.copy(alpha = 0.34f),
                        0.58f to colors.accent.copy(alpha = 0f),
                    ),
                )
                val ink = Color(0xFF08080A)
                drawRect(
                    Brush.verticalGradient(
                        0f to ink.copy(alpha = 0.28f),
                        0.4f to ink.copy(alpha = 0.5f),
                        0.68f to ink.copy(alpha = 0.82f),
                        1f to ink.copy(alpha = 0.94f),
                    ),
                )
            },
    )
}

/** A 1px ring just outside the box (`box-shadow: 0 0 0 1px`). */
private fun Modifier.outerRing(color: Color, radius: Float): Modifier = drawBehind {
    val ring = 1.dp.toPx()
    val corner = radius.dp.toPx() + ring / 2
    drawRoundRect(
        color,
        topLeft = Offset(-ring / 2, -ring / 2),
        size = Size(size.width + ring, size.height + ring),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner),
        style = Stroke(ring),
    )
}

/** An initial or "+N" in a 64 circle, ringed in the surface colour, as `.avatar--fallback` / `--more`. */
@Composable
private fun AvatarChip(label: String, fill: Brush, ink: Color, ring: Color, size: Int, family: FontFamily?) {
    Box(
        Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(fill)
            .border(3.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        CardText(label, size, FontWeight.Bold, ink, family)
    }
}

/** One line of the card's copy at a size in its own pixels. */
@Composable
private fun CardText(
    text: String,
    size: Int,
    weight: FontWeight,
    color: Color,
    family: FontFamily?,
    letterSpacing: Float = 0f,
    ellipsis: Boolean = false,
) {
    Text(
        text,
        style = TextStyle(
            fontFamily = family,
            fontWeight = weight,
            fontSize = size.sp,
            letterSpacing = letterSpacing.em,
            color = color,
        ),
        maxLines = 1,
        // A `nowrap` line runs on; an ellipsised one stops at its column.
        softWrap = ellipsis,
        overflow = if (ellipsis) TextOverflow.Ellipsis else TextOverflow.Visible,
    )
}

/** The Sessions S alone in one colour, each lane at its own opacity: the card's badge mark. */
@Composable
private fun SessionsMarkGlyph(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val side = size.minDimension
        SessionsMarkArt.lanes.forEachIndexed { index, points ->
            val path = Path().apply {
                moveTo(points[0] * side, points[1] * side)
                var i = 2
                while (i < points.size) {
                    lineTo(points[i] * side, points[i + 1] * side)
                    i += 2
                }
                close()
            }
            drawPath(path, color.copy(alpha = color.alpha * SessionsMarkArt.laneOpacity[index]))
        }
    }
}
