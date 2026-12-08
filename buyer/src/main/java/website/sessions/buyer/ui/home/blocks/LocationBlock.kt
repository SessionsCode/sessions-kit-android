package website.sessions.buyer.ui.home.blocks

import android.content.Intent
import android.net.Uri
import android.telephony.PhoneNumberUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.util.Locale
import website.sessions.buyer.R
import website.sessions.buyer.data.HomeBlockLocation
import website.sessions.buyer.data.LocationBlockConfig
import website.sessions.buyer.data.WeeklyHoursLine
import website.sessions.buyer.data.formatWeeklyHours
import website.sessions.buyer.ui.locations.PlaceDot
import website.sessions.core.design.BrandColorScheme
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing

/**
 * The featured location: the block's heading over the same
 * [PublicLocationCard] the About page draws, as on the web — a map (when the
 * block shows one), name, address, the block's description (or the
 * location's own), its weekly hours (closed days named), and "Open in Maps".
 */
@Composable
internal fun LocationBlock(config: LocationBlockConfig, context: HomeBlockContext, onOpenMaps: (HomeBlockLocation) -> Unit) {
    val location = config.location
    val description = (config.blurb ?: location?.description)?.takeIf { it.isNotBlank() }
    if (location == null && description == null) return
    val closed = stringResource(R.string.homeblocks_location_closed)
    val locale = LocalConfiguration.current.locales[0]
    val hours = remember(location?.hours, closed, locale) { formatWeeklyHours(location?.hours, locale, closed) }
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_location_title)))
        PublicLocationCard(
            name = location?.name,
            address = location?.address,
            latitude = location?.latitude,
            longitude = location?.longitude,
            description = description,
            hours = hours,
            mapboxToken = context.mapboxToken.takeIf { config.showMap },
            onOpenMaps = location?.let { place -> { onOpenMaps(place) } },
            phone = context.page.phone,
        )
    }
}

/**
 * The public-page location card — the web's `PublicLocationCard` with its
 * `PublicLocationDetails`, shared by the home location block and the About
 * page. The web draws an interactive Mapbox GL map; the app has no map SDK, so
 * it draws the same place as a Mapbox Static Images tile (see
 * [mapboxStaticMapUrl]) through Coil, edge to edge across the card's top like
 * iOS. Whether the map shows is decided before the first draw (coordinates and
 * a [mapboxToken]); its box holds a skeleton while the tile loads and keeps a
 * neutral fill if it fails, so the card never pops or collapses. Tapping it
 * opens the person's maps app like the button does.
 */
@Composable
internal fun PublicLocationCard(
    name: String?,
    address: String?,
    latitude: Double?,
    longitude: Double?,
    description: String?,
    hours: List<WeeklyHoursLine>,
    mapboxToken: String?,
    onOpenMaps: (() -> Unit)?,
    /** The location's colour dot before its name, where a business lists several ([markerColor]). */
    marker: Color? = null,
    /** The business's customer phone number: a call row under the hours. */
    phone: String? = null,
) {
    val androidContext = LocalContext.current
    val brand = LocalBrandTheme.current
    val addressLine = address?.takeIf { it.isNotBlank() }
    val details = description?.takeIf { it.isNotBlank() }
    SessionsCard(Modifier.fillMaxWidth(), padding = 0.dp) {
        Column {
            val mapUrl = if (latitude != null && longitude != null && mapboxToken != null) {
                mapboxStaticMapUrl(latitude, longitude, brand.accent.toArgb(), brand.colorScheme == BrandColorScheme.Dark, mapboxToken)
            } else {
                null
            }
            if (mapUrl != null) {
                val openLabel = stringResource(R.string.homeblocks_location_open_in_maps)
                var loaded by remember(mapUrl) { mutableStateOf(false) }
                var failed by remember(mapUrl) { mutableStateOf(false) }
                val topCorners = RoundedCornerShape(topStart = brand.radii.card, topEnd = brand.radii.card)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(MAP_WIDTH.toFloat() / MAP_HEIGHT)
                        .clip(topCorners)
                        .background(brand.surfacePrimaryText.copy(alpha = 0.06f))
                        .then(
                            if (onOpenMaps != null) {
                                // Named for TalkBack: the tile itself has no text.
                                Modifier
                                    .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpenMaps)
                                    .semantics { contentDescription = openLabel }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (!loaded && !failed) SkeletonView(Modifier.matchParentSize(), shape = RectangleShape)
                    if (!failed) {
                        AsyncImage(
                            model = mapUrl,
                            // Decorative: the address is right below as text.
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            onSuccess = { loaded = true },
                            onError = { failed = true },
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
            }
            Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (name != null || addressLine != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        name?.let {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                marker?.let { color -> PlaceDot(color) }
                                Text(it, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                            }
                        }
                        addressLine?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
                    }
                }
                details?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
                if (hours.isNotEmpty()) {
                    // One ink, medium-weight days, tabular times; capped so the
                    // hours sit near their days on a wide card. The clock wears
                    // the brand's accent ink, as every client's info icons do.
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Icon(
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = brand.accentText,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(Modifier.widthIn(max = HOURS_MAX_WIDTH), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        hours.forEach { line ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                Text(
                                    line.days,
                                    style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.Medium),
                                    color = brand.surfacePrimaryText,
                                )
                                Spacer(Modifier.weight(1f).widthIn(min = Spacing.md))
                                Text(
                                    line.hours,
                                    style = SessionsType.rowSubtitle.copy(fontFeatureSettings = "tnum"),
                                    color = brand.surfacePrimaryText,
                                    textAlign = TextAlign.End,
                                )
                            }
                        }
                    }
                    }
                }
                phone?.takeIf { it.isNotBlank() }?.let { number ->
                    Row(
                        Modifier
                            .heightIn(min = 44.dp)
                            .clickable(role = Role.Button) {
                                val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number.filter { it.isDigit() || it == '+' }))
                                runCatching { androidContext.startActivity(dial) }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        Icon(Icons.Outlined.Phone, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(20.dp))
                        // Grouped for reading ("+1 613-555-0142"); the dial intent keeps the raw digits.
                        val shown = remember(number) {
                            PhoneNumberUtils.formatNumber(number, Locale.getDefault().country.ifEmpty { "US" }) ?: number
                        }
                        Text(shown, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText)
                    }
                }
                if (onOpenMaps != null && (addressLine != null || (latitude != null && longitude != null))) {
                    SessionsButton(
                        stringResource(R.string.homeblocks_location_open_in_maps),
                        onClick = onOpenMaps,
                        variant = ButtonVariant.Secondary,
                        fullWidth = false,
                        // Tinted with the label: the brand's accent ink, never the theme's.
                        icon = Icons.Outlined.Place,
                    )
                }
            }
        }
    }
}

private val HOURS_MAX_WIDTH = 352.dp

private const val MAP_WIDTH = 600
private const val MAP_HEIGHT = 300

/** The web map's zoom (`MapPreview` defaults to 15). */
private const val MAP_ZOOM = 15

/**
 * A Mapbox Static Images URL for [latitude],[longitude]: a large pin in the
 * brand [accent] (the web map's marker colour) at the web map's zoom, 600x300
 * at 2x (inside the API's 1280px limit). The web basemap is Standard with the
 * neutral `monochrome` theme and a `night` preset in a dark scheme; the
 * static-image equivalents are `light-v11` / `dark-v11`.
 */
internal fun mapboxStaticMapUrl(latitude: Double, longitude: Double, accent: Int, dark: Boolean, token: String): String {
    val style = if (dark) "dark-v11" else "light-v11"
    val hex = String.format(Locale.US, "%06x", accent and 0xFFFFFF)
    val lng = String.format(Locale.US, "%.6f", longitude)
    val lat = String.format(Locale.US, "%.6f", latitude)
    return "https://api.mapbox.com/styles/v1/mapbox/$style/static/pin-l+$hex($lng,$lat)/$lng,$lat,$MAP_ZOOM,0/" +
        "${MAP_WIDTH}x$MAP_HEIGHT@2x?access_token=${android.net.Uri.encode(token)}"
}
