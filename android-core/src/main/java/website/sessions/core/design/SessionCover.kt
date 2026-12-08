package website.sessions.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * The prominent header a session page leads with when the session is more
 * than a booking — the web's `Page` cover (`cover` + `coverContent` and its
 * kicker, title, meta and trailing slots) and iOS's `SessionCover`. A [paint]
 * (a team split, the Polls coral) fills the block, a scrim rising from its
 * foot keeps white type legible, and everything on it reads white.
 *
 * Every slot is optional: [figure] is the cover's own picture of what the
 * session is (a fixture's matchup, a poll's going faces), and the words sit
 * under it — an optional leading [mark], the [kicker] over the [title] over
 * the [meta], and [trailing] content at the end of that row.
 */
@Composable
fun SessionCover(
    paint: Brush,
    modifier: Modifier = Modifier,
    kicker: String? = null,
    title: String? = null,
    meta: String? = null,
    mark: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    figure: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(paint),
    ) {
        Box(Modifier.matchParentSize().background(SessionCoverScrim))
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                figure?.invoke()
                val words = kicker != null || title != null || meta != null
                if (words || mark != null || trailing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        mark?.invoke()
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            kicker?.let { Text(it, style = SessionsType.captionStrong, color = Color.White.copy(alpha = 0.86f)) }
                            title?.let { Text(it, style = SessionsType.sectionTitle, color = Color.White, modifier = Modifier.semantics { heading() }) }
                            meta?.let { Text(it, style = SessionsType.caption, color = Color.White.copy(alpha = 0.86f)) }
                        }
                        trailing?.invoke()
                    }
                }
            }
        }
    }
}

/** The legibility scrim every native cover lays over its paint, the web cover's `.Scrim`. */
val SessionCoverScrim: Brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.42f)))

/** A status chip printed on a cover ("Final", "Up next"): white on a dark capsule. */
@Composable
fun SessionCoverChip(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = SessionsType.captionStrong,
        color = Color.White,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
    )
}

/**
 * Two sides' colours facing each other: the home colour holds the leading
 * fifth, the away colour the trailing fifth, blending across the middle. The
 * one team-v-team paint every big matchup draws — a fixture's cover at full
 * strength, its card as a light tint — mirroring the web's
 * `linear-gradient(in oklab 100deg, home 0 22%, away 78% 100%)` and iOS's
 * `TeamVersusGradient`.
 */
fun teamVersusBrush(home: Color, away: Color): Brush = Brush.linearGradient(
    0f to home,
    0.22f to home,
    0.78f to away,
    1f to away,
    start = androidx.compose.ui.geometry.Offset(0f, 0f),
    end = androidx.compose.ui.geometry.Offset(Float.POSITIVE_INFINITY, 0f),
)
