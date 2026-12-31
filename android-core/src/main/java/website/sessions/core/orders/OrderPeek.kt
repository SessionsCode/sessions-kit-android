package website.sessions.core.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import website.sessions.core.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.PeekCaption
import website.sessions.core.design.PeekInset
import website.sessions.core.design.ProductCardIssuer
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.util.Money
import website.sessions.core.util.stringsLocale

/**
 * An order, whole, for its row's press and hold ([website.sessions.core.design.Peekable]): when it
 * was placed (and with whom, on a list that spans businesses) over what it is called, then every
 * line it holds, how it was paid, anything that needs attention, and the total large — what the
 * row cuts to one line. A tap on the row still opens the receipt. iPhone's `OrderPeek`.
 */
@Composable
fun OrderPeek(
    order: PurchaseOrder,
    zone: ZoneId,
    showsBusiness: Boolean,
    resolveUrl: (String) -> String,
    issuer: ProductCardIssuer? = null,
    productsOnly: Boolean = false,
) {
    val brand = LocalBrandTheme.current
    val copy = rememberOrderTitleCopy()
    val locale = stringsLocale()
    val business = order.business
    val cardIssuer = issuer ?: business?.let {
        ProductCardIssuer(it.name, it.brand?.icon?.url?.let(resolveUrl), it.brand?.colors?.accent?.value)
    }
    val title = if (order.rowKind(productsOnly) == OrderRowKind.Session) order.sessionTitle(copy) else order.productTitle(copy)
    val placed = remember(order.placedAt, zone, locale) {
        order.placedInstant?.let { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).withZone(zone).format(it) }
    }
    val eyebrow = listOfNotNull(placed, business?.name?.takeIf { showsBusiness }).joinToString(" · ").takeIf { it.isNotEmpty() }
    val tags = order.tags
    Column {
        PeekCaption(title, eyebrow = eyebrow) {
            Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (order.items.size > 1 || order.items.any { it.quantity > 1 }) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                        order.items.forEach { item ->
                            val line = if (item.quantity > 1 && (item.price?.quantityStep ?: 1) <= 1) copy.quantity(item.quantity, item.name) else item.name
                            Text(line, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                val methods = order.paymentMethods()
                if (methods.isNotEmpty()) OrderPaymentMarks(methods, issuer = cardIssuer)
                if (tags.isNotEmpty()) OrderTags(order, tags)
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = PeekInset), color = brand.surfacePrimaryBorder.copy(alpha = 0.5f))
        Row(
            Modifier.fillMaxWidth().padding(PeekInset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.orders_peek_total), style = SessionsType.rowTitle, color = brand.surfacePrimaryTextSubdued)
            Text(Money.format(order.total, order.currency), style = SessionsType.numberMedium, color = brand.surfacePrimaryText)
        }
    }
}
