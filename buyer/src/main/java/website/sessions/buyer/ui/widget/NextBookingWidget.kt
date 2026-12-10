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
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import website.sessions.core.util.rethrowIfCancellation
import java.io.ByteArrayOutputStream
import androidx.glance.ColorFilter
import website.sessions.core.design.sessionsMarkBitmap
import java.net.HttpURLConnection
import java.net.URL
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
    /** The business's icon as a small PNG, Base64: a widget can't load a remote image. */
    val icon: String? = null,
) {
    /** When it stops being "next": the end, or an hour after a start with no end. */
    val over: Long get() = endAt ?: (startAt + 60 * 60)

    fun iconBitmap(): Bitmap? = decodeIcon(icon)
}

private fun decodeIcon(icon: String?): Bitmap? = icon?.let {
    runCatching { Base64.decode(it, Base64.DEFAULT).let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } }.getOrNull()
}

/**
 * The app's own business, in a white-label app (Blueprint), which is one business throughout: what
 * the widget wears with nothing booked, and on a booking that carries no colour of its own. Sessions
 * Go, which spans businesses, keeps none. iPhone's `LiveSurfaceBrand`.
 */
@Serializable
data class WidgetBrand(
    val name: String,
    val handle: String? = null,
    /** ARGB. */
    val accent: Int? = null,
    val onAccent: Int? = null,
    /** The business's icon as a small PNG, Base64: a widget can't load a remote image. */
    val icon: String? = null,
) {
    fun iconBitmap(): Bitmap? = decodeIcon(icon)
}

/** Where the app leaves its next bookings for the widget: the app's own preferences. */
object NextBookingStore {
    private const val PREFS = "sessions_next_booking"
    private const val KEY = "bookings"
    private const val BRAND = "brand"
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(NextBooking.serializer())

    /** The app's own business ([WidgetBrand]); null in Sessions Go. */
    fun brand(context: Context): WidgetBrand? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(BRAND, null) ?: return null
        return runCatching { json.decodeFromString(WidgetBrand.serializer(), raw) }.getOrNull()
    }

    /** Keeps the app's business; false when nothing changed. */
    fun writeBrand(context: Context, brand: WidgetBrand): Boolean {
        if (brand == brand(context)) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(BRAND, json.encodeToString(WidgetBrand.serializer(), brand))
            .apply()
        return true
    }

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
        // The business's icon, from another of its bookings, until My sessions brings its own.
        val icon = booking.icon ?: rest.firstOrNull { it.businessName == booking.businessName && it.icon != null }?.icon
        NextBookingStore.write(context, rest + booking.copy(icon = icon))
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
    suspend fun upcoming(
        context: Context,
        bookings: List<NextBooking>,
        replace: Boolean = true,
        /** Each booking's business's icon, by session id: fetched once, then kept on the booking. */
        iconUrls: Map<String, String> = emptyMap(),
    ) {
        val stored = NextBookingStore.read(context)
        val known = stored.associateBy { it.sessionId }
        val keptIcons = stored.filter { it.icon != null }.associate { it.businessName to it.icon }
        val read = bookings.map { booking ->
            val earlier = known[booking.sessionId]
                ?: return@map booking.copy(icon = booking.icon ?: keptIcons[booking.businessName])
            booking.copy(
                businessName = booking.businessName.ifBlank { earlier.businessName },
                spots = booking.spots.ifEmpty { earlier.spots },
                confirmationCode = booking.confirmationCode ?: earlier.confirmationCode,
                accent = booking.accent ?: earlier.accent,
                onAccent = booking.onAccent ?: earlier.onAccent,
                places = maxOf(booking.places, earlier.places),
                icon = booking.icon ?: earlier.icon ?: keptIcons[booking.businessName],
            )
        }
        val ids = read.map { it.sessionId }.toSet()
        NextBookingStore.write(context, if (replace) read else stored.filter { it.sessionId !in ids } + read)
        redraw(context)
        // Then the icons not yet kept, one fetch per business, and a second redraw with them.
        val missing = read.filter { it.icon == null }.mapNotNull { booking -> iconUrls[booking.sessionId]?.let { booking.sessionId to it } }.toMap()
        if (missing.isEmpty()) return
        val fetched = missing.values.distinct().associateWith { fetchIcon(it) }.filterValues { it != null }
        if (fetched.isEmpty()) return
        NextBookingStore.write(
            context,
            NextBookingStore.read(context).map { booking ->
                if (booking.icon != null) booking else booking.copy(icon = missing[booking.sessionId]?.let { fetched[it] })
            },
        )
        redraw(context)
    }

    /**
     * A white-label app's business, as its chrome loaded: what the widget wears with nothing booked,
     * and on a booking read off the schedule. The icon is fetched first, so the widget redraws once.
     */
    suspend fun appBrand(context: Context, name: String, handle: String, accent: Int, onAccent: Int, iconUrl: String?) {
        val fetched = iconUrl?.let { fetchIcon(it) }
        // Offline, the icon kept last time stands in for the same business's.
        val kept = NextBookingStore.brand(context)
        val icon = fetched ?: kept?.icon?.takeIf { iconUrl != null && kept.handle == handle }
        if (NextBookingStore.writeBrand(context, WidgetBrand(name, handle, accent, onAccent, icon))) redraw(context)
    }

    /** The icon at [url], shrunk to [ICON_PIXELS] on a side and kept as a Base64 PNG. */
    private suspend fun fetchIcon(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = (URL(url).openConnection() as HttpURLConnection).run {
                connectTimeout = 10_000
                readTimeout = 10_000
                try {
                    if (responseCode !in 200..299) return@runCatching null
                    inputStream.use { it.readBytes() }
                } finally {
                    disconnect()
                }
            }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
            val scaled = Bitmap.createScaledBitmap(bitmap, ICON_PIXELS, ICON_PIXELS * bitmap.height / bitmap.width.coerceAtLeast(1), true)
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.onFailure { it.rethrowIfCancellation() }.getOrNull()
    }

    private const val ICON_PIXELS = 132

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
        // Two more after it, for the 4 × 4 widget's list.
        listOf("Power Vinyasa" to 26L, "Yin & Restore" to 74L).forEachIndexed { index, (title, hours) ->
            val later = Instant.now().epochSecond + hours * 60 * 60
            booked(
                context.applicationContext,
                NextBooking(sessionId = "debug-sample-${index + 2}", title = title, businessName = "Harbour Yoga Downtown", placeName = "Harbour Street", startAt = later, endAt = later + 60 * 60),
            )
        }
        // Icons copied into the app's files (`run-as`, debug-icons/<business>.png) stand in for fetched ones.
        val icons = java.io.File(context.filesDir, "debug-icons")
        fun debugIcon(business: String): String? = java.io.File(icons, "$business.png").takeIf { it.exists() }?.readBytes()?.let {
            val bitmap = BitmapFactory.decodeByteArray(it, 0, it.size) ?: return@let null
            val out = ByteArrayOutputStream()
            Bitmap.createScaledBitmap(bitmap, ICON_PIXELS, ICON_PIXELS, true).compress(Bitmap.CompressFormat.PNG, 100, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
        // `--es sessionsDebugLiveSurfaces mixed`: the second booking at another business, for Go's
        // two-business layouts.
        if (intent?.getStringExtra("sessionsDebugLiveSurfaces") == "mixed") {
            val later = Instant.now().epochSecond + 20 * 60 * 60
            booked(
                context.applicationContext,
                NextBooking(
                    sessionId = "debug-sample-other",
                    title = "Full Body TREMBLE",
                    businessName = "TREMBLE Ottawa",
                    placeName = "Main Room",
                    startAt = later,
                    endAt = later + 50 * 60,
                    spots = listOf("6"),
                    accent = 0xFFD50000.toInt(),
                    onAccent = 0xFFFFFFFF.toInt(),
                    icon = debugIcon("TREMBLE Ottawa"),
                ),
            )
        }
        debugIcon("Harbour Yoga Downtown")?.let { icon ->
            NextBookingStore.write(context, NextBookingStore.read(context).map { if (it.businessName == "Harbour Yoga Downtown") it.copy(icon = icon) else it })
            redraw(context)
        }
    }

    /**
     * Bumps each widget's [NextBookingWidget.VERSION] before updating it: a widget whose Glance
     * session is still running only recomposes on `update`, so the stores are read in composition,
     * keyed on the version, rather than once when the session starts.
     */
    private suspend fun redraw(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        val ids = manager.getGlanceIds(NextBookingWidget::class.java)
        if (ids.isEmpty()) return
        ids.forEach { id ->
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
                prefs.toMutablePreferences().apply { this[NextBookingWidget.VERSION] = (this[NextBookingWidget.VERSION] ?: 0) + 1 }
            }
        }
        NextBookingWidget().updateAll(context)
    }
}

/** The next booking on the Home Screen: what, when, where and the party's spot. */
class NextBookingWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, LARGE))
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            // Read again whenever the app bumps the version (see BookingSurfaces.redraw).
            val version = currentState<Preferences>()[VERSION] ?: 0
            val bookings = remember(version) { NextBookingStore.read(context) }
            val brand = remember(version) { NextBookingStore.brand(context) }
            val icon = remember(brand) { brand?.iconBitmap() }
            // Sessions Go's: see `next_booking_widget_sessions`.
            val sessions = brand == null && context.resources.getBoolean(R.bool.next_booking_widget_sessions)
            val lanes = remember(sessions) { if (sessions) sessionsMarkBitmap(48, field = false) else null }
            GlanceTheme {
                val size = LocalSize.current
                val wide = size.width >= WIDE.width
                val next = bookings.firstOrNull()
                val second = bookings.getOrNull(1)
                when {
                    next == null && sessions -> SessionsEmpty(roomy = wide)
                    size.height >= LARGE.height && wide -> LargeContent(bookings, brand, icon, lanes)
                    // Go, the next two at different businesses: each on its own business's card.
                    wide && lanes != null && next != null && second != null && second.businessName != next.businessName ->
                        PairContent(next, second, lanes)
                    else -> NextBookingContent(next, more = (bookings.size - 1).coerceAtLeast(0), brand = brand, icon = icon, signature = lanes)
                }
            }
        }
    }

    companion object {
        val SMALL = DpSize(110.dp, 110.dp)
        val WIDE = DpSize(250.dp, 110.dp)
        /** 4 × 4: the next booking, then the ones after it. */
        val LARGE = DpSize(250.dp, 250.dp)
        /** Bumped by each redraw, so a running session reads the stores again. */
        val VERSION = intPreferencesKey("version")
    }
}

class NextBookingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextBookingWidget()
}

@Composable
private fun NextBookingContent(booking: NextBooking?, more: Int, brand: WidgetBrand?, icon: Bitmap?, signature: Bitmap? = null) {
    val context = LocalContext.current
    val wide = LocalSize.current.width >= NextBookingWidget.WIDE.width
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
    val accent = (booking?.accent ?: brand?.accent)?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.primary
    val onAccent = (booking?.onAccent ?: brand?.onAccent)?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.onPrimary
    if (booking == null && brand != null) {
        BrandedEmpty(brand, icon, roomy = wide)
        return
    }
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
                // The business's icon where the booking or the app has it; else its monogram on its accent.
                BusinessTile(booking.businessName, remember(booking.icon) { booking.iconBitmap() } ?: icon, accent, onAccent, 28)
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
            signature?.let {
                Spacer(GlanceModifier.height(6.dp))
                SessionsSignature(it)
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

/** The business's icon where the app has it, else its monogram on its accent. */
@Composable
private fun BusinessTile(name: String, icon: Bitmap?, accent: ColorProvider, onAccent: ColorProvider, size: Int) {
    if (icon != null) {
        Image(
            ImageProvider(icon),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.size(size.dp).cornerRadius((size * 0.28f).dp),
        )
    } else {
        Box(
            GlanceModifier.size(size.dp).background(accent).cornerRadius((size * 0.28f).dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(initials(name), style = TextStyle(color = onAccent, fontSize = (size * 0.42f).sp, fontWeight = FontWeight.Bold))
        }
    }
}

/**
 * Nothing booked, in a white-label app: the card in the business's accent with its icon, as a
 * booking would wear them, and its name beside the icon where there's room.
 */
@Composable
private fun BrandedEmpty(brand: WidgetBrand, icon: Bitmap?, roomy: Boolean) {
    val fill = brand.accent?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.primary
    val ink = brand.onAccent?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.onPrimary
    val subdued = brand.onAccent?.let { ColorProvider(Color(it).copy(alpha = 0.78f)) } ?: GlanceTheme.colors.onPrimary
    EmptyCard(brand.name, GlanceModifier.background(fill), ink, subdued, roomy) { size ->
        // On the accent itself, the monogram is frosted in the ink so it doesn't melt into it.
        BusinessTile(brand.name, icon, ColorProvider(Color.White.copy(alpha = 0.22f)), ink, size)
    }
}

/** Nothing booked, in Sessions Go: Sessions's own, on the Go icon's field with its mark. */
@Composable
private fun SessionsEmpty(roomy: Boolean) {
    val mark = remember { sessionsMarkBitmap(132) }
    EmptyCard(
        "Sessions",
        GlanceModifier.background(ImageProvider(R.drawable.widget_sessions_fill)),
        ColorProvider(Color.White),
        ColorProvider(Color.White.copy(alpha = 0.78f)),
        roomy,
    ) { size ->
        Image(ImageProvider(mark), contentDescription = null, modifier = GlanceModifier.size(size.dp))
    }
}

@Composable
private fun EmptyCard(
    name: String,
    fill: GlanceModifier,
    ink: ColorProvider,
    subdued: ColorProvider,
    roomy: Boolean,
    tile: @Composable (size: Int) -> Unit,
) {
    val context = LocalContext.current
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
    val large = LocalSize.current.height >= NextBookingWidget.LARGE.height
    Column(
        GlanceModifier
            .fillMaxSize()
            .then(fill)
            .cornerRadius(20.dp)
            .padding(14.dp)
            .then(if (launch != null) GlanceModifier.clickable(actionStartActivity(launch)) else GlanceModifier),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            tile(if (roomy) 40 else 32)
            if (roomy) {
                Spacer(GlanceModifier.width(10.dp))
                Text(name, maxLines = 2, style = TextStyle(color = subdued, fontSize = 14.sp, fontWeight = FontWeight.Medium))
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        Text(
            context.getString(R.string.widget_next_booking_empty),
            maxLines = 2,
            style = TextStyle(color = ink, fontSize = if (large) 22.sp else 16.sp, fontWeight = FontWeight.Bold),
        )
        Text(
            context.getString(R.string.widget_next_booking_empty_detail),
            maxLines = 3,
            style = TextStyle(color = subdued, fontSize = if (large) 14.sp else 12.sp),
        )
    }
}

/** 4 × 4: the next booking as the wide widget draws it, then the ones after it, a line each. */
@Composable
private fun LargeContent(bookings: List<NextBooking>, brand: WidgetBrand?, icon: Bitmap?, signature: Bitmap? = null) {
    val next = bookings.firstOrNull()
    if (next == null) {
        if (brand != null) BrandedEmpty(brand, icon, roomy = true) else NextBookingContent(null, 0, null, null)
        return
    }
    val context = LocalContext.current
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
    val following = bookings.drop(1)
    // Go, with bookings at more than one business: a tighter list, each with its business's tile.
    val mixed = signature != null && following.take(MIXED_ROWS).any { it.businessName != next.businessName }
    val rows = if (mixed) MIXED_ROWS else LARGE_ROWS
    // A row with no colour of its own (read off the schedule) wears its business's from another booking.
    val accents = bookings.filter { it.accent != null }.associate { it.businessName to (it.accent to it.onAccent) }
    val icons = bookings.filter { it.icon != null }.associate { it.businessName to it.icon }
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .then(if (launch != null) GlanceModifier.clickable(actionStartActivity(launch)) else GlanceModifier),
    ) {
        Box(GlanceModifier.fillMaxWidth().height(140.dp)) {
            NextBookingContent(next, more = 0, brand = brand, icon = icon)
        }
        Column(GlanceModifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            val accent = (next.accent ?: brand?.accent)?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.primary
            following.take(rows).forEach { booking ->
                if (mixed) {
                    val (accent, onAccent) = accents[booking.businessName] ?: (null to null)
                    MixedRow(booking.copy(accent = booking.accent ?: accent, onAccent = booking.onAccent ?: onAccent, icon = booking.icon ?: icons[booking.businessName]))
                    return@forEach
                }
                Row(GlanceModifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Text(
                        dayAndTime(context, booking.startAt),
                        maxLines = 1,
                        modifier = GlanceModifier.width(140.dp),
                        style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    )
                    Column(GlanceModifier.defaultWeight()) {
                        Text(booking.title, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold))
                        booking.placeName?.let {
                            Text(it, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
                        }
                    }
                }
            }
            if (following.size > rows) {
                Text(
                    context.resources.getQuantityString(R.plurals.widget_next_booking_more, following.size - rows, following.size - rows),
                    modifier = GlanceModifier.padding(top = 4.dp),
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                )
            }
        }
        signature?.let {
            Spacer(GlanceModifier.defaultWeight())
            Box(GlanceModifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) { SessionsSignature(it) }
        }
    }
}

/** A booking after the next in Go's 4 × 4 across businesses: its business's tile, the class, then when and where. */
@Composable
private fun MixedRow(booking: NextBooking) {
    val context = LocalContext.current
    val accent = booking.accent?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.primary
    val onAccent = booking.onAccent?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.onPrimary
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BusinessTile(booking.businessName, remember(booking.icon) { booking.iconBitmap() }, accent, onAccent, 26)
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(booking.title, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold))
            Text(
                listOfNotNull(dayAndTime(context, booking.startAt), booking.placeName).joinToString(" · "),
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
            )
        }
    }
}

/**
 * Go's 4 × 2 when the next two bookings are at different businesses: each on its own business's
 * card, side by side, signed by Sessions below.
 */
@Composable
private fun PairContent(first: NextBooking, second: NextBooking, signature: Bitmap) {
    val context = LocalContext.current
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .then(if (launch != null) GlanceModifier.clickable(actionStartActivity(launch)) else GlanceModifier),
    ) {
        Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
            PairCard(first, GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(8.dp))
            PairCard(second, GlanceModifier.defaultWeight())
        }
        Spacer(GlanceModifier.height(6.dp))
        Box(GlanceModifier.padding(start = 4.dp)) { SessionsSignature(signature) }
    }
}

/** One booking on its business's accent: its tile and spot, then the class and when. */
@Composable
private fun PairCard(booking: NextBooking, modifier: GlanceModifier) {
    val context = LocalContext.current
    val fill = booking.accent?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.primary
    val ink = booking.onAccent?.let { ColorProvider(Color(it)) } ?: GlanceTheme.colors.onPrimary
    Column(modifier.fillMaxHeight().background(fill).cornerRadius(14.dp).padding(10.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BusinessTile(booking.businessName, remember(booking.icon) { booking.iconBitmap() }, ColorProvider(Color.White.copy(alpha = 0.22f)), ink, 24)
            Spacer(GlanceModifier.defaultWeight())
            if (booking.spots.isNotEmpty()) {
                Text(booking.spots.joinToString(" · "), maxLines = 1, style = TextStyle(color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        Text(booking.title, maxLines = 2, style = TextStyle(color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        Text(dayAndTime(context, booking.startAt), maxLines = 1, style = TextStyle(color = ink, fontSize = 12.sp))
    }
}

/** The Sessions mark and word, quiet along the bottom of Go's widget. */
@Composable
private fun SessionsSignature(lanes: Bitmap) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            ImageProvider(lanes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant),
            modifier = GlanceModifier.size(12.dp),
        )
        Spacer(GlanceModifier.width(4.dp))
        Text("Sessions", maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.Medium))
    }
}

/** The bookings after the next that the 4 × 4 widget lists. */
private const val LARGE_ROWS = 3

/** The same, in Go's tighter list across businesses. */
private const val MIXED_ROWS = 4

/** "Tomorrow, 6:30 PM", "Fri, 6:30 PM". */
private fun dayAndTime(context: Context, startAt: Long): String {
    val zone = ZoneId.systemDefault()
    val locale = Locale.getDefault()
    val start = Instant.ofEpochSecond(startAt).atZone(zone)
    val today = java.time.LocalDate.now(zone)
    val day = when (start.toLocalDate()) {
        today -> context.getString(R.string.widget_next_booking_today)
        today.plusDays(1) -> context.getString(R.string.widget_next_booking_tomorrow)
        else -> DateTimeFormatter.ofPattern("EEE", locale).format(start)
    }
    return "$day, " + DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(start)
}

/** "HY" for "Harbour Yoga Downtown". */
private fun initials(name: String): String =
    name.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "S" }

private fun spotsLabel(context: Context, spots: List<String>): String? = when (spots.size) {
    0 -> null
    1 -> context.getString(R.string.session_booking_spot, spots[0])
    else -> context.getString(R.string.session_booking_spots, spots.joinToString(", "))
}
