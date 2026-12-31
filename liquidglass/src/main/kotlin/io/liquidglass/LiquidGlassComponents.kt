package io.liquidglass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A glass panel: [content] drawn over a blurred, refracted region of [backdrop], clipped to [shape].
 */
@Composable
fun LiquidGlassSurface(
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LiquidGlassTokens.BarCornerRadius),
    style: LiquidGlassStyle = LiquidGlassDefaults.surfaceStyle(),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.liquidGlass(backdrop, shape, style), content = content)
}

/**
 * A glass button. Press: scale 1.06 (LensPressSpring) and optics lerp toward
 * [LiquidGlassDefaults.lensPressedStyle]; release: LensReleaseSpring. Disabled: alpha 0.5, no press.
 * Minimum size 48×48 dp, Role.Button.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    style: LiquidGlassStyle = LiquidGlassDefaults.buttonStyle(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val systemReduce = rememberSystemReduceMotion()
    val reduce = style.reduceMotion ?: systemReduce
    val press = remember { Animatable(0f) }
    LaunchedEffect(pressed, enabled) {
        val target = if (pressed && enabled) 1f else 0f
        when {
            reduce -> press.animateTo(target, tween(LiquidGlassTokens.FallbackFadeMillis, easing = LinearEasing))
            target == 1f -> press.animateTo(1f, LiquidGlassTokens.LensPressSpring)
            else -> press.animateTo(0f, LiquidGlassTokens.LensReleaseSpring)
        }
    }
    val pressedStyle = remember(style) {
        val p = LiquidGlassDefaults.controlPressedStyle()
        p.copy(blurRadius = style.blurRadius, tint = style.tint, tintAlpha = style.tintAlpha * 0.6f, shadow = style.shadow ?: p.shadow,
            reduceMotion = style.reduceMotion, forceFallback = style.forceFallback)
    }
    Row(
        modifier
            .graphicsLayer {
                val s = 1f + 0.06f * press.value
                scaleX = s; scaleY = s
                alpha = if (enabled) 1f else 0.5f
            }
            .defaultMinSize(minWidth = LiquidGlassTokens.TabMinTouchTarget, minHeight = LiquidGlassTokens.TabMinTouchTarget)
            .liquidGlassMorph(backdrop, shape, style, pressedStyle) { press.value }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * P2: a 52×32 dp switch whose thumb is a liquid lens. The thumb rests at 28×28 dp (mostly white
 * glass) and widens to 38×28 dp while pressed, turning into a clear lens that refracts the track and
 * the backdrop under it (BUG-016). It travels with a LensPositionSpring-based spring and mirrors in RTL.
 * Not implemented in v1: drag-to-toggle, velocity stretch and rubber-band on the thumb.
 */
@Composable
fun LiquidGlassToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedTrackColor: Color = Color(0xFF34C759),
    style: LiquidGlassStyle = LiquidGlassDefaults.toggleStyle(),
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val systemReduce = rememberSystemReduceMotion()
    val reduce by rememberUpdatedState(style.reduceMotion ?: systemReduce)
    val pos = remember { Animatable(if (checked) 1f else 0f) }
    val press = remember { Animatable(0f) }
    LaunchedEffect(checked) {
        if (reduce) pos.snapTo(if (checked) 1f else 0f)
        else pos.animateTo(if (checked) 1f else 0f, LiquidGlassTokens.LensPositionSpring.let {
            androidx.compose.animation.core.spring(it.dampingRatio, it.stiffness * 2.5f, 0.001f)
        })
    }
    LaunchedEffect(pressed) {
        when {
            reduce -> press.animateTo(if (pressed) 1f else 0f, tween(LiquidGlassTokens.FallbackFadeMillis, easing = LinearEasing))
            else -> press.animateTo(if (pressed) 1f else 0f, if (pressed) LiquidGlassTokens.LensPressSpring else LiquidGlassTokens.LensReleaseSpring)
        }
    }
    val track by animateColorAsState(if (checked) checkedTrackColor else Color(0x29787880), label = "track")
    // Rest: mostly-white glass knob; pressed: clear lens (lens-pressed optics, no shadow).
    val released = remember(style) { style.copy(tint = Color.White, tintAlpha = 0.72f).sanitized() }
    val pressedStyle = remember(style) {
        LiquidGlassDefaults.controlPressedStyle().copy(
            shadow = null, refractionHeight = 8.dp, refractionAmount = 10.dp, chromaticAberration = 0.3f,
            forceFallback = style.forceFallback,
        ).sanitized()
    }
    val effectLayer = rememberGraphicsLayer()
    val renderer = remember(effectLayer) { ToggleRenderer(GlassPainter(effectLayer)) }
    DisposableEffect(backdrop) {
        backdrop.consumers++
        onDispose { backdrop.consumers-- }
    }
    val toggleMod = if (onCheckedChange != null) {
        Modifier.toggleable(checked, interaction, indication = null, enabled = enabled, role = Role.Switch) { onCheckedChange(it) }
    } else Modifier
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .then(toggleMod)
            .size(52.dp, 32.dp)
            .onGloballyPositioned { renderer.position(backdrop, it) }
            .drawBehind {
                renderer.draw(this, backdrop, track, pos.value, press.value, released, pressedStyle)
            },
    )
}

/** Draw state of a [LiquidGlassToggle]: long-lived holders, no per-frame allocation. */
private class ToggleRenderer(val painter: GlassPainter) {
    val params = GlassParams()
    val optics = OpticsPx()
    var offset by mutableStateOf(Offset.Unspecified)
    var inside = false
    // Source lambda fields
    var srcBackdrop: LiquidBackdrop? = null
    var srcOffset = Offset.Zero
    var srcTrack = Color.Transparent
    var srcW = 0f
    var srcH = 0f
    val sources: DrawScope.() -> Unit = {
        val b = srcBackdrop
        if (b != null) translate(-srcOffset.x, -srcOffset.y) { drawLayer(b.layer) }
        drawRoundRect(srcTrack, Offset.Zero, Size(srcW, srcH), CornerRadius(srcH / 2f, srcH / 2f))
    }

    fun position(backdrop: LiquidBackdrop, coords: androidx.compose.ui.layout.LayoutCoordinates) {
        inside = backdrop.contains(coords)
        val o = backdrop.offsetOf(coords) ?: Offset.Unspecified
        if (o != offset) offset = o
    }

    fun draw(
        scope: DrawScope, backdrop: LiquidBackdrop, track: Color, pos: Float, press: Float,
        released: LiquidGlassStyle, pressed: LiquidGlassStyle,
    ) = with(scope) {
        val d = density
        val w = size.width
        val h = size.height
        drawRoundRect(track, cornerRadius = CornerRadius(h / 2f, h / 2f))
        val p = press.coerceIn(0f, 1f)
        val pw = 10f * d * press
        val tw = 28f * d + pw
        val th = 28f * d
        val travel = w - 28f * d - 4f * d - pw
        var l = 2f * d + travel * pos
        if (layoutDirection == LayoutDirection.Rtl) l = w - l - tw
        val t = (h - th) / 2f
        val r = l + tw
        val b = t + th
        params.lerp(released, pressed, p)
        val tier = resolveTier(params.forceFallback)
        val useBackdrop = !backdrop.isRecording && !inside && offset != Offset.Unspecified
        srcBackdrop = if (useBackdrop && tier != LiquidFallback.Solid) backdrop else null
        srcOffset = if (useBackdrop) offset else Offset.Zero
        srcTrack = track; srcW = w; srcH = h
        with(painter) {
            drawShadow(l, t, r, b, th / 2f, Color.Black, 0.12f * (1f - p) + 0.06f, 4f * d, 1.5f * d)
            optics.set(params, d)
            drawOptics(l, t, r, b, th / 2f, optics, tier, sources)
            drawTint(l, t, r, b, th / 2f, params.tint, params.tintAlpha)
            drawRim(l, t, r, b, th / 2f, params.hlWidthDp * d, params.hlAlpha, params.hlIntensity, params.hlAngle, d, outerLineAlpha = 0.06f)
        }
        srcBackdrop = null
    }
}
