package io.liquidglass

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.max
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure motion / geometry math (no Compose runtime), unit-tested in `LiquidMotionTest`.
 * All distances are in dp, velocities in dp/s, unless stated otherwise.
 */
internal object LiquidMotion {

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    /** Rubber band, spec §4: M·d/(d+M), signed. Never exceeds M in magnitude. */
    fun rubberBand(d: Float, max: Float): Float {
        if (max <= 0f || d == 0f || d.isNaN()) return 0f
        val a = abs(d)
        return sign(d) * max * a / (a + max)
    }

    /** Result of the velocity stretch (spec §3). Tests / non-draw code only; the draw path uses [stretchScaleX]. */
    data class Stretch(val s: Float, val scaleX: Float, val scaleY: Float)

    /** s = tanh(|v|/1200), scaleX = 1 + 0.18 s, scaleY = 1 − 0.25 (scaleX − 1). */
    fun velocityStretch(v: Float): Stretch = stretchFromS(tanh(abs(v) / LiquidGlassTokens.StretchVelocityRef))

    fun stretchFromS(s0: Float): Stretch {
        val sx = stretchScaleX(s0)
        return Stretch(s0.safeCoerce(0f, 1f), sx, stretchScaleY(sx))
    }

    /** Allocation-free scaleX for a stretch fraction s (0..1). */
    fun stretchScaleX(s0: Float): Float =
        (1f + LiquidGlassTokens.StretchMaxX * s0.safeCoerce(0f, 1f)).coerceIn(1f, 1f + LiquidGlassTokens.StretchMaxX)

    /** Allocation-free scaleY for a given scaleX. */
    fun stretchScaleY(scaleX: Float): Float =
        (1f - LiquidGlassTokens.StretchYCoupling * (scaleX - 1f)).coerceIn(0.955f, 1f)

    private fun Float.safeCoerce(lo: Float, hi: Float): Float = if (isNaN()) lo else coerceIn(lo, hi)

    // ---- Layout direction (BUG-006) ----
    // All motion state (lens x, tab centers, stretch start/end, velocities) lives in *logical*
    // coordinates: x measured from the bar's start edge (left in LTR, right in RTL). Pointer input is
    // converted with [toLogical] on the way in and drawing is mirrored with [toPhysical] / [mirrorEdges]
    // on the way out, so hit-testing, drag direction, rubber-band side and fling projection all mirror
    // consistently.

    /** Physical x (from the left edge) to logical x (from the start edge). An involution. */
    fun toLogical(x: Float, width: Float, rtl: Boolean): Float = if (rtl) width - x else x

    /** Logical x (from the start edge) to physical x (from the left edge). */
    fun toPhysical(x: Float, width: Float, rtl: Boolean): Float = if (rtl) width - x else x

    /**
     * Converts logical bar edges in [edges] (start, end) to physical (left, right) in place. In RTL the
     * start edge is the right edge, so a start-side stretch moves the physical right edge outward.
     */
    fun mirrorEdges(edges: FloatArray, width: Float, rtl: Boolean) {
        if (!rtl) return
        val start = edges[0]
        edges[0] = width - edges[1]
        edges[1] = width - start
    }

    /** Tab centers: slots = (W − 2·padding)/n, center_i = padding + (i + 0.5)·slot. */
    fun tabCenters(width: Float, padding: Float, n: Int): FloatArray {
        if (n <= 0) return FloatArray(0)
        val slot = (width - 2f * padding) / n
        return FloatArray(n) { padding + (it + 0.5f) * slot }
    }

    /** Center of tab [i] without allocating (same formula as [tabCenters]). */
    fun tabCenter(width: Float, padding: Float, n: Int, i: Int): Float {
        if (n <= 0) return width / 2f
        val slot = (width - 2f * padding) / n
        return padding + (i.coerceIn(0, n - 1) + 0.5f) * slot
    }

    /** Index of the slot under [x] (clamped). */
    fun slotIndexAt(x: Float, width: Float, padding: Float, n: Int): Int {
        if (n <= 0) return 0
        val slot = (width - 2f * padding) / n
        if (slot <= 0f) return 0
        return floor((x - padding) / slot).toInt().coerceIn(0, n - 1)
    }

    fun nearestIndex(x: Float, centers: FloatArray): Int {
        var best = 0
        var bestD = Float.MAX_VALUE
        for (i in centers.indices) {
            val d = abs(centers[i] - x)
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }

    /** Spec §7 release: nearest center to x + clamp(v, ±3000)·0.12 s. */
    fun projectTarget(
        x: Float,
        v: Float,
        centers: FloatArray,
        seconds: Float = LiquidGlassTokens.FlingProjectionSeconds,
        clamp: Float = LiquidGlassTokens.FlingVelocityClamp,
    ): Int = nearestIndex(x + v.coerceIn(-clamp, clamp) * seconds, centers)

    /**
     * Initial velocity for the release spring. Outward velocity at an end tab is capped to
     * [endCap] dp/s: with nothing beyond the end tab, a 3000 dp/s fling would otherwise overshoot
     * ~70 dp past the bar edge (the lens must stay inside the bar, spec §4 wrap rule).
     * With LensPositionSpring (ζ 0.78, k 100) 180 dp/s overshoots ≈ 7 dp, matching the rubber-band
     * lens offset range.
     */
    fun releaseVelocity(v: Float, target: Int, count: Int, endCap: Float = 180f): Float = when {
        target == 0 && v < 0f -> v.coerceAtLeast(-endCap)
        target == count - 1 && v > 0f -> v.coerceAtMost(endCap)
        else -> v
    }

    /** Lens / bar state while dragging. */
    data class Overdrag(val lensX: Float, val stretchLeft: Float, val stretchRight: Float)

    /**
     * Maps a desired lens center ([desiredX], finger − grab offset) to the lens center and bar end
     * stretches (spec §4). Inside [first]..[last] the lens follows 1:1; beyond, the pulled end
     * stretches by rubberBand(d, M) and the lens moves outward by follow × stretch.
     */
    fun overdrag(
        desiredX: Float,
        first: Float,
        last: Float,
        maxStretch: Float,
        follow: Float = LiquidGlassTokens.RubberBandLensFollow,
    ): Overdrag = when {
        desiredX < first -> {
            val s = rubberBand(first - desiredX, maxStretch)
            Overdrag(first - follow * s, s, 0f)
        }
        desiredX > last -> {
            val s = rubberBand(desiredX - last, maxStretch)
            Overdrag(last + follow * s, 0f, s)
        }
        else -> Overdrag(desiredX, 0f, 0f)
    }

    /**
     * Bar containment (spec §4 wrap rule + UX amendment R1 §4). Writes (left, right) bar edges into
     * [out] and returns it.
     *
     * - At rest and while travelling (no stretch) the bar end contains the lens: edge ≥ lens edge +
     *   [restMargin] (0 dp per the amendment). The end cap moves out locally ("wraps") with the same
     *   capsule geometry as an overdrag, so the lens forms the end of the bar at end tabs.
     * - During overdrag the pulled end stretches by rubberBand(d) and keeps ≥ [margin] (4 dp) around
     *   the lens. The margin ramps from [restMargin] to [margin] over the first [blend] of stretch so
     *   the edge never jumps.
     */
    fun barEdges(
        restLeft: Float,
        restRight: Float,
        stretchLeft: Float,
        stretchRight: Float,
        lensLeft: Float,
        lensRight: Float,
        margin: Float,
        out: FloatArray = FloatArray(2),
        restMargin: Float = 0f,
        blend: Float = 2f * margin,
    ): FloatArray {
        val sl = max(0f, stretchLeft)
        val sr = max(0f, stretchRight)
        val kl = if (blend > 0f) (sl / blend).coerceIn(0f, 1f) else 1f
        val kr = if (blend > 0f) (sr / blend).coerceIn(0f, 1f) else 1f
        val ml = lerp(restMargin, margin, kl)
        val mr = lerp(restMargin, margin, kr)
        out[0] = min(restLeft - sl, lensLeft - ml)
        out[1] = max(restRight + sr, lensRight + mr)
        return out
    }

    /** Number of tab centers strictly crossed moving from [prev] to [cur]. */
    fun crossedCenters(prev: Float, cur: Float, centers: FloatArray): Int {
        if (prev == cur) return 0
        val lo = min(prev, cur)
        val hi = max(prev, cur)
        var n = 0
        for (c in centers) {
            // crossing: one side strictly before, other side at/after
            if (prev < cur && c > lo && c <= hi) n++
            if (prev > cur && c >= lo && c < hi) n++
        }
        return n
    }

    /**
     * Edge refraction profile (spec §6, mirrored by the AGSL shader). [dist] = inward distance from
     * the shape edge. Returns the displacement magnitude (towards the center): [amount] at the rim,
     * 0 at and beyond [band].
     *
     * t = 1 − dist/band. The spec's circular profile is 1 − √(1 − t²); it squeezes the mirrored
     * content into the outer ~1.5 dp, so the reference "mirrored label" (AC-8) is barely visible.
     * The shader therefore uses [circularMix] = 0 (pure t², the circle's small-angle approximation),
     * which spreads the mirror band over ~5 dp. Pass 1 for the literal spec profile.
     */
    fun refractionProfile(dist: Float, band: Float, amount: Float, circularMix: Float = SHADER_CIRCULAR_MIX): Float {
        if (band <= 0f || dist >= band) return 0f
        val t = 1f - max(0f, dist) / band
        val circ = 1f - sqrt(max(0f, 1f - t * t))
        return amount * lerp(t * t, circ, circularMix)
    }

    /**
     * R/B channel separation (dp) produced by the shader's three-channel dispersion at [dist] dp inside
     * the shape edge (UX amendment R1, AC-9). Mirrors LiquidOptics33: separation = ca × spread × t,
     * t = 1 − dist/band (linear, so it stays visible across the band).
     */
    fun chromaticSeparation(ca: Float, dist: Float, band: Float, spreadDp: Float = CHROMATIC_SPREAD_DP): Float {
        if (band <= 0f || dist >= band) return 0f
        return ca.coerceIn(0f, 1f) * spreadDp * (1f - max(0f, dist) / band)
    }

    /**
     * On-screen R/B separation (dp) at [dist] dp inside the edge: the source-space separation divided
     * by the local radial compression of the refraction mapping |d(sample)/d(screen)| =
     * |1/mag − d(disp)/d(dist)| (t² profile). This is what QA measures as the 50 %-crossing offset.
     */
    fun screenChromaticSeparation(ca: Float, dist: Float, band: Float, amount: Float, mag: Float): Float {
        if (band <= 0f || dist >= band) return 0f
        val t = 1f - max(0f, dist) / band
        val slope = abs(1f / mag - 2f * amount * t / band).coerceAtLeast(0.05f)
        return chromaticSeparation(ca, dist, band) / slope
    }

    /** Must match CIRC_MIX in LiquidOptics33's shader. */
    const val SHADER_CIRCULAR_MIX = 0f

    /**
     * Advances a damped spring (mass 1) by [dt] seconds. [state] = (value, velocity), mutated.
     * Uses the exact solution for the underdamped case; falls back to sub-stepped semi-implicit
     * Euler otherwise.
     */
    fun springStep(state: FloatArray, target: Float, dt: Float, stiffness: Float, dampingRatio: Float) {
        if (dt <= 0f) return
        val steps = max(1, (dt / 0.004f).toInt())
        val h = dt / steps
        val c = 2f * dampingRatio * sqrt(stiffness)
        var x = state[0] - target
        var v = state[1]
        repeat(steps) {
            val a = -stiffness * x - c * v
            v += a * h
            x += v * h
        }
        state[0] = x + target
        state[1] = v
    }

    /** Underdamped step response 0→1 at time t (s); used by tests to verify AC-12 timings. */
    fun springStepResponse(t: Float, stiffness: Float, dampingRatio: Float): Float {
        val w = sqrt(stiffness)
        val z = dampingRatio
        if (z >= 1f) return 1f - exp(-w * t) * (1f + w * t)
        val wd = w * sqrt(1f - z * z)
        return 1f - exp(-z * w * t) * (kotlin.math.cos(wd * t) + (z / sqrt(1f - z * z)) * kotlin.math.sin(wd * t))
    }
}

/**
 * 1D release-velocity estimator (dp/s) for the tab bar (BUG-004, AC-21). Least-squares slope over the
 * samples of the last [horizonMs].
 *
 * Differs from Compose's VelocityTracker in one respect: Compose treats *any* gap > 40 ms between
 * samples as "pointer stopped". When frames are slow or input is injected/batched, a fast swipe can
 * arrive as 3 samples 20–55 ms apart and would read as v = 0 (a fling becomes a slow release). Here a
 * gap is only a stop if the position did not change across it (finger resting, > [stopMs]); moving
 * gaps up to [maxGapMs] are kept. Allocation-free after construction.
 */
internal class ReleaseVelocity(
    private val horizonMs: Long = 100L,
    private val maxGapMs: Long = 80L,
    private val stopMs: Long = 40L,
    private val stopDistance: Float = 0.5f,
    capacity: Int = 32,
) {
    private val times = LongArray(capacity)
    private val xs = FloatArray(capacity)
    private var count = 0
    private var head = 0 // index of the next write

    fun reset() { count = 0; head = 0 }

    fun add(timeMs: Long, x: Float) {
        if (x.isNaN()) return
        if (count > 0) {
            val li = (head - 1 + times.size) % times.size
            if (timeMs < times[li]) return // out of order: ignore
            val gap = timeMs - times[li]
            if (gap > stopMs && kotlin.math.abs(x - xs[li]) < stopDistance) reset() // rested, then (maybe) lifted
            else if (gap > maxGapMs) reset()
        }
        times[head] = timeMs
        xs[head] = x
        head = (head + 1) % times.size
        if (count < times.size) count++
    }

    /** Velocity in units per second (dp/s for dp input). 0 with fewer than 2 samples in the horizon. */
    fun velocity(): Float {
        if (count < 2) return 0f
        val newest = (head - 1 + times.size) % times.size
        val tN = times[newest]
        var n = 0
        var st = 0.0; var sx = 0.0; var stt = 0.0; var stx = 0.0
        for (k in 0 until count) {
            val i = (newest - k + times.size) % times.size
            val age = tN - times[i]
            if (age > horizonMs) break
            val t = -age / 1000.0
            val x = xs[i].toDouble()
            st += t; sx += x; stt += t * t; stx += t * x
            n++
        }
        if (n < 2) return 0f
        val den = n * stt - st * st
        if (den <= 1e-12) return 0f
        val v = ((n * stx - st * sx) / den).toFloat()
        return if (v.isNaN() || v.isInfinite()) 0f else v
    }
}
