package io.liquidglass.sample

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import io.liquidglass.LiquidTab

// Tab icons drawn to match the reference video (iOS-style filled glyphs) on a 28 dp grid.
// The tab bar tints them, so the fill colour here is irrelevant.
private val Ink = SolidColor(Color.Black)

private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 28.dp, 28.dp, 28f, 28f).apply(block).build()

/** Filled, rounded house with a door cut-out. */
val HomeFilled: ImageVector by lazy {
    icon("HomeFilled") {
        path(fill = Ink) {
            moveTo(12.2f, 2.9f); quadTo(14f, 1.5f, 15.8f, 2.9f)
            lineTo(24.4f, 9.7f); quadTo(25.8f, 10.8f, 25.8f, 12.6f)
            lineTo(25.8f, 22.6f); quadTo(25.8f, 26f, 22.4f, 26f)
            lineTo(18.4f, 26f); lineTo(18.4f, 19.6f); quadTo(18.4f, 17.6f, 16.4f, 17.6f)
            lineTo(11.6f, 17.6f); quadTo(9.6f, 17.6f, 9.6f, 19.6f); lineTo(9.6f, 26f)
            lineTo(5.6f, 26f); quadTo(2.2f, 26f, 2.2f, 22.6f)
            lineTo(2.2f, 12.6f); quadTo(2.2f, 10.8f, 3.6f, 9.7f); close()
        }
    }
}

/** Filled 2×2 grid of rounded squares. */
val GridFilled: ImageVector by lazy {
    icon("GridFilled") {
        fun sq(x: Float, y: Float) = path(fill = Ink) {
            val s = 9.8f; val r = 2.9f
            moveTo(x + r, y); lineTo(x + s - r, y); quadTo(x + s, y, x + s, y + r)
            lineTo(x + s, y + s - r); quadTo(x + s, y + s, x + s - r, y + s)
            lineTo(x + r, y + s); quadTo(x, y + s, x, y + s - r)
            lineTo(x, y + r); quadTo(x, y, x + r, y); close()
        }
        sq(3.1f, 3.1f); sq(15.1f, 3.1f); sq(3.1f, 15.1f); sq(15.1f, 15.1f)
    }
}

/** Broadcast glyph: a dot between two pairs of arcs. */
val RadioWaves: ImageVector by lazy {
    icon("RadioWaves") {
        path(fill = Ink) {
            moveTo(16f, 14f); arcTo(2f, 2f, 0f, true, true, 12f, 14f); arcTo(2f, 2f, 0f, true, true, 16f, 14f); close()
        }
        fun arc(x: Float, yTop: Float, yBottom: Float, r: Float, right: Boolean) =
            path(stroke = Ink, strokeLineWidth = 2.7f, strokeLineCap = StrokeCap.Round) {
                moveTo(x, yTop); arcTo(r, r, 0f, false, right, x, yBottom)
            }
        arc(17.6f, 8.9f, 19.1f, 6.2f, true); arc(10.4f, 8.9f, 19.1f, 6.2f, false)
        arc(20.6f, 4.6f, 23.4f, 11.5f, true); arc(7.4f, 4.6f, 23.4f, 11.5f, false)
    }
}

/** Music library: a rounded tile with a note cut out, flanked by two side bars. */
val LibraryFilled: ImageVector by lazy {
    icon("LibraryFilled") {
        path(fill = Ink, pathFillType = PathFillType.EvenOdd) {
            // tile
            val l = 6.2f; val t = 4.2f; val r = 21.8f; val b = 23.8f; val c = 5.2f
            moveTo(l + c, t); lineTo(r - c, t); quadTo(r, t, r, t + c)
            lineTo(r, b - c); quadTo(r, b, r - c, b)
            lineTo(l + c, b); quadTo(l, b, l, b - c)
            lineTo(l, t + c); quadTo(l, t, l + c, t); close()
            // note (stem + flag + head) as one outline
            moveTo(13.6f, 8.8f); lineTo(18.4f, 8.8f); lineTo(18.4f, 11.5f); lineTo(15.5f, 11.5f)
            lineTo(15.5f, 17.4f); arcTo(2.4f, 2.4f, 0f, true, true, 13.6f, 15.07f); close()
        }
        fun bar(x: Float) = path(stroke = Ink, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round) {
            moveTo(x, 9.2f); lineTo(x, 18.8f)
        }
        bar(2.9f); bar(25.1f)
    }
}

val ReferenceTabs = listOf(
    LiquidTab("Home", HomeFilled),
    LiquidTab("New", GridFilled),
    LiquidTab("Radio", RadioWaves),
    LiquidTab("Library", LibraryFilled),
)
