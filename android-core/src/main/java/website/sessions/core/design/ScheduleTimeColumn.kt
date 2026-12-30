package website.sessions.core.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The schedule row's time column, matching SessionsDesignSystem's
 * `ScheduleTimeColumn` and `ScheduleTimeLayoutMetrics` on iPhone: 68 at the
 * default text size, growing with it, and the start and end times each held
 * to one line ("12:00 PM" never wraps).
 *
 * It grows by the start time's own text size, not by `68.sp`: Android scales
 * fonts non-linearly (a large size grows less than a small one), so at 200%
 * a 68sp width grew about half as much as the 15sp time inside it and cut
 * "6:00 PM" to "6:00 P".
 */
@Composable
fun scheduleTimeColumnWidth(): Dp = ScheduleTimeStart.fontSize.toDp() * (68f / 15f)

/** The start time in the subheadline's bold, the end time as a caption. */
@Composable
fun ScheduleTimeColumn(
    start: String,
    end: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalBrandTheme.current.accent,
) {
    val brand = LocalBrandTheme.current
    Column(modifier.width(scheduleTimeColumnWidth()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // Each shrinks a little (to 3/4, iPhone's `minimumScaleFactor(0.75)`) before it would be
        // cut: "11:00 a.m." in Spanish is wider than the column at any size.
        AutoShrinkText(start, ScheduleTimeStart, tint, minScale = TimeMinScale)
        if (end != null) {
            AutoShrinkText(end, SessionsType.caption, brand.surfacePrimaryTextSubdued, minScale = TimeMinScale)
        }
    }
}

private const val TimeMinScale = 0.75f

/** The iPhone's `.subheadline.weight(.bold)`. */
private val ScheduleTimeStart = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold)
