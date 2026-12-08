package website.sessions.buyer.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsMotion
import website.sessions.core.design.SessionsType
import website.sessions.core.design.SkeletonText
import website.sessions.core.design.initials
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
 * host's [actions] (Go's favourite heart, About, account). Over the cover it
 * is transparent on a scrim of the brand's background colour, strongest at
 * the top and fading into the photo, so its icons and title keep their
 * contrast on any cover; once the cover has scrolled away ([solid]) it fills
 * with the brand's surface, as a scrolled Material bar does.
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
        // The scrim the transparent bar rests on over the cover, reaching a
        // little below it so the photo eases in.
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = 1f - progress }
                .background(
                    Brush.verticalGradient(
                        0f to brand.surfaceSecondaryBackground.copy(alpha = 0.9f),
                        0.7f to brand.surfaceSecondaryBackground.copy(alpha = 0.7f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(imageUrl = iconUrl, initials = initials(name.orEmpty()), diameter = 32.dp, brandFill = true, rounded = true)
                    Spacer(Modifier.width(12.dp))
                    if (name == null) {
                        SkeletonText(characters = 14, style = SessionsType.rowTitleStrong)
                    } else {
                        Text(
                            name,
                            style = SessionsType.rowTitleStrong,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                }
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                }
            },
            actions = actions,
            windowInsets = WindowInsets(top = statusBarInset),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = brand.surfacePrimaryBackground.copy(alpha = progress),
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
