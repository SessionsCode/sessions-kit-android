package website.sessions.buyer.ui.products

import website.sessions.buyer.app.CompletedGuest
import website.sessions.core.design.initials
import website.sessions.core.design.Avatar
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import website.sessions.buyer.R
import website.sessions.buyer.data.MemberPriceMode
import website.sessions.buyer.data.Product
import website.sessions.buyer.data.ProductKind
import website.sessions.buyer.data.shopPrice
import website.sessions.buyer.data.billingCycleOf
import website.sessions.buyer.data.shopBilledNote
import website.sessions.core.design.CardBrandIcon
import website.sessions.core.design.CardBrandTone
import website.sessions.core.design.FactsLine
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.PriceText
import website.sessions.core.design.cardBrandLabel
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.ProductCardFace
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.ProductCardKind
import website.sessions.core.design.ProductCardTicket
import website.sessions.core.design.ProductMiniCard
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.orders.maskedLastFour
import website.sessions.core.util.Money
import website.sessions.core.vocabulary.LocalVocabulary
import website.sessions.core.vocabulary.SessionTerm
import website.sessions.core.vocabulary.vocabularyText

internal val ProductKind.cardKind: ProductCardKind
    get() = when (this) {
        ProductKind.Pass -> ProductCardKind.Pass
        ProductKind.Membership -> ProductCardKind.Membership
        ProductKind.GiftCard -> ProductCardKind.GiftCard
        else -> ProductCardKind.Other
    }

/** "Pass", "Membership", "Gift card": the card's small caps. */
@Composable
internal fun cardKindLabel(kind: ProductKind): String? = when (kind) {
    ProductKind.Pass -> stringResource(R.string.product_card_card_kind_pass)
    ProductKind.Membership -> stringResource(R.string.product_card_card_kind_membership)
    ProductKind.GiftCard -> stringResource(R.string.product_card_card_kind_gift_card)
    else -> null
}

/** Whether [name] holds [count] as a number of its own ("10 Class Package" holds 10). */
internal fun nameCarriesCount(name: String, count: Int?): Boolean =
    count != null && Regex("(^|\\D)$count(\\D|$)").containsMatchIn(name)

/** "Jun 3, 2027", in the business's zone. */
internal fun shortCardDate(instant: Instant, zone: ZoneId): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(instant.atZone(zone))

/** What a pass's stub says at its foot: "Expires" / date, or "Valid for" / "6 months". */
@Composable
internal fun passExpiry(product: Product, zone: ZoneId): Pair<String, String>? {
    val expires = stringResource(R.string.product_card_card_expires)
    product.expiresAt?.let { return expires to shortCardDate(it, zone) }
    val value = product.expiresAfterValue ?: return null
    val unit = product.expiresAfterUnit ?: return null
    if (product.expiryCountsFromFirstSession) {
        return stringResource(R.string.product_card_card_valid_for) to expiryDuration(value, unit)
    }
    val now = ZonedDateTime.now(zone)
    val end = when (unit) {
        "months" -> now.plusMonths(value.toLong())
        "weeks" -> now.plusWeeks(value.toLong())
        else -> now.plusDays(value.toLong())
    }
    return expires to shortCardDate(end.toInstant(), zone)
}

@Composable
private fun expiryDuration(value: Int, unit: String): String = localizedProductTermsStrings().duration(value, unit)

/**
 * A product offered for sale as its card: a pass's punches and stub expiry, a membership's
 * allowance and billing, a gift card's value — the web's `ProductCard`, iPhone's `ProductOfferCard`.
 */
@Composable
internal fun ProductOfferCard(product: Product, businessName: String?, iconUrl: String?, currency: String, zone: ZoneId) {
    val words = vocabularyText()
    val count = product.sessionCount
    val punches = if (product.kind == ProductKind.Pass) count?.takeIf { it in 2..20 } else null
    val expiry = if (product.kind == ProductKind.Pass) passExpiry(product, zone) else null
    val cycle = billingCycleOf(product.billingInterval, product.billingCount)
    val shopCopy = rememberShopBoardCopy()
    val meta = when {
        product.kind == ProductKind.Membership && !nameCarriesCount(product.name, count) && cycle != null ->
            listOf(count?.let { words.productSessionsPerPeriod(it, website.sessions.buyer.ui.home.blocks.period(cycle)) } ?: words.productUnlimitedSessions)
        product.kind == ProductKind.Pass && count == null -> listOf(words.productUnlimitedSessions)
        else -> emptyList()
    }
    val kindLabel = cardKindLabel(product.kind)
    ProductCardFace(
        name = product.name,
        kind = product.kind.cardKind,
        kindLabel = kindLabel,
        issuer = ProductCardIssuer(businessName.orEmpty(), iconUrl),
        artUrl = product.imageUrl?.takeIf { it.isNotBlank() },
        ticket = if (product.kind == ProductKind.Pass && (punches != null || expiry != null)) {
            ProductCardTicket(punches, 0, expiry?.first, expiry?.second)
        } else {
            null
        },
        meta = meta,
        footNote = if (product.kind == ProductKind.Membership) cycle?.let { shopBilledNote(it, shopCopy) } else null,
        footValue = if (product.kind == ProductKind.GiftCard) Money.format(product.effectivePriceSubunits, currency) else null,
        modifier = Modifier.semantics { contentDescription = listOfNotNull(kindLabel, product.name).joinToString(", ") },
    )
}

/**
 * The price, large, under the product: the effective price with its cadence and "+ tax" on one
 * line that never breaks ("$149.00/month + tax", the list price struck before it when lowered),
 * then quietly what it means — "$39.50/class", the intro-offer tag, a membership's minimum.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProductDetailPrice(product: Product, currency: String, taxNote: String?, minimumTerm: String?, spoken: String) {
    val brand = LocalBrandTheme.current
    val words = vocabularyText()
    val free = stringResource(R.string.common_free)
    val cycle = billingCycleOf(product.billingInterval, product.billingCount)
    val cadence = if (product.kind == ProductKind.Membership && cycle != null) "/" + website.sessions.buyer.ui.home.blocks.period(cycle) else null
    val count = product.sessionCount
    val notes = buildList {
        if (product.kind == ProductKind.Pass && count != null && count > 1 && product.effectivePriceSubunits > 0) {
            add(words.productPerSessionPrice(Money.format((product.effectivePriceSubunits.toDouble() / count).roundToInt(), currency)))
        }
        minimumTerm?.let(::add)
    }
    Column(
        // [spoken] already ends on "+ tax" where the price does.
        Modifier.semantics(mergeDescendants = true) { contentDescription = (listOf(spoken) + notes).joinToString(", ") },
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (product.onSale) {
                Text(
                    shopPrice(product.priceSubunits, currency, free),
                    style = SessionsType.sectionTitle.copy(textDecoration = TextDecoration.LineThrough),
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
            // The amount, its unit a size down, "+ tax" a size below that, all on one line.
            PriceText(
                amount = shopPrice(product.effectivePriceSubunits, currency, free),
                unit = cadence,
                taxNote = taxNote,
                // Type roles, so the price scales with the reader's font size like the rest.
                amountStyle = SessionsType.pageTitle,
                unitStyle = SessionsType.rowTitle,
                taxStyle = SessionsType.rowSubtitle,
                color = brand.surfacePrimaryText,
                subdued = brand.surfacePrimaryTextSubdued,
            )
        }
        if (product.introOffer || notes.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                if (product.introOffer) StatusBadge(stringResource(R.string.products_intro_offer), StatusTone.Positive)
                if (notes.isNotEmpty()) {
                    FactsLine(notes, SessionsType.rowSubtitle, brand.surfacePrimaryTextSubdued, Modifier.align(Alignment.CenterVertically))
                }
            }
        }
    }
}

/** One of the session sheet's icon rows: an icon, the fact, a quiet second line. */
internal data class ProductFact(val key: String, val icon: ImageVector, val title: String, val subtitle: String? = null)

/**
 * What the product includes beyond what its card and name already say: a membership's allowance
 * (unless the name carries it), guests, covered activities, challenges, a fixed end, the sale's
 * end, member prices. A pass's count and expiry are on its stub.
 */
@Composable
internal fun productFacts(product: Product, currency: String, zone: ZoneId): List<ProductFact> {
    val terms = localizedProductTermsStrings()
    val facts = mutableListOf<ProductFact>()
    if (product.kind == ProductKind.Membership && !nameCarriesCount(product.name, product.sessionCount)) {
        val cycle = billingCycleOf(product.billingInterval, product.billingCount)
        if (cycle != null) {
            val per = website.sessions.buyer.ui.home.blocks.period(cycle)
            val count = product.sessionCount
            facts += ProductFact(
                "sessions",
                Icons.Outlined.ConfirmationNumber,
                when {
                    count == null -> stringResource(R.string.product_detail_sessions_unlimited, per)
                    product.sessionsAccumulate -> androidx.compose.ui.res.pluralStringResource(R.plurals.product_detail_sessions_per_cycle_accumulating, count, count, per)
                    else -> androidx.compose.ui.res.pluralStringResource(R.plurals.product_detail_sessions_per_cycle, count, count, per)
                },
            )
        }
    }
    if (product.kind == ProductKind.Pass && (product.sessionCount ?: 0) > 1) {
        facts += ProductFact("guests", Icons.Outlined.Group, terms.guestsValue, terms.guests)
    }
    product.coveredActivities?.takeIf { it.isNotEmpty() }?.let {
        facts += ProductFact("activities", Icons.Outlined.GridView, terms.joinAnd(it), terms.goodFor)
    }
    product.challenges.forEach {
        facts += ProductFact(
            "challenge:${it.name}",
            Icons.Outlined.EmojiEvents,
            it.name,
            terms.challengeDetail(it.sessionCount, shortCardDate(it.endsAt, zone)),
        )
    }
    if (product.kind == ProductKind.Membership) {
        product.expiresAt?.let { facts += ProductFact("expiry", Icons.Outlined.CalendarMonth, shortCardDate(it, zone), terms.expiry) }
    }
    product.saleEndsAt?.takeIf { it.isAfter(Instant.now()) }?.let {
        facts += ProductFact("saleEnds", Icons.Outlined.CalendarMonth, shortCardDate(it, zone), terms.saleEnds)
    }
    val fixed = product.memberPrices.filter { it.mode == MemberPriceMode.Fixed }.sortedByDescending { it.amount }
    for (price in fixed + product.memberPrices.filter { it.mode != MemberPriceMode.Fixed }) {
        val value = when (price.mode) {
            MemberPriceMode.Fixed -> Money.format(price.amount, currency)
            MemberPriceMode.AmountOff -> terms.amountOff(Money.format(price.amount, currency))
            MemberPriceMode.PercentOff -> terms.percentOff(price.amount)
        }
        // A member price needs its name: the icon can't tell two apart.
        facts += ProductFact("memberPrice:${price.name}", Icons.Outlined.LocalOffer, "${price.name} · $value")
    }
    return facts
}

@Composable
internal fun ProductFactList(facts: List<ProductFact>) {
    if (facts.isEmpty()) return
    val brand = LocalBrandTheme.current
    Column {
        HorizontalDivider(color = brand.surfacePrimaryText.copy(alpha = 0.1f))
        facts.forEachIndexed { index, fact ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 40.dp + Spacing.md), color = brand.surfacePrimaryText.copy(alpha = 0.1f))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = Spacing.sm).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                    Icon(fact.icon, contentDescription = null, tint = brand.surfacePrimaryText)
                }
                Column(Modifier.weight(1f)) {
                    Text(fact.title, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
                    fact.subtitle?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 2) }
                }
            }
        }
        HorizontalDivider(color = brand.surfacePrimaryText.copy(alpha = 0.1f))
    }
}

/** A product purchase that went through, as its sheet shows it. */
internal data class CompletedProductPurchase(
    val amount: Int,
    val cardBrand: String?,
    val cardLast4: String?,
    val confirmationCode: String? = null,
    val wasGift: Boolean = false,
    /** Who bought it as a guest (signed out), for the account offer; null for a signed-in purchase. */
    val guest: CompletedGuest? = null,
)

/** "Book a class" — in the business's own word ("Get tickets" for shows). */
@Composable
internal fun bookLabel(term: SessionTerm): String = stringResource(
    when (term) {
        SessionTerm.Class -> R.string.product_card_book_class
        SessionTerm.Appointment -> R.string.product_card_book_appointment
        SessionTerm.Game -> R.string.product_card_book_game
        SessionTerm.Showtime -> R.string.product_card_book_showtime
        else -> R.string.product_card_book_session
    },
)

@Composable
private fun bookWithLabel(term: SessionTerm, membership: Boolean): String = stringResource(
    if (membership) {
        when (term) {
            SessionTerm.Class -> R.string.product_card_book_with_membership_class
            SessionTerm.Appointment -> R.string.product_card_book_with_membership_appointment
            SessionTerm.Game -> R.string.product_card_book_with_membership_game
            SessionTerm.Showtime -> R.string.product_card_book_with_membership_showtime
            else -> R.string.product_card_book_with_membership_session
        }
    } else {
        when (term) {
            SessionTerm.Class -> R.string.product_card_book_with_pass_class
            SessionTerm.Appointment -> R.string.product_card_book_with_pass_appointment
            SessionTerm.Game -> R.string.product_card_book_with_pass_game
            SessionTerm.Showtime -> R.string.product_card_book_with_pass_showtime
            else -> R.string.product_card_book_with_pass_session
        }
    },
)

/** "Purchased", "Subscribed", "Gift sent": the header's tag once bought. */
@Composable
internal fun boughtTag(product: Product, completed: CompletedProductPurchase): String = stringResource(
    when {
        completed.wasGift -> R.string.product_card_tag_gift_sent
        product.kind == ProductKind.Membership -> R.string.product_card_tag_subscribed
        else -> R.string.product_card_tag_purchased
    },
)

/**
 * The purchase, as a booked session shows its booking: the check ("Purchase confirmed"), what
 * paid ("$446.35 on [visa] •••• 4242"), the confirmation code as a quiet line with copy, then "What's
 * next" on the same rail — the confirmation sent, and booking with it, emphasized with its button.
 */
@Composable
internal fun ProductPurchasedArea(product: Product, completed: CompletedProductPurchase, currency: String, onBook: (() -> Unit)?) {
    val brand = LocalBrandTheme.current
    val term = LocalVocabulary.current.session
    val books = (product.kind == ProductKind.Pass || product.kind == ProductKind.Membership) && !completed.wasGift
    val clipboard = LocalClipboardManager.current
    val reduce = website.sessions.core.design.rememberReduceMotion()
    var arrived by remember { mutableStateOf(reduce) }
    LaunchedEffect(Unit) { arrived = true }
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (arrived) 1f else 0.4f,
        androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 300f),
        label = "check",
    )
    Column {
        TimelineStep(continues = true, medallion = {
            Box(
                Modifier.size(32.dp).graphicsScale(scale).clip(CircleShape).background(brand.accent),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Check, contentDescription = null, tint = brand.accentOn, modifier = Modifier.size(18.dp)) }
        }) {
            Text(stringResource(R.string.product_card_purchased_title), style = SessionsType.sectionTitle, color = brand.surfacePrimaryText)
            val amount = Money.format(completed.amount, currency)
            if (completed.cardBrand != null && completed.cardLast4 != null) {
                // "$446.35 on [visa] •••• 4242", read as one sentence: "$446.35 on Visa ending in 4242".
                val ink = brand.surfacePrimaryTextSubdued
                val spoken = stringResource(R.string.product_card_purchased_paid_on_card, amount, cardBrandLabel(completed.cardBrand), completed.cardLast4)
                Row(
                    Modifier.clearAndSetSemantics { contentDescription = spoken },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(stringResource(R.string.product_card_purchased_paid_on, amount), style = SessionsType.rowSubtitle, color = ink)
                    CardBrandIcon(completed.cardBrand, height = 12.dp, tone = CardBrandTone.Mono(ink))
                    Text(maskedLastFour(completed.cardLast4), style = SessionsType.rowSubtitle, color = ink)
                }
            } else {
                Text(amount, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
            completed.confirmationCode?.let { code ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${stringResource(R.string.booking_confirmation_code_eyebrow)} $code",
                        style = SessionsType.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                        color = brand.surfacePrimaryTextSubdued,
                    )
                    IconButton(onClick = { clipboard.setText(AnnotatedString(code)) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.booking_confirmation_code_copy), tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        TimelineStep(continues = books, medallion = { PlainMedallion(Icons.Outlined.Email) }) {
            Text(
                stringResource(if (completed.wasGift) R.string.product_card_purchased_gift_sent else R.string.product_card_purchased_confirmation_sent),
                style = SessionsType.rowTitleStrong,
                color = brand.surfacePrimaryText,
            )
            Text(
                stringResource(if (completed.wasGift) R.string.product_card_purchased_gift_sent_detail else R.string.product_card_purchased_confirmation_sent_detail),
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
            )
        }
        if (books) {
            TimelineStep(continues = false, medallion = {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(brand.surfacePrimaryBackground).border(1.5.dp, brand.accent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(16.dp)) }
            }) {
                Text(bookWithLabel(term, product.kind == ProductKind.Membership), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                Text(
                    stringResource(if (product.kind == ProductKind.Membership) R.string.product_card_purchased_book_detail_membership else R.string.product_card_purchased_book_detail_pass),
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                )
                if (onBook != null) {
                    Spacer(Modifier.height(Spacing.xs))
                    website.sessions.core.design.SessionsButton(
                        bookLabel(term),
                        onClick = onBook,
                        variant = website.sessions.core.design.ButtonVariant.Secondary,
                        fullWidth = false,
                    )
                }
            }
        }
    }
}

private fun Modifier.graphicsScale(scale: Float) = this.graphicsLayer { scaleX = scale; scaleY = scale }

@Composable
private fun PlainMedallion(icon: ImageVector) {
    val brand = LocalBrandTheme.current
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(brand.surfaceSecondaryBackground).border(1.dp, brand.surfacePrimaryBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = brand.surfacePrimaryTextSubdued, modifier = Modifier.size(16.dp)) }
}

/** One step of the purchased timeline: the medallion in the leading column, the rail under it. */
@Composable
private fun TimelineStep(continues: Boolean, medallion: @Composable () -> Unit, content: @Composable () -> Unit) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            medallion()
            if (continues) {
                Box(Modifier.width(2.dp).weight(1f).background(brand.surfacePrimaryText.copy(alpha = 0.15f)))
            }
        }
        Column(Modifier.weight(1f).padding(top = 4.dp, bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
    }
}

/** The checkout's head: the product's small card, its name, "Pass · Harbour Yoga Downtown". */
@Composable
internal fun CheckoutSummaryCard(
    product: Product,
    businessName: String?,
    iconUrl: String?,
    /** The card as the way back to the product's sheet beneath: a trailing chevron, and a tap closes the checkout onto it, as a class's booking step goes back to its session. */
    onBack: (() -> Unit)? = null,
) {
    val brand = LocalBrandTheme.current
    val backLabel = stringResource(R.string.session_booking_summary_back)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(brand.radii.md))
            .background(brand.surfaceSecondaryBackground)
            .then(if (onBack == null) Modifier else Modifier.clickable(onClickLabel = backLabel, role = Role.Button, onClick = onBack))
            .padding(Spacing.md)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        ProductMiniCard(
            kind = product.kind.cardKind,
            issuer = ProductCardIssuer(businessName.orEmpty(), iconUrl),
            artUrl = product.imageUrl?.takeIf { it.isNotBlank() },
            size = ProductMiniCardSize.Large,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(product.name, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            ProductSellerLine(
                listOfNotNull(cardKindLabel(product.kind), businessName).joinToString(" · "),
                businessName,
                iconUrl,
                style = SessionsType.caption,
            )
        }
        if (onBack != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = brand.surfacePrimaryTextSubdued,
            )
        }
    }
}

/**
 * A product's quiet line naming whose it is — "Membership for TREMBLE Ottawa" under its name,
 * "Membership · TREMBLE Ottawa" on the checkout's card — led by the business's small avatar, as
 * the web's `ProductSubheading` leads it. The avatar is decoration: the line says the name.
 */
@Composable
internal fun ProductSellerLine(
    text: String,
    businessName: String?,
    iconUrl: String?,
    modifier: Modifier = Modifier,
    style: TextStyle = SessionsType.rowSubtitle,
) {
    val brand = LocalBrandTheme.current
    // The web's `tiny` avatar (1rem), growing with the text.
    val mark = 16.dp * LocalDensity.current.fontScale
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (businessName != null) {
            Avatar(
                imageUrl = iconUrl,
                initials = initials(businessName),
                diameter = mark,
                brandFill = true,
                rounded = true,
                // Centred on the first line's lowercase letters, however many lines the text wraps to.
                modifier = Modifier
                    .alignBy { it.measuredHeight / 2 + (it.measuredHeight * 0.3f).toInt() }
                    .clearAndSetSemantics {},
            )
        }
        Text(text, style = style, color = brand.surfacePrimaryTextSubdued, modifier = Modifier.alignBy(FirstBaseline))
    }
}

/** For me / As a gift: the inline mode chip the session checkout uses for You / Guest. */
@Composable
internal fun GiftModeChip(isGift: Boolean, giftFirst: Boolean, onChange: (Boolean) -> Unit) {
    val brand = LocalBrandTheme.current
    var open by remember { mutableStateOf(false) }
    val forMe = stringResource(R.string.product_gift_for_me)
    val asGift = stringResource(R.string.product_gift_as_gift)
    val modeLabel = stringResource(R.string.product_card_checkout_gift_mode)
    Box {
        Row(
            Modifier
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .clickable { open = true }
                .semantics { contentDescription = "$modeLabel, ${if (isGift) asGift else forMe}" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(brand.surfaceSecondaryBackground)
                    .border(1.dp, brand.surfacePrimaryBorder, CircleShape)
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    (if (isGift) asGift else forMe).uppercase(),
                    style = SessionsType.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                    color = brand.surfacePrimaryText,
                )
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = brand.surfacePrimaryText, modifier = Modifier.size(16.dp))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val order = if (giftFirst) listOf(true, false) else listOf(false, true)
            order.forEach { gift ->
                DropdownMenuItem(
                    text = { Text(if (gift) asGift else forMe) },
                    leadingIcon = { if (gift == isGift) Icon(Icons.Filled.Check, contentDescription = null) else Spacer(Modifier.size(24.dp)) },
                    onClick = { onChange(gift); open = false },
                )
            }
        }
    }
}

/** "About this pass", over the product's details once it's bought. */
@Composable
internal fun aboutHeading(kind: ProductKind): String = stringResource(
    when (kind) {
        ProductKind.Pass -> R.string.product_card_about_pass
        ProductKind.Membership -> R.string.product_card_about_membership
        ProductKind.GiftCard -> R.string.product_card_about_gift_card
        else -> R.string.product_card_about_physical
    },
)

/**
 * Bought, the product's details step back behind one row, as a booked class's do (the booked
 * sheet's `AboutSessionRow`): "About this pass", the start of its description, and a chevron into
 * the sheet holding the rest. One TalkBack stop.
 */
@Composable
internal fun AboutProductRow(kind: ProductKind, preview: String?, onClick: () -> Unit) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(aboutHeading(kind), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
            preview?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = brand.surfacePrimaryTextSubdued)
    }
}

/** The product's photos beyond its card, after the description. */
@Composable
internal fun ProductGallery(urls: List<String>) {
    if (urls.isEmpty()) return
    val brand = LocalBrandTheme.current
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        items(urls.size) { index ->
            coil.compose.AsyncImage(
                model = urls[index],
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.size(240.dp, 180.dp).clip(RoundedCornerShape(brand.radii.md)),
            )
        }
    }
}

