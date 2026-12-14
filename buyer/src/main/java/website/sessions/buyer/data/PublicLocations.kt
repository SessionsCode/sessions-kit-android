package website.sessions.buyer.data

import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Per-location public pages (`BusinessPublicChannel.locationPages`): a
 * business with several locations lets the buyer pick one, and its page then
 * shows that location's schedule, address and blocks. The Kotlin port of the
 * web's `publicLocation.ts` and the `locationPages` / `currentLocation` /
 * `featuredLocation` logic in `BusinessPublicFrame.tsx`.
 */
data class PublicLocation(
    val id: String,
    val name: String,
    /** The location's path segment on the web (`/@handle/locations/<slug>`). */
    val slug: String,
    val address: String = "",
    val city: String? = null,
    val street: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val description: String? = null,
    val hours: List<WeeklyHoursDay>? = null,
    val isPrimary: Boolean = false,
) {
    /**
     * The switcher row's secondary line: the street's first part ("1935 West
     * Ave", not its suite) — what tells two studios apart and gets someone
     * there — else the city, as the web's and the iPhone's.
     */
    val detail: String?
        get() = streetLine(street) ?: city?.takeIf { it.isNotBlank() }
}

/**
 * A street's first part ("100 Harbour St", not its suite), or null when
 * there's none: the switcher row's line and the hero's address beside the
 * place. The web's `streetLine`.
 */
fun streetLine(street: String?): String? =
    street?.substringBefore(',')?.trim()?.takeIf { it.isNotBlank() }

/**
 * The marker hues, in the order locations take them (the web's
 * `LOCATION_MARKER_HUES`): red, green, blue, amber, violet, teal, olive, rose.
 * Past eight they repeat.
 */
private val markerHues = doubleArrayOf(25.0, 160.0, 265.0, 75.0, 320.0, 205.0, 120.0, 350.0)

/**
 * A location's marker colour: the dot that tells studios apart in the
 * switcher, the schedule's rows and the About screen, by the location's place
 * ([index]) in the business's list. One lightness and chroma for every hue,
 * at 3:1 or better against white and near-black. The web's
 * `locationMarkerColor` (`oklch(0.64 0.13 h)`), and the iPhone's
 * `PublicLocationPages.markerColor`.
 */
fun markerColor(index: Int): Color {
    val hue = markerHues[Math.floorMod(index, markerHues.size)]
    val (r, g, b) = oklchToSrgb(0.64, 0.13, hue)
    return Color(r.toFloat(), g.toFloat(), b.toFloat())
}

/**
 * OKLCH ([lightness] 0–1, [chroma], [hueDegrees]) to gamma-encoded sRGB
 * channels in 0–1, through OKLab and linear sRGB (Björn Ottosson's matrices).
 * A colour outside sRGB is clipped per channel, as a dot needs no finer
 * gamut mapping.
 */
internal fun oklchToSrgb(lightness: Double, chroma: Double, hueDegrees: Double): Triple<Double, Double, Double> {
    val radians = Math.toRadians(hueDegrees)
    val a = chroma * cos(radians)
    val b = chroma * sin(radians)
    val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
    val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
    val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
    fun encode(linear: Double): Double {
        val x = linear.coerceIn(0.0, 1.0)
        return if (x <= 0.0031308) 12.92 * x else 1.055 * x.pow(1 / 2.4) - 0.055
    }
    return Triple(
        encode(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s),
        encode(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s),
        encode(-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s),
    )
}

/**
 * Whether the page works per location: the flag is on and the business has
 * two or more locations. Below two there is nothing to choose, so no switcher
 * and no scopes.
 */
fun locationPagesActive(locationPages: Boolean, locations: List<PublicLocation>): Boolean =
    locationPages && locations.size >= 2

/**
 * The location [selectedId] names, or null for "All locations" — and always
 * null while per-location pages are off.
 */
fun currentPublicLocation(
    locationPages: Boolean,
    locations: List<PublicLocation>,
    selectedId: String?,
): PublicLocation? {
    if (selectedId == null || !locationPagesActive(locationPages, locations)) return null
    return locations.firstOrNull { it.id == selectedId }
}

/** The location the page speaks for when it names one place: the current, else the primary, else the first. */
fun featuredPublicLocation(current: PublicLocation?, locations: List<PublicLocation>): PublicLocation? =
    current ?: locations.firstOrNull { it.isPrimary } ?: locations.firstOrNull()

/**
 * Whether a home-page block shows on the page for [locationId] (null: all
 * locations). A block with no locations shows everywhere; one scoped to some
 * locations shows only on theirs, so never on "All locations". Scopes only
 * apply while per-location pages are on ([active]).
 */
fun blockShowsAtLocation(block: HomePageBlock, locationId: String?, active: Boolean): Boolean {
    if (!active) return true
    if (block.locations.isEmpty()) return true
    return locationId != null && block.locations.any { it.id == locationId }
}

/**
 * A location block left on the primary location (`pinned == false`) shows the
 * selected location instead; one the operator pointed at a location keeps it.
 */
fun followCurrentLocation(block: HomePageBlock, current: PublicLocation?): HomePageBlock {
    val config = block.location ?: return block
    if (current == null || config.pinned) return block
    return block.copy(
        location = config.copy(
            location = HomeBlockLocation(
                id = current.id,
                name = current.name,
                address = current.address,
                latitude = current.latitude,
                longitude = current.longitude,
                description = current.description,
                hours = current.hours,
            ),
        ),
    )
}

/**
 * The schedule for one location: sessions held there, plus sessions with no
 * location at all (an online class belongs to every location's page). Null
 * [locationId] keeps everything.
 */
fun filterSessionsByLocation(sessions: List<ScheduleSession>, locationId: String?): List<ScheduleSession> =
    if (locationId == null) sessions else sessions.filter { it.locationId == null || it.locationId.raw == locationId }

/**
 * The switcher pill's and the schedule rows' name for a location: the brand it
 * shares with the business dropped, since the business name is already on
 * screen ("Harbour Yoga Downtown" at "Harbour Yoga Metro" reads "Downtown", "Northwind
 * Eastside" at "Northwind Central" reads "Eastside"). When the name starts with
 * the business's whole name its last word stays ("Harbour Yoga Metro East" reads
 * "Metro East"); a name that is only the brand stays whole. Menu rows keep
 * the full name. The web's `shortLocationName`.
 */
fun shortLocationName(locationName: String, businessName: String?): String {
    val brand = businessName?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: return locationName
    val words = locationName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    var shared = 0
    while (shared < brand.size && shared < words.size && words[shared].lowercase() == brand[shared].lowercase()) shared++
    if (shared == words.size) return locationName
    if (shared == brand.size && shared > 1) shared--
    return if (shared > 0) words.drop(shared).joinToString(" ") else locationName
}

/**
 * Whether a place or headline line only says what the business's name already
 * does, so it can be left out under the name: true when every word of [line]
 * appears in [name] as a run of whole words, ignoring case and accents.
 * "Ottawa" under "TREMBLE Ottawa" adds nothing; "Ottawa · 100 Bank St",
 * "Kanata" or "Otta" all do. An empty line adds nothing either. The web's
 * `repeatsName`, the same on iPhone (`PublicLocationPages.repeatsName`).
 */
fun repeatsName(line: String?, name: String?): Boolean {
    val words = nameWords(line.orEmpty())
    if (words.isEmpty()) return true
    val named = nameWords(name.orEmpty())
    return (0..named.size - words.size).any { start -> named.subList(start, start + words.size) == words }
}

private val NAME_MARKS = Regex("\\p{M}+")
private val NAME_BREAKS = Regex("[^\\p{L}\\p{N}]+")

private fun nameWords(text: String): List<String> =
    java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
        .replace(NAME_MARKS, "")
        .lowercase(java.util.Locale.ROOT)
        .split(NAME_BREAKS)
        .filter { it.isNotEmpty() }

/** A place as a schedule row names it on an all-locations page: its short name and its dot. */
data class PlaceMarker(val name: String, val color: Color)

/**
 * Each location's [PlaceMarker] by id, for a schedule that spans several
 * places: the short name ([shortLocationName]) and the colour from the
 * location's place in [locations] (the business's list, `id` to `name`).
 */
fun locationMarkers(locations: List<Pair<String, String>>, businessName: String?): Map<String, PlaceMarker> =
    locations.mapIndexed { index, (id, name) -> id to PlaceMarker(shortLocationName(name, businessName), markerColor(index)) }.toMap()

/**
 * The "● Downtown" each schedule row carries, by location id: for a business
 * with more than one location, on a view not [scoped] to one of them (every
 * row there is at the same place). Empty otherwise. The web's
 * `scheduleRowPlaces` and iPhone's `PublicLocationPages.rowPlace`, so every
 * buyer client names the place alike.
 */
fun scheduleRowMarkers(
    locations: List<Pair<String, String>>,
    businessName: String?,
    scoped: Boolean,
): Map<String, PlaceMarker> =
    if (scoped || locations.size < 2) emptyMap() else locationMarkers(locations, businessName)

/**
 * Whether a schedule shows one location's classes only, so its rows need no
 * place: with per-location pages, the switcher's location; without them, the
 * Filters sheet's location facet narrowed to one ([filteredLocations] holds
 * its names).
 */
fun scheduleScopedToOneLocation(
    byLocation: Boolean,
    switcherLocationId: String?,
    filteredLocations: Set<String>,
    locationIds: List<String>,
): Boolean =
    if (byLocation) locationIds.any { it == switcherLocationId } else filteredLocations.size == 1

/** One row of the location switcher. */
data class PlaceSwitcherPlace(
    val id: String,
    val name: String,
    val detail: String?,
    val isCurrent: Boolean,
    /** The group it's listed under ("Florida", "More from Harbour Yoga"); consecutive places share one. */
    val heading: String? = null,
    /** Its mark at the row's lead: a business's brand icon. Null leads with a map pin. */
    val imageUrl: String? = null,
    /** A short marker beside the name, e.g. "Near you". */
    val badge: String? = null,
    /** A business's own location: its colour dot ([markerColor]), drawn instead of a mark. */
    val marker: Color? = null,
    /** Another business's page: choosing it opens that business rather than picking a location. */
    val businessHandle: String? = null,
)

/** A business of an organization, as the switcher lists it. */
data class OrganizationPlaceBusiness(
    val id: String,
    val name: String,
    val handle: String,
    val iconUrl: String?,
    /** Its first few locations: enough to place it and mark it near. */
    val locations: List<Location>,
    /** How many locations it has in all. */
    val locationCount: Int = locations.size,
) {
    data class Location(val city: String?, val regionCode: String?, val regionName: String?, val country: String?)
}

/** The visitor's rough place (edge geo-IP); its region is a code ("ON") or a name ("Ontario"). */
data class OrganizationPlaceNear(val country: String?, val region: String?)

/**
 * An organization's businesses as switcher rows — the web's `organizationPlaces`
 * and iOS's `PublicPlaceSwitcherData.organizationPlaces`. Listed under their
 * region when they span more than one (the visitor's region first), named
 * with its country ("Ontario, Canada"), else with no heading; [heading]
 * replaces the regions with one group.
 */
fun organizationPlaces(
    businesses: List<OrganizationPlaceBusiness>,
    currentBusinessId: String?,
    locationCount: (Int) -> String,
    nearLabel: String,
    excluding: String? = null,
    heading: String? = null,
    near: OrganizationPlaceNear? = null,
    /** A country's name for its ISO code ("CA" → "Canada"), in the reader's language. */
    countryName: (String) -> String? = ::displayCountryName,
): List<PlaceSwitcherPlace> {
    data class Row(
        val business: OrganizationPlaceBusiness,
        val region: String?,
        val isNear: Boolean,
        val detail: String?,
        val regionLabel: String?,
    )
    val rows = businesses.filter { it.id != excluding }.map { business ->
        val first = business.locations.firstOrNull()
        val region = first?.regionName ?: first?.regionCode
        val country = near?.country?.uppercase()
        val wanted = near?.region?.uppercase()
        val isNear = country != null && wanted != null && business.locations.any { location ->
            location.country?.uppercase() == country &&
                (location.regionCode?.uppercase() == wanted || location.regionName?.uppercase() == wanted)
        }
        val detail = if (business.locationCount > 1) locationCount(business.locationCount) else first?.city ?: region
        val countryLabel = first?.country?.takeIf { it.isNotBlank() }?.let(countryName)
        val regionLabel = when {
            region == null -> countryLabel
            countryLabel == null -> region
            else -> "$region, $countryLabel"
        }
        Row(business, region, isNear, detail, regionLabel)
    }
    // A brand's businesses usually wear one mark; on every row it tells nothing
    // apart, so rows only carry marks when those differ.
    val showIcons = rows.map { it.business.iconUrl.orEmpty() }.toSet().size > 1
    val byRegion = heading == null && rows.map { it.region.orEmpty() }.toSet().size > 1
    val nearRegions = rows.filter { it.isNear }.map { it.region.orEmpty() }.toSet()
    val sorted = rows.sortedWith(
        compareBy<Row>(
            { if (byRegion) (if (it.region.orEmpty() in nearRegions) 0 else 1) else (if (it.isNear) 0 else 1) },
            { if (byRegion) it.region.orEmpty().lowercase() else "" },
            { it.business.name.lowercase() },
        ),
    )
    return sorted.map { row ->
        PlaceSwitcherPlace(
            id = row.business.id,
            name = row.business.name,
            detail = row.detail,
            isCurrent = row.business.id == currentBusinessId,
            heading = heading ?: if (byRegion) row.regionLabel else null,
            imageUrl = if (showIcons) row.business.iconUrl else null,
            badge = if (row.isNear) nearLabel else null,
            businessHandle = row.business.handle,
        )
    }
}

/** A country's name for its ISO code ("CA" → "Canada") in the device's language; null for an unknown code. */
fun displayCountryName(code: String): String? =
    java.util.Locale("", code.uppercase(java.util.Locale.ROOT)).displayCountry.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
