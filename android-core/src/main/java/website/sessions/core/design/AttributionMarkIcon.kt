package website.sessions.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.core.R

/**
 * Where a visitor came from, as a small monochrome mark — the server's
 * `AttributionMark` (`google`, `facebook`, `email`, `flyer`…). The ten brands
 * draw their own marks (`mark_<name>` drawables, generated from the web's
 * `attributionMarks.ts`); the generic ones use the platform's icons, and
 * `sessions` the Sessions S. The twin of the web's `AttributionMark` and
 * iPhone's `AttributionMarkImage`.
 *
 * Always drawn beside a label that carries the meaning, so it is decorative to
 * assistive tech. A mark the app doesn't know yet draws the link glyph.
 */
@Composable
fun AttributionMarkIcon(
    mark: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalBrandTheme.current.surfacePrimaryTextSubdued,
    size: Dp = 18.dp,
) {
    val decorative = modifier.size(size).clearAndSetSemantics { }
    val brand = brandMarkDrawable(mark)
    when {
        brand != null -> Icon(painterResource(brand), contentDescription = null, tint = tint, modifier = decorative)
        mark == "sessions" -> SessionsMonochromeMark(tint, decorative)
        else -> Icon(genericMark(mark), contentDescription = null, tint = tint, modifier = decorative)
    }
}

/** The generated brand drawable for [mark], or null for a generic mark. */
fun brandMarkDrawable(mark: String?): Int? = when (mark) {
    "google" -> R.drawable.mark_google
    "facebook" -> R.drawable.mark_facebook
    "instagram" -> R.drawable.mark_instagram
    "tiktok" -> R.drawable.mark_tiktok
    "pinterest" -> R.drawable.mark_pinterest
    "snapchat" -> R.drawable.mark_snapchat
    "x" -> R.drawable.mark_x
    "reddit" -> R.drawable.mark_reddit
    "youtube" -> R.drawable.mark_youtube
    "threads" -> R.drawable.mark_threads
    else -> null
}

private fun genericMark(mark: String?): ImageVector = when (mark) {
    "search" -> Icons.Outlined.Search
    "email" -> Icons.Outlined.MailOutline
    "sms" -> Icons.Outlined.ChatBubbleOutline
    "globe" -> Icons.Outlined.Language
    "flyer" -> Icons.Outlined.QrCode2
    "direct" -> Icons.Outlined.NearMe
    else -> Icons.Outlined.Link
}

/** The Sessions S's three lanes, in one colour. */
@Composable
private fun SessionsMonochromeMark(tint: Color, modifier: Modifier) {
    Canvas(modifier) {
        SessionsMarkArt.lanes.forEachIndexed { index, points ->
            val path = Path()
            var i = 0
            while (i + 1 < points.size) {
                val x = points[i] * size.width
                val y = points[i + 1] * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                i += 2
            }
            path.close()
            drawPath(path, tint.copy(alpha = tint.alpha * SessionsMarkArt.laneOpacity[index]))
        }
    }
}
