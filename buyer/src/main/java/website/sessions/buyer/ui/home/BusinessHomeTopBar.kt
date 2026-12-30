package website.sessions.buyer.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.buyer.ui.overPhotoButton
import website.sessions.core.design.Spacing
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.rememberReduceMotion

/** The brand top bar's measures, shared by the hosts that lay it over a cover. */
object BusinessHomeTopBarDefaults {
    /** Material's small top app bar. */
    val Height: Dp = 64.dp

    /** The room the bar takes over the page's top, under the status bar: what a cover running under it keeps clear. */
    val CoverInset: Dp = Height
}

/**
 * The business home's top bar: Material's own top app bar, carrying the
 * business's mark and name as its title — never "Home" — with back and the
 * host's [actions]. Over the cover ([solid] false) it is clear, with only a
 * soft wash of the brand's background behind the status bar, so the photo
 * runs clean up to the top and the back button sits on its own dark round
 * backing; once the page's profile header has scrolled under it, it fills
 * with the brand's surface, as a scrolled Material bar does.
 *
 * The title opens the business's nav where the host provides one
 * ([LocalBusinessNav]). [titleShown] keeps it out of the bar while the
 * profile header names the page, and brings it in (springy, from the bar's
 * start edge) once the header's name has gone under the bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessHomeTopBar(
    /** Null while the business loads: the title is a skeleton, never "Loading". */
    name: String?,
    iconUrl: String?,
    solid: Boolean,
    modifier: Modifier = Modifier,
    /** The status bar's height when the page runs under it ([UnderStatusBar]). */
    statusBarInset: Dp = 0.dp,
    onBack: (() -> Unit)? = null,
    /** Whether the bar carries the business's title (the profile header's name has scrolled under it). */
    titleShown: Boolean = true,
    /** Picking Home again in the title's menu: back up to the header. */
    onReselect: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val brand = LocalBrandTheme.current
    val reduceMotion = rememberReduceMotion()
    val progress by animateFloatAsState(
        if (solid) 1f else 0f,
        tween(if (reduceMotion) SessionsMotion.REDUCED_MS else SessionsMotion.SWAP_MS + 60),
        label = "home-bar-solid",
    )
    Box(modifier.fillMaxWidth()) {
        // Over the cover, just the status bar's strip, so the clock reads on any photo.
        Box(
            Modifier
                .fillMaxWidth()
                .height(statusBarInset + Spacing.md)
                .graphicsLayer { alpha = 1f - progress }
                .background(
                    Brush.verticalGradient(
                        0f to brand.surfaceSecondaryBackground.copy(alpha = 0.72f),
                        0.6f to brand.surfaceSecondaryBackground.copy(alpha = 0.45f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        TopAppBar(
            title = {
                BusinessNavTitle(
                    current = BusinessNavPage.Home,
                    fallbackName = name,
                    fallbackIconUrl = iconUrl,
                    enabled = titleShown,
                    onReselect = onReselect,
                    modifier = Modifier.businessBarTitleReveal(titleShown),
                )
            },
            navigationIcon = {
                if (onBack != null) {
                    val overCover = progress < 0.5f
                    IconButton(onClick = onBack, modifier = if (overCover) Modifier.overPhotoButton() else Modifier) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = if (overCover) Color.White else brand.surfacePrimaryText,
                        )
                    }
                }
            },
            actions = actions,
            // The status bar's height as padding, not as `windowInsets`: the app's NavHost consumes
            // the system bars it pads for, and a TopAppBar's insets subtract what an ancestor
            // consumed, so `WindowInsets(top = …)` came to nothing and the bar sat under the clock.
            // The container is painted behind the padding, so it still runs up under the clock.
            windowInsets = WindowInsets(0, 0, 0, 0),
            modifier = Modifier
                .background(brand.surfacePrimaryBackground.copy(alpha = progress))
                .padding(top = statusBarInset),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = brand.surfacePrimaryText,
                navigationIconContentColor = brand.surfacePrimaryText,
                actionIconContentColor = brand.surfacePrimaryText,
            ),
        )
        // A scrolled bar's hairline.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .graphicsLayer { alpha = progress }
                .background(brand.surfacePrimaryBorder.copy(alpha = 0.6f)),
        )
    }
}

/**
 * Whether the page's leading cover (its first row) has scrolled up under the
 * bar: the bar turns solid once less of it shows than the bar covers.
 */
@Composable
fun rememberCoverScrolledAway(listState: LazyListState, statusBarInset: Dp = 0.dp): State<Boolean> {
    val barPx = with(LocalDensity.current) { (BusinessHomeTopBarDefaults.CoverInset + statusBarInset).toPx() }
    return remember(listState, barPx) {
        derivedStateOf {
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull() ?: return@derivedStateOf false
            first.index > 0 || first.offset + first.size <= barPx
        }
    }
}

/**
 * Lays [content] out from the very top of the screen, under the status bar,
 * though the app shell's scaffold pads its screens below it: the business
 * home's cover runs edge to edge, as it does on iPhone and the web. [content]
 * gets the status bar's height, to keep the bar and the cover's text clear
 * of it (pass it to [BusinessHomeTopBar] and add it to the cover's inset).
 */
@Composable
fun UnderStatusBar(modifier: Modifier = Modifier, content: @Composable (statusBarInset: Dp) -> Unit) {
    val density = LocalDensity.current
    val topPx = WindowInsets.statusBars.getTop(density)
    Box(
        modifier.layout { measurable, constraints ->
            val extended = if (constraints.hasBoundedHeight) {
                constraints.copy(minHeight = constraints.minHeight + topPx, maxHeight = constraints.maxHeight + topPx)
            } else {
                constraints
            }
            val placeable = measurable.measure(extended)
            layout(placeable.width, (placeable.height - topPx).coerceAtLeast(0)) { placeable.place(0, -topPx) }
        },
    ) {
        content(with(density) { topPx.toDp() })
    }
}
