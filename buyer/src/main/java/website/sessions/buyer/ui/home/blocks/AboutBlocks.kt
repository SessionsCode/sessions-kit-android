package website.sessions.buyer.ui.home.blocks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.AboutTag
import website.sessions.buyer.data.HomeBlockDetailsLayout
import website.sessions.buyer.data.HomeBlockLocation
import website.sessions.buyer.data.PublicLocation
import website.sessions.buyer.data.formatWeeklyHours
import website.sessions.buyer.data.markerColor
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing

// The blocks that replaced the About page: the business's highlights, its
// amenities and its locations. Each reads the business's own fields from the
// home query (highlights and amenities carry only a layout) and
// `blockHasContent` leaves each out when it has nothing to show. The web's
// `AboutHomeBlocks`.

/** `highlights`: the business's highlights as tiles or compact chips. */
@Composable
internal fun HighlightsBlock(context: HomeBlockContext, layout: HomeBlockDetailsLayout = HomeBlockDetailsLayout.Tiles) {
    FeatureTilesSection(stringResource(R.string.homeblocks_highlights_title), context.page.highlights, layout)
}

/** `amenities`: the business's amenities, drawn like the highlights. */
@Composable
internal fun AmenitiesBlock(context: HomeBlockContext, layout: HomeBlockDetailsLayout = HomeBlockDetailsLayout.Tiles) {
    FeatureTilesSection(stringResource(R.string.homeblocks_amenities_title), context.page.amenities, layout)
}

@Composable
private fun FeatureTilesSection(title: String, tags: List<AboutTag>, layout: HomeBlockDetailsLayout) {
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(title)
        if (layout == HomeBlockDetailsLayout.Compact) {
            FeatureChipRow(tags)
        } else {
            FeatureTileGrid(tags.size) { index -> FeatureTile(tags[index]) }
        }
    }
}

/** The compact layout: a wrapping row of pill chips, emoji and label on one line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeatureChipRow(tags: List<AboutTag>) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        tags.forEach { tag -> FeatureChip(tag) }
    }
}

/** One compact chip: a faint accent fill, the emoji beside the label. */
@Composable
private fun FeatureChip(tag: AboutTag) {
    val brand = LocalBrandTheme.current
    val label = stringResource(tag.label)
    Row(
        Modifier
            .clip(brand.radii.roundShape)
            .background(brand.accent.copy(alpha = FEATURE_CHIP_ALPHA))
            .border(1.dp, brand.accent.copy(alpha = FEATURE_WELL_ALPHA), brand.radii.roundShape)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tag.emoji, style = SessionsType.rowSubtitle, modifier = Modifier.clearAndSetSemantics {})
        Text(
            nonBreakingHyphens(label),
            style = SessionsType.rowSubtitle.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
            color = brand.surfacePrimaryText,
        )
    }
}

/**
 * Two columns on a phone, three from a small tablet's width and four on a
 * wide one; every tile in a row takes the row's tallest height so a label
 * that wraps never leaves its neighbour short.
 */
@Composable
internal fun FeatureTileGrid(count: Int, tile: @Composable (index: Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = featureTileColumns(maxWidth)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            (0 until count).chunked(columns).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    row.forEach { index -> Box(Modifier.weight(1f).fillMaxHeight()) { tile(index) } }
                    // A short last row keeps the grid's column widths.
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

internal fun featureTileColumns(width: Dp): Int = when {
    width >= 840.dp -> 4
    width >= 560.dp -> 3
    else -> 2
}

/** One tile: the emoji in a round well of the brand's accent, then the label. */
@Composable
private fun FeatureTile(tag: AboutTag) {
    val brand = LocalBrandTheme.current
    val label = stringResource(tag.label)
    SessionsCard(Modifier.fillMaxWidth().fillMaxHeight().semantics(mergeDescendants = true) {}, padding = Spacing.md) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Box(
                Modifier
                    .size(FEATURE_WELL)
                    .clip(brand.radii.roundShape)
                    .background(brand.accent.copy(alpha = FEATURE_WELL_ALPHA))
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text(tag.emoji, style = SessionsType.rowTitle)
            }
            Text(
                nonBreakingHyphens(label),
                style = SessionsType.rowSubtitle.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                color = brand.surfacePrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The tile grid while the page loads: the heading and one row of tiles at the loaded size. */
@Composable
internal fun FeatureTilesSkeleton(modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Column(modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SkeletonText(characters = 10, style = SessionsType.sectionTitle)
        FeatureTileGrid(2) {
            SessionsCard(Modifier.fillMaxWidth(), padding = Spacing.md) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SkeletonView(Modifier.size(FEATURE_WELL), shape = brand.radii.roundShape)
                    SkeletonText(characters = 14, style = SessionsType.rowSubtitle)
                }
            }
        }
    }
}

/**
 * A label's hyphens as U+2011, so "Drop-in" or "Wi-Fi" never breaks at the
 * hyphen across the tile's two lines.
 */
internal fun nonBreakingHyphens(label: String): String = label.replace('-', '\u2011')

/** The tile's emoji well: 36dp, the accent at 14% over the card. */
private val FEATURE_WELL = 36.dp
private const val FEATURE_WELL_ALPHA = 0.14f

/** A compact chip's fill: the accent at 10%, as the web's. */
private const val FEATURE_CHIP_ALPHA = 0.10f

/**
 * `locations`: every location the page covers, each on the public location
 * card (map, address, description, hours, Open in Maps). Two or more lead
 * each name with the dot the switcher and the schedule's rows use for it; a
 * single one also offers the business's phone, as the web does.
 */
@Composable
internal fun LocationsBlock(context: HomeBlockContext, onOpenMaps: (HomeBlockLocation) -> Unit) {
    val page = context.page
    val locations = page.coveredLocations
    if (locations.isEmpty()) return
    val locale = LocalConfiguration.current.locales[0]
    val closed = stringResource(R.string.homeblocks_location_closed)
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(pluralStringResource(R.plurals.homeblocks_locations_title, locations.size))
        locations.forEach { location ->
            val hours = remember(location.hours, locale, closed) { formatWeeklyHours(location.hours, locale, closed) }
            PublicLocationCard(
                marker = if (locations.size > 1) markerColor(page.locations.indexOf(location)) else null,
                name = location.name.takeIf { it.isNotBlank() },
                address = location.address,
                latitude = location.latitude,
                longitude = location.longitude,
                description = location.description,
                hours = hours,
                mapboxToken = context.mapboxToken,
                onOpenMaps = { onOpenMaps(location.asBlockLocation()) },
                phone = if (locations.size == 1) page.phone else null,
            )
        }
    }
}

private fun PublicLocation.asBlockLocation() = HomeBlockLocation(
    id = id,
    name = name,
    address = address,
    latitude = latitude,
    longitude = longitude,
    description = description,
    hours = hours,
)
