package website.sessions.buyer.ui.products

import website.sessions.buyer.data.ProductsGridHeadingStyle

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.ConfigurationCompat
import coil.compose.AsyncImage
import website.sessions.buyer.R
import website.sessions.buyer.data.BillingIntervalUnit
import website.sessions.buyer.data.HomeProductKind
import website.sessions.buyer.data.ShopBoardCopy
import website.sessions.buyer.data.ShopBoardSection
import website.sessions.buyer.data.ShopItem
import website.sessions.buyer.data.shopUnitPrice
import website.sessions.buyer.data.ShopMembershipTable
import website.sessions.buyer.data.ShopSectionKey
import website.sessions.buyer.data.effectivePrice
import website.sessions.buyer.data.shopBilledNote
import website.sessions.buyer.data.shopBoardSections
import website.sessions.buyer.data.shopCadence
import website.sessions.buyer.data.shopCellAccessibilityLabel
import website.sessions.buyer.data.shopCellFilled
import website.sessions.buyer.data.shopPassesHeading
import website.sessions.buyer.data.shopPrice
import website.sessions.buyer.data.shopResizedImage
import website.sessions.buyer.data.shopRowAccessibilityLabel
import website.sessions.buyer.data.shopRowFacts
import website.sessions.buyer.data.shopRowMeta
import website.sessions.buyer.data.shopShowsTaxNote
import website.sessions.buyer.ui.LocalBusiness
import website.sessions.buyer.data.shopSectionPhotos
import website.sessions.buyer.data.shopTableRowLabel
import website.sessions.buyer.data.shopTermLabel
import website.sessions.core.design.FactsLine
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.PriceText
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.SkeletonView
import website.sessions.core.design.Spacing
import website.sessions.core.util.localizedFormatter
import website.sessions.core.vocabulary.LocalVocabulary
import website.sessions.core.vocabulary.VocabularyTerm
import website.sessions.core.vocabulary.VocabularyText
import website.sessions.core.vocabulary.vocabularyText
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.ProductCardKind
import website.sessions.buyer.ui.session.currentBusinessIssuer

// The shop as a studio's price board — the one layout the web's products
// block (`PriceBoard`), the embed and the iPhone apps draw: condensed section
// headings (Start here, passes, memberships, gift cards, merchandise), every
// product a row you press, memberships as a table whose every price is a
// button. Headings sit on the business's own photos when there is one for
// every section. Sectioning is `shopBoardSections` (data/ShopSections.kt); the
// words are `ShopBoardCopy` (data/ShopBoardCopy.kt).

/** The space between the board's sections (the web board's `gap: 2.25rem`). */
internal val ShopBoardSectionGap = 36.dp

/**
 * Accessibility text sizes: the membership table gives way to rows, and a
 * row stacks its price and action under the name.
 */
@Composable
@ReadOnlyComposable
fun shopBoardLargeText(): Boolean = LocalDensity.current.fontScale >= 1.5f

/**
 * How the board's section titles look. [Standard] is an ordinary sub-heading,
 * a step below the block title above it; [Display] is the opt-in poster look —
 * heavy, condensed, uppercase, over a thick accent rule — for a brand whose
 * own type is built that way (the web's `data-heading-style`).
 */
enum class ShopBoardHeadingStyle { Standard, Display }

/** The board's headings as the products block sets them: anything but display is standard. */
val ProductsGridHeadingStyle.boardStyle: ShopBoardHeadingStyle
    get() = if (this == ProductsGridHeadingStyle.Display) ShopBoardHeadingStyle.Display else ShopBoardHeadingStyle.Standard

/**
 * The whole board in a column, for a screen that isn't a lazy list (the home
 * page's products block). [photos] are absolute URLs in section order;
 * [onOpen] opens the product's purchase sheet.
 */
@Composable
fun ShopBoard(
    items: List<ShopItem>,
    photos: List<String>,
    currency: String,
    zone: ZoneId,
    onOpen: (ShopItem) -> Unit,
    modifier: Modifier = Modifier,
    headingStyle: ShopBoardHeadingStyle = ShopBoardHeadingStyle.Standard,
) {
    val largeText = shopBoardLargeText()
    val sections = remember(items, largeText) { shopBoardSections(items, tables = !largeText) }
    val sectionPhotos = shopSectionPhotos(photos, sections.size)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ShopBoardSectionGap)) {
        sections.forEachIndexed { index, section ->
            ShopBoardSectionView(section, sectionPhotos?.get(index), currency, zone, onOpen, headingStyle = headingStyle)
        }
    }
}

/** One section: its heading (on [photo] when there is one), the membership table, then its rows. */
@Composable
fun ShopBoardSectionView(
    section: ShopBoardSection,
    photo: String?,
    currency: String,
    zone: ZoneId,
    onOpen: (ShopItem) -> Unit,
    modifier: Modifier = Modifier,
    headingStyle: ShopBoardHeadingStyle = ShopBoardHeadingStyle.Standard,
) {
    val copy = rememberShopBoardCopy()
    // Every price on the board by the product surfaces' one rule: "$30", "$33.80", "Free".
    val money = remember(currency, copy) { { cents: Int -> shopPrice(cents, currency, copy.free) } }
    val largeText = shopBoardLargeText()
    val now = remember { Instant.now() }
    val chrome = LocalBusiness.current.chrome
    val taxAdded = chrome?.taxAddedAtCheckout == true
    val plusTax = stringResource(R.string.session_price_plus_tax)
    // Why an intro offer isn't the viewer's to buy: the row's tooltip, and what TalkBack reads with it.
    val firstTimeReason = chrome?.name?.let { stringResource(R.string.products_first_time_only_explainer, it) }
        ?: stringResource(R.string.products_first_time_only_reason)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val title = sectionTitle(section.key, copy)
        val note = sectionNote(section, copy)
        if (photo != null) PhotoHeading(title, note, photo, headingStyle) else PlainHeading(title, note, headingStyle)
        section.table?.let { MembershipTable(it, copy, money, plusTax.takeIf { taxAdded }, onOpen) }
        if (section.items.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                section.items.forEach { item ->
                    ShopRow(
                        item = item,
                        facts = shopRowFacts(item, copy, money, zone, now),
                        meta = shopRowMeta(item, copy, money, zone, now),
                        copy = copy,
                        money = money,
                        taxNote = plusTax.takeIf { shopShowsTaxNote(item, taxAdded) },
                        firstTimeReason = firstTimeReason,
                        largeText = largeText,
                    ) { onOpen(item) }
                }
            }
        }
    }
}

// region Headings

/** A section title in [style]: display is uppercased in the condensed board face, standard stays as written. */
@Composable
private fun headingText(title: String, style: ShopBoardHeadingStyle): Pair<String, TextStyle> = when (style) {
    ShopBoardHeadingStyle.Display -> title.uppercase(currentLocale()) to SessionsType.boardHeading
    // A step over a row's 17sp name ([SessionsType.rowTitleStrong]) and under the block's 20sp title.
    ShopBoardHeadingStyle.Standard -> title to SessionsType.rowTitleStrong.copy(fontSize = 18.sp, lineHeight = 24.sp)
}

@Composable
private fun PlainHeading(title: String, note: String?, style: ShopBoardHeadingStyle) {
    val brand = LocalBrandTheme.current
    val (text, textStyle) = headingText(title, style)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(
                text,
                style = textStyle,
                color = brand.surfacePrimaryText,
                modifier = Modifier.weight(1f).alignByBaseline().semantics { heading() },
            )
            note?.let {
                Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.alignByBaseline())
            }
        }
        // Display only: the thick accent rule under the heading.
        if (style == ShopBoardHeadingStyle.Display) {
            Spacer(Modifier.height(Spacing.sm))
            Box(Modifier.fillMaxWidth().height(3.dp).background(brand.accent))
        }
    }
}

/**
 * The heading at the foot of a band of the business's photo, white over a
 * darkening scrim so any photo reads (the web's `.BoardHead-photo`). The band
 * is at least 96dp and grows with large text rather than clipping it; the
 * photo is asked for at the screen's width, not the original upload.
 */
@Composable
private fun PhotoHeading(title: String, note: String?, photo: String, style: ShopBoardHeadingStyle) {
    val brand = LocalBrandTheme.current
    val (text, textStyle) = headingText(title, style)
    val widthPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.roundToPx() }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .clip(brand.radii.cardShape)
            // The photo sits at 78% over black, as the web band does: there is no
            // brand token for "behind a photo", and the scrim must be dark on any brand.
            .background(Color.Black),
        contentAlignment = Alignment.BottomStart,
    ) {
        AsyncImage(
            model = shopResizedImage(photo, widthPx),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().alpha(0.78f),
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to Color.Transparent, 0.25f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f)),
            ),
        )
        Row(
            Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.xl, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text,
                style = textStyle,
                color = brand.onMedia,
                modifier = Modifier.weight(1f).alignByBaseline().semantics { heading() },
            )
            note?.let {
                Text(it, style = SessionsType.caption, color = brand.onMedia.copy(alpha = 0.82f), modifier = Modifier.alignByBaseline())
            }
        }
    }
}

// endregion

// region Rows

/**
 * One product as a single pressable row that opens it: name and facts line,
 * the price (a membership's cadence and "+ tax" on the same line), then the
 * accent arrow — or, for merchandise, a thumbnail and a Buy pill. An intro
 * offer is washed in the brand colour. One the viewer can't buy (they've
 * bought here before) is subdued, says "For first-time visitors", and
 * explains itself in a tooltip rather than opening. A sold-out product dims,
 * says so, and can't be pressed. With [largeText] the price and action stack
 * under the name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShopRow(
    item: ShopItem,
    facts: List<String>,
    meta: String,
    copy: ShopBoardCopy,
    money: (Int) -> String,
    taxNote: String?,
    firstTimeReason: String,
    largeText: Boolean,
    onPress: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val shape = brand.radii.cardShape
    val goods = item.kind == HomeProductKind.PhysicalProduct
    val thumbnail = item.imageUrl?.takeIf { goods || item.kind == HomeProductKind.GiftCard }
    // A pass or membership leads with the business's small card, as iPhone's price board and the
    // web's shop draw it — the same card the buyer later holds and pays with.
    val cardKind = when (item.kind) {
        HomeProductKind.Pass -> ProductCardKind.Pass
        HomeProductKind.Membership -> ProductCardKind.Membership
        else -> null
    }
    val surface = brand.surfacePrimaryBackground
    // Not theirs to buy: one subdued treatment — no brand wash, quiet ink, no arrow.
    val outgrown = item.firstTimeOnly && !item.soldOut
    val washed = item.introOffer && !item.firstTimeOnly
    val border = if (washed) lerp(brand.surfacePrimaryBorder, brand.accent, 0.45f) else brand.surfacePrimaryBorder
    val background = if (washed) lerp(surface, brand.accent, 0.09f) else surface
    val label = shopRowAccessibilityLabel(item, meta, copy, money, taxNote, firstTimeReason.takeIf { outgrown })
    val enabled = !item.soldOut
    val tooltip = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    val press: () -> Unit = if (outgrown) {
        { scope.launch { tooltip.show() } }
    } else {
        onPress
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberRichTooltipPositionProvider(),
        state = tooltip,
        // The row's own tap shows it; a long press adds nothing.
        enableUserInput = false,
        tooltip = {
            // Only an outgrown intro offer has anything to explain.
            if (outgrown) {
                RichTooltip(
                    caretSize = TooltipDefaults.caretSize,
                    shape = brand.radii.nested.mdShape,
                    colors = TooltipDefaults.richTooltipColors(
                        containerColor = brand.surfacePrimaryBackground,
                        contentColor = brand.surfacePrimaryText,
                        titleContentColor = brand.surfacePrimaryText,
                        actionContentColor = brand.accentText,
                    ),
                    title = { Text(copy.firstTimeOnly, style = SessionsType.captionStrong) },
                ) {
                    Text(firstTimeReason, style = SessionsType.caption)
                }
            }
        },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .alpha(if (item.soldOut) 0.55f else 1f)
                .clip(shape)
                .background(background)
                .border(1.dp, border, shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = press)
                .clearAndSetSemantics {
                    contentDescription = label
                    role = Role.Button
                    if (enabled) onClick(label = null) { press(); true } else disabled()
                }
                .padding(start = if (thumbnail != null || cardKind != null) Spacing.sm else Spacing.lg, end = Spacing.md, top = Spacing.md, bottom = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (cardKind != null) {
                ProductMiniCard(
                    cardKind,
                    currentBusinessIssuer(),
                    artUrl = item.imageUrl,
                    size = ProductMiniCardSize.List,
                )
            }
            thumbnail?.let { url ->
                val widthPx = with(LocalDensity.current) { 56.dp.roundToPx() }
                AsyncImage(
                    model = shopResizedImage(url, widthPx * 2),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    // The surface tint shows only while the photo loads.
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(brand.radii.nested.md)).background(brand.surfaceTertiaryBackground),
                )
            }
            if (largeText) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    RowText(item, facts, copy, outgrown)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        RowPrice(item, copy, money, taxNote, outgrown, Modifier.weight(1f), Alignment.Start)
                        RowAction(item, goods, outgrown)
                    }
                }
            } else {
                RowText(item, facts, copy, outgrown, Modifier.weight(1f))
                RowPrice(item, copy, money, taxNote, outgrown, Modifier, Alignment.End)
                RowAction(item, goods, outgrown)
            }
        }
    }
}

@Composable
private fun RowText(item: ShopItem, facts: List<String>, copy: ShopBoardCopy, outgrown: Boolean, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            item.name,
            style = SessionsType.rowTitleStrong,
            color = if (outgrown) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        // Facts wrap between one another, never after a "·".
        FactsLine(facts, SessionsType.caption, brand.surfacePrimaryTextSubdued)
        if (item.firstTimeOnly) {
            // The cue, with the info mark that says a tap explains it.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(14.dp))
                Text(copy.firstTimeOnly, style = SessionsType.captionStrong, color = brand.surfacePrimaryTextSubdued)
            }
        }
    }
}

@Composable
private fun RowPrice(
    item: ShopItem,
    copy: ShopBoardCopy,
    money: (Int) -> String,
    taxNote: String?,
    outgrown: Boolean,
    modifier: Modifier,
    alignment: Alignment.Horizontal,
) {
    val brand = LocalBrandTheme.current
    val price = effectivePrice(item.priceCents, item.effectivePriceCents, money)
    Column(modifier, horizontalAlignment = alignment) {
        price.strikethrough?.let {
            Text(it, style = SessionsType.caption.copy(textDecoration = TextDecoration.LineThrough), color = brand.surfacePrimaryTextSubdued)
        }
        // "$149.00/month + tax" on one line: the amount, its unit a size down, "+ tax" smaller still.
        PriceText(
            amount = price.effective,
            unit = shopCadence(item, copy),
            taxNote = taxNote,
            amountStyle = SessionsType.boardPrice,
            unitStyle = SessionsType.caption,
            taxStyle = SessionsType.micro,
            color = if (outgrown) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
            subdued = brand.surfacePrimaryTextSubdued,
        )
        // A pack's per-visit price under its price, as on the web's board.
        shopUnitPrice(item, copy, money)?.let {
            Text(it, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
    }
}

@Composable
private fun RowAction(item: ShopItem, goods: Boolean, outgrown: Boolean) {
    when {
        // Nothing to open: the cue's info mark says a tap explains why.
        outgrown -> Unit
        goods -> BuyPill(item.soldOut)
        else -> GoArrow()
    }
}

/** A quiet chevron, "this opens", as the web's board ends a row: not a filled button that reads as Buy. */
@Composable
private fun GoArrow() {
    val brand = LocalBrandTheme.current
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(22.dp))
}

/** Merchandise's outlined "Buy" (or a greyed "Sold out"). */
@Composable
private fun BuyPill(soldOut: Boolean) {
    val brand = LocalBrandTheme.current
    val color = if (soldOut) brand.surfacePrimaryTextSubdued else brand.accentText
    Box(
        Modifier
            .clip(brand.radii.roundShape)
            .border(1.dp, if (soldOut) brand.surfacePrimaryBorder else brand.accent, brand.radii.roundShape)
            .padding(horizontal = Spacing.md, vertical = 6.dp),
    ) {
        Text(
            stringResource(if (soldOut) R.string.homeblocks_product_sold_out else R.string.homeblocks_product_buy),
            style = SessionsType.captionStrong,
            color = color,
        )
    }
}

// endregion

// region Membership table

/**
 * Allowance × minimum term: a row per allowance ("4 classes", "Unlimited"), a
 * column per term ("Month to month", "6 months"), every price a button. A
 * committed cell is filled with the accent only when it saves on the row's
 * month-to-month price; otherwise every cell is outlined. An empty cell is
 * just space. The headings are hidden from accessibility: each cell says its
 * own row and column ("8 classes, 6 months, $199 per month").
 */
@Composable
private fun MembershipTable(
    table: ShopMembershipTable<ShopItem>,
    copy: ShopBoardCopy,
    money: (Int) -> String,
    taxNote: String?,
    onOpen: (ShopItem) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val gap = Spacing.sm
    val termLabels = table.terms.map { shopTermLabel(it, table.billingCycle, copy) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = table.terms.size
        // ~100dp a cell, narrower when a phone can't fit them beside the row labels.
        val cellWidth = minOf(100.dp, (maxWidth - 88.dp - gap * columns) / columns).coerceAtLeast(56.dp)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            Row(
                Modifier.clearAndSetSemantics { },
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Bottom,
            ) {
                Spacer(Modifier.weight(1f))
                termLabels.forEach { term ->
                    Text(
                        term,
                        style = SessionsType.captionStrong,
                        color = brand.surfacePrimaryTextSubdued,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(cellWidth),
                    )
                }
            }
            table.rows.forEach { row ->
                val rowLabel = shopTableRowLabel(row.sessionCount, copy)
                Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        rowLabel,
                        style = SessionsType.rowTitleStrong,
                        color = brand.surfacePrimaryText,
                        modifier = Modifier.weight(1f).clearAndSetSemantics { },
                    )
                    row.cells.forEachIndexed { index, item ->
                        Box(Modifier.width(cellWidth).heightIn(min = 52.dp)) {
                            item?.let {
                                val tax = taxNote?.takeIf { _ -> shopShowsTaxNote(it, taxAddedAtCheckout = true) }
                                TableCell(
                                    item = it,
                                    filled = shopCellFilled(table, row, index),
                                    label = shopCellAccessibilityLabel(it, rowLabel, termLabels[index], copy, money, tax),
                                    copy = copy,
                                    money = money,
                                    taxNote = tax,
                                ) { onOpen(it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    item: ShopItem,
    filled: Boolean,
    label: String,
    copy: ShopBoardCopy,
    money: (Int) -> String,
    taxNote: String?,
    onPress: () -> Unit,
) {
    val brand = LocalBrandTheme.current
    val shape = brand.radii.buttonShape
    val price = effectivePrice(item.priceCents, item.effectivePriceCents, money)
    val cadence = shopCadence(item, copy)
    val ink = if (filled) brand.accentOn else brand.surfacePrimaryText
    // Secondary text keeps full contrast: on-accent in a filled cell, the subdued ink otherwise.
    val quiet = if (filled) brand.accentOn else brand.surfacePrimaryTextSubdued
    val enabled = !item.soldOut
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .alpha(if (item.soldOut) 0.55f else 1f)
            .clip(shape)
            .then(
                if (filled) {
                    Modifier.background(brand.accent)
                } else {
                    Modifier.background(brand.surfacePrimaryBackground).border(1.dp, brand.surfacePrimaryBorder, shape)
                },
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onPress)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                if (enabled) onClick(label = null) { onPress(); true } else disabled()
            }
            .padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        price.strikethrough?.let {
            Text(it, style = SessionsType.micro.copy(textDecoration = TextDecoration.LineThrough), color = quiet)
        }
        Text(price.effective, style = SessionsType.boardPrice, color = ink, maxLines = 1)
        // A cell is too narrow for the whole price on one line: "/month + tax" sits under the
        // amount, together, so "+ tax" never stands alone.
        if (cadence != null || taxNote != null) {
            PriceText(
                amount = "",
                unit = cadence,
                taxNote = taxNote,
                amountStyle = SessionsType.micro,
                unitStyle = SessionsType.micro,
                taxStyle = SessionsType.micro.copy(fontSize = 9.sp),
                color = quiet,
                subdued = quiet,
            )
        }
    }
}

// endregion

// region Copy

/** The board's strings from the app's resources, in the business's vocabulary and the person's language. */
@Composable
fun rememberShopBoardCopy(): ShopBoardCopy {
    val resources = LocalContext.current.resources
    val configuration = LocalConfiguration.current
    val words = vocabularyText()
    val locale = currentLocale()
    return remember(resources, configuration, words.vocabulary, locale) { ResourceShopBoardCopy(resources, words, locale) }
}

private class ResourceShopBoardCopy(
    private val res: Resources,
    private val words: VocabularyText,
    private val locale: Locale,
) : ShopBoardCopy {
    override fun sessionCount(count: Int) = words.productSessionCount(count)
    override val unlimitedSessions: String get() = words.productUnlimitedSessions
    override fun sessionsPerPeriod(count: Int, period: String) = words.productSessionsPerPeriod(count, period)
    override fun creditsPerCycle(count: Int): String = res.getQuantityString(R.plurals.homeblocks_sessions_per_cycle, count, count)
    override fun perSessionPrice(price: String) = words.productPerSessionPrice(price)
    override fun periodOne(unit: BillingIntervalUnit): String = res.getString(
        when (unit) {
            BillingIntervalUnit.Weeks -> R.string.homeblocks_period_week
            BillingIntervalUnit.Years -> R.string.homeblocks_period_year
            else -> R.string.homeblocks_period_month
        },
    )
    override fun periodMany(unit: BillingIntervalUnit, count: Int): String = res.getString(
        when (unit) {
            BillingIntervalUnit.Weeks -> R.string.homeblocks_period_weeks
            BillingIntervalUnit.Years -> R.string.homeblocks_period_years
            else -> R.string.homeblocks_period_months
        },
        count,
    )
    override fun cadence(period: String): String = res.getString(R.string.homeblocks_billing_cadence, period)
    override fun perPeriod(period: String): String = res.getString(R.string.homeblocks_shop_per_period, period)
    override fun billedOnce(unit: BillingIntervalUnit): String = res.getString(
        when (unit) {
            BillingIntervalUnit.Weeks -> R.string.homeblocks_shop_billed_week
            BillingIntervalUnit.Years -> R.string.homeblocks_shop_billed_year
            else -> R.string.homeblocks_shop_billed_month
        },
    )
    override fun billedEvery(unit: BillingIntervalUnit, count: Int): String = res.getString(
        when (unit) {
            BillingIntervalUnit.Weeks -> R.string.homeblocks_shop_billed_weeks
            BillingIntervalUnit.Years -> R.string.homeblocks_shop_billed_years
            else -> R.string.homeblocks_shop_billed_months
        },
        count,
    )
    override fun noMinimum(unit: BillingIntervalUnit): String = res.getString(
        when (unit) {
            BillingIntervalUnit.Weeks -> R.string.homeblocks_shop_no_minimum_weeks
            BillingIntervalUnit.Years -> R.string.homeblocks_shop_no_minimum_years
            else -> R.string.homeblocks_shop_no_minimum_months
        },
    )
    override fun minimumTerm(term: String): String = res.getString(R.string.homeblocks_shop_minimum_term, term)
    override fun duration(value: Int, unit: BillingIntervalUnit?): String {
        val id = when (unit) {
            null -> R.plurals.terms_days
            BillingIntervalUnit.Weeks -> R.plurals.terms_weeks
            BillingIntervalUnit.Years -> R.plurals.homeblocks_shop_years
            else -> R.plurals.terms_months
        }
        return res.getQuantityString(id, value, value)
    }
    override fun validFor(duration: String): String = res.getString(R.string.homeblocks_shop_valid_for, duration)
    override fun validUntil(date: String): String = res.getString(R.string.homeblocks_shop_valid_until, date)
    override fun date(at: Instant, zone: ZoneId, withYear: Boolean): String =
        localizedFormatter(if (withYear) "yMMMd" else "MMMd", zone, locale).format(at)
    override fun was(price: String): String = res.getString(R.string.homeblocks_shop_was, price)
    override val unlimited: String get() = res.getString(R.string.homeblocks_shop_unlimited)
    override val buy: String get() = res.getString(R.string.homeblocks_product_buy)
    override val soldOut: String get() = res.getString(R.string.homeblocks_product_sold_out)
    override val firstTimeOnly: String get() = res.getString(R.string.products_first_time_only)
    override val free: String get() = res.getString(R.string.common_free)
    override fun termName(term: VocabularyTerm, plural: Boolean): String = words.name(term, plural)
    override fun termInSentence(term: VocabularyTerm, plural: Boolean): String = words.inSentence(term, plural)
    override fun passes(noun: String, nouns: String): String = res.getString(R.string.homeblocks_shop_packs, noun, nouns)
}

@Composable
private fun sectionTitle(key: ShopSectionKey, copy: ShopBoardCopy): String = when (key) {
    ShopSectionKey.Start -> stringResource(R.string.homeblocks_shop_start_here)
    ShopSectionKey.Packs -> shopPassesHeading(LocalVocabulary.current, copy)
    ShopSectionKey.Memberships -> stringResource(R.string.homeblocks_shop_memberships)
    ShopSectionKey.GiftCards -> stringResource(R.string.homeblocks_shop_gift_cards)
    ShopSectionKey.Goods -> stringResource(R.string.homeblocks_shop_goods)
}

@Composable
@ReadOnlyComposable
private fun sectionNote(section: ShopBoardSection, copy: ShopBoardCopy): String? = when (section.key) {
    ShopSectionKey.Start -> stringResource(R.string.homeblocks_shop_start_here_note)
    ShopSectionKey.Packs -> stringResource(R.string.homeblocks_shop_packs_note)
    ShopSectionKey.Memberships -> section.billingCycle?.let { shopBilledNote(it, copy) }
    else -> null
}

@Composable
@ReadOnlyComposable
private fun currentLocale(): Locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

// endregion

// region Skeleton

/**
 * The board while it loads: [rows] sections of plain headings over rows of
 * the loaded rows' height, in the board's own spacing.
 */
@Composable
fun ShopBoardSkeleton(modifier: Modifier = Modifier, rows: List<Int> = listOf(2, 3)) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ShopBoardSectionGap)) {
        rows.forEachIndexed { section, count ->
            key(section) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        SkeletonText(12, SessionsType.boardHeading)
                        Spacer(Modifier.height(Spacing.sm))
                        SkeletonView(Modifier.fillMaxWidth().height(3.dp), RectangleShape)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        repeat(count) { index -> key(index) { ShopRowSkeleton() } }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopRowSkeleton() {
    val brand = LocalBrandTheme.current
    val shape = brand.radii.cardShape
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(shape)
            .border(1.dp, brand.surfacePrimaryBorder, shape)
            .padding(start = Spacing.lg, end = Spacing.md, top = Spacing.md, bottom = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SkeletonText(16, SessionsType.rowTitleStrong)
            SkeletonText(22, SessionsType.caption)
        }
        SkeletonText(5, SessionsType.boardPrice)
        SkeletonView(Modifier.size(30.dp), brand.radii.roundShape)
    }
}

// endregion
