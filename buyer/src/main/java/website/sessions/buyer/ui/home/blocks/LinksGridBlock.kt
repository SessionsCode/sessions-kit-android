package website.sessions.buyer.ui.home.blocks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.ui.platform.LocalContext
import website.sessions.core.design.LocalToastCenter
import website.sessions.core.design.PeekAction
import website.sessions.core.design.PeekCaption
import website.sessions.core.design.Peekable
import website.sessions.core.design.shareActionLabel
import website.sessions.core.design.shareText
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.social.SocialLink
import website.sessions.buyer.data.LinksGridBlockConfig

/**
 * A Linktree-style two-column grid of link tiles, followed by the business's
 * social links when the block asks for them. Mirrors the swift-core
 * `LinksGridView` and the web links grid.
 */
@Composable
internal fun LinksGridBlock(config: LinksGridBlockConfig, context: HomeBlockContext, onOpenUrl: (String) -> Unit) {
    val social = if (config.showSocialLinks) context.page.socialLinks else emptyList()
    val tiles: List<@Composable (Modifier) -> Unit> =
        config.items.map { item ->
            @Composable { modifier: Modifier ->
                val url = context.asset(item.url)
                // Held: the tile's link spelled out, with Open (its tap), Copy link and Share —
                // what a link offers anywhere on the phone.
                Peekable(
                    preview = { LinkPeek(item.heading, item.subheading, url) },
                    enabled = url != null,
                    actions = url?.let { linkPeekActions(it, item.heading, onOpenUrl) }.orEmpty(),
                    modifier = modifier,
                ) {
                    LinkTile(
                        heading = item.heading,
                        subheading = item.subheading,
                        iconUrl = context.asset(item.icon?.url),
                        glyph = Icons.Filled.Link,
                        modifier = Modifier,
                    ) { url?.let(onOpenUrl) }
                }
            }
        } + social.map { link ->
            @Composable { modifier: Modifier ->
                LinkTile(
                    heading = socialLabel(link),
                    subheading = null,
                    iconUrl = null,
                    glyph = socialGlyph(link),
                    modifier = modifier,
                ) { onOpenUrl(link.url) }
            }
        }
    if (tiles.isEmpty()) return
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_links_title)))
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                row.forEach { tile -> tile(Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LinkTile(
    heading: String,
    subheading: String?,
    iconUrl: String?,
    glyph: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    SessionsCard(modifier.clip(brand.radii.cardShape).clickable(onClick = onClick), padding = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                if (iconUrl != null) {
                    BlockImage(iconUrl, Modifier.size(40.dp).clip(RoundedCornerShape(brand.radii.nested.sm)))
                } else {
                    Icon(glyph, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(26.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(heading, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subheading?.takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** A link tile held: its heading and line, then the whole address the tile never spells out. */
@Composable
private fun LinkPeek(heading: String, subheading: String?, url: String?) {
    val brand = LocalBrandTheme.current
    PeekCaption(heading, subheading) {
        url?.let {
            Spacer(Modifier.height(Spacing.sm))
            Text(it, style = SessionsType.caption, color = brand.accentText, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A link's choices under its peek: Open, Copy link (with its toast), Share. */
@Composable
private fun linkPeekActions(url: String, title: String, onOpenUrl: (String) -> Unit): List<PeekAction> {
    val context = LocalContext.current
    val toasts = LocalToastCenter.current
    val copyLabel = stringResource(website.sessions.core.R.string.share_copy_link)
    val copied = stringResource(website.sessions.core.R.string.share_link_copied)
    return listOf(
        PeekAction(stringResource(R.string.buyer_peek_open), Icons.AutoMirrored.Outlined.OpenInNew) { onOpenUrl(url) },
        PeekAction(copyLabel, Icons.Outlined.ContentCopy) {
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(title, url))
            toasts.show(copied)
        },
        PeekAction(shareActionLabel(), Icons.Outlined.Share) { shareText(context, title, url) },
    )
}

private fun socialGlyph(link: SocialLink): ImageVector = when (link.platform.lowercase()) {
    "email", "mail" -> Icons.Filled.Email
    "phone", "tel" -> Icons.Filled.Phone
    "website", "web", "link" -> Icons.Filled.Language
    else -> Icons.Filled.Link
}

/** "Instagram", "Strava Route": platform names are brands, the same in every language. */
private fun socialLabel(link: SocialLink): String = link.label
