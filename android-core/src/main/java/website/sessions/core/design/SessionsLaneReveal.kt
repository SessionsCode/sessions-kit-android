package website.sessions.core.design

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The S's reveal: each lane fades in and draws on along the curve, from its thin
 * start to its heavy finish, thickening as it goes. The back lane leaves first and the others
 * follow a beat apart, like a staggered start on a track; each leans a touch past
 * its finish and settles, and the lead lane lands with a small swell of weight.
 * The same numbers as the web's `laneReveal.ts` and the iPhone's
 * `SessionsLaneReveal.swift`.
 */
internal object SessionsLaneReveal {
    /** Whether a mark has drawn itself on since the process started; later marks show the S drawn. */
    @Volatile
    var played = false

    /**
     * How long a mark waits, drawn empty, before its lanes start: long enough
     * for a sheet or screen to finish arriving. The iPhone waits the same.
     */
    const val START_DELAY_MS = 380L

    /** Battery Saver on, or the device throttling for heat: show the S drawn, don't animate it. */
    fun prefersStill(context: Context): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        if (power.isPowerSaveMode) return true
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            power.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
    }

    /** How long each lane takes to draw, and the beat between one lane and the next (ms). */
    const val DURATION = 900f
    const val STAGGER = 100f
    /** The spring the draw rides: damping ratio and natural frequency (per run). */
    private const val DAMPING = 0.6f
    private const val FREQUENCY = 9f
    /** How much of the spring's overshoot carries past the finish. */
    private const val LEAN = 0.25f
    /** A lane's weight when it leaves, against its full weight. */
    private const val START_WEIGHT = 0.4f
    /** The lead lane's landing swell: how much heavier, when it starts and for how long. */
    private const val SWELL = 0.06f
    private const val SWELL_AT = 0.45f
    private const val SWELL_FOR = 360f
    /** The share of its draw a lane spends fading in. */
    private const val FADE_FOR = 0.3f

    /** The whole reveal, in milliseconds. */
    fun length(lanes: Int): Float = (lanes - 1) * STAGGER + DURATION

    /**
     * Where lane [index] (back lane first) is [elapsed] ms in: how much of its
     * length is drawn (a little over 1 while it leans past its finish), its
     * weight against its full weight, and how far it has faded in.
     */
    fun at(index: Int, elapsed: Float, lanes: Int): Triple<Float, Float, Float> {
        val started = elapsed - index * STAGGER
        val t = (started / DURATION).coerceIn(0f, 1f)
        val sprung = spring(t)
        val reach = if (sprung <= 1f) sprung else 1f + (sprung - 1f) * LEAN
        var weight = START_WEIGHT + (1f - START_WEIGHT) * (1f - (1f - t).pow(3))
        if (index == lanes - 1) {
            val v = (started - DURATION * SWELL_AT) / SWELL_FOR
            if (v > 0f && v < 1f) weight *= 1f + SWELL * sin(PI.toFloat() * v) * (1f - v)
        }
        val fade = (t / FADE_FOR).coerceAtMost(1f)
        return Triple(reach, weight, fade * fade * (3f - 2f * fade))
    }

    /** A damped spring from 0 to 1, landing exactly at [t] = 1. */
    private fun spring(t: Float): Float {
        if (t >= 1f) return 1f
        val wd = FREQUENCY * sqrt(1f - DAMPING * DAMPING)
        return 1f - exp(-DAMPING * FREQUENCY * t) *
            (cos(wd * t) + (DAMPING * FREQUENCY / wd) * sin(wd * t))
    }

    /** A lane's centre line in the unit square, from flat x, y, width samples. */
    class Spine(flat: FloatArray) {
        val xs = FloatArray(flat.size / 3) { flat[it * 3] }
        val ys = FloatArray(flat.size / 3) { flat[it * 3 + 1] }
        val ws = FloatArray(flat.size / 3) { flat[it * 3 + 2] }
        val along = FloatArray(xs.size).also { a ->
            for (i in 1 until xs.size) a[i] = a[i - 1] + hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
        }
        val length = along.last()

        /** The point [distance] along the line; past the finish it runs straight on. */
        fun at(distance: Float): Triple<Float, Float, Float> {
            val n = xs.size
            if (distance >= length) {
                val dx = xs[n - 1] - xs[n - 2]
                val dy = ys[n - 1] - ys[n - 2]
                val k = (distance - length) / hypot(dx, dy)
                return Triple(xs[n - 1] + dx * k, ys[n - 1] + dy * k, ws[n - 1])
            }
            var i = 1
            while (along[i] < distance) i++
            val t = (distance - along[i - 1]) / (along[i] - along[i - 1])
            return Triple(
                xs[i - 1] + (xs[i] - xs[i - 1]) * t,
                ys[i - 1] + (ys[i] - ys[i - 1]) * t,
                ws[i - 1] + (ws[i] - ws[i - 1]) * t,
            )
        }
    }

    /**
     * The lane drawn [reach] of the way along [spine] at [weight] of its width,
     * round at both ends, on a square of [side] px. Null before it has left.
     */
    fun path(spine: Spine, reach: Float, weight: Float, side: Float): Path? {
        val distance = spine.length * reach
        if (distance <= 0.0005f) return null
        val cx = ArrayList<Float>()
        val cy = ArrayList<Float>()
        val cw = ArrayList<Float>()
        for (i in spine.xs.indices) {
            if (spine.along[i] >= distance) break
            cx += spine.xs[i]; cy += spine.ys[i]; cw += spine.ws[i]
        }
        spine.at(distance).let { (x, y, w) -> cx += x; cy += y; cw += w }
        val n = cx.size
        if (n < 2) return null

        val left = ArrayList<Offset>(n)
        val right = ArrayList<Offset>(n)
        for (i in 0 until n) {
            val a = max(0, i - 1)
            val b = min(n - 1, i + 1)
            var tx = cx[b] - cx[a]
            var ty = cy[b] - cy[a]
            val tl = hypot(tx, ty).takeIf { it > 0f } ?: 1f
            tx /= tl; ty /= tl
            val half = cw[i] * weight / 2f
            left += Offset((cx[i] - ty * half) * side, (cy[i] + tx * half) * side)
            right += Offset((cx[i] + ty * half) * side, (cy[i] - tx * half) * side)
        }

        fun Path.cap(i: Int, from: Offset) {
            val centre = Offset(cx[i] * side, cy[i] * side)
            val r = cw[i] * weight / 2f * side
            val start = Math.toDegrees(atan2(from.y - centre.y, from.x - centre.x).toDouble()).toFloat()
            arcTo(Rect(centre, r), start, -180f, false)
        }

        return Path().apply {
            moveTo(left[0].x, left[0].y)
            for (i in 1 until n) lineTo(left[i].x, left[i].y)
            cap(n - 1, left[n - 1])
            for (i in n - 1 downTo 0) lineTo(right[i].x, right[i].y)
            cap(0, right[0])
            close()
        }
    }
}
