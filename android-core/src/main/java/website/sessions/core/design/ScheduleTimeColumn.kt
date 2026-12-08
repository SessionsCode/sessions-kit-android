package website.sessions.core.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The schedule row's time column, matching SessionsDesignSystem's
 * `ScheduleTimeColumn` and `ScheduleTimeLayoutMetrics` on iPhone: 68 at the
 * default text size, growing with it, and the start and end times each held
 * to one line ("12:00 PM" never wraps).
 */
@Composable
fun scheduleTimeColumnWidth(): Dp = 68.sp.toDp()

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
        Text(
            start,
            style = ScheduleTimeStart,
            color = tint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
        if (end != null) {
            Text(
                end,
                style = SessionsType.caption,
                color = brand.surfacePrimaryTextSubdued,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

/** The iPhone's `.subheadline.weight(.bold)`. */
private val ScheduleTimeStart = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold)
