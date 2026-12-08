package website.sessions.core.design

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * A price as one line that never breaks: the amount, its unit a size down
 * ("/month"), then "+ tax" a size below that in the subdued ink —
 * "$149.00/month + tax". The web's and iPhone's price-with-tax rule: "+ tax"
 * never drops to a line of its own, and the unit stays with its amount.
 *
 * [unitStyle] and [taxStyle] set the sizes (each smaller than the one before);
 * the unit and "+ tax" both take [subdued].
 */
@Composable
fun PriceText(
    amount: String,
    unit: String?,
    taxNote: String?,
    amountStyle: TextStyle,
    unitStyle: TextStyle,
    taxStyle: TextStyle,
    color: Color,
    subdued: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        priceLine(amount, unit, taxNote, amountStyle.toSpanStyle().copy(color = color), unitStyle.toSpanStyle().copy(color = subdued), taxStyle.toSpanStyle().copy(color = subdued, fontWeight = FontWeight.Normal)),
        style = amountStyle,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

/** [PriceText]'s line as a styled string, for a caller that sets it inside its own text. */
fun priceLine(
    amount: String,
    unit: String?,
    taxNote: String?,
    amountStyle: SpanStyle,
    unitStyle: SpanStyle,
    taxStyle: SpanStyle,
): AnnotatedString = buildAnnotatedString {
    withStyle(amountStyle) { append(unbreakable(amount)) }
    unit?.takeIf { it.isNotEmpty() }?.let { withStyle(unitStyle) { append(unbreakable(it)) } }
    taxNote?.takeIf { it.isNotEmpty() }?.let { withStyle(taxStyle) { append(NoBreakSpace + unbreakable(it)) } }
}

/**
 * "$149.00/month + tax" as plain text that can't break: for a label that is
 * only a string (a button's trailing amount).
 */
fun priceLineText(amount: String, unit: String?, taxNote: String?): String =
    unbreakable(amount) + unbreakable(unit.orEmpty()) + taxNote?.takeIf { it.isNotEmpty() }?.let { NoBreakSpace + unbreakable(it) }.orEmpty()

/** [text] with no break opportunity: no-break spaces, and a word joiner after each "/". */
fun unbreakable(text: String): String = text.replace(' ', NoBreakSpace).replace("/", "/$WordJoiner")

private const val NoBreakSpace = ' '
private const val WordJoiner = '⁠'
