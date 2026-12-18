package website.sessions.buyer.ui.session

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import website.sessions.buyer.data.Production
import website.sessions.buyer.data.SessionDetail
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ThumbHash
import website.sessions.core.design.ThumbHashImage
import website.sessions.core.design.sessionsImageLoader
import website.sessions.core.vocabulary.Vocabulary

/** One picture for the photo band: its address and its ThumbHash. */
internal data class CoverArtImage(val url: String, val thumbHash: String? = null)

/**
 * What a photo band shows, shared by the session page and the production page: a photo fills the
 * band; a show's one-sheet stands whole as the band's mark, where a class has its business's
 * avatar, since upright key art cropped into a wide band is the mistake this vertical's artwork
 * handling exists to avoid. Behind it the band shows the production photo, else the poster blurred.
 * The web's `CoverArt`.
 */
internal sealed interface CoverArt {
    data class Photo(val image: CoverArtImage) : CoverArt

    /** [backdrop] is the production photo behind the poster; null blurs the poster itself. */
    data class Poster(val poster: CoverArtImage, val backdrop: CoverArtImage?) : CoverArt

    companion object {
        /**
         * A show's band from its key art and its production photo: the key art in front of the
         * photo (or of itself), else the photo alone, else nothing. The web's `resolveCoverArt`.
         */
        fun resolve(keyArt: CoverArtImage?, photo: CoverArtImage?): CoverArt? = when {
            keyArt != null -> Poster(keyArt, photo)
            photo != null -> Photo(photo)
            else -> null
        }
    }
}

/**
 * The band's [HeroCover] for this art: the photo (a show's production photo) as its picture, sharp,
 * and a show's key art as the band's mark; with no photo the band is the key art blurred.
 */
internal fun CoverArt.heroCover(placeholderUrl: String? = null): HeroCover = when (this) {
    is CoverArt.Photo -> HeroCover(url = image.url, placeholderUrl = placeholderUrl, thumbHash = image.thumbHash)
    is CoverArt.Poster -> HeroCover(
        url = backdrop?.url,
        placeholderUrl = placeholderUrl.takeIf { backdrop != null },
        thumbHash = backdrop?.thumbHash,
        keyArt = poster,
    )
}

/**
 * The session page's band: a show's key art as its mark over its production photo (or itself, blurred), a
 * show with only a photo that photo, as a class's; anything else its activity's photo. [rowThumbHash]
 * stands in for the photo's own while only the row's is known. The web's `resolveSessionCoverArt`.
 */
internal fun SessionDetail.coverArt(rowThumbHash: String? = null): CoverArt? {
    val photo = coverImageUrl?.let { CoverArtImage(it, coverThumbHash ?: rowThumbHash) }
    val keyArt = posterImageUrl
        ?.takeIf { Vocabulary.activityIsPerformance(activityType) }
        ?.let { CoverArtImage(it, posterThumbHash) }
    return CoverArt.resolve(keyArt, photo)
}

/**
 * A production page's band: its key art as its mark over its production photo, or the photo alone when
 * [Production.posterUrl] is only that photo. A card that doesn't say which its poster is (no
 * [Production.coverImageUrl]) keeps it whole, as key art. The web's `productionCoverArt`.
 */
internal fun Production.coverArt(): CoverArt? {
    val photo = coverImageUrl?.let { CoverArtImage(it, coverThumbHash) }
    val keyArt = posterUrl?.takeUnless { it == coverImageUrl }?.let { CoverArtImage(it, posterThumbHash) }
    return CoverArt.resolve(keyArt, photo)
}

/** The poster mark's size: an upright 2:3 one-sheet where a class has the business's avatar. */
internal val PosterMarkWidth = 72.dp
internal val PosterMarkHeight = 108.dp

/** How soft the backdrop is, as the web's `blur(1.5rem)`. */
private val BackdropBlur = 24.dp

/** The backdrop's dim: the web's `brightness(0.7)`, as black over it. */
private const val BackdropDim = 0.3f

/**
 * A show's band when it has no production photo: its one-sheet blurred, dimmed and overfilling the
 * band so the blur's soft rim falls outside it, so the sharp copy in the mark ([PosterMark]) reads
 * as the subject. Below Android 12, which has no blur, the backdrop is the poster's ThumbHash
 * (already a soft picture) or a heavily downscaled copy. Fills the box it is given.
 */
@Composable
internal fun PosterCoverArt(poster: CoverArtImage, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        PosterBackdrop(poster)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = BackdropDim)))
    }
}

/**
 * A show's one-sheet as the band's mark, in the business avatar's place at the band's foot above
 * the heading: upright and whole, square-cornered as a printed one-sheet is whatever the brand's
 * radius, ringed in the page's surface with the avatar's soft shadow. The web's
 * `CoverArtPosterMark`.
 */
@Composable
internal fun PosterMark(poster: CoverArtImage, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val average = remember(poster.thumbHash) { ThumbHash.averageColor(poster.thumbHash) }
    val hash = remember(poster.thumbHash) { ThumbHashImage.image(poster.thumbHash) }
    Box(
        modifier
            .shadow(SessionMarkElevation, RectangleShape, clip = false)
            .background(brand.surfaceSecondaryBackground, RectangleShape)
            .padding(SessionMarkRing),
    ) {
        Box(
            Modifier
                .size(PosterMarkWidth, PosterMarkHeight)
                .background(average ?: brand.surfaceTertiaryBackground),
        ) {
            hash?.let {
                Image(
                    BitmapPainter(it, filterQuality = FilterQuality.Low),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            AsyncImage(
                model = poster.url,
                imageLoader = sessionsImageLoader(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** The band's soft backdrop, overfilling it so the blur's rim falls outside. */
@Composable
private fun PosterBackdrop(image: CoverArtImage) {
    val brand = LocalBrandTheme.current
    val average = remember(image.thumbHash) { ThumbHash.averageColor(image.thumbHash) }
    val overfill = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = 1.15f
            scaleY = 1.15f
        }
    Box(Modifier.fillMaxSize().background(average ?: brand.surfaceTertiaryBackground))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        AsyncImage(
            model = image.url,
            imageLoader = sessionsImageLoader(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = overfill.blur(BackdropBlur, BlurredEdgeTreatment.Unbounded),
        )
        return
    }
    // No blur before Android 12: the ThumbHash is already the picture softened; without one, a copy
    // decoded a few dozen pixels wide and stretched reads as the same.
    val hash = remember(image.thumbHash) { ThumbHashImage.image(image.thumbHash) }
    if (hash != null) {
        Image(BitmapPainter(hash, filterQuality = FilterQuality.Low), contentDescription = null, contentScale = ContentScale.Crop, modifier = overfill)
    } else {
        val context = LocalContext.current
        val request = remember(image.url) {
            ImageRequest.Builder(context).data(image.url).size(24).build()
        }
        AsyncImage(
            model = request,
            imageLoader = sessionsImageLoader(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Low,
            modifier = overfill,
        )
    }
}

/**
 * A show's one-sheet at a row's leading face size ([SessionMoreFaceSize] tall): upright 2:3,
 * whole and square-cornered, where a class's row has the business's mark.
 */
@Composable
internal fun PosterThumb(poster: CoverArtImage, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val average = remember(poster.thumbHash) { ThumbHash.averageColor(poster.thumbHash) }
    // Centred in the face's square slot, so the row's title lines up with its neighbours'.
    Box(modifier.size(SessionMoreFaceSize), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = poster.url,
            imageLoader = sessionsImageLoader(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(SessionMoreFaceSize * (2f / 3f), SessionMoreFaceSize)
                .background(average ?: brand.surfaceTertiaryBackground),
        )
    }
}
