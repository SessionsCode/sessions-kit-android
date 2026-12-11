package website.sessions.buyer.ui.session

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import website.sessions.buyer.data.ReminderStep
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.rememberReduceMotion
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * The moment a booking lands, on one clock — iPhone's `BookingLanding` and the web's: the pressed
 * button becomes the check disc ([BookingSuccessDisc]) for [DISC_MS], then the booked page assembles
 * — the head first, then each step dropping in after it. About 1.2s end to end, and nothing waits
 * on it: the booked page takes taps as soon as it is there.
 */
object BookingLanding {
    /** How long the pressed button plays its check before the booked page takes over. */
    const val DISC_MS = 480L

    /** Each piece's own entrance. */
    internal const val STEP_MS = 340

    /** When the piece at [order] starts: the hero at once, the head a beat later, then each step 70ms apart. */
    internal fun delayMs(order: Int): Long = when {
        order < 1 -> 0L
        order == 1 -> 80L
        else -> minOf(600L, 200L + 70L * (order - 2))
    }
}

/**
 * Whether the booked page under it is arriving piece by piece ([plays]) — only on the transition the
 * buyer just watched — and whether it may start yet ([started]): a page laid out under the sheets
 * that cover it waits, hidden, until they go.
 */
data class BookingAssembly(val plays: Boolean, val started: Boolean = true)

val LocalBookingAssembly = compositionLocalOf { BookingAssembly(plays = false) }

/**
 * One piece of a just-booked page arriving in its turn ([order]: 0 the hero, 1 the head, then each
 * step): the hero settles into place from a touch larger ([settles]), the rest drop in from just
 * above. With animations off every piece fades in together, nothing moving.
 */
fun Modifier.bookingAssemblyStep(order: Int, settles: Boolean = false): Modifier = composed {
    val assembly = LocalBookingAssembly.current
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (assembly.plays) 0f else 1f) }
    LaunchedEffect(assembly.plays, assembly.started) {
        if (!assembly.plays) {
            progress.snapTo(1f)
        } else if (assembly.started && progress.value < 1f) {
            if (reduce) {
                progress.animateTo(1f, tween(250))
            } else {
                delay(BookingLanding.delayMs(order))
                progress.animateTo(1f, tween(BookingLanding.STEP_MS, easing = FastOutSlowInEasing))
            }
        }
    }
    graphicsLayer {
        val p = progress.value
        alpha = p
        if (!reduce && p < 1f) {
            if (settles) {
                val scale = 1f + 0.05f * (1f - p)
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 1f)
            } else {
                translationY = -10.dp.toPx() * (1f - p)
            }
        }
    }
}

/** The check disc's size, a step larger than the button's height. */
private val DiscSize = 60.dp

/**
 * The pressed button, once the booking has landed: it closes in on its own centre into a large
 * accent disc, the check pops in, a short burst of the brand's colours goes up from it, and the phone
 * taps once (CONFIRM). With animations off the button crossfades to the disc and its check, with no
 * burst. Drawn over the button it replaces, at its size.
 */
@Composable
internal fun BookingSuccessDisc(modifier: Modifier = Modifier) {
    val brand = LocalBrandTheme.current
    val reduce = rememberReduceMotion()
    val view = LocalView.current
    val closed = remember { Animatable(if (reduce) 1f else 0f) }
    val checked = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK,
        )
        if (reduce) {
            checked.animateTo(1f, tween(200))
        } else {
            launch { closed.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
            delay(160)
            checked.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    BoxWithConstraints(modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        if (!reduce && checked.value > 0f) CelebrationBurst()
        val t = closed.value
        val width = lerp(maxWidth, DiscSize, t)
        val height = lerp(maxHeight.coerceAtMost(DiscSize), DiscSize, t)
        val radius = lerp(brand.radii.button, DiscSize / 2, t)
        Box(
            Modifier
                .requiredSize(width, height)
                .background(brand.accent, RoundedCornerShape(radius)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = brand.accentOn,
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer {
                        val c = checked.value
                        alpha = c.coerceIn(0f, 1f)
                        val scale = if (reduce) 1f else 0.4f + 0.6f * c
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }
    }
}

/**
 * A one-beat burst of brand-tinted confetti from the middle of its box, overhanging it on every side:
 * the loudest thing in a calm sheet for under a second, then gone — the web's `CelebrationBurst`.
 * Never loops.
 */
@Composable
private fun CelebrationBurst() {
    val brand = LocalBrandTheme.current
    val particles = remember {
        List(26) { index ->
            val angle = -Math.PI / 2 + (Random.nextDouble() - 0.5) * Math.PI * 1.5
            val speed = 70f + Random.nextFloat() * 60f
            Particle(
                index = index,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat(),
                size = 5f + Random.nextFloat() * 4f,
                spin = (Random.nextFloat() - 0.5f) * 16f,
            )
        }
    }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(900, easing = LinearEasing)) }
    val tints = listOf(brand.accent, brand.accentText, brand.accent.copy(alpha = 0.55f))
    Canvas(Modifier.requiredSize(280.dp, 220.dp)) {
        val t = time.value
        if (t >= 1f) return@Canvas
        val eased = 1f - (1f - t).pow(3)
        val alpha = if (t < 0.6f) 1f else 1f - (t - 0.6f) / 0.4f
        val origin = Offset(size.width / 2, size.height / 2)
        val unit = 1.dp.toPx()
        particles.forEach { p ->
            val x = origin.x + p.vx * unit * eased
            val y = origin.y + (p.vy * eased + 110f * t * t) * unit
            translate(x, y) {
                rotate(Math.toDegrees((p.spin * t).toDouble()).toFloat(), pivot = Offset.Zero) {
                    val w = p.size * unit
                    drawRect(
                        color = tints[p.index % tints.size].let { it.copy(alpha = it.alpha * alpha) },
                        topLeft = Offset(-w / 2, -w / 4),
                        size = Size(w, w / 2),
                    )
                }
            }
        }
    }
}

private data class Particle(val index: Int, val vx: Float, val vy: Float, val size: Float, val spin: Float)

/** Whether this install will get a push before the booked session, as the system's permission stands. */
enum class PushReminderStatus { NotDetermined, Granted, Declined }

/**
 * What the app gives the shared booking screens to offer reminders — the twin of iPhone's
 * `VerticalsHost.pushReminders`: how notification permission stands, and the one way to ask for it,
 * which registers push once it is allowed. An app that sends no push (Sessions Kit's host) gives none
 * ([LocalBookingReminders] stays null), and the step never shows.
 */
interface BookingReminders {
    /** Null where there is nothing to offer (push isn't set up in this build). */
    fun status(): PushReminderStatus?

    /** Shows the system's prompt — only ever from Turn on — then says how it was answered. */
    fun request(onAnswer: (PushReminderStatus) -> Unit)
}

val LocalBookingReminders = compositionLocalOf<BookingReminders?> { null }

/**
 * The booked page's reminder step, as one page holds it: offered while the system hasn't been asked,
 * on once the buyer allowed it there, gone once they declined. [turnOn] is null where there is
 * nothing to offer.
 */
@Stable
class ReminderStepState internal constructor(initial: ReminderStep?, reminders: BookingReminders?) {
    var step by mutableStateOf(initial)
        private set

    val turnOn: (() -> Unit)? = reminders?.let { r ->
        {
            r.request { answer ->
                step = if (answer == PushReminderStatus.Granted) ReminderStep.On else null
            }
        }
    }
}

/** The reminder step for one just-booked page, asked of the app as the page arrives. */
@Composable
fun rememberReminderStep(): ReminderStepState {
    val reminders = LocalBookingReminders.current
    return remember(reminders) {
        ReminderStepState(reminderStepFor(reminders?.status()), reminders)
    }
}

/**
 * The step a just-booked page opens with, from how notification permission stands: offered while the
 * system can still ask, on when the app already may notify — so a buyer who allowed notifications
 * earlier is told they'll be reminded, in Go as in Blueprint — and none when they declined or the app
 * sends no push. The twin of iPhone's `ReminderStep(_:)`.
 */
fun reminderStepFor(status: PushReminderStatus?): ReminderStep? = when (status) {
    PushReminderStatus.NotDetermined -> ReminderStep.Offered
    PushReminderStatus.Granted -> ReminderStep.On
    PushReminderStatus.Declined, null -> null
}
