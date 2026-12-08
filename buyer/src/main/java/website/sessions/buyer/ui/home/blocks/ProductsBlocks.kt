package website.sessions.buyer.ui.home.blocks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.ButtonVariant
import website.sessions.core.design.FactsLine
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.PriceText
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.core.design.Pill
import website.sessions.core.design.SessionsButton
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.buyer.data.BillingCycleConfig
import website.sessions.buyer.data.BillingIntervalUnit
import website.sessions.buyer.data.HomeProductKind
import website.sessions.buyer.data.shopPrice
import website.sessions.buyer.data.PricingTableBlockConfig
import website.sessions.buyer.data.shopValidityLabel
import website.sessions.buyer.ui.products.rememberShopBoardCopy
import java.time.Instant
import website.sessions.buyer.data.ProductsGridBlockConfig
import website.sessions.buyer.data.ProductsGridHeadingStyle
import website.sessions.buyer.data.shopItems
import website.sessions.buyer.ui.products.ShopBoard
import website.sessions.buyer.ui.products.ShopBoardHeadingStyle
import androidx.compose.runtime.remember
import website.sessions.buyer.data.effectivePrice
import website.sessions.core.vocabulary.vocabularyText

// The products grid and the pricing table — the two blocks that sell. Both
// read the viewer's effective price (an intro offer strikes the list price
// through) and open the product's purchase flow in the app.

/**
 * The shop as a price board (`ShopBoard`): intro offers, packs, the
 * membership table, gift cards and merchandise, each under its own heading
 * (plain, or condensed uppercase when the block opts into `display`) — on the
 * business's photos when there is one per section. Every row
 * and table cell opens that product's purchase sheet, like the web board's
 * deep links.
 */
@Composable
internal fun ProductsGridBlock(
    config: ProductsGridBlockConfig,
    context: HomeBlockContext,
    onOpenProduct: (String) -> Unit,
    onOpenProducts: () -> Unit,
) {
    val items = remember(config, context) { config.shopItems(context::asset) }
    if (items.isEmpty()) return
    val brand = LocalBrandTheme.current
    val photos = remember(config, context) { config.sectionImages.mapNotNull { context.asset(it.url) } }
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_products_title)), Modifier.weight(1f))
            TextButton(onClick = onOpenProducts) {
                Text(stringResource(R.string.homeblocks_see_all), style = SessionsType.caption.copy(fontWeight = FontWeight.SemiBold), color = brand.accentText)
            }
        }
        ShopBoard(
            items,
            photos,
            context.page.currencyCode,
            context.zone,
            onOpen = { onOpenProduct(it.id) },
            headingStyle = if (config.headingStyle == ProductsGridHeadingStyle.Display) ShopBoardHeadingStyle.Display else ShopBoardHeadingStyle.Standard,
        )
    }
}

/**
 * "$80.00" (with "$100.00" struck through under an intro price) plus a membership's "/month" and
 * "+ tax" where checkout adds it, the price itself on one line that never breaks.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PriceLine(base: Int, effective: Int?, cadence: String?, kind: HomeProductKind, context: HomeBlockContext, large: Boolean = false) {
    val brand = LocalBrandTheme.current
    // A product surface's price: "$149", "$12.50".
    val free = stringResource(R.string.common_free)
    val price = effectivePrice(base, effective) { shopPrice(it, context.page.currencyCode, free) }
    val taxed = LocalBusiness.current.chrome?.taxAddedAtCheckout == true && (effective ?: base) > 0 && kind != HomeProductKind.GiftCard
    val taxNote = if (taxed) stringResource(R.string.session_price_plus_tax) else null
    FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        price.strikethrough?.let {
            Text(
                it,
                style = SessionsType.caption.copy(textDecoration = TextDecoration.LineThrough),
                color = brand.surfacePrimaryTextSubdued,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
        PriceText(
            amount = price.effective,
            unit = cadence,
            taxNote = taxNote,
            amountStyle = if (large) SessionsType.numberLarge else SessionsType.rowTitleStrong,
            unitStyle = SessionsType.rowSubtitle.takeIf { large } ?: SessionsType.caption,
            taxStyle = SessionsType.caption.takeIf { large } ?: SessionsType.micro,
            color = if (large) brand.surfacePrimaryText else brand.accent,
            subdued = brand.surfacePrimaryTextSubdued,
            modifier = Modifier.align(Alignment.CenterVertically),
        )
    }
}

/**
 * The pricing table: a tier card per pass / membership, the recommended tier
 * ringed with a "Recommended" badge, the operator's comparison rows (✓ / – /
 * a value) and a "Select" that opens that product's purchase flow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PricingTableBlock(config: PricingTableBlockConfig, context: HomeBlockContext, onOpenProduct: (String) -> Unit) {
    if (config.columns.isEmpty()) return
    val brand = LocalBrandTheme.current
    val copy = rememberShopBoardCopy()
    val now = remember { Instant.now() }
    Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        BlockTitle(config.title.orDefault(stringResource(R.string.homeblocks_pricing_title)))
        config.columns.forEachIndexed { columnIndex, column ->
            val ring = if (column.highlight) Modifier.border(BorderStroke(2.dp, brand.accent), brand.radii.cardShape) else Modifier
            SessionsCard(Modifier.fillMaxWidth().then(ring)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    if (column.highlight) {
                        Pill(stringResource(R.string.homeblocks_pricing_recommended), brand.accent, prominent = true)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(column.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                        column.blurb?.takeIf { it.isNotBlank() }?.let {
                            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        PriceLine(column.priceCents, column.effectivePriceCents, cadence(column.kind, column.billingCycle), column.kind, context, large = true)
                        val primary = productStat(column.kind, column.sessionCount, column.billingCycle)
                        // A multi-session pack's per-visit cost, so packs compare on
                        // what actually differs. A free pack's "Free/session" only
                        // repeats the price, so it is left off.
                        val effective = column.effectivePriceCents ?: column.priceCents
                        val perSession = column.sessionCount
                            ?.takeIf { column.kind == HomeProductKind.Pass && it > 1 && effective > 0 }
                            ?.let { vocabularyText().productPerSessionPrice(context.money(Math.round(effective.toDouble() / it).toInt())) }
                        // A pass's time limit, as the price board says it: "Use within 30 days".
                        val validity = shopValidityLabel(column.validity, copy, context.zone, now)
                        // Facts wrap between one another, never after a "·".
                        FactsLine(listOfNotNull(primary, validity, perSession), SessionsType.caption, brand.surfacePrimaryTextSubdued)
                    }
                    if (config.features.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            config.features.forEach { feature ->
                                val cell = feature.cells.getOrNull(columnIndex)
                                val text = cell?.text?.trim()?.takeIf { it.isNotEmpty() }
                                val included = text != null || cell?.included == true
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        feature.label,
                                        style = SessionsType.rowSubtitle,
                                        color = if (included) brand.surfacePrimaryText else brand.surfacePrimaryTextSubdued,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (text != null) {
                                        Text(text, style = SessionsType.rowSubtitle.copy(fontWeight = FontWeight.SemiBold), color = brand.surfacePrimaryText)
                                    } else {
                                        val label = stringResource(if (included) R.string.homeblocks_pricing_included else R.string.homeblocks_pricing_not_included)
                                        Box(Modifier.semantics { contentDescription = label }) {
                                            Icon(
                                                if (included) Icons.Filled.Check else Icons.Filled.Remove,
                                                contentDescription = null,
                                                tint = if (included) brand.positive else brand.surfacePrimaryTextSubdued,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    SessionsButton(
                        text = stringResource(R.string.homeblocks_pricing_cta),
                        onClick = { onOpenProduct(column.id) },
                        variant = if (column.highlight) ButtonVariant.Primary else ButtonVariant.Secondary,
                    )
                }
            }
        }
    }
}

// region Labels

/** "week" / "2 weeks" — a billing cycle's period word. */
@Composable
@ReadOnlyComposable
internal fun period(cycle: BillingCycleConfig): String {
    val one = cycle.count <= 1
    return when (cycle.interval) {
        BillingIntervalUnit.Weeks ->
            if (one) stringResource(R.string.homeblocks_period_week) else stringResource(R.string.homeblocks_period_weeks, cycle.count)
        BillingIntervalUnit.Years ->
            if (one) stringResource(R.string.homeblocks_period_year) else stringResource(R.string.homeblocks_period_years, cycle.count)
        else ->
            if (one) stringResource(R.string.homeblocks_period_month) else stringResource(R.string.homeblocks_period_months, cycle.count)
    }
}

/** A membership's "/month" price suffix; null for anything else. */
@Composable
@ReadOnlyComposable
internal fun cadence(kind: HomeProductKind, cycle: BillingCycleConfig?): String? {
    if (kind != HomeProductKind.Membership || cycle == null) return null
    return stringResource(R.string.homeblocks_billing_cadence, period(cycle))
}

/**
 * The stat line under a price: a membership's allowance ("4 sessions per
 * month" / "Unlimited sessions"), or a pass's session count ("Unlimited sessions"
 * on an unlimited pass).
 */
@Composable
@ReadOnlyComposable
internal fun productStat(kind: HomeProductKind, sessionCount: Int?, cycle: BillingCycleConfig?): String? = when {
    kind == HomeProductKind.Membership && cycle != null -> when {
        sessionCount == null -> vocabularyText().productUnlimitedSessions
        cycle.count != 1 -> pluralStringResource(R.plurals.homeblocks_sessions_per_cycle, sessionCount, sessionCount)
        else -> vocabularyText().productSessionsPerPeriod(sessionCount, period(cycle))
    }
    // A pass with no session count is unlimited for as long as it lasts.
    kind == HomeProductKind.Pass ->
        sessionCount?.let { vocabularyText().productSessionCount(it) } ?: vocabularyText().productUnlimitedSessions
    else -> null
}

// endregion
