package website.sessions.buyer.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.outlined.CardGiftcard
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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

/** The brand a franchise is part of, linked from Home's footer (Go's). */
class FooterBrand(val name: String, val onOpen: () -> Unit)

/**
 * The foot of Home in both buyer apps, as a Material list in the web
 * footer's order: Redeem a gift card ([onRedeem], where the business sells
 * them), the business's policies, the brand it's part of ([brand], Go's
 * link to the brand's page) and its social links, each a section of rows
 * on the brand's card surface. A hosted policy opens the app's policy screen
 * through [onOpenPolicy]; one kept on the business's own site, and a social
 * link, open in the browser.
 *
 * With nothing to show the footer draws nothing. iOS's `BusinessHomeFooter`.
 */
@Composable
fun HomeFooter(
    page: HomePage,
    /** The app's web origin, for the social platforms' brand marks. */
    origin: String,
    onOpenPolicy: (slug: String, label: String) -> Unit,
    modifier: Modifier = Modifier,
    onRedeem: (() -> Unit)? = null,
    brand: FooterBrand? = null,
) {
    val context = LocalContext.current
    if (onRedeem == null && brand == null && page.socialLinks.isEmpty() && page.policies.isEmpty()) return
    Column(
        modifier.fillMaxWidth().padding(horizontal = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        if (onRedeem != null) RedeemGiftCardRow(onRedeem)
        if (page.policies.isNotEmpty()) {
            FooterSection(header = stringResource(R.string.about_policies)) {
                page.policies.forEachIndexed { index, policy ->
                    if (index > 0) FooterDivider(leadingGlyph = false)
                    val label = policyLabel(policy.kind, policy.customLabel)
                    val external = policy.externalUrl
                    FooterRow(
                        title = label,
                        trailing = if (external != null) FooterTrailing.External else FooterTrailing.Page,
                        onClick = {
                            if (external != null) openCustomTab(context, external) else onOpenPolicy(policy.slug, label)
                        },
                    )
                }
            }
        }
        if (brand != null) {
            FooterSection(header = stringResource(R.string.about_part_of, brand.name)) {
                FooterRow(
                    title = stringResource(R.string.about_all_locations),
                    trailing = FooterTrailing.Page,
                    onClick = brand.onOpen,
                )
            }
        }
        if (page.socialLinks.isNotEmpty()) {
            FooterSection(header = stringResource(R.string.about_follow_along)) {
                page.socialLinks.forEachIndexed { index, link ->
                    if (index > 0) FooterDivider(leadingGlyph = true)
                    FooterRow(
                        title = link.label,
                        value = link.displayText.takeIf { it != link.label },
                        trailing = FooterTrailing.External,
                        leading = { SocialGlyph(link, origin) },
                        onClick = { openCustomTab(context, link.url) },
                    )
                }
            }
        }
    }
}

/**
 * "Redeem a gift card", one row in a section of its own, opening [onRedeem]'s sheet: the lead of
 * Home's footer, and the foot of the products page (the web's Shop page draws the same button under
 * its board). iOS's `BusinessHomeFooter` lead.
 */
@Composable
fun RedeemGiftCardRow(onRedeem: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth()) {
        FooterSection(header = null) {
            // It opens a sheet, not a page: no chevron.
            FooterRow(
                title = stringResource(R.string.account_link_redeem),
                trailing = FooterTrailing.None,
                leading = { FooterGlyph(Icons.Outlined.CardGiftcard) },
                onClick = onRedeem,
            )
        }
    }
}

/** A section: an optional quiet header over its rows on the brand's card surface. */
@Composable
private fun FooterSection(header: String?, content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (header != null) {
            Text(
                header,
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.padding(horizontal = Spacing.md).semantics { heading() },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(brand.radii.cardShape)
                .background(brand.surfacePrimaryBackground),
        ) { content() }
    }
}

/** Where a row leads: a page in the app, the browser, or a sheet (no mark). */
private enum class FooterTrailing { Page, External, None }

/** A one-line list item: an optional leading glyph, the title, a trailing value and where it leads. */
@Composable
private fun FooterRow(
    title: String,
    trailing: FooterTrailing,
    onClick: () -> Unit,
    value: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        if (leading != null) {
            Box(Modifier.width(GLYPH_COLUMN), contentAlignment = Alignment.Center) { leading() }
        }
        Text(title, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(
                value,
                style = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryTextSubdued,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = VALUE_MAX_WIDTH),
            )
        }
        if (trailing != FooterTrailing.None) {
            Icon(
                if (trailing == FooterTrailing.Page) {
                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                } else {
                    Icons.AutoMirrored.Filled.OpenInNew
                },
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.size(if (trailing == FooterTrailing.Page) 24.dp else 18.dp),
            )
        }
    }
}

@Composable
private fun FooterGlyph(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = LocalBrandTheme.current.accentText, modifier = Modifier.size(SOCIAL_GLYPH + 4.dp))
}

/** The rule between rows, inset to the titles as a list's divider is. */
@Composable
private fun FooterDivider(leadingGlyph: Boolean) {
    val brand = LocalBrandTheme.current
    HorizontalDivider(
        modifier = Modifier.padding(start = Spacing.lg + if (leadingGlyph) GLYPH_COLUMN + Spacing.lg else 0.dp),
        color = brand.surfacePrimaryText.copy(alpha = HAIRLINE_ALPHA),
    )
}

/**
 * A social platform's own mark, in its own colours; the generic glyph in
 * the brand's accent shows only when there is no mark or it fails to load.
 */
@Composable
private fun SocialGlyph(link: SocialLink, origin: String) {
    val brand = LocalBrandTheme.current
    val fallback = if (link.platform == "website") Icons.Default.Public else Icons.Default.Link
    val icon = SocialLinks.iconUrl(link.platform, origin)
    var failed by remember(icon) { mutableStateOf(icon == null) }
    if (failed) {
        Icon(fallback, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(SOCIAL_GLYPH))
    } else {
        AsyncImage(
            model = icon,
            contentDescription = null,
            // A tint paints the whole raster, logo and ground, one flat square.
            modifier = Modifier.size(SOCIAL_GLYPH),
            onError = { failed = true },
        )
    }
}

/** Material's one-line list item height. */
private val ROW_HEIGHT = 56.dp
private val GLYPH_COLUMN = 24.dp
private val SOCIAL_GLYPH = 20.dp
private val VALUE_MAX_WIDTH = 180.dp
private const val HAIRLINE_ALPHA = 0.08f

/**
 * The business's social links as a row of icons: each platform's mark in the
 * brand's accent ink at full strength, on a faint accent-washed circle (a
 * muted grey reads as disabled), each named by its label for TalkBack. The
 * generic glyph shows only when there is no brand mark or it fails to load.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SocialIconRow(links: List<SocialLink>, origin: String, onOpen: (String) -> Unit) {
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
private val SOCIAL_WELL = 40.dp
private const val SOCIAL_WELL_ALPHA = 0.12f
