package website.sessions.buyer.ui.session

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import website.sessions.core.design.LinkPreviewBubble
import website.sessions.core.design.SessionsShareSheet
import website.sessions.core.design.rememberLinkShareWays
import website.sessions.core.design.sessionsImageLoader

/** What a public link's share sheet shows: the link's own preview image (its page's `og:image`) and title. */
data class LinkSharePreview(
    val imageUrl: String?,
    val title: String,
    /** Shown while the preview renders, or if it fails: the page's own photo. */
    val photoUrl: String? = null,
)

/**
 * Share a public link — a session's page: the share as it will arrive (the
 * link preview a messaging app shows) on top, then Copy link, Messages,
 * WhatsApp, Facebook, X, Email and the system share sheet last. Built from
 * android-core's `SessionsShareSheet`, which Cue's plan sheet uses too.
 */
@Composable
fun LinkShareSheet(url: String, preview: LinkSharePreview, onDismiss: () -> Unit) {
    SessionsShareSheet(
        ways = rememberLinkShareWays(url, preview.title),
        onDismiss = onDismiss,
        preview = {
            LinkPreviewBubble(preview.imageUrl, preview.title, url) {
                preview.photoUrl?.let {
                    AsyncImage(
                        model = it,
                        imageLoader = sessionsImageLoader(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        },
    )
}
