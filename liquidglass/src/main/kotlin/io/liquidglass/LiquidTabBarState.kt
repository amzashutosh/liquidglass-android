package io.liquidglass

import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.tanh

/**
 * Motion state of a [LiquidGlassTabBar]: lens position, press morph, bar rubber-band and velocity
 * stretch, plus the gesture state machine (spec §3–§7).
 *
 * Normally created internally. Hoist it with [rememberLiquidTabBarState] only to drive the bar from
 * a script (QA replay, tests) through the `script*` hooks, which run the exact same code path as real
 * touches, or to read [lensCenterDp].
 */
@Stable
class LiquidTabBarState internal constructor(private val scope: CoroutineScope) {

    // ---- Animated values (dp / fraction) ----
    internal val lensX = Animatable(0f, visibilityThreshold = 0.5f)
    internal val press = Animatable(0f)
    /** Bar stretch at the logical start / end edge (left / right in LTR, mirrored in RTL). */
    internal val stretchStart = Animatable(0f, visibilityThreshold = 0.5f)
    internal val stretchEnd = Animatable(0f, visibilityThreshold = 0.5f)
    internal var stretchS by mutableFloatStateOf(0f)
    internal var dragging by mutableStateOf(false)
    internal var visualSelected by mutableIntStateOf(-1)
    internal var initialized by mutableStateOf(false)

    // ---- Configuration, refreshed every composition ----
    internal var widthDp = 0f
    internal var count = 0
    internal var centers = FloatArray(0)
    internal var selectedIndex = 0
    internal var onSelect: (Int) -> Unit = {}
    internal var reduceMotion = false
    internal var hapticsEnabled = true
    internal var view: View? = null
    internal var touchSlopDp = 8f
    /** Layout direction: all state is logical (from the start edge); input/output are mirrored in RTL. */
    internal var rtl = false

    internal var lastN = -1
        private set
    internal var lastW = -1f
        private set

    /** True until [syncSelection] has snapped the lens for the current item count and width. */
    internal fun needsSnap(n: Int, widthDp: Float): Boolean = !initialized || n != lastN || widthDp != lastW

    // ---- Gesture internals ----
    private var active = false
    private var dragStarted = false
    private var tapCancelled = false
    private var pressedNow = false
    private var catching = false
    private var downX = 0f
    private var downY = 0f
    private var grabOffset = 0f
    private var prevHapticX = 0f
    private var lastHapticAt = 0L
    private var thresholdFired = false
    private var lastTargetX = 0f
    private var releaseSerial = 0
    private val tracker = ReleaseVelocity()
    private val motionSignal = Channel<Unit>(Channel.CONFLATED)

    /** Wakes the velocity-stretch loop. */
    private fun kick() { motionSignal.trySend(Unit) }
    private var stretchVel = 0f
    private var dragVelocity = 0f

    /** Current lens center in dp from the bar's rest left edge (physical, also in RTL; QA hook). */
    val lensCenterDp: Float get() = LiquidMotion.toPhysical(lensX.value, widthDp, rtl)

    /** True while the lens is pressed (finger down on it or dragging). */
    val isPressed: Boolean get() = pressedNow

    private val maxStretch: Float
        get() = if (reduceMotion) LiquidGlassTokens.RubberBandMaxReducedMotion.value else LiquidGlassTokens.RubberBandMax.value

    internal fun configure(
        widthDp: Float, count: Int, selectedIndex: Int, onSelect: (Int) -> Unit,
        reduceMotion: Boolean, hapticsEnabled: Boolean, view: View, touchSlopDp: Float,
        rtl: Boolean = false,
    ) {
        if (widthDp != this.widthDp || count != this.count) {
            this.centers = LiquidMotion.tabCenters(widthDp, LiquidGlassTokens.BarHorizontalPadding.value, count)
        }
        this.widthDp = widthDp
        this.count = count
        this.selectedIndex = selectedIndex
        this.onSelect = onSelect
        this.reduceMotion = reduceMotion
        this.hapticsEnabled = hapticsEnabled
        this.view = view
        this.touchSlopDp = touchSlopDp
        this.rtl = rtl
    }

    /** Current lens base width (dp) for hit testing. */
    private fun lensHalfWidth(): Float {
        val p = press.value
        return LiquidMotion.lerp(LiquidGlassTokens.LensReleasedWidth.value, LiquidGlassTokens.LensPressedWidth.value, p) / 2f
    }

    // ------------------------------------------------------------------------------------------
    // Selection sync (selectedIndex is the single source of truth)
    // ------------------------------------------------------------------------------------------

    internal suspend fun syncSelection(sel: Int, n: Int, widthDp: Float) {
        if (widthDp <= 0f || n <= 0) return
        val c = LiquidMotion.tabCenters(widthDp, LiquidGlassTokens.BarHorizontalPadding.value, n)
        val target = c[sel.coerceIn(0, n - 1)]
        if (!initialized || n != lastN || widthDp != lastW) {
            lastN = n; lastW = widthDp
            lensX.snapTo(target)
            visualSelected = sel
            initialized = true
            return
        }
        if (dragging) return // resolved on release
        if (reduceMotion) {
            lensX.snapTo(target)
            visualSelected = sel
            return
        }
        kick()
        lensX.animateTo(target, LiquidGlassTokens.LensPositionSpring)
    }

    /**
     * A touch can arrive before [syncSelection] has run (first frames, BUG-005): snap the lens onto
     * selectedIndex synchronously so the gesture is not dropped.
     */
    private fun ensureInitialized() {
        if (initialized || widthDp <= 0f || count <= 0 || centers.size != count) return
        val sel = selectedIndex.coerceIn(0, count - 1)
        snap(lensX, centers[sel])
        lastN = count; lastW = widthDp
        visualSelected = sel
        initialized = true
    }

    /**
     * Tint crossfade trigger (spec §7): the visual selection switches when the lens passes 50 % of
     * its travel towards [sel]. Independent of the travel animation, so retargeting it never
     * flips the tint early.
     */
    internal suspend fun syncTint(sel: Int, n: Int, widthDp: Float) {
        if (widthDp <= 0f || n <= 0) return
        if (!initialized || reduceMotion || visualSelected < 0) { visualSelected = sel; return }
        if (visualSelected == sel) return
        val c = LiquidMotion.tabCenters(widthDp, LiquidGlassTokens.BarHorizontalPadding.value, n)
        val target = c[sel.coerceIn(0, n - 1)]
        val start = lensX.value
        // Frame-polled (not snapshotFlow) so the switch lands on the exact frame the lens passes 50 %.
        // If the lens stays idle for a few frames (parked, e.g. finger held), commit the tint rather
        // than polling frames forever.
        var idleFrames = 0
        while (true) {
            val x = withFrameNanos { lensX.value }
            if (abs(x - start) >= abs(target - start) * 0.5f || abs(x - target) < 1f) break
            idleFrames = if (!lensX.isRunning && !dragging) idleFrames + 1 else 0
            if (idleFrames >= 4) break
        }
        visualSelected = sel
    }

    // ------------------------------------------------------------------------------------------
    // Velocity stretch loop: runs only while something moves (idle = no frames, AC-29)
    // ------------------------------------------------------------------------------------------

    internal suspend fun runStretchLoop() {
        val st = FloatArray(2)
        while (true) {
            motionSignal.receive() // event-driven start: no frames while idle (AC-29)
            var last = withFrameNanos { it }
            var prevX = lensX.value
            dragVelocity = 0f
            var idleFrames = 0
            while (true) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1e9f).coerceIn(0.001f, 0.05f)
                last = now
                val x = lensX.value
                val frameV = (x - prevX) / dt
                prevX = x
                dragVelocity += (frameV - dragVelocity) * 0.5f
                val v = when {
                    reduceMotion -> 0f
                    lensX.isRunning -> lensX.velocity
                    dragging -> dragVelocity
                    else -> 0f
                }
                val target = if (reduceMotion) 0f else tanh(abs(v) / LiquidGlassTokens.StretchVelocityRef)
                st[0] = stretchS; st[1] = stretchVel
                LiquidMotion.springStep(st, target, dt, stiffness = 600f, dampingRatio = 0.55f)
                stretchVel = st[1]
                val idle = !lensX.isRunning && !dragging
                idleFrames = if (idle) idleFrames + 1 else 0
                // grace of a few frames: a just-launched animation may not report isRunning yet
                val settled = idleFrames >= 4 && abs(st[0]) < 0.002f && abs(st[1]) < 0.05f
                if (settled || (reduceMotion && idleFrames >= 4)) {
                    stretchS = 0f; stretchVel = 0f
                    break
                }
                stretchS = st[0].coerceIn(-0.1f, 1.1f)
            }
        }
    }

    // ------------------------------------------------------------------------------------------
    // Gesture state machine (shared by real touches and the script hooks)
    // ------------------------------------------------------------------------------------------

    /** Pointer down at physical [px] (dp from the bar's left edge). */
    internal fun onDown(px: Float, y: Float, timeMs: Long) {
        ensureInitialized()
        if (!initialized || count == 0) return
        val x = LiquidMotion.toLogical(px, widthDp, rtl)
        active = true
        dragStarted = false
        tapCancelled = false
        catching = false
        downX = x; downY = y
        val onLens = abs(x - lensX.value) <= max(lensHalfWidth(), LiquidGlassTokens.TabMinTouchTarget.value / 2f)
        grabOffset = if (onLens) x - lensX.value else 0f
        catching = !onLens
        tracker.reset()
        tracker.add(timeMs, x)
        if (onLens) startPress()
    }

    /** Adds an intermediate (historical) pointer sample at physical [px] to the velocity tracker. */
    internal fun track(px: Float, timeMs: Long) {
        if (!active) return
        tracker.add(timeMs, LiquidMotion.toLogical(px, widthDp, rtl))
    }

    /** Pointer move to physical [px] (dp from the bar's left edge). */
    internal fun onMove(px: Float, y: Float, timeMs: Long) {
        if (!active) return
        val x = LiquidMotion.toLogical(px, widthDp, rtl)
        tracker.add(timeMs, x)
        if (!dragStarted) {
            if (!tapCancelled && abs(y - downY) > touchSlopDp && abs(y - downY) > abs(x - downX)) {
                tapCancelled = true // vertical gesture (e.g. parent scroll): not a tap
            }
            if (tapCancelled || abs(x - downX) <= touchSlopDp) return
            dragStarted = true
            dragging = true
            kick()
            thresholdFired = false
            prevHapticX = lensX.value
            if (!pressedNow) startPress()
        }
        val c = centers
        if (c.isEmpty()) return
        val od = LiquidMotion.overdrag(x - grabOffset, c.first(), c.last(), maxStretch)
        snap(stretchStart, od.stretchLeft)
        snap(stretchEnd, od.stretchRight)
        lastTargetX = od.lensX
        if (catching && !reduceMotion) {
            if (abs(lensX.value - od.lensX) < 1f) {
                catching = false
                snap(lensX, od.lensX)
            } else {
                kick()
                scope.launch { lensX.animateTo(od.lensX, LiquidGlassTokens.LensPositionSpring) }
            }
        } else {
            catching = false
            snap(lensX, od.lensX)
        }
        // Haptics
        if (LiquidMotion.crossedCenters(prevHapticX, od.lensX, c) > 0) {
            val now = SystemClock.uptimeMillis()
            if (now - lastHapticAt >= LiquidGlassTokens.HapticDebounceMillis) {
                lastHapticAt = now
                haptic(threshold = false)
            }
        }
        prevHapticX = od.lensX
        val s = max(od.stretchLeft, od.stretchRight)
        if (s > LiquidGlassTokens.RubberBandHapticThreshold.value && !thresholdFired) {
            thresholdFired = true
            haptic(threshold = true)
        } else if (s == 0f) {
            thresholdFired = false
        }
    }

    /**
     * Pointer up. [upPx] (physical dp, if known) is added to the velocity estimate so that resting
     * before the lift reads as a slow release, as in Compose's draggable.
     */
    internal fun onUp(timeMs: Long, tapHandledElsewhere: Boolean = false, upPx: Float = Float.NaN) {
        if (!active) return
        active = false
        if (!dragStarted) {
            if (pressedNow) startRelease()
            if (!tapCancelled && !tapHandledElsewhere) {
                onSelect(LiquidMotion.slotIndexAt(downX, widthDp, LiquidGlassTokens.BarHorizontalPadding.value, count))
            }
            return
        }
        dragStarted = false
        if (!upPx.isNaN()) tracker.add(timeMs, LiquidMotion.toLogical(upPx, widthDp, rtl))
        val v = tracker.velocity()
            .coerceIn(-LiquidGlassTokens.FlingVelocityClamp, LiquidGlassTokens.FlingVelocityClamp)
        val c = centers
        // While the lens is still catching up with the finger (drag started off the lens, or the
        // whole movement arrived with the UP event, BUG-004) project from where the finger put it.
        val x = if (catching) lastTargetX else lensX.value
        catching = false
        val target = LiquidMotion.projectTarget(x, v, c)
        dragging = false
        startRelease()
        releaseStretch()
        animateLens(c[target], LiquidMotion.releaseVelocity(v, target, c.size))
        val selAtRelease = selectedIndex
        if (target != selAtRelease) {
            onSelect(target)
            awaitHostDecision(target, selAtRelease)
        }
    }

    /**
     * Host-ignore check (AC-22, BUG-012). Instead of a fixed 2-frame window, wait for a real signal:
     * - the host commits [target] (selectedIndex == target) → done;
     * - the host picks something else → [syncSelection] animates there → done;
     * - a new gesture starts → done;
     * - otherwise, once [HOST_DECISION_TIMEOUT_MS] has elapsed *and* the release spring has settled
     *   (so an async host committing during the travel never sees a bounce), spring back to
     *   selectedIndex.
     */
    private fun awaitHostDecision(target: Int, selAtRelease: Int) {
        val serial = ++releaseSerial
        scope.launch {
            val start = SystemClock.uptimeMillis()
            while (true) {
                withFrameNanos { }
                if (serial != releaseSerial || active || dragging) return@launch
                val sel = selectedIndex
                if (sel == target || sel != selAtRelease) return@launch
                val elapsed = SystemClock.uptimeMillis() - start
                if (elapsed >= HOST_DECISION_TIMEOUT_MS && (!lensX.isRunning || elapsed >= HOST_DECISION_MAX_MS)) break
            }
            if (count > 0 && centers.isNotEmpty()) animateLens(centers[selectedIndex.coerceIn(0, count - 1)], lensX.velocity)
        }
    }

    internal fun onCancel() {
        if (!active) return
        active = false
        val wasDragging = dragStarted
        dragStarted = false
        catching = false
        dragging = false
        if (pressedNow) startRelease()
        if (wasDragging) {
            releaseStretch()
            if (centers.isNotEmpty()) animateLens(centers[selectedIndex.coerceIn(0, count - 1)], 0f)
        }
    }

    // ------------------------------------------------------------------------------------------
    // QA / test hooks (scripted input in dp from the bar's left edge, vertical center assumed)
    // ------------------------------------------------------------------------------------------

    /** Scripted touch-down at [xDp] (dp from the bar's physical left edge; mirrored like real touches in RTL). */
    @VisibleForTesting
    fun scriptDown(xDp: Float) = onDown(xDp, LiquidGlassTokens.BarHeight.value / 2f, SystemClock.uptimeMillis())

    /** Scripted move to [xDp]. */
    @VisibleForTesting
    fun scriptMove(xDp: Float) = onMove(xDp, LiquidGlassTokens.BarHeight.value / 2f, SystemClock.uptimeMillis())

    /** Scripted lift. */
    @VisibleForTesting
    fun scriptUp() = onUp(SystemClock.uptimeMillis())

    /** Scripted cancel (as if a parent intercepted the gesture). */
    @VisibleForTesting
    fun scriptCancel() = onCancel()

    // ------------------------------------------------------------------------------------------

    private fun snap(a: Animatable<Float, *>, v: Float) {
        if (a.value == v && !a.isRunning) return
        kick()
        scope.launch(start = CoroutineStart.UNDISPATCHED) { a.snapTo(v) }
    }

    private fun startPress() {
        pressedNow = true
        scope.launch {
            if (reduceMotion) press.animateTo(1f, tween(LiquidGlassTokens.FallbackFadeMillis, easing = LinearEasing))
            else press.animateTo(1f, LiquidGlassTokens.LensPressSpring)
        }
    }

    private fun startRelease() {
        pressedNow = false
        scope.launch {
            if (reduceMotion) press.animateTo(0f, tween(LiquidGlassTokens.FallbackFadeMillis, easing = LinearEasing))
            else press.animateTo(0f, LiquidGlassTokens.LensReleaseSpring)
        }
    }

    private fun releaseStretch() {
        scope.launch { returnStretch(stretchStart) }
        scope.launch { returnStretch(stretchEnd) }
    }

    private suspend fun returnStretch(a: Animatable<Float, *>) {
        if (reduceMotion) a.snapTo(0f) else a.animateTo(0f, LiquidGlassTokens.BarRubberBandReturnSpring)
    }

    private fun animateLens(target: Float, velocity: Float) {
        kick()
        scope.launch {
            if (reduceMotion) lensX.snapTo(target)
            else lensX.animateTo(target, LiquidGlassTokens.LensPositionSpring, initialVelocity = velocity)
        }
    }

    private fun haptic(threshold: Boolean) {
        if (!hapticsEnabled) return
        val v = view ?: return
        val type = when {
            Build.VERSION.SDK_INT >= 34 && threshold -> HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
            Build.VERSION.SDK_INT >= 34 -> HapticFeedbackConstants.SEGMENT_TICK
            Build.VERSION.SDK_INT >= 27 -> HapticFeedbackConstants.TEXT_HANDLE_MOVE
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        v.performHapticFeedback(type)
        if (Log.isLoggable(TAG, Log.DEBUG) || v.context.isDebuggable()) {
            Log.d(TAG, if (threshold) "haptic GestureThresholdActivate" else "haptic SegmentTick")
        }
    }
}

/** Minimum wait before treating an unanswered onSelect as a host rejection (BUG-012). */
internal const val HOST_DECISION_TIMEOUT_MS = 300L
/** Upper bound on that wait, even if the release spring is still moving. */
internal const val HOST_DECISION_MAX_MS = 900L

/**
 * Creates a [LiquidTabBarState]. Only needed to drive a [LiquidGlassTabBar] from a script
 * (QA replay) or to observe the lens position; otherwise the bar creates its own.
 */
@Composable
fun rememberLiquidTabBarState(): LiquidTabBarState {
    val scope = rememberCoroutineScope()
    return remember(scope) { LiquidTabBarState(scope) }
}
