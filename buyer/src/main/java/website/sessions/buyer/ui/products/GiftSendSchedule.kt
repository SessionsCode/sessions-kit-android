package website.sessions.buyer.ui.products

import android.icu.text.TimeZoneNames
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsCard
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.sessionsEnter
import website.sessions.core.design.sessionsExit
import website.sessions.buyer.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

/** When a gift's email goes out: the web's "Send now" / "Schedule" choice. */
object GiftSchedule {
    /** How far ahead a send can be scheduled. */
    const val MAX_DAYS_AHEAD = 365L

    /** The pick a first "Schedule" starts on: tomorrow at 09:00 local. */
    fun defaultSendAt(today: LocalDate = LocalDate.now()): LocalDateTime = today.plusDays(1).atTime(9, 0)

    /** The earliest pick: now, rounded up to the next five minutes. */
    fun earliest(now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        val minute = now.withSecond(0).withNano(0)
        return if (minute.minute % 5 == 0 && minute == now) minute else minute.plusMinutes((5 - minute.minute % 5).toLong())
    }

    /** [pick], moved to [earliest] when it is in the past: a scheduled send can't be. */
    fun clamp(pick: LocalDateTime, now: LocalDateTime = LocalDateTime.now()): LocalDateTime =
        earliest(now).let { if (pick.isBefore(it)) it else pick }

    /** The instant a local pick names, in the device's zone. */
    fun instant(sendAt: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Instant = sendAt.atZone(zone).toInstant()

    /** "Oct 21, 2026, 9:00 AM": medium date, short time, in the device's zone. */
    fun format(instant: Instant, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
            .withZone(ZoneId.systemDefault())
            .format(instant)

    /** The device zone's generic name ("Eastern Time"), falling back to java.time's. */
    fun zoneName(locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
        runCatching {
            TimeZoneNames.getInstance(locale).getDisplayName(zone.id, TimeZoneNames.NameType.LONG_GENERIC, Date().time)
        }.getOrNull() ?: zone.getDisplayName(TextStyle.FULL, locale)
}

/**
 * Under a gift's recipient: "Send now" or "Schedule", and when scheduled the
 * date and time the email goes out, with the zone it's read in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GiftSendScheduleField(
    scheduled: Boolean,
    onScheduledChange: (Boolean) -> Unit,
    sendAt: LocalDateTime?,
    onSendAtChange: (LocalDateTime) -> Unit,
) {
    val brand = LocalBrandTheme.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(false, true).forEachIndexed { index, option ->
                SegmentedButton(
                    selected = scheduled == option,
                    onClick = {
                        if (option) onSendAtChange(GiftSchedule.clamp(sendAt ?: GiftSchedule.defaultSendAt()))
                        onScheduledChange(option)
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                ) {
                    Text(stringResource(if (option) R.string.commerce_gift_schedule else R.string.commerce_gift_sendNow))
                }
            }
        }
        AnimatedVisibility(visible = scheduled && sendAt != null, enter = sessionsEnter(), exit = sessionsExit()) {
            val pick = sendAt ?: GiftSchedule.defaultSendAt()
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(stringResource(R.string.commerce_gift_sendAt), style = SessionsType.rowTitleStrong, color = brand.surfacePrimaryText)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(onClick = { pickingDate = true }, modifier = Modifier.weight(1f)) {
                        Text(pick.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)), color = brand.accentText)
                    }
                    OutlinedButton(onClick = { pickingTime = true }, modifier = Modifier.weight(1f)) {
                        Text(pick.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)), color = brand.accentText)
                    }
                }
                Text(
                    stringResource(R.string.commerce_gift_timeZone, GiftSchedule.zoneName(locale)),
                    style = SessionsType.caption,
                    color = brand.surfacePrimaryTextSubdued,
                )
            }
        }
    }

    val pick = sendAt ?: GiftSchedule.defaultSendAt()
    if (pickingDate) {
        // The Material picker works in UTC midnights; map the local date through it.
        val today = LocalDate.now()
        val last = today.plusDays(GiftSchedule.MAX_DAYS_AHEAD)
        val state = rememberDatePickerState(
            initialSelectedDateMillis = pick.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            yearRange = today.year..last.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val day = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !day.isBefore(today) && !day.isAfter(last)
                }
                override fun isSelectableYear(year: Int) = year in today.year..last.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onSendAtChange(GiftSchedule.clamp(pick.with(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())))
                    }
                    pickingDate = false
                }) { Text(stringResource(R.string.common_done), color = brand.accentText) }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) { Text(stringResource(R.string.common_cancel), color = brand.accentText) }
            },
        ) { DatePicker(state) }
    }
    if (pickingTime) {
        val state = rememberTimePickerState(initialHour = pick.hour, initialMinute = pick.minute)
        Dialog(onDismissRequest = { pickingTime = false }) {
            SessionsCard {
                Column(horizontalAlignment = Alignment.End) {
                    TimePicker(state)
                    Row {
                        TextButton(onClick = { pickingTime = false }) { Text(stringResource(R.string.common_cancel), color = brand.accentText) }
                        TextButton(onClick = {
                            onSendAtChange(GiftSchedule.clamp(pick.with(LocalTime.of(state.hour, state.minute))))
                            pickingTime = false
                        }) { Text(stringResource(R.string.common_done), color = brand.accentText) }
                    }
                }
            }
        }
    }
}
