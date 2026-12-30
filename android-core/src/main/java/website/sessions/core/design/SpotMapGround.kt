package website.sessions.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * The ground every spot map sits on, in three layers: the surface under it, a share of the
 * surface's text, then a share of the accent; and a hairline round it. So a small map reads as the
 * room the buyer picked from, in the brand's colours, not a grey copy of it.
 *
 * Per scheme. On a light surface, a whisper of the text and the accent: paper, barely tinted, so
 * the seats carry the colour. On a dark one, the surface lifted by more of the text, so the map
 * reads as a panel of its own rather than a hole in the card, and only a trace of the accent, which
 * on near-black turns every grey a muddy brown; its hairline is the text alone.
 *
 * The same numbers as the web's `.Hero[data-background='map']` and the picker's `.Viewport`,
 * iPhone's `SpotMapGround` and the booking email's picture (`mapBackground`). The layers are
 * see-through, as the web's are, so the ground takes whatever surface it sits on and a dark brand's
 * map stays dark.
 */
object SpotMapGround {
    /** The shares one scheme mixes: the surface's text, the accent over it, and how far the hairline's text leans toward the accent. */
    data class Wash(val text: Float, val accent: Float, val hairlineAccent: Float)

    val Light = Wash(text = 0.03f, accent = 0.04f, hairlineAccent = 0.4f)
    val Dark = Wash(text = 0.07f, accent = 0.025f, hairlineAccent = 0f)

    /** How strong the hairline is drawn, in either scheme. */
    const val HAIRLINE_ALPHA = 0.1f

    fun wash(brand: BrandTheme): Wash = if (brand.colorScheme == BrandColorScheme.Dark) Dark else Light

    /** The hairline round a framed map. */
    fun hairline(brand: BrandTheme): Color =
        lerp(brand.surfacePrimaryText, brand.accent, wash(brand).hairlineAccent).copy(alpha = HAIRLINE_ALPHA)
}

/**
 * Clips to [shape] and lays the spot map's ground ([SpotMapGround]) in it, traced by its hairline
 * unless [hairline] is false (a peek, whose host's surface is the card).
 */
fun Modifier.spotMapGround(brand: BrandTheme, shape: Shape, hairline: Boolean = true): Modifier {
    val wash = SpotMapGround.wash(brand)
    return clip(shape)
        .background(brand.surfacePrimaryText.copy(alpha = wash.text))
        .background(brand.accent.copy(alpha = wash.accent))
        .then(if (hairline) Modifier.border(1.dp, SpotMapGround.hairline(brand), shape) else Modifier)
}

/**
 * The spot map's ground ([SpotMapGround]) edge to edge: a band with no corners or sides of its own,
 * its hairline above and below it. How the web's picker frame squares off where it bleeds through a
 * sheet's padding (`.Viewport`), and iPhone's `spotMapGroundBand`.
 */
fun Modifier.spotMapGroundBand(brand: BrandTheme): Modifier {
    val wash = SpotMapGround.wash(brand)
    val hairline = SpotMapGround.hairline(brand)
    return background(brand.surfacePrimaryText.copy(alpha = wash.text))
        .background(brand.accent.copy(alpha = wash.accent))
        .drawWithContent {
            drawContent()
            val stroke = 1.dp.toPx()
            drawLine(hairline, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), stroke)
            drawLine(hairline, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), stroke)
        }
}
