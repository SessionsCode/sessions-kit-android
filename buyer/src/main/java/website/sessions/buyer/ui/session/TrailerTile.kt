package website.sessions.buyer.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.R
import website.sessions.buyer.data.VideoLink

/**
 * A show's trailer: a 16:9 still with a play mark, "Watch the trailer" and where it plays — the
 * web's `TrailerTile`. The whole tile opens the video's own page. Any other host, or a still that
 * fails to load, falls back to the show's poster, softened, and to the plain tile with no poster.
 */
@Composable
fun TrailerTile(link: VideoLink, onOpen: (String) -> Unit, modifier: Modifier = Modifier, posterUrl: String? = null) {
    val brand = LocalBrandTheme.current
    var stillFailed by remember(link.url) { mutableStateOf(false) }
    val still = link.thumbnailUrl?.takeUnless { stillFailed }
    val label = stringResource(R.string.showtimes_watch_trailer)
    val open = { onOpen(link.url) }
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(brand.radii.md))
            .background(Color(0xFF111111))
            .clickable(onClick = open)
            // The one link TalkBack reads, naming where it goes.
            .clearAndSetSemantics {
                contentDescription = "$label, ${link.source}"
                role = Role.Button
                onClick { open(); true }
            },
    ) {
        when {
            still != null -> AsyncImage(
                model = still,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { stillFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
            posterUrl != null -> AsyncImage(
                model = posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(6.dp),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f)),
            ),
        )
        Box(
            Modifier.align(Alignment.Center).size(56.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(label, style = SessionsType.rowTitleStrong.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
            Text(
                link.source,
                style = SessionsType.caption,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = Spacing.sm),
            )
        }
    }
}
