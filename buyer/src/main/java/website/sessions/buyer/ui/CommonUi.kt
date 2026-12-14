package website.sessions.buyer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.launch
import website.sessions.buyer.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.ResourceHeader
import website.sessions.core.design.ResourceScaffold
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing

/** Build a [ViewModel] from the manual container with a one-liner. */
@Composable
inline fun <reified VM : ViewModel> rememberViewModel(key: String? = null, crossinline create: () -> VM): VM =
    viewModel(key = key, factory = viewModelFactory { initializer { create() } })

/** Where a screen is drawn, which decides whether [ScreenScaffold] draws its top bar. */
enum class ScreenChrome {
    /** A screen of the app's own: its top app bar. */
    Bar,
    /** Sessions Kit's element inside a host app's screen: the host's bar is the bar. */
    Embedded,
}

/** The chrome [ScreenScaffold] draws below here; Sessions Kit's elements provide [ScreenChrome.Embedded]. */
val LocalScreenChrome = androidx.compose.runtime.compositionLocalOf { ScreenChrome.Bar }

/** Top app bar + brand background, the standard chrome for a tab/detail screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    /** Null while the page loads: the title is a skeleton, never "Loading". */
    title: String?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    /**
     * The bar floats over the content's top with no fill and light icons: a page
     * that opens on a photo running up under it (the session page). The content's
     * padding then leaves the bar's height out, and the page draws under it.
     */
    overPhoto: Boolean = false,
    /** A second, smaller line under the title: the business a screen of the buyer's own is at. */
    subtitle: String? = null,
    /**
     * A resource page (a league, a team, a production): its media, name and
     * identifying line sit in a large header that collapses into the bar on
     * scroll, and [title] is unused. Such a page drops its own body header.
     */
    resource: ResourceHeader? = null,
    /**
     * The business page this screen is in the business's own nav
     * ([website.sessions.buyer.ui.home.BusinessNavPage]). Where the host
     * provides that nav, the bar carries the business's mark and name, which
     * opens it, and the page's heading ([navHeading], else [title]) sits large
     * under the bar, collapsing as the page scrolls — then the title's second
     * line names the page instead.
     */
    navPage: website.sessions.buyer.ui.home.BusinessNavPage? = null,
    /** The page's heading in nav mode, where [title] names something else (Go's account names the business). */
    navHeading: String? = null,
    /** A page whose content leads with a pinned field (Schedule's search): no large heading, the title names the page from the start. */
    namesPageInBar: Boolean = false,
    /**
     * In nav mode, the nav menu's current page picked again: the bar's heading
     * comes back out on its own, and the page scrolls its content to the top.
     */
    onNavReselect: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val nav = website.sessions.buyer.ui.home.LocalBusinessNav.current
    if (navPage != null && nav != null && resource == null && LocalScreenChrome.current == ScreenChrome.Bar && !overPhoto) {
        BusinessNavScaffold(
            page = navPage,
            heading = navHeading ?: title,
            modifier = modifier,
            onBack = onBack,
            actions = actions,
            namesPageInBar = namesPageInBar,
            onReselect = onNavReselect,
            content = content,
        )
        return
    }
    if (resource != null) {
        ResourceScaffold(
            header = resource,
            modifier = modifier,
            onBack = onBack,
            backLabel = stringResource(R.string.common_back),
            actions = { actions() },
            content = content,
        )
        return
    }
    // Sessions Kit's elements sit in the host's own screen, under the host's
    // own top bar: no second bar, only the screen's actions (a place
    // switcher) at the end of a row of their own.
    if (LocalScreenChrome.current == ScreenChrome.Embedded && resource == null) {
        androidx.compose.foundation.layout.Column(modifier.fillMaxSize().background(brand.surfaceSecondaryBackground)) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.xs),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides brand.accentText,
                ) { actions() }
            }
            Box(Modifier.weight(1f)) { content(PaddingValues()) }
        }
        return
    }
    val barFill by androidx.compose.animation.animateColorAsState(
        if (overPhoto) androidx.compose.ui.graphics.Color.Transparent else brand.surfaceSecondaryBackground,
        label = "barFill",
    )
    val onBar = if (overPhoto) androidx.compose.ui.graphics.Color.White else brand.surfacePrimaryText
    // Light status bar icons over the photo's dark top fade.
    if (overPhoto) website.sessions.core.design.SystemBarIcons(darkBackground = true)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = brand.surfaceSecondaryBackground,
        // Outer tab Scaffold already consumes system insets via the padding it
        // hands the NavHost, so this nested Scaffold must not consume them again.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                // One line: a long business name ends in an ellipsis rather
                // than wrapping when actions (a place switcher) need the room.
                title = {
                    if (title == null) {
                        website.sessions.core.design.SkeletonText(characters = 14, style = SessionsType.sectionTitle)
                    } else if (subtitle.isNullOrBlank()) {
                        Text(title, style = SessionsType.sectionTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        androidx.compose.foundation.layout.Column {
                            Text(title, style = SessionsType.sectionTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                subtitle,
                                style = SessionsType.caption,
                                color = if (overPhoto) onBar else brand.surfacePrimaryTextSubdued,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = if (overPhoto) Modifier.overPhotoButton() else Modifier) {
                            website.sessions.core.design.SessionsBackIcon(stringResource(R.string.common_back))
                        }
                    }
                },
                actions = { actions() },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = barFill,
                    titleContentColor = onBar,
                    navigationIconContentColor = onBar,
                    actionIconContentColor = if (overPhoto) onBar else brand.accentText,
                ),
            )
        },
        content = { padding ->
            // Over a photo the bar takes no room: the page runs up under it.
            content(if (overPhoto) PaddingValues(bottom = padding.calculateBottomPadding()) else padding)
        },
    )
}

/**
 * An icon button sitting on a photo: a round backing that reads on any picture, as iOS's material
 * does — dark enough for a bright photo, with a light rim that still shows on a dark poster.
 */
fun Modifier.overPhotoButton(): Modifier = this
    .padding(4.dp)
    .clip(androidx.compose.foundation.shape.CircleShape)
    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f))
    .border(
        androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.28f)),
        androidx.compose.foundation.shape.CircleShape,
    )

/**
 * A screen's primary action pinned under its scrolling content — the session
 * sheet's Book bar: a full-width button on the screen's own background. Put it
 * after a `weight(1f)` scroll column.
 */
@Composable
fun PinnedActionBar(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val brand = LocalBrandTheme.current
    Box(
        modifier
            .fillMaxWidth()
            .background(brand.surfaceSecondaryBackground)
            .padding(horizontal = Spacing.lg)
            .padding(top = Spacing.sm, bottom = Spacing.md),
        content = content,
    )
}

/**
 * A page of the business's own nav: Material's two-row collapsing top app
 * bar. Its top row holds back, the business's title (mark, name and chevron,
 * which opens the nav) and at most one action; under it the page's heading
 * sits large and collapses as the page scrolls (`exitUntilCollapsed`). Once
 * it has gone, the title's second line names the page, risen in under the
 * name. iOS's `businessNavTitle`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BusinessNavScaffold(
    page: website.sessions.buyer.ui.home.BusinessNavPage,
    heading: String?,
    modifier: Modifier,
    onBack: (() -> Unit)?,
    actions: @Composable () -> Unit,
    namesPageInBar: Boolean,
    onReselect: (() -> Unit)?,
    content: @Composable (PaddingValues) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val nav = website.sessions.buyer.ui.home.LocalBusinessNav.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val state = scrollBehavior.state
    // The heading has gone under the bar: the title takes the page's name.
    val headingGone by androidx.compose.runtime.remember(state) {
        androidx.compose.runtime.derivedStateOf { state.heightOffsetLimit < 0f && state.collapsedFraction > 0.85f }
    }
    // An app's own tab page names itself beside the mark (its words come and
    // go with `showsName`), so it holds the heading through the words' exit.
    val subtitle = heading?.takeIf { namesPageInBar || headingGone || nav?.markOnlyUnderLargeTitle == true }
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .then(if (namesPageInBar) Modifier else Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)),
        containerColor = brand.surfaceSecondaryBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            androidx.compose.foundation.layout.Column(Modifier.background(brand.surfaceSecondaryBackground)) {
                TopAppBar(
                    title = {
                        website.sessions.buyer.ui.home.BusinessNavTitle(
                            current = page,
                            subtitle = subtitle,
                            // An app's own tab page: the mark alone until its heading goes.
                            showsName = website.sessions.buyer.ui.home.showsNavName(nav, namesPageInBar, headingGone),
                            onReselect = onReselect?.let { scrollPage ->
                                {
                                    // The heading slides back out as the page glides to its top.
                                    scope.launch {
                                        androidx.compose.animation.core.animate(state.heightOffset, 0f) { value, _ -> state.heightOffset = value }
                                    }
                                    scrollPage()
                                }
                            },
                        )
                    },
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                website.sessions.core.design.SessionsBackIcon(stringResource(R.string.common_back))
                            }
                        }
                    },
                    actions = { actions() },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = brand.surfaceSecondaryBackground,
                        titleContentColor = brand.surfacePrimaryText,
                        navigationIconContentColor = brand.surfacePrimaryText,
                        actionIconContentColor = brand.accentText,
                    ),
                )
                if (!namesPageInBar && heading != null) {
                    website.sessions.buyer.ui.home.CollapsingHeading(
                        heading = heading,
                        offset = { state.heightOffset },
                        onMeasured = { height -> if (state.heightOffsetLimit != -height) state.heightOffsetLimit = -height },
                    )
                }
            }
        },
        content = content,
    )
}
