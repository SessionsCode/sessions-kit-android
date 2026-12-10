package website.sessions.core.design

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/**
 * What leads a line of a checkout's itemization, so no line is bare text — the web
 * `PaymentSummary` line's `image` or `method` slot. The Swift `SessionsSummaryArt`.
 */
sealed interface SummaryArt {
    /** The session's or activity's photo; with none, a calendar tile. */
    data class Photo(val url: String?) : SummaryArt

    /** A person: the instructor leading a class, or each place's guest. */
    data class Person(val name: String, val url: String? = null) : SummaryArt

    /** A card payment or refund as its brand's own little card ("visa", "mastercard", "amex"). */
    data class Card(val brand: String?) : SummaryArt

    /**
     * A pass or membership, bought or spent, as the business's small card ([ProductMiniCard], as
     * everywhere): [name] and [url] are the issuing business's name and icon.
     */
    data class Product(val name: String, val url: String? = null, val membership: Boolean = false) : SummaryArt

    /** A gift card paying or taking a refund. */
    data object GiftCard : SummaryArt

    /** Money handed over outside Sessions (cash, a terminal of the business's own): a refund staff give back in person. */
    data object Cash : SummaryArt
}

/** One person under a line — a guest a place is for: the web's `detailPeople`. */
data class SummaryPerson(val name: String, val url: String? = null)

/**
 * One line of a checkout's itemization: its picture — the session's photo, a person, a card's
 * brand, a pass's mini card — then what it is and a quiet detail ("2 × $28.00"), the people it is
 * for as a small avatar stack with their names, and its amount trailing. The web `PaymentSummary`
 * line with its `image` or `method`; the Swift `SessionsSummaryLine`.
 */
@Composable
fun SummaryLine(
    label: String,
    value: String?,
    art: SummaryArt,
    modifier: Modifier = Modifier,
    detail: String? = null,
    detailColor: Color? = null,
    people: List<SummaryPerson> = emptyList(),
    /** Money coming back or off, in the positive colour. */
    credit: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.Top) {
        SummaryArtTile(art)
        Spacer(Modifier.width(Spacing.sm))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = SessionsType.rowTitle, color = brand.surfacePrimaryText)
            if (!detail.isNullOrEmpty()) Text(detail, style = SessionsType.caption, color = detailColor ?: brand.surfacePrimaryTextSubdued)
            if (people.isNotEmpty()) {
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Overlapping by a sixth, so each avatar's initials stay whole ("G2", not "G:").
                    // The stack is as wide as its avatars (an offset takes no room of its own), and
                    // the names follow 6 dp after it, as on iPhone.
                    Box(Modifier.width((18 + (people.take(3).size - 1) * 15).dp).clearAndSetSemantics {}) {
                        people.take(3).forEachIndexed { index, person ->
                            Avatar(
                                imageUrl = person.url,
                                initials = initials(person.name),
                                diameter = 18.dp,
                                modifier = Modifier
                                    .offset(x = (index * 15).dp)
                                    .border(BorderStroke(1.5.dp, brand.surfaceSecondaryBackground), CircleShape),
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        people.joinToString(" · ") { it.name },
                        style = SessionsType.caption,
                        color = brand.surfacePrimaryTextSubdued,
                        maxLines = 2,
                    )
                }
            }
        }
        if (!value.isNullOrEmpty()) {
            Spacer(Modifier.width(Spacing.sm))
            Text(
                value,
                style = SessionsType.rowSubtitle.copy(fontFeatureSettings = "tnum"),
                color = if (credit) brand.positive else brand.surfacePrimaryText,
                maxLines = 1,
            )
        }
    }
}

/** A summary line's picture, every kind in the same 40 dp slot so labels line up. Decorative. */
@Composable
fun SummaryArtTile(art: SummaryArt, modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    Box(modifier.size(40.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        when (art) {
            is SummaryArt.Photo -> {
                val shape = brand.radii.nested.smShape
                Box(Modifier.fillMaxSize().clip(shape).background(brand.accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    if (art.url != null) {
                        AsyncImage(model = art.url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    } else {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = brand.accentText, modifier = Modifier.size(20.dp))
                    }
                }
            }
            is SummaryArt.Person -> Avatar(imageUrl = art.url, initials = initials(art.name), diameter = 40.dp)
            is SummaryArt.Card -> CardBrandTile(art.brand)
            is SummaryArt.Product -> ProductMiniCard(
                if (art.membership) ProductCardKind.Membership else ProductCardKind.Pass,
                ProductCardIssuer(art.name, art.url),
                size = ProductMiniCardSize.Row,
            )
            SummaryArt.GiftCard -> WalletTile(Brush.linearGradient(listOf(brand.accent, brand.accent.copy(alpha = 0.65f)))) {
                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = brand.accentOn, modifier = Modifier.size(13.dp))
            }
            SummaryArt.Cash -> WalletTile(Brush.linearGradient(listOf(brand.positive, brand.positive.copy(alpha = 0.7f)))) {
                Icon(Icons.Filled.Payments, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
    }
}

/** A wallet card's shape, 40 × 26, as the web's payment tiles. */
@Composable
private fun WalletTile(fill: Brush, content: @Composable () -> Unit) {
    val shape = LocalBrandTheme.current.radii.nested.xsShape
    Box(
        Modifier
            .size(width = 40.dp, height = 26.dp)
            .clip(shape)
            .background(fill)
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)), shape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * A card as its brand's own little card: the brand's art, edge to edge — the web's
 * `PaymentCardTile`, drawn from the same art ([cardBrandArt]). Any other card is ink with a card
 * glyph. 40 × 26 beside a summary line; a checkout's payment row asks for its own 44 × 28. A new
 * brand fades its face in, as the web's tile turns over.
 */
@Composable
fun CardBrandTile(brand: String?, width: Dp = 40.dp, height: Dp = 26.dp) {
    val art = cardBrandArt(brand)
    val shape = LocalBrandTheme.current.radii.nested.xsShape
    Crossfade(targetState = art, label = "card-brand") { face ->
        Box(
            Modifier
                .size(width = width, height = height)
                .clip(shape)
                .background(Brush.linearGradient(listOf(Color(0xFF383838), Color(0xFF141414))))
                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)), shape),
            contentAlignment = Alignment.Center,
        ) {
            if (face != null) {
                Image(
                    painter = painterResource(face),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Filled.CreditCard, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(13.dp))
            }
        }
    }
}
