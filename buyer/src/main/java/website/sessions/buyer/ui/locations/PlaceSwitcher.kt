package website.sessions.buyer.ui.locations

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import website.sessions.core.design.Avatar
import website.sessions.core.design.initials
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.data.HomePage
import website.sessions.buyer.data.PlaceSwitcherPlace
import website.sessions.buyer.data.OrganizationLink
import website.sessions.buyer.data.organizationPlaces
import androidx.compose.ui.platform.LocalContext
import website.sessions.buyer.data.repeatsName
import website.sessions.buyer.data.shortLocationName
import website.sessions.buyer.data.markerColor
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.rememberReduceMotion

/** The "All locations" row: [isCurrent] when no one location is picked. */
data class PlaceSwitcherAll(
    val label: String,
    val detail: String?,
    val isCurrent: Boolean,
    /** The brand's own page ("All Harbour Yoga locations"): choosing it opens the organization. */
    val organizationHandle: String? = null,
)

/**
 * What the place switcher draws, as plain data: the menu's [label] ("Choose a
 * location"), the pill's [currentName], the optional [all] row and each place.
 * The Kotlin twin of the web's `PublicPlaceSwitcherData`.
 */
data class PlaceSwitcherData(
    val label: String,
    val currentName: String,
    val all: PlaceSwitcherAll?,
    val places: List<PlaceSwitcherPlace>,
    /** The current location's colour dot; null on "All locations" (the pill leads with a pin). */
    val currentMarker: Color? = null,
)

/** A location the switcher lists: its id, name and secondary line (the city). */
data class SwitcherLocation(val id: String, val name: String, val detail: String?)

/**
 * The switcher for a business's locations, or null while per-location pages
 * are off ([active] false) — no pill then. [selectedId] null is "All locations".
 */
@Composable
fun rememberLocationSwitcherData(
    active: Boolean,
    locations: List<SwitcherLocation>,
    selectedId: String?,
    /** The business's name, whose leading brand word the pill drops ([shortLocationName]). */
    businessName: String? = null,
): PlaceSwitcherData? {
    if (!active) return null
    val label = stringResource(R.string.location_switcher_label)
    val all = stringResource(R.string.location_switcher_all)
    val allDetail = pluralStringResource(R.plurals.location_switcher_all_detail, locations.size, locations.size)
    return remember(locations, selectedId, label, all, allDetail, businessName) {
        val currentIndex = locations.indexOfFirst { it.id == selectedId }
        val current = locations.getOrNull(currentIndex)
        PlaceSwitcherData(
            label = label,
            // A place whose name is only the business's ("TREMBLE Ottawa" at
            // TREMBLE Ottawa) would just echo the heading: the pill stays —
            // there are other places to pick — but says what it does, and the
            // street beside it says where this one is.
            currentName = current?.let { place ->
                shortLocationName(place.name, businessName).let { short ->
                    if (repeatsName(short, businessName)) label else short
                }
            } ?: all,
            all = PlaceSwitcherAll(all, allDetail, isCurrent = current == null),
            // Rows sit under the business's name too, so they drop its brand
            // word ("Downtown"), as the pill does. Each carries its colour
            // dot, from its place in the business's list.
            places = locations.mapIndexed { index, location ->
                PlaceSwitcherPlace(
                    location.id,
                    shortLocationName(location.name, businessName),
                    location.detail,
                    isCurrent = location.id == current?.id,
                    marker = markerColor(index),
                )
            },
            currentMarker = current?.let { markerColor(currentIndex) },
        )
    }
}

/**
 * The place switcher for a top app bar's actions: a light pill naming the
 * current place ("Harbour Yoga Downtown", "All locations") with a map pin and a
 * chevron, opening a menu of "All locations", a divider, then each place, the
 * current one checked. [onSelect] gets a place id, or null for all.
 *
 * Pass null [data] to hide it; the pill fades and folds its width in and out
 * rather than popping, and its label change resizes in place.
 */
@Composable
fun PlaceSwitcher(
    data: PlaceSwitcherData?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    onOpenBusiness: ((handle: String, name: String) -> Unit)? = null,
) {
    val reduceMotion = rememberReduceMotion()
    // Keep the last data while the exit plays, so the pill doesn't blank first.
    val shown = remember { arrayOf<PlaceSwitcherData?>(null) }
    if (data != null) shown[0] = data
    AnimatedVisibility(
        visible = data != null,
        modifier = modifier,
        enter = if (reduceMotion) {
            fadeIn(tween(SessionsMotion.REDUCED_MS))
        } else {
            fadeIn(tween(SessionsMotion.SWAP_MS)) + expandHorizontally(SessionsMotion.reveal(), expandFrom = Alignment.End)
        },
        exit = if (reduceMotion) {
            fadeOut(tween(SessionsMotion.REDUCED_MS))
        } else {
            fadeOut(tween(SessionsMotion.SWAP_MS)) +
                shrinkHorizontally(tween(SessionsMotion.LEAVE_ANIMATION_MS), shrinkTowards = Alignment.End)
        },
    ) {
        shown[0]?.let { PlaceSwitcherPill(it, onSelect, onOpenBusiness, reduceMotion) }
    }
}

@Composable
private fun PlaceSwitcherPill(
    data: PlaceSwitcherData,
    onSelect: (String?) -> Unit,
    onOpenBusiness: ((handle: String, name: String) -> Unit)?,
    reduceMotion: Boolean,
) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val shape = brand.radii.roundShape
    // The visible name leads, so Voice Access matches what is on screen
    // (WCAG 2.5.3); what the control does follows it, as on the web.
    val description = if (data.currentName == data.label) data.label else "${data.currentName}, ${data.label}"
    val interaction = remember { MutableInteractionSource() }
    // The whole bar-height box (at least 48dp) takes the tap; the ripple
    // stays inside the visible pill.
    Box(
        Modifier
            .padding(end = Spacing.xs)
            .heightIn(min = 48.dp)
            .clickable(interactionSource = interaction, indication = null, onClickLabel = data.label) { open = true }
            .semantics {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .widthIn(max = 168.dp)
                .clip(shape)
                .border(1.dp, brand.surfacePrimaryBorder, shape)
                .indication(interaction, ripple())
                .padding(horizontal = Spacing.md, vertical = Spacing.xs)
                .then(if (reduceMotion) Modifier else Modifier.animateContentSize(SessionsMotion.reveal())),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Icon(Icons.Outlined.Place, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(18.dp))
            Text(
                data.currentName,
                style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.Medium),
                color = brand.surfacePrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(18.dp))
        }
        PlaceMenu(data, open, onDismiss = { open = false }, onSelect = onSelect, onOpenBusiness = onOpenBusiness)
    }
}

/**
 * The hero's secondary line on a page with places to switch between, as on
 * the web: the place's name in the hero's ink ([darkText] on a light hero),
 * bold, after its colour dot and before a chevron, then — for one location —
 * the street's first part ([street], "100 Harbour St") as plain text, or
 * "All locations ⌄" alone. Tapping the name opens the switcher's menu,
 * anchored to the line. [shadow] is the headline's, so the pair read as one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeroPlaceLine(
    data: PlaceSwitcherData,
    street: String?,
    darkText: Boolean,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    shadow: Shadow? = null,
    onOpenBusiness: ((handle: String, name: String) -> Unit)? = null,
    onOpenOrganization: ((handle: String) -> Unit)? = null,
    /** The line's ink where it sits on the page rather than a photo (the profile header); null follows [darkText]. */
    ink: Color? = null,
) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val ink = ink ?: if (darkText) Color.Black else Color.White
    val description = if (data.currentName == data.label) data.label else "${data.currentName}, ${data.label}"
    Box(modifier) {
        FlowRow(
            // Tight: the name's plate pads its end by 4dp and the chevron's
            // glyph has its own side bearing, so 2dp here leaves about 10dp
            // of visible space and the pair reads as one line.
            horizontalArrangement = Arrangement.spacedBy(2.dp, horizontalAlignment),
        ) {
            Row(
                Modifier
                    .align(Alignment.CenterVertically)
                    // A touch-sized target; the ripple stays on the name's plate.
                    .heightIn(min = 48.dp)
                    .clip(brand.radii.buttonShape)
                    .clickable(onClickLabel = data.label) { open = true }
                    .semantics {
                        contentDescription = description
                        role = Role.Button
                    }
                    .padding(end = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                val marker = data.currentMarker
                if (marker != null) {
                    PlaceDot(marker)
                } else {
                    Icon(Icons.Outlined.Place, contentDescription = null, tint = ink.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                }
                Text(
                    data.currentName,
                    style = SessionsType.rowTitleStrong.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, shadow = shadow),
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = ink.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
            }
            street?.let {
                Text(
                    it,
                    style = SessionsType.rowSubtitle.copy(shadow = shadow),
                    color = ink.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
        PlaceMenu(data, open, onDismiss = { open = false }, onSelect = onSelect, onOpenBusiness = onOpenBusiness, onOpenOrganization = onOpenOrganization)
    }
}

/** A location's marker: a small dot in its colour ([markerColor]). */
@Composable
fun PlaceDot(color: Color, modifier: Modifier = Modifier, diameter: Dp = 10.dp) {
    Box(modifier.size(diameter).clip(CircleShape).background(color))
}

/** "All locations", then each group of places under its heading. */
@Composable
private fun PlaceMenu(
    data: PlaceSwitcherData,
    open: Boolean,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
    onOpenBusiness: ((handle: String, name: String) -> Unit)?,
    onOpenOrganization: ((handle: String) -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    // Each row draws its own mark. A business's own locations carry their
    // colour dot (the same dot the hero, the schedule's rows and the About
    // screen use, so a studio is recognisable wherever it's listed); a
    // brand's other businesses carry their icon, or a pin where they have
    // none. A list with an icon anywhere sets every mark in the icon's
    // square, so the names share one edge; a list of dots alone keeps them
    // small. Rows with neither ("All locations", a brand business beside
    // dotted locations) hold the column with a blank, never a grey dot that
    // reads as a location. The web's `PublicPlaceSwitcher`.
    val column = when {
        data.places.any { it.imageUrl != null } -> MarkColumn.Square
        data.places.any { it.marker != null } -> MarkColumn.Dot
        else -> MarkColumn.None
    }
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        // Opaque: the menu opens over the hero's photo and the page's
        // headings, which would read through a translucent surface.
        containerColor = brand.surfacePrimaryBackground.copy(alpha = 1f),
        // A card's corners, a step clear of the pill it opens from.
        shape = brand.radii.cardShape,
        offset = DpOffset(0.dp, 8.dp),
        // Wide enough that a "Near you" marker never squeezes a name away.
        modifier = Modifier.widthIn(min = 300.dp),
    ) {
        data.all?.let { all ->
            PlaceRow(all.label, all.detail, all.isCurrent, column = column, glyph = Icons.Outlined.GridView) {
                onDismiss()
                val organization = all.organizationHandle
                if (organization != null) onOpenOrganization?.invoke(organization) else onSelect(null)
            }
            HorizontalDivider(color = brand.surfacePrimaryBorder)
        }
        data.places.forEachIndexed { index, place ->
            val heading = place.heading
            if (heading != null && heading != data.places.getOrNull(index - 1)?.heading) {
                if (index > 0) HorizontalDivider(color = brand.surfacePrimaryBorder)
                Text(
                    heading.uppercase(),
                    style = SessionsType.captionStrong,
                    color = brand.surfacePrimaryTextSubdued,
                    modifier = Modifier
                        .padding(horizontal = Spacing.lg, vertical = Spacing.xs)
                        .semantics { heading() },
                )
            }
            PlaceRow(
                place.name,
                place.detail,
                place.isCurrent,
                column = column,
                marker = place.marker,
                imageUrl = place.imageUrl,
                badge = place.badge,
            ) {
                onDismiss()
                val handle = place.businessHandle
                if (handle == null) onSelect(place.id) else if (!place.isCurrent) onOpenBusiness?.invoke(handle, place.name)
            }
        }
    }
}

/** How the menu's rows lead: no mark, a small colour dot, or an icon's square. */
private enum class MarkColumn { None, Dot, Square }

/** The square every mark sits in once any row carries an icon. */
private val MarkSquare = 32.dp

@Composable
private fun PlaceRow(
    name: String,
    detail: String?,
    current: Boolean,
    column: MarkColumn,
    marker: Color? = null,
    imageUrl: String? = null,
    badge: String? = null,
    glyph: ImageVector = Icons.Outlined.Place,
    onClick: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val text: @Composable () -> Unit = {
        Column {
            Text(name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // The street (or a city, or "3 locations"), then the marker
            // ("Near you") on the same line, so it never squeezes the name.
            if (!detail.isNullOrBlank() || badge != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!detail.isNullOrBlank()) {
                        Text(detail, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                    }
                    if (badge != null) {
                        Text(
                            badge,
                            style = SessionsType.captionStrong,
                            // The accent as a tint, the text in the menu's
                            // own ink: legible on any brand.
                            color = brand.surfacePrimaryText,
                            modifier = Modifier
                                .clip(brand.radii.roundShape)
                                .background(brand.accent.copy(alpha = 0.22f))
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
    DropdownMenuItem(
        leadingIcon = if (column != MarkColumn.Square) null else {
            {
                Box(Modifier.size(MarkSquare), contentAlignment = Alignment.Center) {
                    when {
                        // A location's dot, centred in the icons' square.
                        marker != null -> PlaceDot(marker)
                        // A business's icon, else a glyph on a quiet tile.
                        imageUrl != null -> Avatar(imageUrl = imageUrl, initials = initials(name), diameter = MarkSquare, brandFill = true)
                        else -> Box(
                            Modifier
                                .size(MarkSquare)
                                .clip(brand.radii.cardShape)
                                .background(brand.surfaceSecondaryBackground),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(glyph, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        text = {
            if (column == MarkColumn.Dot) {
                // A list of dots alone: each sits on its name's line rather
                // than between the name and the street below it. The
                // invisible line of the name's type gives the dot that
                // line's height; a row without a dot keeps the column blank.
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Box(Modifier.width(10.dp), contentAlignment = Alignment.Center) {
                        Text("\u200B", style = SessionsType.rowTitle)
                        if (marker != null) PlaceDot(marker)
                    }
                    text()
                }
            } else {
                text()
            }
        },
        trailingIcon = {
            // Reserve the check's width on every row, so names line up.
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                if (current) Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentText)
            }
        },
        onClick = onClick,
        modifier = Modifier
            // The current place: a faint accent fill as well as its check.
            .then(if (current) Modifier.background(brand.accent.copy(alpha = 0.12f)) else Modifier)
            .semantics { selected = current },
    )
}

/** The switcher for a home page's locations; null until it loads and while per-location pages are off. */
@Composable
fun rememberHomeLocationSwitcher(page: HomePage?, selectedId: String?): PlaceSwitcherData? {
    val locations = remember(page?.locations) {
        page?.locations.orEmpty().map { SwitcherLocation(it.id, it.name, it.detail) }
    }
    // An id that names none of the locations (a stale pick) reads as all.
    val currentId = page?.atLocation(selectedId)?.currentLocation?.id
    return rememberLocationSwitcherData(page?.hasLocationPages == true, locations, currentId, page?.businessName)
}

/**
 * The switcher for a business in an organization: on per-location pages,
 * [locations] (the business's own) then "More from <brand>"; otherwise the
 * brand's businesses by region, under "5 Harbour Yoga locations". Returns
 * [locations] unchanged when there's no brand or nothing else in it.
 */
@Composable
fun rememberOrganizationSwitcher(
    locations: PlaceSwitcherData?,
    organization: OrganizationLink?,
    currentBusinessId: String?,
): PlaceSwitcherData? {
    val allOrganization = organization?.let { stringResource(R.string.location_switcher_all_organization, it.name) }
    if (organization == null || organization.businesses.size < 2 || currentBusinessId == null) return locations
    val label = stringResource(R.string.location_switcher_label)
    val nearLabel = stringResource(R.string.location_switcher_near_you)
    val moreFrom = stringResource(R.string.location_switcher_more_from, organization.name)
    val total = organization.businesses.sumOf { maxOf(it.locationCount, 1) }
    val countLabel = pluralStringResource(R.plurals.location_switcher_organization_count, total, total, organization.name)
    val resources = LocalContext.current.resources
    val locationCount: (Int) -> String = { count ->
        resources.getQuantityString(R.plurals.location_switcher_all_detail, count, count)
    }
    return remember(locations, organization, currentBusinessId, label, nearLabel, moreFrom, countLabel) {
        if (locations != null) {
            locations.copy(
                places = locations.places + organizationPlaces(
                    organization.businesses,
                    currentBusinessId = null,
                    locationCount = locationCount,
                    nearLabel = nearLabel,
                    excluding = currentBusinessId,
                    heading = moreFrom,
                    near = organization.near,
                ),
            )
        } else {
            PlaceSwitcherData(
                label = label,
                currentName = countLabel,
                // The brand's page: every location, with its picker.
                all = PlaceSwitcherAll(
                    label = allOrganization.orEmpty(),
                    detail = locationCount(total),
                    isCurrent = false,
                    organizationHandle = organization.handle,
                ),
                places = organizationPlaces(
                    organization.businesses,
                    currentBusinessId = currentBusinessId,
                    locationCount = locationCount,
                    nearLabel = nearLabel,
                    near = organization.near,
                ),
            )
        }
    }
}

/**
 * The switcher on a brand's own page: a chip counting the brand's locations
 * ("5 Harbour Yoga locations") that opens every business by region, with "All
 * Harbour Yoga locations" as the current place — the same control a franchise's
 * page carries. Null for a brand with no business.
 */
@Composable
fun rememberOrganizationPageSwitcher(organization: OrganizationLink): PlaceSwitcherData? {
    val allOrganization = stringResource(R.string.location_switcher_all_organization, organization.name)
    val label = stringResource(R.string.location_switcher_label)
    val nearLabel = stringResource(R.string.location_switcher_near_you)
    val total = organization.businesses.sumOf { maxOf(it.locationCount, 1) }
    val countLabel = pluralStringResource(R.plurals.location_switcher_organization_count, total, total, organization.name)
    val resources = LocalContext.current.resources
    val locationCount: (Int) -> String = { count ->
        resources.getQuantityString(R.plurals.location_switcher_all_detail, count, count)
    }
    return remember(organization, label, nearLabel, countLabel, allOrganization) {
        if (organization.businesses.isEmpty()) {
            null
        } else {
            PlaceSwitcherData(
                label = label,
                currentName = countLabel,
                all = PlaceSwitcherAll(
                    label = allOrganization,
                    detail = locationCount(total),
                    isCurrent = true,
                    organizationHandle = organization.handle,
                ),
                places = organizationPlaces(
                    organization.businesses,
                    currentBusinessId = null,
                    locationCount = locationCount,
                    nearLabel = nearLabel,
                    near = organization.near,
                ),
            )
        }
    }
}
