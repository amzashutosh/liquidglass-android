package io.liquidglass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo

/**
 * A recorded snapshot of some content that glass elements can blur and refract.
 *
 * Create with [rememberLiquidBackdrop], record with [Modifier.liquidBackdrop], consume with
 * [Modifier.liquidGlass] / [LiquidGlassTabBar] / [LiquidGlassSurface] / [LiquidGlassButton].
 * Multiple glass nodes may share one backdrop.
 */
@Stable
class LiquidBackdrop internal constructor(
    /** The recorded content (re-recorded every time the recorded node draws). */
    val layer: GraphicsLayer,
) {
    /** Layout coordinates of the recorded node, or null before the first layout. */
    var coordinates: LayoutCoordinates? = null
        internal set

    /** Root position of the recorded node; snapshot state so glass redraws when the backdrop moves. */
    internal var rootPosition by mutableStateOf(Offset.Unspecified)

    /** Number of attached glass consumers; recording happens only while > 0. */
    internal var consumers by mutableIntStateOf(0)

    /** True while the backdrop node is recording (recursion guard). */
    internal var isRecording: Boolean = false

    /** Offset of [glass] relative to the recorded node, or null if unknown. */
    internal fun offsetOf(glass: LayoutCoordinates): Offset? {
        val bc = coordinates ?: return null
        if (!bc.isAttached || !glass.isAttached) return null
        return try { bc.localPositionOf(glass, Offset.Zero) } catch (_: Throwable) { null }
    }

    /** True if [glass] lies inside the recorded subtree (would recurse). */
    internal fun contains(glass: LayoutCoordinates): Boolean {
        val bc = coordinates ?: return false
        var c: LayoutCoordinates? = glass
        var guard = 0
        while (c != null && guard++ < 512) {
            if (c === bc) return true
            c = c.parentCoordinates
        }
        return false
    }
}

/** Creates and remembers a [LiquidBackdrop]. */
@Composable
fun rememberLiquidBackdrop(): LiquidBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidBackdrop(layer) }
}

/**
 * Records this node's content into [backdrop].layer each frame, then draws it normally.
 *
 * Records only while at least one glass node consumes the backdrop; costs nothing otherwise.
 * A glass node must not be placed inside this subtree (it would be skipped, with a debug warning).
 */
fun Modifier.liquidBackdrop(backdrop: LiquidBackdrop): Modifier = this then LiquidBackdropElement(backdrop)

private class LiquidBackdropElement(val backdrop: LiquidBackdrop) : ModifierNodeElement<LiquidBackdropNode>() {
    override fun create() = LiquidBackdropNode(backdrop)
    override fun update(node: LiquidBackdropNode) { node.backdrop = backdrop }
    override fun equals(other: Any?) = other is LiquidBackdropElement && other.backdrop === backdrop
    override fun hashCode() = backdrop.hashCode()
    override fun InspectorInfo.inspectableProperties() { name = "liquidBackdrop" }
}

private class LiquidBackdropNode(var backdrop: LiquidBackdrop) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        backdrop.coordinates = coordinates
        val p = coordinates.positionInRoot()
        if (p != backdrop.rootPosition) backdrop.rootPosition = p
    }

    override fun onDetach() {
        backdrop.coordinates = null
    }

    override fun ContentDrawScope.draw() {
        val b = backdrop
        if (b.consumers <= 0) {
            drawContent()
            return
        }
        b.isRecording = true
        try {
            b.layer.record { this@draw.drawContent() }
        } finally {
            b.isRecording = false
        }
        drawLayer(b.layer)
    }
}
