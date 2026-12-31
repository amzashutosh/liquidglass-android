package io.liquidglass

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.focusable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.requestFocus
import androidx.compose.ui.unit.LayoutDirection
import android.util.Log
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Liquid-glass tab bar with a refracting lens that rests on [selectedIndex].
 *
 * - Height = 68 dp; width = incoming constraint. Slots = (W − 2·12 dp) / n. 2..5 items supported.
 * - [selectedIndex] is the single source of truth: the lens animates whenever it changes (tap, drag
 *   or programmatic). [onSelect] fires once per committed change (tap-up or drag release; also on a
 *   tap of the selected tab). If the host ignores it, the lens returns to [selectedIndex].
 * - The lens refracts the composite of [backdrop] + bar tint + icons/labels. It overflows the bar
 *   vertically (pressed: 7 dp top and bottom) and is not clipped: give the bar ≥ 8 dp vertical room
 *   and do not clip its parent. The rubber-band can stretch the bar up to 30 dp horizontally.
 *
 * @param backdrop content behind the bar to frost; null = tint only (the lens still refracts the bar).
 */
@Composable
fun LiquidGlassTabBar(
    items: List<LiquidTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LiquidBackdrop? = null,
    style: LiquidGlassStyle = LiquidGlassDefaults.barStyle(),
    lensStyle: LiquidGlassStyle = LiquidGlassDefaults.lensReleasedStyle(),
    lensPressedStyle: LiquidGlassStyle = LiquidGlassDefaults.lensPressedStyle(),
    selectedColor: Color = LiquidGlassTokens.SelectedTint,
    unselectedIconColor: Color = LiquidGlassTokens.UnselectedIcon,
    unselectedLabelColor: Color = LiquidGlassTokens.UnselectedLabel,
    showLabels: Boolean = true,
    hapticsEnabled: Boolean = true,
) {
    LiquidGlassTabBar(
        items, selectedIndex, onSelect, modifier, backdrop, style, lensStyle, lensPressedStyle,
        selectedColor, unselectedIconColor, unselectedLabelColor, showLabels, hapticsEnabled,
        state = rememberLiquidTabBarState(),
    )
}

/**
 * Same as the primary overload, with an explicit [state] (QA hook: scripted input via
 * [LiquidTabBarState.scriptDown] / [LiquidTabBarState.scriptMove] / [LiquidTabBarState.scriptUp]).
 */
@Composable
fun LiquidGlassTabBar(
    items: List<LiquidTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LiquidBackdrop? = null,
    style: LiquidGlassStyle = LiquidGlassDefaults.barStyle(),
    lensStyle: LiquidGlassStyle = LiquidGlassDefaults.lensReleasedStyle(),
    lensPressedStyle: LiquidGlassStyle = LiquidGlassDefaults.lensPressedStyle(),
    selectedColor: Color = LiquidGlassTokens.SelectedTint,
    unselectedIconColor: Color = LiquidGlassTokens.UnselectedIcon,
    unselectedLabelColor: Color = LiquidGlassTokens.UnselectedLabel,
    showLabels: Boolean = true,
    hapticsEnabled: Boolean = true,
    state: LiquidTabBarState,
) {
    val localDensity = LocalDensity.current
    val context = LocalContext.current
    val view = LocalView.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val n = items.size
    val sel = if (n == 0) 0 else selectedIndex.coerceIn(0, n - 1)
    val barStyle = remember(style) { style.sanitized() }
    val lensReleased = remember(lensStyle) { lensStyle.sanitized() }
    val lensPressed = remember(lensPressedStyle) { lensPressedStyle.sanitized() }
    val systemReduce = rememberSystemReduceMotion() // live (BUG-009)
    val reduce = style.reduceMotion ?: lensStyle.reduceMotion ?: systemReduce
    val touchSlopDp = with(localDensity) { LocalViewConfiguration.current.touchSlop.toDp().value }
    var widthDp by remember { mutableFloatStateOf(0f) }
    val labelsVisible = showLabels && localDensity.fontScale < LiquidGlassTokens.LabelHideFontScale
    val debuggable = remember(context) { context.isDebuggable() }

    SideEffect {
        state.configure(widthDp, n, sel, onSelect, reduce, hapticsEnabled, view, touchSlopDp, rtl)
    }
    // configure synchronously too, so the first syncSelection sees the right values
    state.configure(widthDp, n, sel, onSelect, reduce, hapticsEnabled, view, touchSlopDp, rtl)

    LaunchedEffect(sel, n, widthDp) { state.syncSelection(sel, n, widthDp) }
    LaunchedEffect(sel, n, widthDp, state.initialized) { state.syncTint(sel, n, widthDp) }
    LaunchedEffect(state) { state.runStretchLoop() }

    if (backdrop != null) {
        DisposableEffect(backdrop) {
            backdrop.consumers++
            onDispose { backdrop.consumers-- }
        }
    }

    val contentLayer = rememberGraphicsLayer()
    val barEffectLayer = rememberGraphicsLayer()
    val lensEffectLayer = rememberGraphicsLayer()
    val renderer = remember(contentLayer, barEffectLayer, lensEffectLayer) {
        TabBarRenderer(contentLayer, GlassPainter(barEffectLayer), GlassPainter(lensEffectLayer))
    }
    var focusedIndex by remember { mutableIntStateOf(-1) }

    Box(
        modifier
            .height(LiquidGlassTokens.BarHeight)
            .onSizeChanged { widthDp = it.width / localDensity.density }
            .onGloballyPositioned { coords -> renderer.position(backdrop, coords) }
            .pointerInput(state) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val d = localDensity.density
                    state.onDown(down.position.x / d, down.position.y / d, down.uptimeMillis)
                    var finished = false
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            // Batched samples (slow frames, fast swipes) carry the intermediate
                            // positions in `historical`; feed them to the velocity tracker so a
                            // fast fling is not mistaken for a stopped pointer (BUG-004 / AC-21).
                            for (hs in ch.historical) state.track(hs.position.x / d, hs.uptimeMillis)
                            if (ch.changedToUpIgnoreConsumed()) {
                                // BUG-004: movement delivered only with the UP event is a drag/fling,
                                // not a tap at the down position: feed the up position first.
                                if (ch.position != ch.previousPosition) {
                                    state.onMove(ch.position.x / d, ch.position.y / d, ch.uptimeMillis)
                                }
                                // A tap already handled elsewhere (consumed up) must not fire onSelect
                                // a second time (AC-22).
                                state.onUp(
                                    ch.uptimeMillis,
                                    tapHandledElsewhere = ch.isConsumed && !state.dragging,
                                    upPx = ch.position.x / d,
                                )
                                finished = true
                                break
                            }
                            state.onMove(ch.position.x / d, ch.position.y / d, ch.uptimeMillis)
                            if (state.dragging) ch.consume()
                        }
                    } finally {
                        if (!finished) state.onCancel()
                    }
                }
            }
            .drawWithContent {
                renderer.draw(
                    this, state, backdrop, n, sel, rtl, reduce, barStyle, lensReleased, lensPressed,
                    focusedIndex, selectedColor, debuggable,
                )
            }
            .selectableGroup()
            .semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = n) },
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = LiquidGlassTokens.BarHorizontalPadding),
        ) {
            items.forEachIndexed { i, tab ->
                LiquidTabItem(
                    tab = tab,
                    index = i,
                    selected = i == sel,
                    visualSelected = { (if (state.visualSelected >= 0) state.visualSelected else sel) == i },
                    selectedColor = selectedColor,
                    unselectedIconColor = unselectedIconColor,
                    unselectedLabelColor = unselectedLabelColor,
                    showLabel = labelsVisible,
                    onClick = { onSelect(i) },
                    onFocusChange = { f ->
                        if (f) focusedIndex = i else if (focusedIndex == i) focusedIndex = -1
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

/**
 * Draw pipeline of [LiquidGlassTabBar]. Long-lived holders and source lambdas: no allocation per frame
 * in steady state (BUG-010). All motion state is logical (from the start edge) and mirrored here for
 * RTL (BUG-006).
 *
 * Per frame, in order:
 * 1. Ambient + contact shadow of the (stretched / wrapping) bar shape.
 * 2. [contentLayer] = bar tint + rim + icons/labels (drawContent), **without** the blurred backdrop.
 * 3. The bar outside the lens: blurred backdrop optics, then [contentLayer], with the lens cut out.
 * 4. The lens over the **sharp** backdrop + [contentLayer] (BUG-001): refraction, magnification,
 *    dispersion + rim tint, then lens tint and rim.
 * 5. Keyboard focus ring (BUG-007).
 */
internal class TabBarRenderer(
    private val contentLayer: GraphicsLayer,
    private val barPainter: GlassPainter,
    private val lensPainter: GlassPainter,
) {
    private val barParams = GlassParams()
    private val lensParams = GlassParams()
    private val barOptics = OpticsPx()
    private val lensOptics = OpticsPx()
    private val lensPath = Path()
    private val edges = FloatArray(2)
    private var barStyleRef: LiquidGlassStyle? = null

    /** Offset of the bar inside the backdrop's recorded node (snapshot state: redraws on change). */
    var offset by mutableStateOf(Offset.Unspecified)
        private set
    /** True if the bar sits inside its own backdrop's recorded subtree (BUG-011). */
    private var insideBackdrop = false
    private var warned = false

    // ---- Fields read by the long-lived lambdas below ----
    private var contentScope: ContentDrawScope? = null
    private var srcBackdrop: LiquidBackdrop? = null
    private var srcOffset = Offset.Zero
    private var barL = 0f
    private var barR = 0f
    private var barH = 0f
    private var barTier = LiquidFallback.Full
    private var dens = 1f

    private val recordContent: DrawScope.() -> Unit = {
        val r = barH / 2f
        with(barPainter) {
            drawTint(
                barL, 0f, barR, barH, r, barParams.tint, barParams.tintAlpha,
                fallbackSolid = if (barTier == LiquidFallback.Solid) LiquidGlassTokens.BarFallbackTint else Color.Unspecified,
            )
            drawRim(
                barL, 0f, barR, barH, r, barParams.hlWidthDp * dens, barParams.hlAlpha, barParams.hlIntensity,
                barParams.hlAngle, dens, outerLineAlpha = LiquidGlassTokens.BarOuterLineAlpha,
            )
        }
        contentScope?.drawContent()
    }

    private val backdropSource: DrawScope.() -> Unit = {
        val b = srcBackdrop
        if (b != null) translate(-srcOffset.x, -srcOffset.y) { drawLayer(b.layer) }
    }

    private val lensSources: DrawScope.() -> Unit = {
        val b = srcBackdrop
        if (b != null) translate(-srcOffset.x, -srcOffset.y) { drawLayer(b.layer) }
        drawLayer(contentLayer)
    }

    fun position(backdrop: LiquidBackdrop?, coords: LayoutCoordinates) {
        insideBackdrop = backdrop != null && backdrop.contains(coords)
        val o = backdrop?.offsetOf(coords) ?: Offset.Unspecified
        if (o != offset) offset = o
    }

    fun draw(
        scope: ContentDrawScope,
        state: LiquidTabBarState,
        backdrop: LiquidBackdrop?,
        n: Int,
        sel: Int,
        rtl: Boolean,
        reduce: Boolean,
        barStyle: LiquidGlassStyle,
        lensReleased: LiquidGlassStyle,
        lensPressed: LiquidGlassStyle,
        focusedIndex: Int,
        selectedColor: Color,
        debuggable: Boolean,
    ): Unit = with(scope) {
        val d = density
        dens = d
        val w = size.width
        val h = size.height
        @Suppress("UNUSED_VARIABLE") val track = backdrop?.rootPosition
        if (barStyleRef !== barStyle) { barParams.set(barStyle); barStyleRef = barStyle }
        barTier = resolveTier(barStyle.forceFallback)
        val lensTier = resolveTier(lensReleased.forceFallback ?: barStyle.forceFallback)
        val pad = LiquidGlassTokens.BarHorizontalPadding.value

        // ---- Backdrop source + recursion guard (BUG-011, same rule as Modifier.liquidGlass) ----
        val off = offset
        val recursion = backdrop != null && (backdrop.isRecording || insideBackdrop)
        if (recursion && !warned) {
            warned = true
            if (debuggable) Log.w(TAG, "LiquidGlassTabBar is placed inside its own liquidBackdrop subtree; backdrop skipped.")
        }
        val useBackdrop = backdrop != null && !recursion && off != Offset.Unspecified
        srcBackdrop = if (useBackdrop) backdrop else null
        srcOffset = if (useBackdrop) off else Offset.Zero

        // ---- Lens geometry (spec §3, §5), logical px ----
        val p = state.press.value
        val pc = p.coerceIn(0f, 1f)
        val s = if (reduce) 0f else state.stretchS.coerceIn(0f, 1f)
        val sx = LiquidMotion.stretchScaleX(s)
        val sy = LiquidMotion.stretchScaleY(sx)
        val baseW = LiquidMotion.lerp(LiquidGlassTokens.LensReleasedWidth.value, LiquidGlassTokens.LensPressedWidth.value, p)
        val baseH = LiquidMotion.lerp(LiquidGlassTokens.LensReleasedHeight.value, LiquidGlassTokens.LensPressedHeight.value, p)
        val lw = baseW * sx * d
        val lh = baseH * sy * d
        val wDp = w / d
        // BUG-005: until the state has snapped for this width / count, place the lens on selectedIndex
        // synchronously so the very first frame already shows it.
        val cxLog = if (state.needsSnap(n, wDp)) LiquidMotion.tabCenter(wDp, pad, n, sel) * d else state.lensX.value * d
        val cy = h / 2f
        val lensRadius = min(lw, lh) / 2f
        val cx = LiquidMotion.toPhysical(cxLog, w, rtl)
        val lensL = cx - lw / 2f
        val lensT = cy - lh / 2f
        val lensR = cx + lw / 2f
        val lensB = cy + lh / 2f

        // ---- Bar geometry: rubber band + containment (spec §4, amendment §4), logical -> physical ----
        if (n > 0) {
            LiquidMotion.barEdges(
                0f, w, state.stretchStart.value * d, state.stretchEnd.value * d,
                cxLog - lw / 2f, cxLog + lw / 2f, LiquidGlassTokens.RubberBandLensMargin.value * d, edges,
            )
            LiquidMotion.mirrorEdges(edges, w, rtl)
        } else {
            edges[0] = 0f; edges[1] = w
        }
        barL = edges[0]; barR = edges[1]; barH = h
        val barRadius = h / 2f

        // 1. Shadows (outside the bar shape)
        with(barPainter) {
            if (barParams.hasShadow) {
                drawShadow(barL, 0f, barR, h, barRadius, barParams.shadowColor, barParams.shadowAlpha,
                    barParams.shadowBlurDp * d, barParams.shadowOffsetDp * d)
                drawShadow(barL, 0f, barR, h, barRadius, barParams.shadowColor, LiquidGlassTokens.BarContactShadowAlpha,
                    LiquidGlassTokens.BarContactShadowBlur.value * d, LiquidGlassTokens.BarContactShadowOffsetY.value * d)
            }
        }

        // 2. Bar content layer: tint + rim + icons/labels (no blurred backdrop)
        contentScope = this
        contentLayer.record(IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)), recordContent)
        contentScope = null

        // 3. Bar outside the lens: blurred backdrop + content, lens region cut out
        if (n <= 0) {
            drawBarBody(d, h, barRadius)
            srcBackdrop = null
            return@with
        }
        lensPainter.roundRectPath(lensL, lensT, lensR, lensB, lensRadius, lensPath)
        clipPath(lensPath, ClipOp.Difference) { drawBarBody(d, h, barRadius) }

        // 4. Lens (drawn above the bar, not clipped by it): sharp backdrop + bar content
        lensParams.lerp(lensReleased, lensPressed, pc)
        with(lensPainter) {
            if (lensParams.hasShadow) {
                drawShadow(lensL, lensT, lensR, lensB, lensRadius, lensParams.shadowColor, lensParams.shadowAlpha,
                    lensParams.shadowBlurDp * d, lensParams.shadowOffsetDp * d)
            }
            lensOptics.set(lensParams, d)
            lensOptics.blur = 0f // AC-11: content inside the lens is never blurred
            lensOptics.amount *= 1f + LiquidGlassTokens.MotionRefractionBoost * s
            lensOptics.setChromatic(lensParams.chromatic * (1f + LiquidGlassTokens.MotionChromaticBoost * s), d)
            if (reduce) {
                lensOptics.setChromatic(0f, d)
                lensOptics.amount *= 0.5f
            }
            // Clear-glass body (UX amendment R3): the shader lifts light content towards white and
            // shades the inner edge, so the lens reads as a drop of glass without a painted ring.
            val full = lensTier == LiquidFallback.Full
            lensOptics.lift = if (full) LiquidGlassTokens.LensLift else 0f
            lensOptics.edgeW = if (full) LiquidGlassTokens.LensEdgeShadeWidth.value * d else 0f
            drawOptics(lensL, lensT, lensR, lensB, lensRadius, lensOptics, lensTier, lensSources)
            // Fallback tiers have no shader: the light tint and a faint outline stand in for the glass body.
            if (!full) drawTint(lensL, lensT, lensR, lensB, lensRadius, lensParams.tint, lensParams.tintAlpha)
            val edge = if (full) 0f else 0.09f
            drawRim(lensL, lensT, lensR, lensB, lensRadius, lensParams.hlWidthDp * d, lensParams.hlAlpha,
                lensParams.hlIntensity, lensParams.hlAngle, d, outerLineAlpha = edge)
            if (lensTier != LiquidFallback.Full && !reduce) drawFakeFringes(lensL, lensT, lensR, lensB, lensRadius, d, pc)

            // 5. Focus ring around the focused slot (spec §8): 2 dp, selected colour at 0.6 alpha
            if (focusedIndex in 0 until n) {
                val slot = (w - 2f * pad * d) / n
                val c = LiquidMotion.toPhysical(LiquidMotion.tabCenter(wDp, pad, n, focusedIndex) * d, w, rtl)
                val inset = 4f * d
                drawFocusRing(
                    c - slot / 2f, inset, c + slot / 2f, h - inset, 18f * d, 2f * d,
                    selectedColor.copy(alpha = 0.6f * selectedColor.alpha),
                )
            }
        }
        srcBackdrop = null
    }

    private fun DrawScope.drawBarBody(d: Float, h: Float, radius: Float) {
        if (srcBackdrop != null && barTier != LiquidFallback.Solid) {
            with(barPainter) {
                drawOptics(barL, 0f, barR, h, radius, barOptics.set(barParams, d), barTier, backdropSource)
            }
        }
        drawLayer(contentLayer)
    }
}

@Composable
private fun LiquidTabItem(
    tab: LiquidTab,
    index: Int,
    selected: Boolean,
    visualSelected: () -> Boolean,
    selectedColor: Color,
    unselectedIconColor: Color,
    unselectedLabelColor: Color,
    showLabel: Boolean,
    onClick: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val vis = visualSelected()
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val spec = tween<Color>(LiquidGlassTokens.TintCrossfadeMillis, easing = FastOutSlowInEasing)
    val iconColor = animateColorAsState(if (vis) selectedColor else unselectedIconColor, spec, label = "icon")
    val labelColor = animateColorAsState(if (vis) selectedColor else unselectedLabelColor, spec, label = "label")
    val painter = rememberVectorPainter(if (vis && tab.selectedIcon != null) tab.selectedIcon else tab.icon)
    val description = tab.contentDescription ?: tab.label
    Layout(
        // Semantics only (equivalent to Modifier.selectable(role = Tab) for accessibility, but
        // without a second pointer-input node): taps are handled by the bar's single gesture
        // detector so onSelect fires exactly once; TalkBack double-tap uses the onClick action.
        // Keyboard / D-pad (BUG-007): focusable, Enter / DPAD_CENTER / Space selects; the 2 dp focus
        // ring is drawn by the bar above the lens.
        modifier = modifier
            .onFocusChanged { if (it.isFocused != focused) { focused = it.isFocused; onFocusChange(it.isFocused) } }
            .onPreviewKeyEvent { e ->
                val activate = e.key == Key.Enter || e.key == Key.DirectionCenter ||
                    e.key == Key.NumPadEnter || e.key == Key.Spacebar
                if (!activate) return@onPreviewKeyEvent false
                if (e.type == KeyEventType.KeyUp) onClick()
                true
            }
            .focusRequester(focusRequester)
            .focusable()
            .clearAndSetSemantics {
            role = Role.Tab
            this.focused = focused
            requestFocus { focusRequester.requestFocus(); true }
            this.selected = selected
            contentDescription = description
            stateDescription = if (selected) "Selected" else "Not selected"
            collectionItemInfo = CollectionItemInfo(rowIndex = 0, rowSpan = 1, columnIndex = index, columnSpan = 1)
            onClick { onClick(); true }
        },
        content = {
            Box(
                Modifier
                    .size(LiquidGlassTokens.IconSize)
                    .drawBehind {
                        with(painter) { draw(size, colorFilter = ColorFilter.tint(iconColor.value)) }
                    },
            )
            if (showLabel) {
                BasicText(
                    text = tab.label,
                    style = TextStyle(
                        fontSize = LiquidGlassTokens.LabelFontSize,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = { labelColor.value },
                )
            }
        },
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val loose = Constraints(maxWidth = w, maxHeight = h)
        val icon = measurables[0].measure(loose)
        val label = measurables.getOrNull(1)?.measure(loose)
        layout(w, h) {
            val iconCy = if (label != null) h * LiquidGlassTokens.IconCenterYFraction else h / 2f
            icon.place((w - icon.width) / 2, (iconCy - icon.height / 2f).roundToInt())
            if (label != null) {
                val ly = h * LiquidGlassTokens.LabelCenterYFraction - label.height / 2f
                label.place((w - label.width) / 2, ly.roundToInt())
            }
        }
    }
}
