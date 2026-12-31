package io.liquidglass

import android.util.Log
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Draws the region of [backdrop] under this node with blur + refraction, clipped to [shape].
 *
 * Draw order: shadow (outside the clip) → backdrop region (blur, then refraction / magnification /
 * chromatic aberration) → tint → specular rim → rim stroke → the node's own content.
 *
 * The rendering tier is chosen by `SDK_INT` (spec §8): API 33+ AGSL optics, API 31–32 blur only,
 * API 24–30 solid tint. The optics use a rounded-rect model; the corner radius is taken from
 * [style].cornerRadius if specified, otherwise from [shape] (CircleShape = fully rounded).
 *
 * Usage: `Box { Content(Modifier.liquidBackdrop(b)); Glass(Modifier.liquidGlass(b)) }`. A glass node
 * placed inside its own backdrop subtree is skipped (no recursion) and logs one warning in debug builds.
 */
fun Modifier.liquidGlass(
    backdrop: LiquidBackdrop,
    shape: Shape = CircleShape,
    style: LiquidGlassStyle = LiquidGlassDefaults.surfaceStyle(),
): Modifier = this then LiquidGlassElement(backdrop, shape, style, null, null)

/**
 * Internal variant that morphs between [released] and [pressed] by [progress] (read lazily in the draw
 * phase: no recomposition and no style allocation per frame, BUG-010).
 */
internal fun Modifier.liquidGlassMorph(
    backdrop: LiquidBackdrop,
    shape: Shape,
    released: LiquidGlassStyle,
    pressed: LiquidGlassStyle,
    progress: () -> Float,
): Modifier = this then LiquidGlassElement(backdrop, shape, released, pressed, progress)

private class LiquidGlassElement(
    val backdrop: LiquidBackdrop,
    val shape: Shape,
    val style: LiquidGlassStyle,
    val pressed: LiquidGlassStyle?,
    val progress: (() -> Float)?,
) : ModifierNodeElement<LiquidGlassNode>() {
    override fun create() = LiquidGlassNode(backdrop, shape, style, pressed, progress)
    override fun update(node: LiquidGlassNode) = node.update(backdrop, shape, style, pressed, progress)
    override fun equals(other: Any?) = other is LiquidGlassElement && other.backdrop === backdrop &&
        other.shape == shape && other.style == style && other.pressed == pressed && other.progress === progress
    override fun hashCode(): Int {
        var h = backdrop.hashCode()
        h = 31 * h + shape.hashCode()
        h = 31 * h + style.hashCode()
        h = 31 * h + (pressed?.hashCode() ?: 0)
        h = 31 * h + (progress?.hashCode() ?: 0)
        return h
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "liquidGlass"
        properties["shape"] = shape
        properties["style"] = style
    }
}

internal class LiquidGlassNode(
    private var backdrop: LiquidBackdrop,
    private var shape: Shape,
    style: LiquidGlassStyle,
    pressed: LiquidGlassStyle?,
    private var progress: (() -> Float)?,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode {

    private var painter: GlassPainter? = null
    private var effectLayer: androidx.compose.ui.graphics.layer.GraphicsLayer? = null
    private var coords: LayoutCoordinates? = null
    private var offset: Offset = Offset.Unspecified
    private var warned = false
    private val optics = OpticsPx()
    private val params = GlassParams()

    // Sanitized styles, recomputed only when the style changes (BUG-010).
    private var styleA: LiquidGlassStyle = style.sanitized()
    private var styleB: LiquidGlassStyle? = pressed?.sanitized()

    // Outline cache (BUG-010): re-created only when size / direction / density / shape change.
    private var outline: Outline? = null
    private var outlineSize = Size.Unspecified
    private var outlineDir: LayoutDirection? = null
    private var outlineDensity = 0f
    private var outlineShape: Shape? = null

    // Long-lived source lambda: reads [srcOffset] instead of capturing per frame.
    private var srcOffset = Offset.Zero
    private val backdropSource: DrawScope.() -> Unit = {
        translate(-srcOffset.x, -srcOffset.y) { drawLayer(backdrop.layer) }
    }

    override val shouldAutoInvalidate: Boolean get() = false

    fun update(b: LiquidBackdrop, s: Shape, st: LiquidGlassStyle, pr: LiquidGlassStyle?, pg: (() -> Float)?) {
        if (b !== backdrop) {
            if (isAttached) { backdrop.consumers--; b.consumers++ }
            backdrop = b
        }
        shape = s
        styleA = st.sanitized()
        styleB = pr?.sanitized()
        progress = pg
        invalidateDraw()
    }

    override fun onAttach() {
        val layer = requireGraphicsContext().createGraphicsLayer()
        effectLayer = layer
        painter = GlassPainter(layer)
        backdrop.consumers++
    }

    override fun onDetach() {
        backdrop.consumers--
        effectLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        effectLayer = null
        coords = null
        painter = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        coords = coordinates
        val o = backdrop.offsetOf(coordinates) ?: Offset.Unspecified
        if (o != offset) {
            offset = o
            invalidateDraw()
        }
    }

    private fun outlineFor(size: Size, dir: LayoutDirection, density: Density): Outline {
        val cached = outline
        if (cached != null && outlineSize == size && outlineDir == dir && outlineDensity == density.density &&
            outlineShape === shape
        ) return cached
        return shape.createOutline(size, dir, density).also {
            outline = it; outlineSize = size; outlineDir = dir; outlineDensity = density.density; outlineShape = shape
        }
    }

    override fun ContentDrawScope.draw() {
        @Suppress("UNUSED_VARIABLE")
        val track = backdrop.rootPosition // re-draw when the backdrop node moves
        val p = painter
        val c = coords
        if (p == null) { drawContent(); return }
        val b = styleB
        val pg = progress
        if (b != null && pg != null) params.lerp(styleA, b, pg()) else params.set(styleA)
        val recursion = backdrop.isRecording || (c != null && backdrop.contains(c))
        if (recursion) {
            if (!warned) {
                warned = true
                if (currentValueOf(LocalContext).isDebuggable()) {
                    Log.w(TAG, "liquidGlass is placed inside its own liquidBackdrop subtree; glass skipped.")
                }
            }
            drawContent()
            return
        }
        val off = if (c != null) backdrop.offsetOf(c) ?: offset else offset
        val tier = resolveTier(params.forceFallback)
        val ol = outlineFor(size, layoutDirection, this)
        val radius = if (!params.cornerRadiusDp.isNaN()) params.cornerRadiusDp * density else outlineRadius(ol)
        val genericPath = (ol as? Outline.Generic)?.path
        if (genericPath != null) clipPath(genericPath) { drawBody(p, off, tier, radius) } else drawBody(p, off, tier, radius)
        drawContent()
    }

    private fun DrawScope.drawBody(p: GlassPainter, off: Offset, tier: LiquidFallback, radius: Float) {
        val d = density
        val w = size.width
        val h = size.height
        with(p) {
            if (params.hasShadow) {
                drawShadow(0f, 0f, w, h, radius, params.shadowColor, params.shadowAlpha, params.shadowBlurDp * d, params.shadowOffsetDp * d)
            }
            if (tier != LiquidFallback.Solid && off != Offset.Unspecified) {
                srcOffset = off
                drawOptics(0f, 0f, w, h, radius, optics.set(params, d), tier, backdropSource)
            }
            drawTint(
                0f, 0f, w, h, radius, params.tint, params.tintAlpha,
                fallbackSolid = if (tier == LiquidFallback.Solid) {
                    params.tint.copy(alpha = maxOf(params.tintAlpha, LiquidGlassTokens.BarFallbackTint.alpha))
                } else Color.Unspecified,
            )
            drawRim(
                0f, 0f, w, h, radius, params.hlWidthDp * d, params.hlAlpha, params.hlIntensity, params.hlAngle, d,
                outerLineAlpha = LiquidGlassTokens.BarOuterLineAlpha,
            )
        }
    }
}

internal fun outlineRadius(outline: Outline): Float = when (outline) {
    is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
    is Outline.Rectangle -> 0f
    is Outline.Generic -> {
        val b = outline.path.getBounds()
        minOf(b.width, b.height) / 2f
    }
}
