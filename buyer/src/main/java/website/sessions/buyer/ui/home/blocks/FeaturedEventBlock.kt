package website.sessions.buyer.ui.home.blocks

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import website.sessions.core.design.Spacing
import website.sessions.buyer.R
import website.sessions.buyer.data.FeaturedEventBlockConfig
import website.sessions.buyer.data.toDomain
import website.sessions.buyer.ui.showtimes.FeaturedEventCard

/**
 * A `featuredSession` or `featuredActivity` block: one event the operator pins
 * to the home page, drawn by the showtimes vertical's [FeaturedEventCard].
 * [pinnedSession] is a `featuredSession` block, whose one showtime is the action.
 */
@Composable
internal fun FeaturedEventBlock(
    config: FeaturedEventBlockConfig,
    context: HomeBlockContext,
    pinnedSession: Boolean,
    onOpenSession: (sessionId: String) -> Unit,
    onOpenProduction: (activityId: String) -> Unit,
) {
    val dto = config.event ?: return
    val production = remember(dto) { dto.toDomain().let { it.copy(posterUrl = context.asset(it.posterUrl)) } }
    val label = stringResource(R.string.showtimes_featured_event)
    FeaturedEventCard(
        production = production,
        zone = context.zone,
        currency = context.page.currencyCode,
        onOpenSession = { onOpenSession(it.raw) },
        onSeeDates = { onOpenProduction(it.raw) },
        modifier = Modifier
            .padding(horizontal = Spacing.lg)
            .semantics {
                isTraversalGroup = true
                contentDescription = label
            },
        eyebrow = config.title,
        blurb = config.blurb,
        pinnedSession = pinnedSession,
        heldSessionIds = context.heldSessionIds,
    )
}
