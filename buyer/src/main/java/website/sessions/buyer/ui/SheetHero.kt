package website.sessions.buyer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing

/**
 * A sheet's lead, as the web's booked sheet and product sheet draw it: the photo full-bleed across the
 * top, [height] tall, a scrim from clear to the sheet's own surface at its foot, and on it the
 * [title] (a heading), the [subtitle] ("Tuesday, December 1 · 4:30 PM", "Membership for Harbour Yoga
 * Downtown") and any [badge] ("Booked"). With no photo the same words sit on a block of the brand's
 * surface colour — never an empty box. iPhone's `SheetHero` makes the same choices.
 */
@Composable
fun SheetHero(
    imageUrl: String?,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    height: Dp = SheetHeroHeight,
    badge: String? = null,
) {
    val brand = LocalBrandTheme.current
    val words: @Composable ColumnScope.() -> Unit = {
        Text(
            title,
            style = SessionsType.pageTitle.copy(fontSize = SessionsType.numberLarge.fontSize),
            color = brand.surfacePrimaryText,
            modifier = Modifier.semantics { heading() },
        )
        if (subtitle != null || badge != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                subtitle?.let {
                    Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryText, modifier = Modifier.weight(1f, fill = false))
                }
                badge?.let { HeroBadge(it) }
            }
        }
    }
    if (imageUrl.isNullOrBlank()) {
        Column(
            modifier
                .fillMaxWidth()
                .background(brand.surfaceSecondaryBackground)
                .padding(horizontal = Spacing.lg, vertical = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            content = words,
        )
        return
    }
    Box(modifier.fillMaxWidth().height(height)) {
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        // The surface rises from the foot so the words read on any photo.
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.3f to brand.surfacePrimaryBackground.copy(alpha = 0f),
                        0.75f to brand.surfacePrimaryBackground.copy(alpha = 0.8f),
                        1f to brand.surfacePrimaryBackground,
                    ),
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            content = words,
        )
    }
}

/** The booked confirmation's hero height; a product's is [ProductHeroHeight]. */
val SheetHeroHeight = 200.dp
val ProductHeroHeight = 160.dp

/** "Booked": a small capsule in the text colour, its word in the surface's. */
@Composable
private fun HeroBadge(text: String) {
    val brand = LocalBrandTheme.current
    Text(
        text,
        style = SessionsType.captionStrong,
        color = brand.surfacePrimaryBackground,
        modifier = Modifier
            .background(brand.surfacePrimaryText, RoundedCornerShape(brand.radii.sm))
            .padding(horizontal = Spacing.sm, vertical = 2.dp),
    )
}
