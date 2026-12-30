package website.sessions.buyer.ui.home.blocks

import java.time.ZoneId
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import coil.compose.AsyncImage
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.HeroCta
import website.sessions.buyer.data.HeroCtaVariant
import website.sessions.buyer.data.HomeAssets
import website.sessions.buyer.data.HomeBlockLocation
import website.sessions.buyer.data.HomeMoney
import website.sessions.buyer.data.HomePage
import website.sessions.core.model.Id

/**
 * Business-level context the blocks render against: the page's live records,
 * and the host used to resolve root-relative asset paths.
 */
class HomeBlockContext(
    val page: HomePage,
    private val assetBase: String,
    /** The zone the session dates blocks show read in: the device's (#4086). */
    val zone: ZoneId = ZoneId.systemDefault(),
    /** Sessions the signed-in viewer holds a confirmed place on: a featured night offers their tickets. */
    val heldSessionIds: Set<Id> = emptySet(),
    /** The business's own zone, for windows on its clock: a product's validity, a challenge's dates. */
    val businessZone: ZoneId = zone,
) {
    fun asset(raw: String?): String? = HomeAssets.resolve(raw, assetBase)

    /** The business's web origin — the base URL an embedded player is framed from. */
    val webOrigin: String get() = assetBase

    /** The platform Mapbox token, or null when the server sent none (no map is drawn). */
    val mapboxToken: String? get() = page.mapboxToken

    fun money(cents: Int): String = HomeMoney.format(cents, page.currencyCode)
}

/**
 * Every tap a block can make, routed back to the host. The blocks are
 * presentation-only, like the swift-core `HomeBlockActions`.
 */
class HomeBlockActions(
    /** A hero / rich-text / banner / media-slide CTA. */
    val onCta: (HeroCta) -> Unit,
    val onOpenSchedule: () -> Unit,
    val onOpenProducts: () -> Unit,
    /** A product's purchase flow, by its `Pass` / `Membership` / product id. */
    val onOpenProduct: (productId: String) -> Unit,
    val onSelectStaff: (staffId: String) -> Unit,
    val onSelectActivity: (activityId: String) -> Unit,
    val onOpenUrl: (url: String) -> Unit,
    val onOpenMaps: (HomeBlockLocation) -> Unit,
    /** The app's challenge detail (where a visitor joins). */
    val onOpenChallenge: (challengeId: String) -> Unit,
    /** The app's league screen (sign-up lives there). */
    val onOpenLeague: (leagueId: String) -> Unit,
    /** A showtime's session sheet (tickets, booking, waitlist) — a featured event's action. */
    val onOpenSession: (sessionId: String) -> Unit,
    /** A production's page with all its dates — a featured run's "See dates". */
    val onOpenProduction: (activityId: String) -> Unit,
)

/**
 * The one section heading every home block, and every section a host adds
 * to the page (Go's schedule, the footer), wears: the title, and an optional
 * quieter line under it.
 */
@Composable
fun HomeSectionHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    val brand = LocalBrandTheme.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            title,
            style = SessionsType.sectionTitle,
            color = brand.surfacePrimaryText,
            modifier = Modifier.semantics { heading() },
        )
        subtitle?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
        }
    }
}

/** A block's section heading: [HomeSectionHeader]. */
@Composable
internal fun BlockTitle(text: String, modifier: Modifier = Modifier, subtitle: String? = null) =
    HomeSectionHeader(text, modifier, subtitle)

/** The operator's title, or the block's default when they left it blank. */
internal fun String?.orDefault(default: String): String = this?.trim()?.takeIf { it.isNotEmpty() } ?: default

/**
 * A remote image, with a neutral tile under it while it loads (and in place of
 * it when there is none), so a block's layout never waits on the network.
 */
@Composable
internal fun BlockImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null,
    placeholder: Boolean = true,
) {
    val brand = LocalBrandTheme.current
    Box(modifier.then(if (placeholder) Modifier.background(brand.surfaceTertiaryBackground) else Modifier)) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** A block's CTA button, primary or secondary per the operator's choice. */
@Composable
internal fun BlockCtaButton(cta: HeroCta, onCta: (HeroCta) -> Unit, modifier: Modifier = Modifier) {
    SessionsButton(
        text = cta.label,
        onClick = { onCta(cta) },
        modifier = modifier,
        variant = if (cta.variant == HeroCtaVariant.Secondary) ButtonVariant.Secondary else ButtonVariant.Primary,
        fullWidth = false,
    )
}

/**
 * Whether the person asked the system to remove animations — the Android
 * counterpart of `prefers-reduced-motion`. Looping video then holds its poster.
 */
@Composable
internal fun reducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}
