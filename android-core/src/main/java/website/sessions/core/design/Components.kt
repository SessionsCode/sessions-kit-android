package website.sessions.core.design

import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import coil.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.Icons

/** Surface card: brand primary background, hairline border, rounded corners. */
@Composable
fun SessionsCard(
    modifier: Modifier = Modifier,
    padding: Dp = Spacing.lg,
    content: @Composable () -> Unit,
) {
    val brand = LocalBrandTheme.current
    Box(
        modifier
            .clip(brand.radii.cardShape)
            .background(brand.surfacePrimaryBackground)
            .border(BorderStroke(0.5.dp, brand.surfacePrimaryBorder.copy(alpha = 0.6f)), brand.radii.cardShape)
            .padding(padding),
    ) { content() }
}

enum class ButtonVariant { Primary, Secondary, Destructive }

/** Branded button matching `SessionsButtonStyle` (filled / tinted / destructive). */
@Composable
fun SessionsButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    fullWidth: Boolean = true,
    /** A leading icon, tinted with the label. */
    icon: ImageVector? = null,
    /**
     * What follows the label after a hairline, as the web's `PurchasePrimaryActionLabel`:
     * "Subscribe | $149.00/month". At a large font size it goes under the label instead, with no
     * hairline, so neither half is squeezed. Read as one phrase.
     */
    trailing: String? = null,
    /**
     * False steps [trailing] out — its hairline and text fade as the label glides to the middle —
     * while the button keeps the width it had with them, so it never changes size; true brings it
     * back the same way. A checkout's Pay does this while its order summary, which ends on the same
     * amount, is up. Still spoken either way.
     */
    trailingVisible: Boolean = true,
    /**
     * What a screen reader says for the button, where the drawn label doesn't read well aloud:
     * "Subscribe, $149.00 per month". Without it, the label (and [trailing]) as drawn.
     */
    contentDescription: String? = null,
    /** A leading mark drawn in the label's colour (the Sessions S), for art that isn't a vector icon. */
    leading: (@Composable (tint: Color) -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    // A button that changes what it is (Pay turning into Close) settles from one fill to the
    // other rather than snapping; the system animator scale keeps it a cut under reduce motion.
    // A primary waiting on the viewer (Continue before a spot is picked) draws neutral, as the
    // web's does: a faded accent read as a different, muddier colour on a dark sheet. One that is
    // working keeps its colour.
    val neutral = variant == ButtonVariant.Primary && !enabled && !loading
    val background by animateColorAsState(
        when {
            neutral -> brand.surfacePrimaryText.copy(alpha = 0.10f)
            else -> when (variant) {
            ButtonVariant.Primary -> brand.accent
            ButtonVariant.Secondary -> brand.accent.copy(alpha = 0.10f)
            ButtonVariant.Destructive -> brand.criticalFill
            }
        },
        tween(420),
        label = "button-background",
    )
    val foreground by animateColorAsState(
        if (neutral) brand.surfacePrimaryTextSubdued else when (variant) {
            ButtonVariant.Primary -> brand.accentOn
            ButtonVariant.Secondary -> brand.accentText
            ButtonVariant.Destructive -> brand.criticalOn
        },
        tween(420),
        label = "button-foreground",
    )
    val source = remember { MutableInteractionSource() }
    // Past 130% the verb and the amount no longer fit side by side on a phone: stack them.
    val stackTrailing = LocalDensity.current.fontScale > STACK_TRAILING_FONT_SCALE
    val reduceMotion = rememberReduceMotion()
    val trailingAlpha by animateFloatAsState(
        if (trailingVisible) 1f else 0f,
        tween(if (reduceMotion) SessionsMotion.REDUCED_MS else SessionsMotion.SWAP_MS),
        label = "button-trailing",
    )
    val content: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            // A label that changes (Subscribe → Subscribe $169.00 once the price
            // arrives) crossfades rather than popping; reduce motion keeps it a
            // cut by Crossfade's own handling of the system animator scale.
            Crossfade(targetState = text to trailing, label = "button-label") { (label, after) ->
                if (after != null && stackTrailing) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            label,
                            style = SessionsType.rowTitleStrong,
                            color = if (loading) Color.Transparent else foreground,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            after,
                            style = SessionsType.rowTitleStrong,
                            color = if (loading) Color.Transparent else foreground,
                            textAlign = TextAlign.Center,
                            // Stacked, the amount fades in its own line, which stays.
                            modifier = Modifier.graphicsLayer { alpha = trailingAlpha },
                        )
                    }
                    return@Crossfade
                }
                // The label, then (after a hairline) what follows it, unless stepped out.
                val labelRow = @Composable { modifier: Modifier, showsTrailing: Boolean ->
                    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            if (icon != null) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = if (loading) Color.Transparent else foreground,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            leading?.invoke(if (loading) Color.Transparent else foreground)
                            Text(
                                label,
                                style = SessionsType.rowTitleStrong,
                                color = if (loading) Color.Transparent else foreground,
                            )
                        }
                        if (after != null) {
                            AnimatedVisibility(
                                visible = showsTrailing,
                                enter = if (reduceMotion) fadeIn(tween(SessionsMotion.REDUCED_MS)) + expandHorizontally(tween(0), expandFrom = Alignment.Start) else fadeIn(tween(SessionsMotion.SWAP_MS, delayMillis = 60)) + expandHorizontally(SessionsMotion.reveal(), expandFrom = Alignment.Start, clip = false),
                                exit = if (reduceMotion) fadeOut(tween(SessionsMotion.REDUCED_MS)) + shrinkHorizontally(tween(0, delayMillis = SessionsMotion.REDUCED_MS), shrinkTowards = Alignment.Start) else fadeOut(tween(SessionsMotion.SWAP_MS)) + shrinkHorizontally(SessionsMotion.reveal(), shrinkTowards = Alignment.Start, clip = false),
                            ) {
                                // The gaps go with it, so the label lands exactly in the middle.
                                Row(Modifier.padding(start = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .padding(horizontal = Spacing.xs)
                                            .size(width = 1.dp, height = 18.dp)
                                            .background(if (loading) Color.Transparent else foreground.copy(alpha = 0.4f)),
                                    )
                                    Text(
                                        after,
                                        style = SessionsType.rowTitleStrong,
                                        color = if (loading) Color.Transparent else foreground,
                                        modifier = Modifier.padding(start = Spacing.sm),
                                    )
                                }
                            }
                        }
                    }
                }
                Box(contentAlignment = Alignment.Center) {
                    // Holds the full label's width while what follows it is stepped out.
                    if (after != null) labelRow(Modifier.alpha(0f).clearAndSetSemantics {}, true)
                    labelRow(Modifier, trailingVisible)
                }
            }
            if (loading) {
                CircularProgressIndicator(
                    Modifier.size(20.dp),
                    color = foreground,
                    strokeWidth = 2.dp,
                )
            }
        }
    }
    Box(
        modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .clip(brand.radii.buttonShape)
            .background(background.copy(alpha = background.alpha * (if (enabled || neutral) 1f else 0.5f)))
            .then(
                if (variant == ButtonVariant.Secondary) {
                    Modifier.border(BorderStroke(1.dp, brand.accent.copy(alpha = 0.4f)), brand.radii.buttonShape)
                } else Modifier,
            )
            .then(
                (contentDescription ?: trailing?.let { "$text, $it" })?.let { spoken ->
                    Modifier.semantics { this.contentDescription = spoken }
                } ?: Modifier,
            )
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled && !loading,
                onClick = onClick,
            )
            .padding(vertical = Spacing.md, horizontal = Spacing.lg),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The font scale past which [SessionsButton] stacks its trailing amount under the label. */
private const val STACK_TRAILING_FONT_SCALE = 1.3f

/** Small pill tag (e.g. "Sale", "Sold out"), round with the brand's corners. */
@Composable
fun Pill(text: String, color: Color, prominent: Boolean = false) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .clip(brand.radii.roundShape)
            .background(if (prominent) color else color.copy(alpha = 0.14f))
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
    ) {
        Text(
            text,
            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = if (prominent) brand.onMedia else color,
        )
    }
}

/** `Celebration` marks a milestone (a person's 1st, 10th, 50th session), the web `Tag`'s `celebration`. */
enum class StatusTone { Neutral, Positive, Warning, Critical, Accent, Celebration }

/**
 * [icon] replaces the dot, as a web `Tag`'s `icon` does; [iconAtEnd] puts it after the word, as a
 * held place's "Booked ✓" draws it ([BookedBadge]). [singleLine] holds the word to one line,
 * shortened with an ellipsis when the badge is given less than its width.
 */
@Composable
fun StatusBadge(
    text: String,
    tone: StatusTone,
    icon: ImageVector? = null,
    iconAtEnd: Boolean = false,
    singleLine: Boolean = false,
) {
    val maxLines = if (singleLine) 1 else Int.MAX_VALUE
    val brand = LocalBrandTheme.current
    val color = when (tone) {
        StatusTone.Neutral -> brand.surfacePrimaryTextSubdued
        StatusTone.Positive -> brand.statusPositive
        StatusTone.Warning -> brand.warning
        StatusTone.Critical -> brand.critical
        StatusTone.Accent -> brand.accent
        StatusTone.Celebration -> brand.celebration
    }
    // The accent tone's label is the accent as ink, as on the web `Tag`.
    val ink = if (tone == StatusTone.Accent) brand.accentText else color
    Row(
        Modifier
            .clip(brand.radii.roundShape)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // In sp, so it grows with the caption at larger font sizes.
        val size = with(LocalDensity.current) { 12.sp.toDp() }
        if (icon != null && iconAtEnd) {
            Text(
                text,
                style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                color = ink,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(Spacing.xs))
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(size))
            return@Row
        }
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(size))
        } else {
            Box(Modifier.size(6.dp).clip(brand.radii.roundShape).background(color))
        }
        Spacer(Modifier.width(Spacing.xs))
        Text(
            text,
            style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
            color = ink,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/**
 * "Booked ✓": a held place, quiet, its check after the word — no tone, which a brand's themed
 * surface can't be trusted to carry. The web sheet's and iPhone's booked tag: an outlined circle
 * with a check (the web's `SuccessIcon`), never a filled disc, which at a caption's size reads as a
 * grey blot beside the word.
 */
@Composable
fun BookedBadge(text: String) {
    StatusBadge(text, StatusTone.Neutral, Icons.Outlined.CheckCircle, iconAtEnd = true)
}

/**
 * Section title with an optional line under it ([subtitle]) and an optional
 * trailing text action ("See All").
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    subtitle: String? = null,
) {
    val brand = LocalBrandTheme.current
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (subtitle == null) {
            Text(title, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText, modifier = Modifier.semantics { heading() })
        } else {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = SessionsType.sectionTitle, color = brand.surfacePrimaryText, modifier = Modifier.semantics { heading() })
                Text(subtitle, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = SessionsType.caption, color = brand.accentText)
            }
        }
    }
}

/**
 * Big-number metric tile used in dashboards / account headers, with an
 * optional accent icon above the number — SessionsDesignSystem's `MetricTile`.
 */
@Composable
fun MetricTile(value: String, caption: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val brand = LocalBrandTheme.current
    SessionsCard(modifier) {
        Column {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(Spacing.xs))
            }
            Text(value, style = SessionsType.numberLarge, color = brand.surfacePrimaryText)
            Spacer(Modifier.height(Spacing.xs))
            Text(caption, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
    }
}

/** Circular progress arc with optional centered label. */
@Composable
fun ProgressRing(
    fraction: Float,
    modifier: Modifier = Modifier,
    diameter: Dp = 48.dp,
    strokeWidth: Dp = 6.dp,
    center: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = brand.accent.copy(alpha = 0.16f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke,
            )
            drawArc(
                color = brand.accent,
                startAngle = -90f,
                sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                style = stroke,
            )
        }
        center?.invoke()
    }
}

/** Round avatar (square on a square brand) with initials fallback (Coil for the image). */
/**
 * The letters an [Avatar] shows when there is no photo: the first letter of
 * the first two words, uppercased ("Nadia Beaulieu" → "NB"), or "?" for a
 * blank name. The same rule as SessionsDesignSystem's `Avatar` on iPhone.
 */
/**
 * Web's `getInitials` (its `Avatar`): each word's first letter
 * or digit, so leading punctuation is skipped — `[Demo] Test Co` reads `DC`,
 * not `[T`. Two words or more give the first and last word's initials. A name
 * with no letter or digit keeps its first character, and an empty one reads
 * `?`. iOS `Avatar.initials(for:)` is the same rule.
 */
fun initials(name: String?): String {
    val trimmed = name.orEmpty().trim()
    if (trimmed.isEmpty()) return "?"
    val found = trimmed.split(Regex("\\s+"))
        .mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
    return when (found.size) {
        0 -> String(Character.toChars(trimmed.codePointAt(0))).uppercase()
        1 -> found[0].uppercase()
        else -> "${found.first()}${found.last()}".uppercase()
    }
}

/**
 * [brandFill] is for a business's own mark: with it on, a brand that publishes
 * a gradient fills the avatar with [BrandTheme.monogram] (the gradient, made
 * legible for its ink) instead of the 16% accent tint — the web's
 * `BusinessAvatar`. People, and a neutral theme, draw their initials on
 * [AvatarPalette]'s tone of the accent.
 */
@Composable
fun Avatar(
    imageUrl: String?,
    initials: String,
    modifier: Modifier = Modifier,
    diameter: Dp = 40.dp,
    /**
     * The avatar sits on the accent (a brand-gradient hero), where the usual
     * accent-tinted initials all but vanish: the monogram fills with the
     * accent's on colour and draws its letters in the accent — the pair the
     * brand guarantees AA contrast for. iOS's `Avatar(onAccent:)`.
     */
    onAccent: Boolean = false,
    brandFill: Boolean = false,
    /**
     * A squircle rather than a circle, for a business's mark, so a square logo
     * isn't cropped at its corners: iOS's `Avatar(rounded:)`, capped at the
     * brand's round radius so a brand that squares its corners squares this too.
     */
    rounded: Boolean = false,
    /**
     * What the initials colour is hashed from — the person's full name, as the
     * web hashes it; defaults to [initials]. See [AvatarPalette].
     */
    colorSeed: String? = null,
    /**
     * The photo's ThumbHash: its average colour fills the circle while the photo loads, so a
     * face never flashes the initials' tone first. The web `Avatar`'s `image.thumbhash`.
     */
    thumbHash: String? = null,
) {
    val brand = LocalBrandTheme.current
    val monogram = if (brandFill && !onAccent) brand.monogram else null
    val fill = monogram?.brush()
    // No photo and no brand mark: a tone of the accent picked by the person,
    // with initials that clear AA — the web `Avatar`'s `avatarColors`.
    val accent = brand.accent.toArgb()
    // SVG logos decode through `SessionsImageLoader`; one that still
    // can't load (a dead link) falls back to the initials, as on iOS,
    // rather than an empty fill.
    var failed by remember(imageUrl) { mutableStateOf(false) }
    val placeholder = remember(thumbHash) { ThumbHash.averageColor(thumbHash) }?.takeIf { !imageUrl.isNullOrBlank() && !failed }
    val derived = placeholder ?: Color(AvatarPalette.fill(colorSeed ?: initials, accent))
    val derivedInk = Color(AvatarPalette.ink(accent))
    Box(
        modifier
            .size(diameter)
            .clip(if (rounded) RoundedCornerShape(minOf(diameter * 0.28f, brand.radii.round)) else brand.radii.roundShape)
            .then(
                when {
                    onAccent -> Modifier.background(brand.accentOn)
                    fill != null -> Modifier.background(fill)
                    else -> Modifier.background(derived)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageUrl.isNullOrBlank() && !failed) {
            AsyncImage(
                model = imageUrl,
                imageLoader = sessionsImageLoader(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onError = { failed = true },
            )
        } else {
            // Sized from the box, not the text around it, and centred on a line box of its own
            // height: the inherited line height dropped them low in a small mark (16dp beside a
            // product's subheading).
            val size = with(LocalDensity.current) { (diameter * 0.4f).toSp() }
            Text(
                initials.take(2).uppercase(),
                style = TextStyle(
                    fontSize = size,
                    lineHeight = size,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                ),
                color = if (onAccent) brand.accent else monogram?.inkColor ?: derivedInk,
            )
        }
    }
}

/** The monogram's initials colour. */
val BrandMonogram.Fill.inkColor: Color
    get() = BrandTheme.parseHex(ink) ?: Color.White

/**
 * The monogram fill as a brush: solid for one stop, otherwise a linear
 * gradient laid out the way CSS `linear-gradient(<angle>deg, …)` lays it out
 * over whatever box it paints.
 */
fun BrandMonogram.Fill.brush(): Brush {
    val colors = stops.map { BrandTheme.parseHex(it.color) ?: Color.Transparent }
    if (colors.size == 1) return SolidColor(colors[0])
    return CssLinearGradientBrush(colors, stops.map { it.offset.toFloat() }, angle)
}

/**
 * CSS `linear-gradient` geometry: the line runs through the centre at
 * [angle] (0° points up, clockwise), and is long enough that 0% and 100% land
 * on the corners the line points away from and toward.
 */
internal class CssLinearGradientBrush(
    private val colors: List<Color>,
    private val offsets: List<Float>,
    private val angle: Double,
) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val radians = Math.toRadians(angle)
        val dx = sin(radians).toFloat()
        val dy = -cos(radians).toFloat()
        val half = (abs(size.width * dx) + abs(size.height * dy)) / 2
        val cx = size.width / 2
        val cy = size.height / 2
        return LinearGradientShader(
            from = Offset(cx - dx * half, cy - dy * half),
            to = Offset(cx + dx * half, cy + dy * half),
            colors = colors,
            colorStops = offsets,
        )
    }

    override fun equals(other: Any?): Boolean =
        other is CssLinearGradientBrush && other.colors == colors && other.offsets == offsets && other.angle == angle

    override fun hashCode(): Int = (colors.hashCode() * 31 + offsets.hashCode()) * 31 + angle.hashCode()
}

/**
 * The top corners for a `ModalBottomSheet`: the brand's sheet radius once it
 * has set one, Material's own sheet shape until then.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun brandSheetShape(): Shape =
    LocalBrandTheme.current.radii.sheetShape ?: BottomSheetDefaults.ExpandedShape

/**
 * The corners for an `OutlinedTextField`: the brand's field radius once it has
 * set one, Material's own field shape until then.
 */
@Composable
fun brandFieldShape(): Shape =
    LocalBrandTheme.current.radii.fieldShape ?: OutlinedTextFieldDefaults.shape

/** Full-bleed brand gradient (used behind hero/header sections). */
@Composable
fun brandGradientBrush(): Brush {
    val brand = LocalBrandTheme.current
    return Brush.linearGradient(brand.gradientColors)
}
