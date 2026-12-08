package website.sessions.buyer.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import website.sessions.buyer.R
import website.sessions.buyer.data.HomePage
import website.sessions.buyer.ui.account.policyLabel
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.social.SocialLink
import website.sessions.core.social.SocialLinks
import website.sessions.core.util.openCustomTab

/**
 * The quiet foot of Home in both buyer apps — what the retired About page
 * carried that isn't a block: the business's social links as a row of icons,
 * then its policies, its calendar (subscribe, or open in Google Calendar) and
 * its public page on the web as plain links. A
 * hosted policy opens the app's policy screen through [onOpenPolicy]; one kept
 * on the business's own site, the calendar and the public page open in the browser.
 *
 * [leading] is what a host adds above the hairline (Go's Redeem a gift card
 * and its organization link). With nothing to show the footer draws nothing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeFooter(
    page: HomePage,
    /** The app's web origin, for the social platforms' brand marks. */
    origin: String,
    onOpenPolicy: (slug: String, label: String) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val brand = LocalBrandTheme.current
    val hasLinks = page.policies.isNotEmpty() || page.calendarUrl != null ||
        page.googleCalendarUrl != null || page.publicPageUrl != null
    if (leading == null && page.socialLinks.isEmpty() && !hasLinks) return
    Column(
        modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        leading?.invoke()
        if (page.socialLinks.isNotEmpty() || hasLinks) {
            HorizontalDivider(color = brand.surfacePrimaryText.copy(alpha = HAIRLINE_ALPHA))
        }
        if (page.socialLinks.isNotEmpty()) {
            SocialIconRow(page.socialLinks, origin = origin, onOpen = { openCustomTab(context, it) })
        }
        if (hasLinks) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                page.policies.forEach { policy ->
                    val label = policyLabel(policy.kind, policy.customLabel)
                    FooterLink(label) {
                        val external = policy.externalUrl
                        if (external != null) openCustomTab(context, external) else onOpenPolicy(policy.slug, label)
                    }
                }
                page.calendarUrl?.let { url ->
                    FooterLink(stringResource(R.string.about_subscribe_calendar)) { openCustomTab(context, url) }
                }
                page.googleCalendarUrl?.let { url ->
                    FooterLink(stringResource(R.string.about_google_calendar)) { openCustomTab(context, url) }
                }
                page.publicPageUrl?.let { url ->
                    FooterLink(stringResource(R.string.about_open_public_page)) { openCustomTab(context, url) }
                }
            }
        }
    }
}

/** A plain, subdued text link at a full touch target's height. */
@Composable
private fun FooterLink(label: String, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier
            .heightIn(min = MIN_TOUCH)
            .clip(brand.radii.buttonShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(label, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
    }
}

/**
 * The business's social links as a row of icons: each platform's mark in the
 * brand's accent ink at full strength, on a faint accent-washed circle (a
 * muted grey reads as disabled), each named by its label for TalkBack. The
 * generic glyph shows only when there is no brand mark or it fails to load.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SocialIconRow(links: List<SocialLink>, origin: String, onOpen: (String) -> Unit) {
    val brand = LocalBrandTheme.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        links.forEach { link ->
            Box(
                Modifier
                    .size(MIN_TOUCH)
                    .clip(brand.radii.roundShape)
                    .clickable(role = Role.Button, onClickLabel = link.displayText) { onOpen(link.url) }
                    .semantics { contentDescription = link.label },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(SOCIAL_WELL).background(brand.accent.copy(alpha = SOCIAL_WELL_ALPHA), brand.radii.roundShape))
                val fallback = if (link.platform == "website") Icons.Default.Public else Icons.Default.Link
                val icon = SocialLinks.iconUrl(link.platform, origin)
                var failed by remember(icon) { mutableStateOf(icon == null) }
                if (failed) {
                    Icon(fallback, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(SOCIAL_GLYPH))
                } else {
                    AsyncImage(
                        model = icon,
                        contentDescription = null,
                        // The platform's own mark, in its own colours: a tint
                        // paints the whole raster, logo and ground, one flat
                        // square.
                        modifier = Modifier.size(SOCIAL_GLYPH),
                        onError = { failed = true },
                    )
                }
            }
        }
    }
}

private val MIN_TOUCH = 48.dp
private val SOCIAL_GLYPH = 20.dp
private val SOCIAL_WELL = 40.dp
private const val SOCIAL_WELL_ALPHA = 0.12f
private const val HAIRLINE_ALPHA = 0.08f

