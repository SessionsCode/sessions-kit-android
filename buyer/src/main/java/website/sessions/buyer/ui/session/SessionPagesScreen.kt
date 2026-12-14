package website.sessions.buyer.ui.session

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import website.sessions.buyer.data.ScheduleSession
import website.sessions.buyer.ui.Routes

/**
 * A Schedule's sessions as pages to swipe through, opened on the one tapped: the iPhone apps'
 * session carousel, as Android pages through things — each page is the session's own screen, its
 * bar and Book button with it, and a swipe sideways is the next session in the list. Blueprint and
 * Sessions Go both open their Schedule's rows here.
 */
object SessionPages {
    /** What [open] hands the pages: their ids, and each row's preview for when its page composes. */
    internal class Handed(val ids: List<String>, val previews: Map<String, SessionPreview>)

    private var handed: Pair<String, Handed>? = null

    /**
     * Opens [id]'s page among [rows]: hands the tapped row its preview now, so its first frame
     * draws, and keeps every other row's for when its page composes, so a page swiped to however
     * far away opens on its title and time, and [DetailPreviews]' 32 never overflows.
     */
    fun open(navController: NavController, id: String, rows: List<ScheduleSession>, preview: (ScheduleSession) -> SessionPreview) {
        val previews = rows.associate { it.id.raw to preview(it) }
        previews[id]?.handOff(id)
        val ids = rows.map { it.id.raw }
        handed = id to Handed(ids.ifEmpty { listOf(id) }, previews)
        navController.navigate(Routes.sessionPages(id))
    }

    /** What was handed for [id], once; null after process death, when the page stands alone. */
    internal fun take(id: String): Handed? = handed?.takeIf { it.first == id }?.second.also { handed = null }
}

@Composable
fun SessionPagesScreen(id: String, navController: NavController) {
    val handed = remember(id) { SessionPages.take(id) }
    // Saved with the entry, so the list survives a configuration change.
    val ids = rememberSaveable(id) { ArrayList(handed?.ids ?: listOf(id)) }
    val pager = rememberPagerState(initialPage = ids.indexOf(id).coerceAtLeast(0)) { ids.size }
    HorizontalPager(
        state = pager,
        key = { ids[it] },
        pageSpacing = 8.dp,
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        val pageId = ids[page]
        // Its row's preview, handed just before the page's screen reads it.
        remember(pageId) { handed?.previews?.get(pageId)?.handOff(pageId) }
        SessionDetailScreen(pageId, navController)
    }
}
