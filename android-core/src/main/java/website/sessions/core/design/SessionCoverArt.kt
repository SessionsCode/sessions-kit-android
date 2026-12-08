package website.sessions.core.design

import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage

/**
 * A session's cover art: its activity's cover image, and the ThumbHash the
 * API sends with it. The twin of swift-core's `BookingRowCard.Cover`.
 */
@Immutable
data class SessionCoverImage(val url: String, val thumbHash: String? = null) {
    companion object {
        /** A cover from the API's `coverImage { url thumbhash }`, when it has a URL. */
        fun of(url: String?, thumbHash: String?): SessionCoverImage? =
            url?.takeIf { it.isNotBlank() }?.let { SessionCoverImage(it, thumbHash) }
    }
}

/**
 * A session's cover art filling whatever it's given (a hero's backdrop, a
 * thumbnail), its ThumbHash colour while it loads. Decorative: whatever sits
 * on it names the session. Clip it to the shape it sits in.
 */
@Composable
fun SessionCoverArt(cover: SessionCoverImage, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val placeholder = remember(cover.thumbHash) { ThumbHash.averageColor(cover.thumbHash) }
    Box(modifier.clearAndSetSemantics {}.background(placeholder ?: brand.surfacePrimaryBorder)) {
        AsyncImage(
            model = cover.url,
            imageLoader = sessionsImageLoader(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}

/** A session's cover art in a small rounded square, as a row's thumbnail. */
@Composable
fun CoverThumbnail(cover: SessionCoverImage, size: Dp, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    SessionCoverArt(
        cover,
        modifier
            .size(size)
            .clip(RoundedCornerShape(minOf(size * 0.24f, brand.radii.md))),
    )
}

/** What a ThumbHash says without decoding the picture: its average colour. */
object ThumbHash {
    /** The average colour of a base64 ThumbHash, or null when there's none or it doesn't parse. */
    fun averageColor(base64: String?): Color? {
        if (base64.isNullOrBlank()) return null
        val bytes = runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull() ?: return null
        return averageColor(bytes)
    }

    /** The thumbhash.js `thumbHashToAverageRGBA`, on decoded bytes. */
    fun averageColor(hash: ByteArray): Color? {
        if (hash.size < 6) return null
        // An all-zero hash ("AAAAAAA=") is an image with no hash, not a
        // colour: decoded, it's a saturated blue no picture is.
        if (hash.all { it.toInt() == 0 }) return null
        fun b(i: Int) = hash[i].toInt() and 0xFF
        val header = b(0) or (b(1) shl 8) or (b(2) shl 16)
        val l = (header and 63) / 63f
        val p = ((header shr 6) and 63) / 31.5f - 1f
        val q = ((header shr 12) and 63) / 31.5f - 1f
        val hasAlpha = (header shr 23) != 0
        val a = if (hasAlpha) (b(5) and 15) / 15f else 1f
        val blue = l - 2f / 3f * p
        val red = (3f * l - blue + q) / 2f
        val green = red - q
        return Color(red.coerceIn(0f, 1f), green.coerceIn(0f, 1f), blue.coerceIn(0f, 1f), a)
    }
}
