package website.sessions.buyer.data

import java.time.Instant

/**
 * How a business's shop is sectioned — the "price board" every client draws
 * (start here, packs, memberships, gift cards, merchandise). The Kotlin port
 * of the web's `shopSections`; `ShopSectionsTest` mirrors its tests.
 *
 * - **Start here** holds every intro offer, whatever its kind, so a new buyer
 *   meets the first-visit price before the catalogue.
 * - **Packs** are the remaining passes, pay-once.
 * - **Memberships** become a small table when the catalogue has the common
 *   "frequency × term" shape (4 / 8 / unlimited a month, each month-to-month
 *   and on a 6-month commitment): rows are the allowance, columns the minimum
 *   term — at most three of them, or every plan is a row. Anything that doesn't fit the table stays a plain row beneath it,
 *   in input order.
 * - **Gift cards** and **goods** keep their own sections; a kind the app
 *   doesn't know is left out.
 *
 * Pure and order-preserving: callers pass items already in display order (the
 * server leads with intro offers, then price low to high) and get the same
 * items back, placed. Placement is by position, never equality, so two equal
 * items stay two items.
 */
interface ShopSectionItem {
    val kind: HomeProductKind
    val introOffer: Boolean

    /** A pass's total or a membership's per-cycle allowance; null = unlimited. */
    val sessionCount: Int?
    val billingCycle: BillingCycleConfig?

    /** A membership's minimum commitment in billing intervals; null = none. */
    val minimumBillingIntervals: Int?
}

/** One row of the membership table: an allowance, one cell per term. */
data class ShopMembershipRow<T>(
    /** Per-cycle allowance; null for unlimited. */
    val sessionCount: Int?,
    /** Aligned with [ShopMembershipTable.terms]; null where no plan exists. */
    val cells: List<T?>,
)

data class ShopMembershipTable<T>(
    val billingCycle: BillingCycleConfig,
    /** Each column's minimum billing intervals, ascending; 0 is no commitment. */
    val terms: List<Int>,
    val rows: List<ShopMembershipRow<T>>,
)

data class ShopMemberships<T>(
    val table: ShopMembershipTable<T>?,
    /** Memberships the table doesn't hold (or all of them, with no table). */
    val rows: List<T>,
)

data class ShopSections<T>(
    val start: List<T>,
    val packs: List<T>,
    val memberships: ShopMemberships<T>,
    val giftCards: List<T>,
    val goods: List<T>,
)

/** A membership's commitment as a column key: 0 for none, else the count. */
fun shopMembershipTerm(item: ShopSectionItem): Int {
    val minimum = item.minimumBillingIntervals ?: 0
    return if (minimum > 1) minimum else 0
}

fun <T : ShopSectionItem> shopSections(items: List<T>): ShopSections<T> {
    val start = mutableListOf<T>()
    val packs = mutableListOf<T>()
    val memberships = mutableListOf<Int>()
    val giftCards = mutableListOf<T>()
    val goods = mutableListOf<T>()

    items.forEachIndexed { index, item ->
        when {
            // A kind the app doesn't know is left out, even as an intro offer.
            item.kind == HomeProductKind.Unknown -> Unit
            item.introOffer -> start += item
            item.kind == HomeProductKind.Pass -> packs += item
            item.kind == HomeProductKind.Membership -> memberships += index
            item.kind == HomeProductKind.GiftCard -> giftCards += item
            item.kind == HomeProductKind.PhysicalProduct -> goods += item
        }
    }

    val placed = membershipTable(items, memberships)
    val inTable = placed?.second.orEmpty()
    return ShopSections(
        start = start,
        packs = packs,
        memberships = ShopMemberships(
            table = placed?.first,
            rows = memberships.filter { it !in inTable }.map { items[it] },
        ),
        giftCards = giftCards,
        goods = goods,
    )
}

/**
 * The frequency × term table and the positions it holds, or null when the
 * memberships don't have that shape. A table needs at least two terms and two
 * allowances that each come in two or more of those terms — anything thinner
 * reads better as rows.
 */
private fun <T : ShopSectionItem> membershipTable(
    items: List<T>,
    memberships: List<Int>,
): Pair<ShopMembershipTable<T>, Set<Int>>? {
    // One billing cadence per table: the most common one among the plans.
    val byCycle = LinkedHashMap<BillingCycleConfig, MutableList<Int>>()
    for (index in memberships) {
        val cycle = items[index].billingCycle ?: continue
        byCycle.getOrPut(cycle) { mutableListOf() } += index
    }
    var candidates: List<Int> = emptyList()
    for (group in byCycle.values) {
        if (group.size > candidates.size) candidates = group
    }
    if (candidates.size < 4) return null

    // First plan wins a (allowance, term) cell; a duplicate stays a row.
    val cells = LinkedHashMap<Pair<Int?, Int>, Int>()
    for (index in candidates) {
        val item = items[index]
        cells.putIfAbsent(item.sessionCount to shopMembershipTerm(item), index)
    }

    // An allowance earns a row when it comes in at least two terms; a term
    // earns a column when at least two of those rows offer it.
    val termsByCount = LinkedHashMap<Int?, MutableSet<Int>>()
    for ((count, term) in cells.keys) {
        termsByCount.getOrPut(count) { linkedSetOf() } += term
    }
    var rowCounts = termsByCount.filterValues { it.size >= 2 }.keys.toList()
    val termUse = LinkedHashMap<Int, Int>()
    for (count in rowCounts) {
        for (term in termsByCount.getValue(count)) termUse[term] = (termUse[term] ?: 0) + 1
    }
    val terms = termUse.filterValues { it >= 2 }.keys.sorted()
    // Two or three columns fit a phone; more reads better as rows.
    if (terms.size < 2 || terms.size > 3) return null
    // Re-check rows against the surviving columns.
    rowCounts = rowCounts.filter { count -> terms.count { (count to it) in cells } >= 2 }
    if (rowCounts.size < 2) return null
    rowCounts = rowCounts.sortedWith(nullsLast(naturalOrder()))

    val held = mutableSetOf<Int>()
    val rows = rowCounts.map { count ->
        ShopMembershipRow(
            sessionCount = count,
            cells = terms.map { term -> cells[count to term]?.let { held += it; items[it] } },
        )
    }
    val table = ShopMembershipTable(
        billingCycle = items[candidates.first()].billingCycle!!,
        terms = terms,
        rows = rows,
    )
    return table to held
}

// region The board's items

/** A pass's validity: a duration after purchase ([afterValue] [afterUnit]) or a fixed date. */
data class ShopValidity(val afterValue: Int? = null, val afterUnit: String? = null, val at: Instant? = null)

/**
 * One product on the price board, from the home page's products block or the
 * shop screen's catalogue. [imageUrl] is already absolute.
 */
data class ShopItem(
    val id: String,
    val name: String,
    override val kind: HomeProductKind,
    val priceCents: Int,
    /** Null when the price is the list price. */
    val effectivePriceCents: Int? = null,
    override val introOffer: Boolean = false,
    override val sessionCount: Int? = null,
    override val billingCycle: BillingCycleConfig? = null,
    override val minimumBillingIntervals: Int? = null,
    val validity: ShopValidity? = null,
    val soldOut: Boolean = false,
    val imageUrl: String? = null,
    /** An intro offer the viewer can no longer buy: listed, marked "For first-time visitors". */
    val firstTimeOnly: Boolean = false,
) : ShopSectionItem

/** The board's sections, in order. */
enum class ShopSectionKey { Start, Packs, Memberships, GiftCards, Goods }

/**
 * One section of the board: its rows, plus the membership table for
 * [ShopSectionKey.Memberships]. [billingCycle] words the memberships' "Billed
 * monthly" note.
 */
data class ShopBoardSection(
    val key: ShopSectionKey,
    val items: List<ShopItem>,
    val table: ShopMembershipTable<ShopItem>? = null,
    val billingCycle: BillingCycleConfig? = null,
)

/**
 * The board's visible sections, empty ones left out, as the web's price board
 * lists them. Without [tables] (large text) every membership is a row, in
 * input order. The memberships' "Billed monthly" note shows only when every
 * one of them bills on the same cycle.
 */
fun shopBoardSections(items: List<ShopItem>, tables: Boolean = true): List<ShopBoardSection> {
    val sections = shopSections(items)
    val table = sections.memberships.table?.takeIf { tables }
    val membershipRows = if (table == null) {
        items.filter { !it.introOffer && it.kind == HomeProductKind.Membership }
    } else {
        sections.memberships.rows
    }
    val memberships = membershipRows + table?.rows.orEmpty().flatMap { row -> row.cells.filterNotNull() }
    val cycles = memberships.map { it.billingCycle }.distinct()
    return listOf(
        ShopBoardSection(ShopSectionKey.Start, sections.start),
        ShopBoardSection(ShopSectionKey.Packs, sections.packs),
        ShopBoardSection(ShopSectionKey.Memberships, membershipRows, table, cycles.singleOrNull()),
        ShopBoardSection(ShopSectionKey.GiftCards, sections.giftCards),
        ShopBoardSection(ShopSectionKey.Goods, sections.goods),
    ).filter { it.items.isNotEmpty() || it.table != null }
}

/** Section photos only when there is one for every section; never some headings on photos and some plain. */
fun <P> shopSectionPhotos(photos: List<P>, sectionCount: Int): List<P>? =
    photos.takeIf { sectionCount > 0 && it.size >= sectionCount }

/**
 * A products block's rows, as the web's price board lists them: every intro
 * offer first, in place, then the rest. An intro offer the server lists in
 * `introOffers` but leaves out of `items` is one this buyer can't buy (they've
 * bought here before): it stays, marked for first-time visitors.
 */
fun ProductsGridBlockConfig.shopItems(resolve: (String?) -> String?): List<ShopItem> {
    val itemIds = items.mapTo(HashSet()) { it.id }
    val intro = introOffers.ifEmpty { items.filter { it.introOffer } }
    val introIds = intro.mapTo(HashSet()) { it.id }
    return intro.map { it.toShopItem(firstTimeOnly = it.id !in itemIds, resolve = resolve) } +
        items.filter { it.id !in introIds }.map { it.toShopItem(resolve = resolve) }
}

/** A products-block item on the board; [resolve] makes its image URL absolute. */
fun ProductsGridItem.toShopItem(firstTimeOnly: Boolean = false, resolve: (String?) -> String?): ShopItem = ShopItem(
    id = id,
    name = name,
    kind = kind,
    priceCents = priceCents,
    effectivePriceCents = effectivePriceCents,
    introOffer = introOffer,
    sessionCount = sessionCount,
    billingCycle = billingCycle,
    minimumBillingIntervals = minimumBillingIntervals,
    validity = expiration?.let { ShopValidity(it.after?.value, it.after?.unit, it.at) },
    soldOut = soldOut,
    imageUrl = resolve(featuredImage?.url),
    firstTimeOnly = firstTimeOnly,
)

/** A catalogue product on the board (the shop screen and Go's storefront without a products block). */
fun Product.toShopItem(): ShopItem = ShopItem(
    id = id.raw,
    name = name,
    kind = when (kind) {
        ProductKind.Pass -> HomeProductKind.Pass
        ProductKind.Membership -> HomeProductKind.Membership
        ProductKind.GiftCard -> HomeProductKind.GiftCard
        ProductKind.Physical -> HomeProductKind.PhysicalProduct
        // A kind newer than the app: the board leaves it out rather than guess.
        ProductKind.Other -> HomeProductKind.Unknown
    },
    priceCents = priceSubunits,
    effectivePriceCents = effectivePriceSubunits,
    introOffer = introOffer,
    sessionCount = sessionCount,
    billingCycle = billingCycleOf(billingInterval, billingCount),
    minimumBillingIntervals = minimumBillingIntervals,
    validity = when {
        expiresAt != null -> ShopValidity(at = expiresAt)
        expiresAfterValue != null && expiresAfterUnit != null -> ShopValidity(expiresAfterValue, expiresAfterUnit)
        else -> null
    },
    soldOut = soldOut,
    imageUrl = imageUrl?.takeIf { it.isNotBlank() },
    firstTimeOnly = firstTimeOnly,
)

/**
 * A catalogue product's `billingCycle { interval count }`. The interval is
 * `weeks` / `months` / `years` (a singular or any case reads the same); one the
 * app doesn't recognise bills as months rather than dropping the cadence.
 * Null without an interval.
 */
fun billingCycleOf(interval: String?, count: Int?): BillingCycleConfig? {
    interval ?: return null
    val wire = interval.trim().lowercase()
    val known = BillingIntervalUnit.entries.filter { it != BillingIntervalUnit.Unknown }
    val unit = known.firstOrNull { it.wire == wire }
        ?: known.firstOrNull { it.wire == wire + "s" }
        ?: BillingIntervalUnit.Months
    return BillingCycleConfig(unit, count?.takeIf { it > 0 } ?: 1)
}

/**
 * [url] resized to [widthPx] by the image service (`?w=…&format=webp`), the
 * web `Image`'s `renderWidth`. A URL that already carries a query (resized by
 * the API) or an inline `data:` / `blob:` source is returned as is.
 */
fun shopResizedImage(url: String, widthPx: Int): String {
    if ('?' in url || url.startsWith("data:", ignoreCase = true) || url.startsWith("blob:", ignoreCase = true)) return url
    return "$url?w=$widthPx&format=webp"
}

/**
 * The catalogue in the products block's order: intro offers first, then price
 * low to high (stable, so equal prices keep the catalogue's order).
 */
fun shopCatalogueOrder(products: List<Product>): List<Product> =
    products.sortedWith(compareBy<Product>({ !it.introOffer }, { it.effectivePriceSubunits }))

// endregion
