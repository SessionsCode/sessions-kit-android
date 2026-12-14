package website.sessions.buyer.ui.home.blocks

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.height
import androidx.compose.ui.viewinterop.AndroidView
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.brandGradientBrush
import website.sessions.buyer.data.HeroAlignX
import website.sessions.buyer.data.HeroAlignY
import website.sessions.buyer.data.HeroBackgroundKind
import website.sessions.buyer.data.HeroBlockConfig
import website.sessions.buyer.data.HeroCta
import website.sessions.buyer.data.HeroScrimLevel
import website.sessions.buyer.data.HeroTextBackdrop
import website.sessions.buyer.data.HomeBlockVideo
import website.sessions.buyer.data.repeatsName
import website.sessions.buyer.data.strongIndex

/**
 * How the hero sets its secondary line, for a host drawing it ([HeroBlock]'s
 * `placeLine`): the text's ink ([darkText] on a light hero), the hero's
 * horizontal alignment and the headline's shadow.
 */
data class HeroLineStyle(
    val darkText: Boolean,
    val horizontalAlignment: Alignment.Horizontal,
    val shadow: Shadow?,
    /** The line's ink on the page itself (a profile header); null draws it on the photo, per [darkText]. */
    val ink: Color? = null,
)

/**
 * The hero: a brand-gradient / image / muted looping-video backdrop under a
 * darkening scrim, the 3×3-aligned headline + subheadline, and up to three
 * CTAs. Mirrors the swift-core `HeroBlockView` and the web `Hero()`; it runs
 * edge to edge, so it pads its own content.
 */
@Composable
internal fun HeroBlock(
    config: HeroBlockConfig?,
    context: HomeBlockContext,
    onCta: (HeroCta) -> Unit,
    /**
     * The host's secondary line under the headline (the place switcher and
     * the street), in place of the location name; an operator's subheadline
     * still leads, above it. Null keeps the subheadline / location name.
     */
    placeLine: (@Composable (HeroLineStyle) -> Unit)? = null,
    /**
     * The room a bar floating over the page's top takes (the brand top bar):
     * the hero runs up under it, grows by as much, and keeps its text clear of it.
     */
    topInset: Dp = 0.dp,
    /** The synthesized brand cover's shorter band ([BrandCover]). */
    compact: Boolean = false,
    /**
     * The business's mark and the page's scroll, on the page's opening cover
     * only: the hero draws as a profile header ([ProfileHeader]) instead.
     */
    identity: HeroIdentity? = null,
) {
    if (identity != null) {
        ProfileHeader(config, context, identity, onCta, placeLine)
        return
    }
    val textIsDark = config?.resolvedTextIsDark ?: false
    val foreground = if (textIsDark) Color.Black else Color.White
    val kind = config?.background?.kind
    val hasMedia = config?.hasMedia == true
    val align = config?.align
    val contentAlignment = Alignment.Companion.let {
        val x = align?.x ?: HeroAlignX.Start
        val y = align?.y ?: HeroAlignY.Bottom
        when (y) {
            HeroAlignY.Top -> when (x) { HeroAlignX.Center -> it.TopCenter; HeroAlignX.End -> it.TopEnd; else -> it.TopStart }
            HeroAlignY.Middle -> when (x) { HeroAlignX.Center -> it.Center; HeroAlignX.End -> it.CenterEnd; else -> it.CenterStart }
            else -> when (x) { HeroAlignX.Center -> it.BottomCenter; HeroAlignX.End -> it.BottomEnd; else -> it.BottomStart }
        }
    }
    val horizontal = when (align?.x) {
        HeroAlignX.Center -> Alignment.CenterHorizontally
        HeroAlignX.End -> Alignment.End
        else -> Alignment.Start
    }
    val textAlign = when (align?.x) {
        HeroAlignX.Center -> TextAlign.Center
        HeroAlignX.End -> TextAlign.End
        else -> TextAlign.Start
    }
    val gradient = brandGradientBrush()

    Box(
        Modifier
            .fillMaxWidth()
            // Image/video backdrops get a tall, cinematic hero; the gradient-only
            // default stays compact so it doesn't read as empty colour.
            .heightIn(min = (if (hasMedia) 440.dp else if (compact) COMPACT_HEIGHT else 260.dp) + topInset),
        contentAlignment = contentAlignment,
    ) {
        // Backdrop + scrim sit behind the content and take its size.
        Box(Modifier.matchParentSize()) {
            when (kind) {
                HeroBackgroundKind.Image -> BlockImage(context.asset(config?.background?.image?.url), Modifier.fillMaxSize())
                HeroBackgroundKind.Video -> HeroVideoBackdrop(config?.background?.video, context)
                else -> Box(Modifier.fillMaxSize().background(gradient))
            }
            scrimOpacity(config?.scrim)?.takeIf { hasMedia }?.let { opacity ->
                // Weighted to the foot, where the bottom-aligned text sits: full
                // strength under the calls to action, most of it at the
                // headline, then easing out so the photo's upper half reads.
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = opacity * 0.15f),
                            0.38f to Color.Black.copy(alpha = opacity * 0.35f),
                            0.7f to Color.Black.copy(alpha = opacity * 0.8f),
                            1f to Color.Black.copy(alpha = opacity),
                        ),
                    ),
                )
            }
            if (hasMedia) {
                // A soft shade along the top, under the app bar, so the bar
                // rests on the page rather than the photo's brightest detail.
                // Darker under light text, lighter under dark text, as the web.
                val shade = if (textIsDark) Color.White else Color.Black
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(TOP_SHADE_HEIGHT)
                        .background(
                            Brush.verticalGradient(
                                0f to shade.copy(alpha = 0.55f),
                                0.55f to shade.copy(alpha = 0.25f),
                                1f to shade.copy(alpha = 0f),
                            ),
                        ),
                )
            }
        }

        val backdrop = config?.resolvedTextBackdrop ?: HeroTextBackdrop.None
        val plate = if (textIsDark) Color.White else Color.Black
        val brand = LocalBrandTheme.current
        Column(
            Modifier
                .padding(top = topInset)
                .padding(Spacing.xl)
                .widthIn(max = 520.dp)
                .then(
                    when (backdrop) {
                        HeroTextBackdrop.Wash -> Modifier.drawBehind {
                            // A soft feathered darkening that bleeds past the text,
                            // so the falloff never lands on the glyphs.
                            val radius = maxOf(size.width, size.height) * 0.75f + 48.dp.toPx()
                            drawRect(
                                Brush.radialGradient(
                                    0f to plate.copy(alpha = 0.55f),
                                    0.55f to plate.copy(alpha = 0.42f),
                                    1f to plate.copy(alpha = 0f),
                                    center = Offset(size.width / 2, size.height / 2),
                                    radius = radius,
                                ),
                                topLeft = Offset(-radius, -radius),
                                size = androidx.compose.ui.geometry.Size(size.width + radius * 2, size.height + radius * 2),
                            )
                        }
                        HeroTextBackdrop.Panel -> Modifier
                            .clip(brand.radii.cardShape)
                            .background(plate.copy(alpha = 0.42f))
                            .padding(Spacing.md)
                        else -> Modifier
                    },
                ),
            horizontalAlignment = horizontal,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            val shadow = if (textIsDark) null else Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 2f), 14f)
            val headline = config?.headline?.takeIf { it.isNotEmpty() } ?: context.page.businessName
            Text(
                headline,
                // Sized to sit on a photo with its secondary line and calls to
                // action as one compact block: the headline leads, but no
                // longer fills the band. The brand's heading weight stays.
                style = SessionsType.pageTitle.copy(
                    fontSize = HEADLINE_SIZE,
                    lineHeight = HEADLINE_SIZE * 1.1f,
                    letterSpacing = (-0.02).em,
                    shadow = shadow,
                ),
                color = foreground,
                textAlign = textAlign,
            )
            // With a place line, only an operator's own subheadline leads it;
            // the line itself names the place.
            val subheadline = config?.subheadline.let {
                when {
                    it != null -> it.takeIf { s -> s.isNotEmpty() }
                    placeLine != null -> null
                    // The location's name, unless it only repeats the headline.
                    else -> context.page.heroLocationName?.takeUnless { repeatsName(it, headline) }
                }
            }
            subheadline?.let {
                Text(
                    it,
                    style = SessionsType.rowSubtitle.copy(shadow = shadow),
                    color = foreground.copy(alpha = 0.82f),
                    textAlign = textAlign,
                )
            }
            placeLine?.invoke(
                HeroLineStyle(
                    darkText = textIsDark,
                    horizontalAlignment = horizontal,
                    shadow = shadow,
                ),
            )
            val ctas = config?.ctas.orEmpty().take(3)
            if (ctas.isNotEmpty()) {
                HeroCtaRow(ctas, textIsDark, horizontal, onCta)
            }
        }
    }
}

/**
 * The cover a page that doesn't lead with a hero gets: the hero renderer on
 * the brand gradient, the business's name as its headline, a compact band and
 * no calls to action — so every business home opens on its brand.
 */
@Composable
internal fun BrandCover(
    context: HomeBlockContext,
    placeLine: (@Composable (HeroLineStyle) -> Unit)? = null,
    topInset: Dp = 0.dp,
    identity: HeroIdentity? = null,
) {
    HeroBlock(
        config = HeroBlockConfig(),
        context = context,
        onCta = {},
        placeLine = placeLine,
        topInset = topInset,
        compact = true,
        identity = identity,
    )
}

/** The synthesized cover's band: shorter than an operator's gradient hero, which has more to hold. */
private val COMPACT_HEIGHT = 180.dp

/** The web's scrim strengths (`.HeroScrim[data-scrim]`). */
private fun scrimOpacity(level: HeroScrimLevel?): Float? = when (level) {
    HeroScrimLevel.Light -> 0.4f
    HeroScrimLevel.Medium -> 0.62f
    HeroScrimLevel.Heavy -> 0.8f
    else -> null
}

/** The hero headline's size: the web's 1.875rem floor, a step under [SessionsType.pageTitle]. */
private val HEADLINE_SIZE = 30.sp

/** The top shade's depth: the app bar's height and a little past it. */
private val TOP_SHADE_HEIGHT = 112.dp

/** The hero's calls to action, laid out as [HeroCtaLayout] lays them. */
@Composable
private fun HeroCtaRow(ctas: List<HeroCta>, textIsDark: Boolean, horizontal: Alignment.Horizontal, onCta: (HeroCta) -> Unit) {
    val strong = ctas.strongIndex()
    HeroCtaLayout(ctas.size, Modifier.padding(top = Spacing.xs), horizontal) { index, fill ->
        val cta = ctas[index]
        HeroCtaButton(cta, index == strong, textIsDark, fill) { onCta(cta) }
    }
}

/**
 * Hero CTAs sit over arbitrary backdrops: the strong one is a solid accent
 * button, the rest a translucent one with a hairline that stays legible on
 * photos.
 */
@Composable
private fun HeroCtaButton(cta: HeroCta, primary: Boolean, textIsDark: Boolean, fill: Boolean, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    val onMedia = if (textIsDark) Color.Black else Color.White
    Box(
        Modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = HERO_CTA_MIN_HEIGHT)
            .clip(brand.radii.roundShape)
            .background(if (primary) brand.accent else onMedia.copy(alpha = 0.18f))
            .then(if (primary) Modifier else Modifier.border(BorderStroke(1.dp, onMedia.copy(alpha = 0.5f)), brand.radii.roundShape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm + 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            cta.label,
            style = SessionsType.rowTitleStrong,
            color = if (primary) brand.accentOn else onMedia,
            textAlign = TextAlign.Center,
        )
    }
}

/** A header button's least height: Material's 48dp touch target. */
internal val HERO_CTA_MIN_HEIGHT = 48.dp

/**
 * How a header's calls to action sit. On a phone, one column: each button the
 * content's full width, stacked in the operator's order, so one, two or three
 * line up with the account card under the header. Wider, side by side, wrapping
 * onto new lines when they don't fit. [item] draws button `index`; `fill` says
 * whether it takes the column's width.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HeroCtaLayout(
    count: Int,
    modifier: Modifier = Modifier,
    horizontal: Alignment.Horizontal = Alignment.Start,
    item: @Composable (index: Int, fill: Boolean) -> Unit,
) {
    val phone = LocalConfiguration.current.screenWidthDp < 600
    if (phone) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            repeat(count) { item(it, true) }
        }
    } else {
        FlowRow(
            modifier,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm, horizontal),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            repeat(count) { item(it, false) }
        }
    }
}

/**
 * A muted, looping, centre-cropped video with its poster underneath as the
 * instant placeholder. Framework `MediaPlayer` on a `TextureView` — the app
 * has no media library. With animations turned off it holds the poster.
 */
@Composable
private fun HeroVideoBackdrop(video: HomeBlockVideo?, context: HomeBlockContext) {
    val reduced = reducedMotion()
    var playing by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        BlockImage(context.asset(video?.poster?.url), Modifier.fillMaxSize())
        val url = context.asset(video?.url)
        if (url != null && !reduced) {
            LoopingVideo(url, Modifier.fillMaxSize().alpha(if (playing) 1f else 0f), onStarted = { playing = true })
        }
    }
}

@Composable
internal fun LoopingVideo(url: String, modifier: Modifier = Modifier, onStarted: () -> Unit = {}) {
    val holder = remember(url) { LoopingPlayer(url) }
    DisposableEffect(holder) { onDispose { holder.release() } }
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            TextureView(viewContext).apply {
                holder.onStarted = onStarted
                surfaceTextureListener = holder.listener(this)
            }
        },
    )
}

/** Owns one muted looping `MediaPlayer` bound to a `TextureView`'s surface. */
private class LoopingPlayer(private val url: String) {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    var onStarted: () -> Unit = {}

    fun listener(view: TextureView) = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
            start(view, Surface(texture))
        }

        override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
            player?.let { crop(view, it.videoWidth, it.videoHeight) }
        }

        override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
            release()
            return true
        }

        override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
    }

    private fun start(view: TextureView, newSurface: Surface) {
        release()
        surface = newSurface
        player = runCatching {
            MediaPlayer().apply {
                setSurface(newSurface)
                setDataSource(url)
                isLooping = true
                setVolume(0f, 0f)
                setOnVideoSizeChangedListener { _, w, h -> crop(view, w, h) }
                setOnPreparedListener {
                    it.start()
                    onStarted()
                }
                setOnErrorListener { _, _, _ -> true }
                prepareAsync()
            }
        }.getOrNull()
    }

    /** Aspect-fill: scale the video past the view on one axis, centred. */
    private fun crop(view: TextureView, videoWidth: Int, videoHeight: Int) {
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (videoWidth <= 0 || videoHeight <= 0 || w <= 0f || h <= 0f) return
        val scale = maxOf(w / videoWidth, h / videoHeight)
        val matrix = Matrix()
        matrix.setScale(videoWidth * scale / w, videoHeight * scale / h, w / 2, h / 2)
        view.setTransform(matrix)
    }

    fun release() {
        player?.runCatching { release() }
        player = null
        surface?.release()
        surface = null
    }
}
