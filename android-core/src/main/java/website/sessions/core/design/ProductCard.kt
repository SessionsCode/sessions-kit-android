package website.sessions.core.design

import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Loyalty
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/**
 * What a product card is: the same object full size ([ProductCardFace]) and small
 * ([ProductMiniCard]), the web's `ProductCardFace` / `ProductMiniCard` and iPhone's.
 */
enum class ProductCardKind { Pass, Membership, GiftCard, Other }

/** The business a card is issued by: its icon (the card's bare mark) and accent (its face). */
data class ProductCardIssuer(
    val name: String,
    val iconUrl: String?,
    /** `#RRGGBB`; null takes the surrounding brand's accent. */
    val accentHex: String? = null,
)

/** A pass as a ticket: a stub past a perforation, a ring a visit (used ones punched), its expiry. */
data class ProductCardTicket(
    val punches: Int?,
    val used: Int = 0,
    val expiresLabel: String? = null,
    val expiresValue: String? = null,
) {
    val rings: Int? get() = punches?.takeIf { it in 1..20 }
}

/** "3/8" over "REMAINING", in a membership card's corner. */
data class ProductCardRemaining(val count: Int, val total: Int, val label: String)

private val CardRatio = 1.586f

/** Black or white, whichever reads on [color] — the web's `inkOnColor`. */
private fun inkOn(color: Color): Color {
    val l = color.luminance()
    return if ((1.05f / (l + 0.05f)) >= ((l + 0.05f) / 0.05f) * 0.9f) Color.White else Color.Black
}

/** The face: the accent lit from the upper-left. */
private fun faceBrush(accent: Color, width: Float, height: Float) = Brush.linearGradient(
    0f to lerp(accent, Color.White, 0.16f),
    0.46f to accent,
    1f to lerp(accent, Color.Black, 0.22f),
    start = Offset(width * 0.08f, 0f),
    end = Offset(width * 0.92f, height),
)

private fun glossBrush(width: Float, height: Float) = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.28f),
    0.32f to Color.White.copy(alpha = 0.08f),
    0.52f to Color.Transparent,
    1f to Color.White.copy(alpha = 0.07f),
    start = Offset(width * 0.12f, 0f),
    end = Offset(width * 0.88f, height),
)

/**
 * A membership's sheen: satin light in the business's own colour — a soft wash from the top
 * edge and one gentle, near-level band low across the face — soft-light blended.
 */
private fun Modifier.satin(accent: Color): Modifier = drawWithContent {
    drawContent()
    val wash = lerp(accent, Color.White, 0.7f)
    val band = lerp(accent, Color.White, 0.55f)
    val start = Offset(size.width * 0.46f, 0f)
    val end = Offset(size.width * 0.54f, size.height)
    drawRect(
        Brush.linearGradient(0f to wash, 0.42f to Color.Transparent, start = start, end = end),
        alpha = 0.92f,
        blendMode = BlendMode.Softlight,
    )
    drawRect(
        Brush.linearGradient(0.55f to Color.Transparent, 0.71f to band, 0.87f to Color.Transparent, start = start, end = end),
        alpha = 0.92f,
        blendMode = BlendMode.Softlight,
    )
}

/** The business's mark, bare: its icon, else its initials in the card's ink. */
@Composable
private fun CardMark(issuer: ProductCardIssuer?, size: Dp, ink: Color, kind: ProductCardKind) {
    // 24% of the mark (the web's and the email tile's), clamped by `round` so a brand that squares
    // its corners squares the mark too.
    val shape = RoundedCornerShape(minOf(size * 0.24f, LocalBrandTheme.current.radii.round))
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        val url = issuer?.iconUrl
        when {
            !url.isNullOrBlank() -> AsyncImage(
                model = url,
                imageLoader = sessionsImageLoader(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().shadow(size * 0.06f, shape, clip = false).clip(shape),
            )
            !issuer?.name.isNullOrBlank() -> Text(
                initials(issuer!!.name),
                color = ink,
                fontWeight = FontWeight.Black,
                // 46% of the mark, the web's and iPhone's initials; fixed, not scaled with the font size.
                fontSize = with(LocalDensity.current) { (size * 0.46f).toSp() },
                maxLines = 1,
            )
            else -> Icon(
                when (kind) {
                    ProductCardKind.GiftCard -> Icons.Outlined.CardGiftcard
                    ProductCardKind.Membership -> Icons.Outlined.Loyalty
                    else -> Icons.Outlined.ConfirmationNumber
                },
                contentDescription = null,
                tint = ink,
                modifier = Modifier.fillMaxSize().padding(size * 0.1f),
            )
        }
    }
}

/**
 * A gift card as the code sheets draw it while a code is typed, the way the web's
 * `ProductCardFace` draws it: lit from the upper-left in the business's surface-dominant blend
 * (74% its surface, 26% its accent, never the raw accent), with gloss and a shade at the far
 * corner; the mark bare at the top-left and "GIFT CARD" in small caps at the top-right; the
 * business's name along the foot over [slot], the code filling in group by group (handed the
 * slot's font size, which scales with the card). iPhone's `GiftCardCodeCard` draws the same card.
 * Decorative: the field beside it is what TalkBack reads.
 */
@Composable
fun GiftCardCodeCard(
    kindLabel: String,
    issuer: ProductCardIssuer?,
    modifier: Modifier = Modifier,
    slot: @Composable (fontSize: TextUnit) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val face = lerp(brand.surfacePrimaryBackground, brand.accent, 0.26f)
    val ink = brand.surfacePrimaryText
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(CardRatio)) {
        val unit = maxWidth / 100f
        val shape = RoundedCornerShape(minOf(brand.radii.lg, unit * 6.5f))
        fun clampSp(value: Dp, low: Float, high: Float): TextUnit = value.value.coerceIn(low, high).sp
        Box(
            Modifier
                .fillMaxSize()
                // The web card's resting depth: a soft drop that seats it on the sheet.
                .shadow(unit * 3f, shape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.34f))
                .clip(shape)
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.3f), Color.Transparent, Color.Black.copy(alpha = 0.2f))), shape),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(faceBrush(face, size.width, size.height))
                drawRect(glossBrush(size.width, size.height))
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width, size.height),
                        radius = size.width * 0.6f,
                    ),
                )
            }
            Column(
                Modifier.fillMaxSize().padding(horizontal = unit * 7f, vertical = unit * 6.5f),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    CardMark(issuer, size = unit * 11f, ink = ink, kind = ProductCardKind.GiftCard)
                    Spacer(Modifier.weight(1f))
                    Text(
                        kindLabel.uppercase(),
                        style = TextStyle(
                            fontSize = clampSp(unit * 2.9f, 9f, 11.5f),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.12.em,
                            color = ink.copy(alpha = 0.78f),
                        ),
                        maxLines = 1,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(unit * 3.5f)) {
                    val name = issuer?.name
                    if (!name.isNullOrBlank()) {
                        Text(
                            name,
                            style = TextStyle(
                                fontSize = clampSp(unit * 5f, 13f, 18f),
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.012).em,
                                color = ink,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    slot(clampSp(unit * 5f, 12f, 15f))
                }
            }
        }
    }
}

/** [model] blurred by [radius] (API 31+; plainer devices skip the frost), masked by [mask] first. */
private fun Modifier.frost(radius: Dp, mask: Brush?): Modifier =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        this.graphicsLayer { alpha = 0f }
    } else {
        this
            .graphicsLayer {
                val px = radius.toPx().coerceAtLeast(0.5f)
                renderEffect = BlurEffect(px, px, TileMode.Clamp)
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                if (mask != null) drawRect(mask, blendMode = BlendMode.DstIn)
            }
    }

/** The product's art with a blurred copy of itself fading in toward the foot: clear at the top, frosted where the words sit. */
@Composable
private fun CardArt(url: String, blur: Dp, frostFrom: Float = 0.45f, frosted: Boolean = true) {
    val loader = sessionsImageLoader()
    Box(Modifier.fillMaxSize()) {
        AsyncImage(model = url, imageLoader = loader, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (frosted) {
            AsyncImage(
                model = url,
                imageLoader = loader,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .frost(
                        blur,
                        Brush.verticalGradient(
                            frostFrom to Color.Transparent,
                            (frostFrom + (1 - frostFrom) * 0.55f) to Color.Black,
                        ),
                    ),
            )
        }
    }
}

/**
 * How a small card's meter splits and fills — the web's `meterLayout`
 * (`packages/payment-tile/source/meter.ts`), restated so one pass reads the same in every client:
 *
 * - a counted pass or membership splits into 4 or 5 segments, whichever divides its count
 *   (10 → 5, 8 → 4; otherwise 5 from 7 up, 4 below), and one per credit for 1–3;
 * - it fills from the foot with the share **used**, segments in order and a partly used one
 *   partly: a fresh pass is an empty track;
 * - an unlimited one (or one whose count isn't known where it's drawn) has nothing to count
 *   down: no meter at all.
 */
object ProductCardMeterLayout {
    fun segmentCount(total: Int?): Int {
        if (total == null || total <= 0) return 0
        if (total < 4) return total
        if (total % 5 == 0) return 5
        if (total % 4 == 0) return 4
        return if (total >= 7) 5 else 4
    }

    /** Each segment's fill (0–1), the foot first; empty for no meter. [remaining] is the share left (null: nothing used yet). */
    fun fills(total: Int?, remaining: Float?): List<Float> {
        val segments = segmentCount(total)
        val used = 1f - (remaining ?: 1f).coerceIn(0f, 1f)
        return List(segments) { index -> (used * segments - index).coerceIn(0f, 1f) }
    }
}

/**
 * The meter every card carries: segments stacked up the trailing edge in the card's ink, thin gaps
 * between them reading as lines, each filled from its foot ([ProductCardMeterLayout]).
 */
@Composable
private fun SegmentedCardMeter(fills: List<Float>, ink: Color, modifier: Modifier) {
    val radii = LocalBrandTheme.current.radii
    Canvas(modifier) {
        val count = fills.size.coerceAtLeast(1)
        val gap = if (count > 1) maxOf(0.75.dp.toPx(), size.height * 0.05f) else 0f
        val segment = (size.height - gap * (count - 1)) / count
        // 1.5dp on the default scale, scaled with the brand's xs step; one segment is a capsule
        // clamped by `round`. Both square off with a brand that squares its corners, as the web's do.
        val radius = if (count > 1) {
            minOf((1.5.dp * (radii.xs / BrandRadii.Standard.xs)).toPx(), size.width * 0.3f)
        } else {
            minOf(size.width / 2, radii.round.toPx())
        }
        fills.forEachIndexed { index, fill ->
            // The foot is the first segment: stack upward from the bottom.
            val top = size.height - (index + 1) * segment - index * gap
            val track = RoundRect(0f, top, size.width, top + segment, CornerRadius(radius, radius))
            val path = Path().apply { addRoundRect(track) }
            drawPath(path, ink.copy(alpha = 0.22f))
            if (fill > 0f) {
                clipRect(top = top + segment * (1f - fill), bottom = top + segment) {
                    drawPath(path, ink.copy(alpha = 0.78f))
                }
            }
        }
    }
}

/**
 * A pass, membership or gift card as the card the buyer holds: one even rectangle at
 * credit-card proportions. The accent lit from the upper-left (or the product's art, frosted
 * behind its words), the business's mark bare at the top-left, the kind in small caps at the
 * top-right, the name along the foot.
 *
 * - A pass is a ticket: a stub past a dashed perforation at 73% of the width, a shade deeper,
 *   holding the kind (or [stubHead], a wallet card's Book), a ring per visit — used ones punched
 *   through — and "EXPIRES" over its date.
 * - A membership wears a satin sheen in the business's colour and, counted, a quiet vertical meter
 *   on its lower trailing edge under "3/8 REMAINING"; its foot says how it bills.
 *
 * Sized by its width: type and insets scale with the card.
 */
@Composable
fun ProductCardFace(
    name: String,
    kind: ProductCardKind,
    kindLabel: String?,
    issuer: ProductCardIssuer?,
    modifier: Modifier = Modifier,
    artUrl: String? = null,
    ticket: ProductCardTicket? = null,
    meta: List<String> = emptyList(),
    footNote: String? = null,
    footValue: String? = null,
    remaining: ProductCardRemaining? = null,
    meterShare: Float? = null,
    stubHead: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val accent = BrandTheme.parseHex(issuer?.accentHex) ?: brand.accent
    val ink = when {
        artUrl != null -> Color.White
        issuer?.accentHex != null -> inkOn(accent)
        else -> brand.accentOn
    }
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(CardRatio)) {
        val width = maxWidth
        val cardHeight = maxHeight
        val unit = width / 100f
        val radius = minOf(brand.radii.lg, unit * 6.5f)
        val shape = RoundedCornerShape(radius)
        fun clampSp(value: Dp, low: Float, high: Float): TextUnit = value.value.coerceIn(low, high).sp
        val textShadow = if (artUrl != null) Shadow(Color.Black.copy(alpha = 0.4f), Offset(0f, 1f), 3f) else null
        fun caps(size: TextUnit, alpha: Float) = TextStyle(
            fontSize = size,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.12.em,
            color = ink.copy(alpha = alpha),
            shadow = textShadow,
        )

        Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .then(if (kind == ProductCardKind.Membership) Modifier.satin(accent) else Modifier)
                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.3f), Color.Transparent, Color.Black.copy(alpha = 0.2f))), shape),
        ) {
            // Face.
            if (artUrl != null) {
                CardArt(artUrl, blur = unit * 2.6f)
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.28f),
                            0.34f to Color.Black.copy(alpha = 0.12f),
                            0.54f to Color.Black.copy(alpha = 0.2f),
                            1f to Color.Black.copy(alpha = 0.6f),
                        ),
                    ),
                )
            } else {
                Canvas(Modifier.fillMaxSize()) { drawRect(faceBrush(accent, size.width, size.height)) }
            }
            Canvas(Modifier.fillMaxSize()) {
                drawRect(glossBrush(size.width, size.height))
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width, size.height),
                        radius = size.width * 0.6f,
                    ),
                )
            }

            // Stub.
            if (ticket != null) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(0.27f).align(Alignment.CenterEnd)) {
                    if (artUrl != null) {
                        // Over a photograph, a solid strip of the accent taken toward black: the
                        // photograph doesn't show through, so the punches and the date read on any image.
                        Box(Modifier.fillMaxSize().background(lerp(accent, Color.Black, 0.22f)))
                    } else {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.14f)))
                    }
                    Canvas(Modifier.fillMaxHeight().width(1.dp)) {
                        drawLine(
                            ink.copy(alpha = 0.45f),
                            Offset(0f, 0f),
                            Offset(0f, size.height),
                            strokeWidth = maxOf(1f, (unit * 0.45f).toPx()),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf((unit * 1.4f).toPx(), (unit * 1.1f).toPx())),
                        )
                    }
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = unit * 2, vertical = unit * 6),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        when {
                            stubHead != null -> stubHead()
                            kindLabel != null -> Text(kindLabel.uppercase(), style = caps(clampSp(unit * 2.6f, 8f, 11f), 0.8f), maxLines = 1)
                            else -> Spacer(Modifier.height(1.dp))
                        }
                        ticket.rings?.let { rings ->
                            // Never under 5dp, so a wallet-sized card's rings still read as rings.
                            val ring = maxOf(5.dp, unit * 3.2f)
                            Column(verticalArrangement = Arrangement.spacedBy(unit * 1.6f)) {
                                (0 until rings).chunked(2).forEach { pair ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(unit * 2.2f)) {
                                        pair.forEach { index -> Punch(used = index < ticket.used, size = ring, ink = ink, stroke = maxOf(1.25.dp, unit * 0.45f)) }
                                        if (pair.size == 1) Spacer(Modifier.size(ring))
                                    }
                                }
                            }
                        } ?: Spacer(Modifier.height(1.dp))
                        if (ticket.expiresLabel != null && ticket.expiresValue != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(ticket.expiresLabel.uppercase(), style = caps(clampSp(unit * 2.2f, 7f, 9.5f), 0.72f), maxLines = 1)
                                Text(
                                    ticket.expiresValue,
                                    color = ink,
                                    fontSize = clampSp(unit * 2.6f, 8f, 11.5f),
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    style = TextStyle(shadow = textShadow),
                                )
                            }
                        } else {
                            Spacer(Modifier.height(1.dp))
                        }
                    }
                }
            }

            // Words.
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = unit * 7, vertical = unit * 6.5f)
                    .padding(end = if (ticket != null) width * 0.27f else 0.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    CardMark(issuer, (unit * 13).coerceIn(26.dp, 52.dp), ink, kind)
                    Spacer(Modifier.weight(1f))
                    if (ticket == null) {
                        if (remaining != null) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    buildAnnotatedString {
                                        withStyle(SpanStyle(fontSize = clampSp(unit * 7.5f, 15f, 30f), fontWeight = FontWeight.Bold)) { append("${remaining.count}") }
                                        // A balance bigger than the plan (stacked credits) is the count alone.
                                        if (remaining.total >= remaining.count) {
                                            withStyle(SpanStyle(fontSize = clampSp(unit * 5.6f, 12f, 22f), color = ink.copy(alpha = 0.72f))) { append(" /${remaining.total}") }
                                        }
                                    },
                                    color = ink,
                                    style = TextStyle(shadow = textShadow),
                                )
                                Text(remaining.label.uppercase(), style = caps(clampSp(unit * 2.5f, 7.5f, 10f), 0.78f), maxLines = 1)
                            }
                        } else if (kindLabel != null) {
                            Text(kindLabel.uppercase(), style = caps(clampSp(unit * 2.9f, 8.5f, 11.5f), 0.78f), maxLines = 1)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(unit * 0.9f)) {
                        Text(
                            name,
                            color = ink,
                            fontSize = clampSp(unit * 5f, 12.5f, 19f),
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(shadow = textShadow, lineHeight = 1.15.em),
                        )
                        meta.forEach {
                            Text(
                                it,
                                color = ink.copy(alpha = 0.8f),
                                fontSize = clampSp(unit * 3.4f, 10f, 13.5f),
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(shadow = textShadow),
                            )
                        }
                        footNote?.let {
                            Text(it.uppercase(), style = caps(clampSp(unit * 2.9f, 8.5f, 11.5f), 0.82f), maxLines = 1, modifier = Modifier.padding(top = unit * 1.2f))
                        }
                    }
                    footValue?.let {
                        Text(it, color = ink, fontSize = clampSp(unit * 6f, 14f, 24f), fontWeight = FontWeight.Bold, style = TextStyle(shadow = textShadow))
                    }
                }
            }

            // The same segmented meter as the small card, at card scale: the credit count from
            // [remaining], filled with the share used.
            val faceMeter = if (ticket == null && meterShare != null && remaining != null) {
                ProductCardMeterLayout.fills(remaining.total, meterShare)
            } else {
                emptyList()
            }
            if (faceMeter.isNotEmpty()) {
                SegmentedCardMeter(
                    faceMeter,
                    ink,
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = unit * 6.5f, bottom = cardHeight * 0.14f)
                        .width(maxOf(3.dp, unit * 1.6f))
                        .height(cardHeight * 0.36f),
                )
            }
        }
    }
}

@Composable
private fun Punch(used: Boolean, size: Dp, ink: Color, stroke: Dp) {
    if (used) {
        // Punched clean through: a dark hole with a soft shadow inside its top edge, no ring.
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.58f))
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.45f to Color.Transparent,
                    ),
                ),
        )
    } else {
        // A ring in near-full ink, at least 1.25dp, so it reads at every size.
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(ink.copy(alpha = 0.12f))
                .border(stroke, ink.copy(alpha = 0.9f), CircleShape),
        )
    }
}

/**
 * The card on a stage softly lit in the business's accent, as a product sheet opens on it: a
 * glow behind it, a floor shadow under it, rising into place.
 */
@Composable
fun ProductCardStage(
    modifier: Modifier = Modifier,
    /**
     * Edge to edge across the top of a sheet, as its hero: no rounded card or ring around the
     * stage, which the sheet's own corners clip. [topInset] is room left above the card (under
     * the sheet's bar), lit like the rest of the stage.
     */
    fullBleed: Boolean = false,
    topInset: Dp = 0.dp,
    card: @Composable () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val accent = brand.accent
    val reduceMotion = rememberReduceMotion()
    var risen by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { risen = true }
    val progress by animateFloatAsState(if (risen) 1f else 0f, spring(dampingRatio = 0.82f, stiffness = 170f), label = "card-rise")
    val shape = if (fullBleed) RectangleShape else RoundedCornerShape(brand.radii.lg)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brand.surfacePrimaryBackground)
            .background(accent.copy(alpha = 0.05f))
            .background(
                Brush.radialGradient(
                    0f to accent.copy(alpha = 0.26f),
                    0.55f to accent.copy(alpha = 0.09f),
                    1f to Color.Transparent,
                ),
            )
            .then(if (fullBleed) Modifier else Modifier.border(1.dp, accent.copy(alpha = 0.14f), shape))
            .padding(top = topInset)
            .padding(horizontal = 44.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .widthIn(max = 352.dp)
                .graphicsLayer {
                    alpha = progress
                    translationY = (1 - progress) * 14.dp.toPx()
                    rotationX = (1 - progress) * 14f
                    scaleX = 0.96f + 0.04f * progress
                    scaleY = 0.96f + 0.04f * progress
                    cameraDistance = 12f * density
                }
                .shadow(18.dp, RoundedCornerShape(brand.radii.lg), ambientColor = lerp(accent, Color.Black, 0.45f), spotColor = lerp(accent, Color.Black, 0.45f)),
        ) { card() }
    }
}

/**
 * The small card's sizes: a row icon's 24dp (a price row's own pass, a payment card's line), a
 * row's 44dp, a list's 56dp, a checkout summary's 64dp.
 */
/** [Lead] is an order summary's lead column: as wide as the class line's avatar above it. */
enum class ProductMiniCardSize(val width: Dp) { Mark(24.dp), Lead(36.dp), Row(44.dp), List(56.dp), Large(64.dp) }

/**
 * A pass, membership or gift card at small size — the one miniature every surface draws: a
 * payment option, an order line, a purchases list, a wallet row. Credit-card proportions; the
 * accent face or the product's art; the business's mark always at the leading edge, centred top
 * to bottom (white over art, seated by a soft shade from that edge); a meter near the trailing
 * edge — segmented for a counted pass or membership ([total]) and filled with the share used,
 * none when unlimited ([ProductCardMeterLayout]); a membership's satin sheen.
 */
@Composable
fun ProductMiniCard(
    kind: ProductCardKind,
    issuer: ProductCardIssuer?,
    modifier: Modifier = Modifier,
    artUrl: String? = null,
    remaining: Float? = null,
    total: Int? = null,
    size: ProductMiniCardSize = ProductMiniCardSize.Row,
) {
    val brand = LocalBrandTheme.current
    val accent = BrandTheme.parseHex(issuer?.accentHex) ?: brand.accent
    val ink = when {
        artUrl != null -> Color.White
        issuer?.accentHex != null -> inkOn(accent)
        else -> brand.accentOn
    }
    val width = size.width
    val height = width / CardRatio
    val shape = RoundedCornerShape(minOf(brand.radii.sm, width * 0.13f))
    Box(
        modifier
            .size(width, height)
            .shadow(1.5.dp, shape)
            .clip(shape)
            .then(if (kind == ProductCardKind.Membership) Modifier.satin(accent) else Modifier)
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), shape),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (artUrl != null) {
            AsyncImage(model = artUrl, imageLoader = sessionsImageLoader(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.42f), 0.55f to Color.Black.copy(alpha = 0.12f), 1f to Color.Transparent),
                ),
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(faceBrush(accent, this.size.width, this.size.height))
                drawRect(glossBrush(this.size.width, this.size.height))
            }
        }
        // The smallest card's mark is larger (66%, not 52%) so the business's icon still reads at 24dp.
        val mark = size == ProductMiniCardSize.Mark
        Box(Modifier.padding(start = width * (if (mark) 0.09f else 0.11f))) {
            CardMark(issuer, height * (if (mark) 0.66f else 0.52f), ink, kind)
        }
        val fills = ProductCardMeterLayout.fills(total, remaining)
        if ((kind == ProductCardKind.Pass || kind == ProductCardKind.Membership) && fills.isNotEmpty()) {
            SegmentedCardMeter(
                fills,
                ink,
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = width * 0.09f)
                    .width((width * 0.11f).coerceIn(2.5.dp, 5.5.dp))
                    .height(height * 0.68f),
            )
        }
    }
}
