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
                LinkTile(
                    heading = item.heading,
                    subheading = item.subheading,
                    iconUrl = context.asset(item.icon?.url),
                    glyph = Icons.Filled.Link,
                    modifier = modifier,
                ) { context.asset(item.url)?.let(onOpenUrl) }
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

private fun socialGlyph(link: SocialLink): ImageVector = when (link.platform.lowercase()) {
    "email", "mail" -> Icons.Filled.Email
    "phone", "tel" -> Icons.Filled.Phone
    "website", "web", "link" -> Icons.Filled.Language
    else -> Icons.Filled.Link
}

/** "Instagram", "Strava Route": platform names are brands, the same in every language. */
private fun socialLabel(link: SocialLink): String = link.label
