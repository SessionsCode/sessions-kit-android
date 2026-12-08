package website.sessions.buyer.ui.widget

import androidx.glance.layout.Row
import androidx.glance.layout.Box
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.Alignment
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.graphics.Color
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.compose.ui.unit.DpSize
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import website.sessions.buyer.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The buyer's next booking, as the Home Screen widget draws it: everything is in hand when the
 * booking lands or the schedule loads, so the widget fetches nothing. iPhone's `NextBooking`.
 */
@Serializable
data class NextBooking(
    val sessionId: String,
    val title: String,
    val businessName: String,
    val placeName: String? = null,
    /** Epoch seconds. */
    val startAt: Long,
    val endAt: Long? = null,
    /** The party's spots on the room's map, in order: "5", or "3", "4", "9". */
    val spots: List<String> = emptyList(),
    val places: Int = 1,
    val confirmationCode: String? = null,
    /** The business's accent and the ink on it (ARGB): the widget wears the business's colour. */
    val accent: Int? = null,
    val onAccent: Int? = null,
) {
    /** When it stops being "next": the end, or an hour after a start with no end. */
    val over: Long get() = endAt ?: (startAt + 60 * 60)
}

/** Where the app leaves its next bookings for the widget: the app's own preferences. */
object NextBookingStore {
    private const val PREFS = "sessions_next_booking"
    private const val KEY = "bookings"
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(NextBooking.serializer())

    fun read(context: Context, now: Long = Instant.now().epochSecond): List<NextBooking> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(emptyList())
            .filter { it.over > now }
            .sortedBy { it.startAt }
    }

    fun write(context: Context, bookings: List<NextBooking>) {
        val now = Instant.now().epochSecond
        val kept = bookings.filter { it.over > now }.sortedBy { it.startAt }.take(8)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, json.encodeToString(serializer, kept))
            .apply()
    }
}

/**
 * What the app tells the widget: a booking landed, one was cancelled, or the schedule was read.
 * Each redraws the widget; a schedule row doesn't know the spots, so they carry over from the
 * booking that left them.
 */
object BookingSurfaces {
    suspend fun booked(context: Context, booking: NextBooking) {
        val rest = NextBookingStore.read(context).filter { it.sessionId != booking.sessionId }
        NextBookingStore.write(context, rest + booking)
        redraw(context)
    }

    suspend fun cancelled(context: Context, sessionId: String) {
        NextBookingStore.write(context, NextBookingStore.read(context).filter { it.sessionId != sessionId })
        redraw(context)
    }

    /**
     * The schedule was read. [replace]: [bookings] is every upcoming place the buyer has — Go's My
     * sessions across businesses, or Blueprint's one business — so it replaces the store and a
     * cancelled place leaves. Otherwise (one business's schedule inside Go) it is merged in by
     * session, keeping the other businesses' bookings.
     */
    suspend fun upcoming(context: Context, bookings: List<NextBooking>, replace: Boolean = true) {
        val stored = NextBookingStore.read(context)
        val known = stored.associateBy { it.sessionId }
        val read = bookings.map { booking ->
            val earlier = known[booking.sessionId] ?: return@map booking
            booking.copy(
                businessName = booking.businessName.ifBlank { earlier.businessName },
                spots = booking.spots.ifEmpty { earlier.spots },
                confirmationCode = booking.confirmationCode ?: earlier.confirmationCode,
                accent = booking.accent ?: earlier.accent,
                onAccent = booking.onAccent ?: earlier.onAccent,
                places = maxOf(booking.places, earlier.places),
            )
        }
        val ids = read.map { it.sessionId }.toSet()
        NextBookingStore.write(context, if (replace) read else stored.filter { it.sessionId !in ids } + read)
        redraw(context)
    }

    /** Signed out: nothing of the account's stays on the Home Screen. */
    suspend fun signedOut(context: Context) {
        NextBookingStore.write(context, emptyList())
        redraw(context)
    }

    /**
     * `--es sessionsDebugLiveSurfaces 1`: a sample class starting in 25 minutes on the widget, so it
     * can be seen and shot without making a booking. Debuggable builds only.
     */
    suspend fun debugSampleIfAsked(context: Context, intent: android.content.Intent?) {
        val debuggable = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!debuggable || intent?.getStringExtra("sessionsDebugLiveSurfaces").isNullOrBlank()) return
        val start = Instant.now().epochSecond + 25 * 60
        booked(
            context.applicationContext,
            NextBooking(
                sessionId = "debug-sample",
                title = "Sunrise Flow",
                businessName = "Harbour Yoga Downtown",
                placeName = "Harbour Street",
                startAt = start,
                endAt = start + 50 * 60,
                spots = listOf("5", "6"),
                places = 2,
                confirmationCode = "75CR-YCXB",
                accent = 0xFFE4402F.toInt(),
                onAccent = 0xFFFFFFFF.toInt(),
            ),
        )
    }

    private suspend fun redraw(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        if (manager.getGlanceIds(NextBookingWidget::class.java).isNotEmpty()) {
            NextBookingWidget().updateAll(context)
        }
    }
}

/** The next booking on the Home Screen: what, when, where and the party's spot. */
class NextBookingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val bookings = NextBookingStore.read(context)
        provideContent {
            GlanceTheme { NextBookingContent(bookings.firstOrNull(), more = (bookings.size - 1).coerceAtLeast(0)) }
        }
    }

    companion object {
        val SMALL = DpSize(110.dp, 110.dp)
        val WIDE = DpSize(250.dp, 110.dp)
    }
}

class NextBookingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextBookingWidget()
}

@Composable
private fun NextBookingContent(booking: NextBooking?, more: Int) {
    val context = LocalContext.current
    val wide = LocalSize.current.width >= NextBookingWidget.WIDE.width
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
    val accent = booking?.accent?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.primary
    val onAccent = booking?.onAccent?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.onPrimary
    Row(
        GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(14.dp)
            .then(if (launch != null) GlanceModifier.clickable(actionStartActivity(launch)) else GlanceModifier),
    ) {
        if (booking == null) {
            Column(GlanceModifier.fillMaxSize()) {
                Text("📅", style = TextStyle(fontSize = 20.sp))
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    context.getString(R.string.widget_next_booking_empty),
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    context.getString(R.string.widget_next_booking_empty_detail),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                )
            }
            return@Row
        }
        val zone = ZoneId.systemDefault()
        val locale = Locale.getDefault()
        val start = Instant.ofEpochSecond(booking.startAt).atZone(zone)
        val today = java.time.LocalDate.now(zone)
        val day = when (start.toLocalDate()) {
            today -> context.getString(R.string.widget_next_booking_today)
            today.plusDays(1) -> context.getString(R.string.widget_next_booking_tomorrow)
            else -> DateTimeFormatter.ofPattern("EEE", locale).format(start)
        }
        val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(start)
        Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // The business's monogram on its accent, where its logo would go.
                Box(
                    GlanceModifier.size(28.dp).background(accent).cornerRadius(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(initials(booking.businessName), style = TextStyle(color = onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                }
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    if (wide) booking.businessName else day,
                    maxLines = 1,
                    style = TextStyle(
                        color = if (wide) GlanceTheme.colors.onSurfaceVariant else accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Spacer(GlanceModifier.defaultWeight())
            Text(
                booking.title,
                maxLines = 2,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = if (wide) 18.sp else 16.sp, fontWeight = FontWeight.Bold),
            )
            Text(
                if (wide) "$day, $time" else time,
                style = TextStyle(color = if (wide) accent else GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Medium),
            )
            if (wide) {
                booking.placeName?.let {
                    Text(it, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
                }
                if (more > 0) {
                    Text(
                        context.resources.getQuantityString(R.plurals.widget_next_booking_more, more, more),
                        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp),
                    )
                }
            } else {
                Spacer(GlanceModifier.height(6.dp))
                spotsLabel(context, booking.spots)?.let { label ->
                    // The spot as a pill in the business's accent: what the buyer looks for at the door.
                    Box(GlanceModifier.background(accent).cornerRadius(50.dp).padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text(label, maxLines = 1, style = TextStyle(color = onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    }
                } ?: booking.placeName?.let {
                    Text(it, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
                }
            }
        }
        if (wide) {
            Spacer(GlanceModifier.width(12.dp))
            // A ticket stub: the spot, large, on the business's colour.
            Column(
                GlanceModifier.width(96.dp).fillMaxHeight().background(accent).cornerRadius(16.dp).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    context.getString(if (booking.spots.size > 1) R.string.widget_next_booking_spots_caps else R.string.widget_next_booking_spot_caps),
                    style = TextStyle(color = onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                )
                Text(
                    booking.spots.joinToString(" · ").ifEmpty { "—" },
                    maxLines = 1,
                    style = TextStyle(color = onAccent, fontSize = if (booking.spots.size > 1) 22.sp else 34.sp, fontWeight = FontWeight.Bold),
                )
                if (booking.places > 1) {
                    Text(
                        context.resources.getQuantityString(R.plurals.widget_next_booking_people, booking.places, booking.places),
                        style = TextStyle(color = onAccent, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    )
                }
            }
        }
    }
}

/** "HY" for "Harbour Yoga Downtown". */
private fun initials(name: String): String =
    name.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "S" }

private fun spotsLabel(context: Context, spots: List<String>): String? = when (spots.size) {
    0 -> null
    1 -> context.getString(R.string.session_booking_spot, spots[0])
    else -> context.getString(R.string.session_booking_spots, spots.joinToString(", "))
}
