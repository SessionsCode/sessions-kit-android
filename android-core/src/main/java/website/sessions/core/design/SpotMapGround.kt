package website.sessions.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * The ground every spot map sits on, in three layers: the surface under it, 4% of the surface's
 * text, then 5% of the accent; and a hairline round it of the text mixed 40% toward the accent, at
 * 10%. So a small map reads as the room the buyer picked from, in the brand's colours, not a grey
 * copy of it.
 *
 * The same numbers as the web's `.Hero[data-background='map']` and the picker's `.Viewport`, and
 * iPhone's `SpotMapGround`. The layers are see-through, as the web's are, so the ground takes
 * whatever surface it sits on and a dark brand's map stays dark.
 */
object SpotMapGround {
    /** How much of the surface's text the ground carries. */
    const val TEXT = 0.04f

    /** How much of the accent lies over that. */
    const val ACCENT = 0.05f

    /** How far the hairline's text leans toward the accent. */
    const val HAIRLINE_ACCENT = 0.4f

    /** How strong the hairline is drawn. */
    const val HAIRLINE_ALPHA = 0.1f

    /** The hairline round a framed map. */
    fun hairline(brand: BrandTheme): Color =
        lerp(brand.surfacePrimaryText, brand.accent, HAIRLINE_ACCENT).copy(alpha = HAIRLINE_ALPHA)
}

/**
 * Clips to [shape] and lays the spot map's ground ([SpotMapGround]) in it, traced by its hairline
 * unless [hairline] is false (a peek, whose host's surface is the card).
 */
fun Modifier.spotMapGround(brand: BrandTheme, shape: Shape, hairline: Boolean = true): Modifier =
    clip(shape)
        .background(brand.surfacePrimaryText.copy(alpha = SpotMapGround.TEXT))
        .background(brand.accent.copy(alpha = SpotMapGround.ACCENT))
        .then(if (hairline) Modifier.border(1.dp, SpotMapGround.hairline(brand), shape) else Modifier)
