package website.sessions.buyer.ui.appointments

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import website.sessions.buyer.R
import website.sessions.buyer.data.BookableActivity
import website.sessions.buyer.data.BookingInstructor
import website.sessions.buyer.data.BookingSlot
import website.sessions.buyer.data.NextStep
import website.sessions.buyer.ui.session.BookedHeadline
import website.sessions.buyer.ui.session.CheckInPlace
import website.sessions.buyer.ui.session.WhatHappensNextTimeline
import website.sessions.buyer.ui.sessions.BookingSummaryCard
import website.sessions.core.design.Avatar
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import website.sessions.core.design.StatusBadge
import website.sessions.core.design.StatusTone
import website.sessions.core.design.initials

// The appointment sheet in the session sheet's design (the web's `AppointmentBookedView`, iPhone's
// `AppointmentBookedViews.swift`): the details step leads with the class booking flow's summary
// card, and the booked step reads like a booked class, on its timeline and check-in place.

/**
 * What the booking is for, leading the details step: the class booking flow's [BookingSummaryCard]
 * — the practitioner's photo with the business's mark on its corner, the service, when, and where
 * with whom.
 */
@Composable
internal fun AppointmentSummaryCard(activity: BookableActivity, whenLabel: String?) {
    val names = activity.practitioners.map { it.name }
    val with = names.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.appointments_summary_with, localizedList(it)) }
    BookingSummaryCard(
        title = activity.name,
        whenLine = whenLabel.orEmpty(),
        place = listOfNotNull(activity.locationName, with).joinToString(" · ").takeIf { it.isNotEmpty() },
        staff = activity.practitioners.map { BookingInstructor(it.name, it.imageUrl) },
        businessName = activity.businessName,
        businessIconUrl = activity.businessIconUrl,
    )
}

/** "A and B", in the person's language where the platform can say it (API 33+). */
private fun localizedList(names: List<String>): String =
    if (Build.VERSION.SDK_INT >= 33) {
        android.icu.text.ListFormatter.getInstance().format(names)
    } else {
        names.joinToString(", ")
    }

/**
 * The booked appointment: the time with its status tag, who it is with, the booking's headline
 * (what paid), then "what happens next" — the confirmation, and the check-in with the address and
 * Open in Maps / Copy address. A request says it waits, and what comes back.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppointmentBookedView(
    activity: BookableActivity,
    slot: BookingSlot?,
    whenLabel: String?,
    requested: Boolean,
    payment: String?,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val copied = stringResource(R.string.appointments_address_copied)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            // Side by side while it fits; the tag wraps under at a large font.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                whenLabel?.let { Text(it, style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued) }
                StatusBadge(
                    stringResource(if (requested) R.string.appointments_status_requested else R.string.appointments_status_booked),
                    if (requested) StatusTone.Accent else StatusTone.Positive,
                )
            }
            if (activity.practitioners.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    activity.practitioners.forEach { person ->
                        Row(
                            Modifier
                                .background(brand.surfaceTertiaryBackground, CircleShape)
                                .padding(start = Spacing.xs, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            Avatar(imageUrl = person.imageUrl, initials = initials(person.name), diameter = 28.dp)
                            Text(person.name, style = SessionsType.caption, color = brand.surfacePrimaryText)
                        }
                    }
                }
            }
        }

        if (requested) {
            // The confirmation's calmer sibling, as the web's `RequestSentMedia`: the medallion leads
            // the headline where a booking would get its check.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                RequestSentMedallion()
                BookedHeadline(title = stringResource(R.string.appointments_requested_title), paymentLine = null)
            }
        } else {
            BookedHeadline(title = stringResource(R.string.appointments_booked_title), paymentLine = payment)
        }

        if (requested) {
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.appointments_next_request_reply),
                    style = SessionsType.rowTitleStrong,
                    color = brand.surfacePrimaryText,
                    modifier = Modifier.semantics { heading() },
                )
                Text(stringResource(R.string.appointments_requested_help), style = SessionsType.rowSubtitle, color = brand.surfacePrimaryTextSubdued)
            }
        } else {
            val steps = buildList {
                add(NextStep.ConfirmationSent())
                slot?.let { add(NextStep.CheckIn(it.startAt, activity.locationName)) }
            }
            val query = activity.locationAddress ?: activity.locationName
            WhatHappensNextTimeline(
                steps,
                zone,
                checkInPlace = query?.let {
                    CheckInPlace(
                        // The place's name where it has no address, as iPhone and the web
                        // draw it, rather than a blank line beside the pin.
                        address = activity.locationAddress ?: activity.locationName,
                        onOpenMaps = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(it)))) }
                        },
                        onCopyAddress = activity.locationAddress?.let { address ->
                            {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText(activity.locationName ?: address, address))
                                // Android 13+ confirms a copy itself.
                                if (Build.VERSION.SDK_INT <= 32) Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                },
            )
        }
    }
}

/**
 * A request waiting on the business: the booked check's round accent medallion at a translucent fill
 * with a faint accent rim, a send mark in the accent's ink in place of the check. It rises into place
 * and the mark drifts up and over, with no ring or burst (the web's `RequestSentMedia`, iPhone's
 * `BookingTimelineStep(requestSent:)`).
 */
@Composable
internal fun RequestSentMedallion(modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        // The system's animator scale (0 with animations off) governs the tween, so reduced motion lands it at once.
        rise.animateTo(1f, tween(durationMillis = 420, delayMillis = 100, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
    }
    Box(
        modifier
            .size(40.dp)
            .graphicsLayer {
                val p = rise.value
                alpha = p
                scaleX = 0.88f + 0.12f * p
                scaleY = 0.88f + 0.12f * p
            }
            .background(brand.accent.copy(alpha = 0.16f), brand.radii.roundShape)
            .border(1.dp, brand.accent.copy(alpha = 0.28f), brand.radii.roundShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.Send,
            contentDescription = null,
            tint = brand.accentText,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    val back = (1f - rise.value) * 3.dp.toPx()
                    translationX = -back
                    translationY = back
                },
        )
    }
}
