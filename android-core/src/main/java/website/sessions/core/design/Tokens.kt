package website.sessions.core.design

import androidx.compose.ui.unit.dp

/** Spacing scale, 1:1 with `SessionsSpacing` (points → dp). */
object Spacing {
    /** Between two lines of one compact label (a title over its detail in a fixed-height row). */
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

// Corner radii are not here: they follow the business's brand, so they live on
// `BrandTheme.radii` (see `BrandRadii`) and are read through `LocalBrandTheme`.
