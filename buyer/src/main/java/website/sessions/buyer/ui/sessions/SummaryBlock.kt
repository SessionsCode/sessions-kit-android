package website.sessions.buyer.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.clearAndSetSemantics
import coil.compose.AsyncImage
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ProductMiniCardSize
import website.sessions.core.design.SessionsType

/**
 * The order summary as the web's `PaymentSummary` draws it: one tinted block, its sections parted
 * by hairlines, so what is bought, what changes its price, what already pays part of it and what
 * is due read as four different kinds of line. Each section is a [ColumnScope] block that may draw
 * nothing; pass null for a section that is absent so no rule is drawn for it.
 */
@Composable
internal fun SummaryBlock(
    vararg sections: (@Composable ColumnScope.() -> Unit)?,
    modifier: Modifier = Modifier,
    /** Off for a block that stands inside a [SummaryFrame] with others: its sections and rules alone. */
    framed: Boolean = true,
) {
    val present = sections.filterNotNull()
    Column(if (framed) modifier.summaryFrame(vertical = 2.dp) else modifier.fillMaxWidth()) {
        present.forEachIndexed { index, section ->
            if (index > 0) SummaryRule()
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = section)
        }
    }
}

/** A stepper button that can't be pressed, faint as iPhone draws it (Material's disabled 38%). */
internal const val DISABLED_ALPHA = 0.38f

/** The summary's tinted card, as [SummaryBlock] draws it. */
@Composable
internal fun Modifier.summaryFrame(vertical: Dp = 12.dp): Modifier {
    val brand = LocalBrandTheme.current
    return fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(brand.surfacePrimaryText.copy(alpha = 0.05f))
        .padding(horizontal = 14.dp, vertical = vertical)
}

/** The rule [SummaryBlock] parts its sections with. */
@Composable
internal fun SummaryRule() {
    HorizontalDivider(color = LocalBrandTheme.current.surfacePrimaryText.copy(alpha = 0.09f))
}

/**
 * What is bought, one line: a small portrait poster leading when there is one, the title
 * ("Sunrise Flow × 2"), a subdued detail ("Sat, Nov 28 · 9:30 AM"), and
 * the amount trailing ("2 credits", "$40.00", "Free").
 */
@Composable
internal fun SummaryItemLine(
    title: String,
    amount: String?,
    detail: String? = null,
    /** The poster, when the line has one; [leading] stands in for it otherwise. */
    imageUrl: String? = null,
    poster: Boolean = false,
    amountSubdued: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    /**
     * Stepped back — smaller, regular weight — where the sheet already names it above; still in the
     * full ink, since it is what is being bought (the web's `quietItems`, #7146).
     */
    quiet: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        when {
            leading != null -> {
                leading()
                Spacer(Modifier.width(10.dp))
            }
            poster -> {
                Box(Modifier.size(width = 40.dp, height = 52.dp).clip(RoundedCornerShape(8.dp)).background(brand.surfacePrimaryText.copy(alpha = 0.08f))) {
                    if (imageUrl != null) AsyncImage(model = imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                }
                Spacer(Modifier.width(10.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = if (quiet) SessionsType.rowSubtitle else SessionsType.rowTitle,
                color = brand.surfacePrimaryText,
            )
            if (!detail.isNullOrEmpty()) Text(detail, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
        }
        if (!amount.isNullOrEmpty()) {
            Spacer(Modifier.width(12.dp))
            Text(
                amount,
                style = SessionsType.rowSubtitle.copy(fontFeatureSettings = "tnum"),
                color = if (amountSubdued) brand.surfacePrimaryTextSubdued else brand.surfacePrimaryText,
                maxLines = 1,
            )
        }
    }
}

/** A line that changes the price — discount, tax, tip, donation: smaller and subdued. */
@Composable
internal fun SummaryAdjustmentLine(label: String, amount: String, detail: String? = null, credit: Boolean = false) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Column(Modifier.weight(1f)) {
            Text(label, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued)
            if (!detail.isNullOrEmpty()) Text(detail, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued.copy(alpha = 0.8f))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            amount,
            style = SessionsType.caption.copy(fontFeatureSettings = "tnum"),
            color = if (credit) brand.positive else brand.surfacePrimaryTextSubdued,
            maxLines = 1,
        )
    }
}

/**
 * What already pays part of it — a pass or membership: a plain row of the summary, edge to edge
 * like the class line above it (no strip of its own), the method's wallet tile, its name, what it
 * leaves ("uses 2 of 4 left"), and what it covers trailing, once. Two lines tall whether or not it
 * has a detail, so an unlimited membership stands as tall as a counted pass.
 */
@Composable
internal fun SummaryAppliedLine(
    passOf: String?,
    name: String,
    detail: String?,
    amount: String,
    passIconUrl: String? = null,
    membership: Boolean = false,
    /** The class line's lead column; the card, as wide as its avatar, stands in it. */
    leadWidth: Dp = SummaryLeadColumn,
) {
    val brand = LocalBrandTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // As wide as the class line's avatar, in its column: the pass's name starts where the
        // class's title does.
        Box(Modifier.width(leadWidth), contentAlignment = Alignment.CenterStart) {
            PayMethodTile(passOf, passIconUrl, membership, size = ProductMiniCardSize.Lead)
        }
        Spacer(Modifier.width(10.dp))
        // Two lines tall whether or not there is a balance line: a hidden two-line placeholder
        // keeps the height, and the real lines sit centred over it — so an unlimited membership's
        // lone name is level with its "Included", as on iPhone.
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Column(Modifier.alpha(0f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(" ", style = SessionsType.rowTitle, maxLines = 1)
                Text(" ", style = SessionsType.caption, maxLines = 1)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = SessionsType.rowTitle, color = brand.surfacePrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!detail.isNullOrEmpty()) {
                    Text(detail, style = SessionsType.caption, color = brand.surfacePrimaryTextSubdued, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(amount, style = SessionsType.rowSubtitle.copy(fontFeatureSettings = "tnum"), color = brand.surfacePrimaryText, maxLines = 1)
    }
}

/** What is due (or comes back): the strong label and amount that close the block. */
@Composable
internal fun SummaryTotalLine(label: String, amount: String) {
    val brand = LocalBrandTheme.current
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(
            amount,
            style = SessionsType.rowTitleStrong.copy(fontFeatureSettings = "tnum"),
            color = brand.surfacePrimaryText,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}
