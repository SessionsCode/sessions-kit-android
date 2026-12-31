package website.sessions.buyer.ui.home.blocks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import website.sessions.buyer.R
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.platform.LocalContext
import website.sessions.core.design.PeekAction
import website.sessions.core.design.PeekCaption
import website.sessions.core.design.PeekMedia
import website.sessions.core.design.Peekable
import website.sessions.core.design.shareActionLabel
import website.sessions.core.design.shareText
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.HeroCta
import website.sessions.buyer.data.HeroCtaTargetKind
import website.sessions.buyer.data.MediaCarouselBlockConfig
import website.sessions.buyer.data.MediaCarouselItem

/**
 * A snap carousel of the operator's images with captions. A linked slide
 * follows its link (the hero CTA vocabulary); a plain photo opens a full-screen
 * paged lightbox. Mirrors the swift-core `MediaCarouselView` + web lightbox.
 */
@Composable
internal fun MediaCarouselBlock(config: MediaCarouselBlockConfig, context: HomeBlockContext, onCta: (HeroCta) -> Unit) {
    val slides = config.items.filter { it.image != null }
    if (slides.isEmpty()) return
    var lightbox by rememberSaveable { mutableStateOf<Int?>(null) }
    val photo = stringResource(R.string.homeblocks_photo)
    CarouselContainer(config.title.orDefault(stringResource(R.string.homeblocks_media_title)), columns = null, defaultCardWidth = 260.dp) {
        items(slides.size) { index ->
            val item = slides[index]
            val androidContext = LocalContext.current
            val imageUrl = context.asset(item.image?.url)
            // Held: the photo larger with its caption, with View photo (the lightbox) and Share.
            Peekable(
                preview = { MediaPeek(item, context) },
                actions = buildList {
                    add(PeekAction(stringResource(R.string.homeblocks_peek_view_photo), Icons.Outlined.Image) { lightbox = index })
                    imageUrl?.let { url ->
                        add(PeekAction(shareActionLabel(), Icons.Outlined.Share) { shareText(androidContext, item.heading.orEmpty(), url) })
                    }
                },
            ) {
                MediaTile(
                    item,
                    context,
                    Modifier.semantics { contentDescription = item.heading ?: item.subheading ?: photo },
                ) {
                    val link = item.linkKind?.takeIf { it != HeroCtaTargetKind.Unknown }
                    if (link != null) {
                        onCta(HeroCta(label = item.heading.orEmpty(), targetKind = link, targetValue = item.linkValue))
                    } else {
                        lightbox = index
                    }
                }
            }
        }
    }
    lightbox?.let { start ->
        MediaLightbox(slides, start, context) { lightbox = null }
    }
}

@Composable
private fun MediaTile(item: MediaCarouselItem, context: HomeBlockContext, modifier: Modifier, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    val shape = RoundedCornerShape(brand.radii.md)
    Box(modifier.size(260.dp, 190.dp).clip(shape).clickable(onClick = onClick)) {
        BlockImage(context.asset(item.image?.url), Modifier.fillMaxSize())
        item.heading?.takeIf { it.isNotEmpty() }?.let { heading ->
            Text(
                heading,
                style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                    .padding(Spacing.sm),
            )
        }
    }
}

/** A photo held: the whole picture at the card's width, then its heading and line. */
@Composable
private fun MediaPeek(item: MediaCarouselItem, context: HomeBlockContext) {
    Column {
        PeekMedia { BlockImage(context.asset(item.image?.url), Modifier.fillMaxWidth().height(260.dp)) }
        item.heading?.trim()?.takeIf { it.isNotEmpty() }?.let { PeekCaption(it, item.subheading) }
    }
}

@Composable
private fun MediaLightbox(items: List<MediaCarouselItem>, start: Int, context: HomeBlockContext, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = start) { items.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                val item = items[page]
                Column(
                    Modifier.fillMaxSize().padding(vertical = Spacing.xxl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BlockImage(
                        context.asset(item.image?.url),
                        Modifier.fillMaxWidth().weight(1f, fill = false),
                        contentScale = ContentScale.Fit,
                        contentDescription = item.heading ?: item.subheading,
                        placeholder = false,
                    )
                    (item.heading ?: item.subheading)?.takeIf { it.isNotEmpty() }?.let {
                        Text(
                            it,
                            style = SessionsType.rowSubtitle,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = Spacing.lg),
                        )
                    }
                }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.sm)) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.homeblocks_close), tint = Color.White)
            }
        }
    }
}
