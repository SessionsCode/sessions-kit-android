package website.sessions.buyer.ui.home.blocks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.InstagramFeedBlockConfig
import website.sessions.buyer.data.InstagramFeedItem
import website.sessions.buyer.data.InstagramFeedLayout
import website.sessions.buyer.data.LogoStripBlockConfig

// The two "proof" strips: recent Instagram posts and partner logos.

/**
 * Recent posts from the business's connected Instagram account — a 3-up grid
 * (or a scrolling row) of square tiles that open each post, plus "Follow @…".
 */
@Composable
internal fun InstagramFeedBlock(config: InstagramFeedBlockConfig, context: HomeBlockContext, onOpenUrl: (String) -> Unit) {
    if (config.items.isEmpty()) return
    val brand = LocalBrandTheme.current
    val username = config.username?.takeIf { it.isNotBlank() }
    val title = config.title?.trim()?.takeIf { it.isNotEmpty() } ?: username?.let { "@$it" }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Row(Modifier.padding(horizontal = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            if (title != null) BlockTitle(title, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
            username?.let { name ->
                TextButton(onClick = { onOpenUrl("https://www.instagram.com/$name/") }) {
                    Text(
                        stringResource(R.string.homeblocks_instagram_follow, name),
                        style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = brand.accentText,
                    )
                }
            }
        }
        if (config.layout == InstagramFeedLayout.Row) {
            LazyRow(contentPadding = PaddingValues(horizontal = Spacing.lg), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(config.items, key = { it.permalink }) { item ->
                    InstagramTile(item, context, Modifier.size(140.dp), onOpenUrl)
                }
            }
        } else {
            Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                config.items.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        row.forEach { item -> InstagramTile(item, context, Modifier.weight(1f).aspectRatio(1f), onOpenUrl) }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstagramTile(item: InstagramFeedItem, context: HomeBlockContext, modifier: Modifier, onOpenUrl: (String) -> Unit) {
    val brand = LocalBrandTheme.current
    val label = item.caption?.trim()?.takeIf { it.isNotEmpty() } ?: stringResource(R.string.homeblocks_instagram_view_post)
    Box(
        modifier
            .clip(RoundedCornerShape(brand.radii.nested.sm))
            .clickable(role = Role.Button) { onOpenUrl(item.permalink) }
            .semantics { contentDescription = label },
    ) {
        BlockImage(context.asset(item.image.url), Modifier.fillMaxSize())
    }
}

/**
 * Partner logos, contain-fit (a cropped logo is the wrong logo), each opening
 * its link when it has one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LogoStripBlock(config: LogoStripBlockConfig, context: HomeBlockContext, onOpenUrl: (String) -> Unit) {
    val items = config.items.filter { it.image != null }
    if (items.isEmpty()) return
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        config.title?.takeIf { it.isNotBlank() }?.let { BlockTitle(it) }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xl, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            items.forEach { item ->
                val link = item.url?.takeIf { it.isNotBlank() }
                Box(
                    Modifier
                        .height(48.dp)
                        .width(120.dp)
                        .then(if (link != null) Modifier.clickable(role = Role.Button) { onOpenUrl(link) } else Modifier)
                        .semantics { item.label?.let { contentDescription = it } },
                ) {
                    BlockImage(
                        context.asset(item.image?.url),
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        placeholder = false,
                    )
                }
            }
        }
    }
}
