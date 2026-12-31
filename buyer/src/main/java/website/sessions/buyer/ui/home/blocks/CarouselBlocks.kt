package website.sessions.buyer.ui.home.blocks

import website.sessions.core.design.initials
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.ui.text.font.FontWeight
import website.sessions.buyer.ui.booking.FavoriteTarget
import website.sessions.buyer.ui.booking.rememberFavoritePeekAction
import website.sessions.core.design.PeekAction
import website.sessions.core.design.PeekCaption
import website.sessions.core.design.PeekMedia
import website.sessions.core.design.Peekable
import website.sessions.core.model.Id
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.CarouselBlockConfig
import website.sessions.buyer.data.HomeActivity
import website.sessions.buyer.data.HomeStaffMember
import website.sessions.buyer.data.resolveCarousel

// Staff & activity carousels. An empty `items` config means every public
// record; a curated config is an ordered subset with optional blurb overrides.
// Card copy (name, image, bio) is read live from the page's records.

@Composable
internal fun StaffCarouselBlock(config: CarouselBlockConfig, context: HomeBlockContext, onSelect: (String) -> Unit) {
    val cards = resolveCarousel(config.items, context.page.staff) { it.id }
    if (cards.isEmpty()) return
    CarouselContainer(config.title.orDefault(stringResource(R.string.homeblocks_staff_title)), config.columns, defaultCardWidth = 150.dp) { scope ->
        items(cards.size, key = { cards[it].first.id }) { index ->
            val (member, blurb) = cards[index]
            // Held: their face large and their whole bio, with their sessions (the tap's own) and
            // the heart under it.
            val favorite = rememberFavoritePeekAction(FavoriteTarget.Instructor(Id(member.id)), member.name)
            Peekable(
                preview = { StaffCarouselPeek(member, blurb ?: member.bio, context) },
                actions = listOf(
                    PeekAction(stringResource(R.string.session_more_from, member.name), Icons.Outlined.CalendarMonth) { onSelect(member.id) },
                    favorite,
                ),
                modifier = Modifier.width(scope.cardWidth),
            ) {
                StaffCard(member, blurb ?: member.bio, context, Modifier.width(scope.cardWidth)) { onSelect(member.id) }
            }
        }
    }
}

@Composable
private fun StaffCard(member: HomeStaffMember, blurb: String?, context: HomeBlockContext, modifier: Modifier, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Column(
        modifier.clip(brand.radii.cardShape).clickable(onClick = onClick).padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Avatar(imageUrl = context.asset(member.imageUrl), initials = initials(member.name), diameter = 96.dp)
        Text(
            member.name,
            style = SessionsType.rowTitleStrong,
            color = brand.surfacePrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        blurb?.takeIf { it.isNotBlank() }?.let {
            Text(
                it,
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun ActivityCarouselBlock(config: CarouselBlockConfig, context: HomeBlockContext, onSelect: (String) -> Unit) {
    val cards = resolveCarousel(config.items, context.page.activities) { it.id }
    if (cards.isEmpty()) return
    CarouselContainer(config.title.orDefault(stringResource(R.string.homeblocks_activities_title)), config.columns, defaultCardWidth = 220.dp) { scope ->
        items(cards.size, key = { cards[it].first.id }) { index ->
            val (activity, blurb) = cards[index]
            // Held: its cover large and the whole description, with its dates (the tap's own) under it.
            Peekable(
                preview = { ActivityCarouselPeek(activity, blurb ?: activity.description, context) },
                actions = listOf(
                    PeekAction(stringResource(R.string.session_more_of, activity.name), Icons.Outlined.CalendarMonth) { onSelect(activity.id) },
                ),
                modifier = Modifier.width(scope.cardWidth),
            ) {
                ActivityCard(activity, blurb ?: activity.description, context, Modifier.width(scope.cardWidth)) { onSelect(activity.id) }
            }
        }
    }
}

@Composable
private fun ActivityCard(activity: HomeActivity, blurb: String?, context: HomeBlockContext, modifier: Modifier, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Column(
        modifier.clip(brand.radii.cardShape).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        BlockImage(
            context.asset(activity.coverImageUrl),
            Modifier.fillMaxWidth().height(128.dp).clip(RoundedCornerShape(brand.radii.nested.md)),
        )
        Text(
            activity.name,
            style = SessionsType.rowTitleStrong,
            color = brand.surfacePrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        blurb?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A staff card held: their photo across the top, their name, and the whole bio the card cuts to three lines. */
@Composable
private fun StaffCarouselPeek(member: HomeStaffMember, blurb: String?, context: HomeBlockContext) {
    val brand = LocalBrandTheme.current
    Column {
        context.asset(member.imageUrl)?.let { url ->
            PeekMedia { BlockImage(url, Modifier.fillMaxWidth().height(280.dp)) }
        }
        PeekCaption(member.name) {
            blurb?.trim()?.takeIf { it.isNotEmpty() }?.let {
                Spacer(Modifier.height(Spacing.sm))
                Text(it, style = SessionsType.rowTitle.copy(fontWeight = FontWeight.Normal), color = brand.surfacePrimaryText, maxLines = 8, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** An activity card held: its cover large, its name and the whole description. */
@Composable
private fun ActivityCarouselPeek(activity: HomeActivity, blurb: String?, context: HomeBlockContext) {
    val brand = LocalBrandTheme.current
    Column {
        context.asset(activity.coverImageUrl)?.let { url ->
            PeekMedia { BlockImage(url, Modifier.fillMaxWidth().height(200.dp)) }
        }
        PeekCaption(activity.name) {
            blurb?.trim()?.takeIf { it.isNotEmpty() }?.let {
                Spacer(Modifier.height(Spacing.sm))
                Text(it, style = SessionsType.rowTitle.copy(fontWeight = FontWeight.Normal), color = brand.surfacePrimaryText, maxLines = 8, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The width every card in a carousel takes. */
internal class CarouselScope(val cardWidth: Dp)


/**
 * A titled horizontal snap carousel. `columns` (clamped 1…5) divides the
 * visible width so that many cards show at once, like the web `columns`
 * config; otherwise cards take [defaultCardWidth].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CarouselContainer(
    title: String,
    columns: Int?,
    defaultCardWidth: Dp,
    content: LazyListScope.(CarouselScope) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(title, Modifier.padding(horizontal = Spacing.lg))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val count = columns?.takeIf { it > 0 }?.coerceIn(1, 5)
            val width = if (count != null) {
                (maxWidth - Spacing.lg * 2 - Spacing.md * (count - 1)) / count
            } else {
                defaultCardWidth
            }
            val scope = CarouselScope(width)
            val state = rememberLazyListState()
            LazyRow(
                state = state,
                flingBehavior = rememberSnapFlingBehavior(state),
                contentPadding = PaddingValues(horizontal = Spacing.lg),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) { content(scope) }
        }
    }
}

