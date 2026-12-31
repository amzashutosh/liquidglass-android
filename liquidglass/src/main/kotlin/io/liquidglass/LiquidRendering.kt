package io.liquidglass

import android.content.Context
import android.content.pm.ApplicationInfo
import android.database.ContentObserver
import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.SparseArray
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal const val TAG = "LiquidGlass"
private const val SHADOW_SPREAD = 1.25f

/**
 * Chromatic dispersion (UX amendment R1, AC-9): R/B separation at the rim per unit of
 * chromaticAberration, in dp of *source* (sampling) space. The edge refraction compresses the rim
 * ~2.5× (pressed), so the on-screen separation is smaller: pressed (0.60) → 6 dp source ≈ 2.4 dp on
 * screen at the rim (measured on device: ≈ 2 dp), released (0.25) → 2.5 dp source ≈ 1.4 dp on screen;
 * ×(1 + 0.5 s) in motion.
 * See [LiquidMotion.screenChromaticSeparation].
 */
internal const val CHROMATIC_SPREAD_DP = 10f

/** Width of the pink / blue rim tint band (dp), measured inward from the inner edge of the rim stroke. */
internal const val CHROMATIC_RIM_BAND_DP = 5f

/** Peak opacity of the pink / blue rim tint per unit of chromaticAberration. */
internal const val CHROMATIC_RIM_TINT = 0f

/** Tier the device can render. */
internal fun deviceTier(): LiquidFallback = when {
    Build.VERSION.SDK_INT >= 33 -> LiquidFallback.Full
    Build.VERSION.SDK_INT >= 31 -> LiquidFallback.BlurOnly
    else -> LiquidFallback.Solid
}

/** Device tier, degraded by [forced] if set (a higher tier than the device's cannot be forced). */
internal fun resolveTier(forced: LiquidFallback?): LiquidFallback {
    val d = deviceTier()
    return if (forced != null && forced.ordinal > d.ordinal) forced else d
}

/** True when the system "Remove animations" setting is on (animator duration scale == 0). */
internal fun systemReduceMotion(context: Context): Boolean = try {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (_: Throwable) { false }

/**
 * Live system "Remove animations" flag (BUG-009): observes Settings.Global.ANIMATOR_DURATION_SCALE
 * with a [ContentObserver], so toggling the setting while the screen is up applies immediately.
 */
@Composable
internal fun rememberSystemReduceMotion(): Boolean {
    val context = LocalContext.current
    val state = remember(context) { mutableStateOf(systemReduceMotion(context)) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                state.value = systemReduceMotion(context)
            }
        }
        val registered = try {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer,
            )
            true
        } catch (_: Throwable) { false }
        state.value = systemReduceMotion(context) // a change between remember and register
        onDispose { if (registered) resolver.unregisterContentObserver(observer) }
    }
    return state.value
}

internal fun Context.isDebuggable(): Boolean =
    (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

/** Resolved optics in px. */
internal class OpticsPx {
    var blur = 0f
    var band = 0f
    var amount = 0f
    var magnification = 1f
    var chromatic = 0f
    /** R/B separation at the rim, px. */
    var caPx = 0f
    /** Peak opacity of the pink / blue rim tint. */
    var rimTint = 0f
    /** Inner edge of the rim stroke (px from the shape edge); the tint band starts here. */
    var rimIn = 0f
    /** Width of the rim tint band, px. */
    var rimW = 0f
    /** 0..1 clear-glass brightening of light content (lens body only). */
    var lift = 0f
    /** Width of the soft inner edge shading, px (lens body only). */
    var edgeW = 0f

    fun set(p: GlassParams, density: Float): OpticsPx {
        blur = p.blurDp * density
        band = p.bandDp * density
        amount = p.amountDp * density
        magnification = p.magnification
        setChromatic(p.chromatic, density, p.hlWidthDp * density)
        return this
    }

    /** Sets chromaticAberration (0..1) and the derived dispersion / rim-tint parameters. */
    fun setChromatic(ca: Float, density: Float, rimInPx: Float = rimIn) {
        chromatic = ca.safeIn(0f, 1f, 0f)
        caPx = chromatic * CHROMATIC_SPREAD_DP * density
        rimTint = (chromatic * CHROMATIC_RIM_TINT).coerceIn(0f, 1f)
        rimIn = rimInPx
        rimW = CHROMATIC_RIM_BAND_DP * density
    }

    val hasRefraction get() = (band > 0.5f && amount > 0.25f) || magnification > 1.001f || chromatic > 0.001f || lift > 0.001f
}

/**
 * Stateful glass painter shared by every component. Holds one offscreen [GraphicsLayer] for the
 * optics effect, the cached API 33 shader, shaders, paints and mask filters. Every draw call is
 * allocation-free in steady state (BUG-010). Not thread-safe; one per node.
 */
internal class GlassPainter(private val effectLayer: GraphicsLayer) {
    private var optics33: Any? = null
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val maskFilters = SparseArray<BlurMaskFilter>()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private val clipOutPath = Path()
    private val matrix = Matrix()

    // Specular sweep gradient, keyed by light angle (intensity is applied as paint alpha).
    private var rimShader: SweepGradient? = null
    private var rimShaderAngle = Float.NaN

    // Tint gradient (unit height, scaled via local matrix), keyed by tint colour.
    private var tintShader: LinearGradient? = null
    private var tintShaderColor = Color.Unspecified

    // Blur effect cache (BlurOnly tier).
    private var blurFx: androidx.compose.ui.graphics.RenderEffect? = null
    private var blurFxRadius = -1f

    // Pre-allocated record block for drawOptics (no capturing lambda per frame).
    private var recL = 0f
    private var recT = 0f
    private var recMag = 1f
    private var recCx = 0f
    private var recCy = 0f
    private var recSources: (DrawScope.() -> Unit)? = null
    private val recordBlock: DrawScope.() -> Unit = {
        translate(-recL, -recT) {
            val src = recSources
            if (src != null) {
                if (recMag > 1.001f) scale(recMag, recMag, pivot = Offset(recCx, recCy)) { src() } else src()
            }
        }
    }

    fun roundRectPath(l: Float, t: Float, r: Float, b: Float, radius: Float, target: Path = path): Path {
        target.reset()
        val rr = min(radius, min(r - l, b - t) / 2f).coerceAtLeast(0f)
        target.asAndroidPath().addRoundRect(l, t, r, b, rr, rr, android.graphics.Path.Direction.CW)
        return target
    }

    fun roundRectPath(rect: Rect, radius: Float, target: Path = path): Path =
        roundRectPath(rect.left, rect.top, rect.right, rect.bottom, radius, target)

    private fun maskFilter(radiusPx: Int): BlurMaskFilter {
        var mf = maskFilters.get(radiusPx)
        if (mf == null) {
            mf = BlurMaskFilter(radiusPx.toFloat(), BlurMaskFilter.Blur.NORMAL)
            maskFilters.put(radiusPx, mf)
        }
        return mf
    }

    /** Blurred drop shadow of the rounded rect, not drawn inside the shape itself. */
    fun DrawScope.drawShadow(
        l: Float, t: Float, r: Float, b: Float, radius: Float,
        color: Color, alpha: Float, blurPx0: Float, offsetY: Float,
    ) {
        // BlurMaskFilter's visible falloff is shorter than a CSS-style blur of the same radius;
        // ×1.25 matches the measured reference extent (fade-out ≈ 90 dp below the bar, AC-6).
        val blurPx = blurPx0 * SHADOW_SPREAD
        if (alpha <= 0.001f || r - l <= 0f || b - t <= 0f) return
        val rad = min(radius, min(r - l, b - t) / 2f)
        val clip = roundRectPath(l, t, r, b, rad, clipOutPath)
        clipPath(clip, ClipOp.Difference) {
            if (Build.VERSION.SDK_INT >= 28 && blurPx > 0.5f) {
                // Quantised radius + cache: no BlurMaskFilter churn when two shadows alternate
                // or the blur animates (BUG-010).
                val mf = maskFilter(blurPx.roundToInt().coerceAtLeast(1))
                if (shadowPaint.maskFilter !== mf) shadowPaint.maskFilter = mf
                shadowPaint.color = color.copy(alpha = alpha.coerceIn(0f, 1f)).toArgb()
                drawIntoCanvas {
                    it.nativeCanvas.drawRoundRect(l, t + offsetY, r, b + offsetY, rad, rad, shadowPaint)
                }
            } else {
                // API < 28: BlurMaskFilter is not hardware accelerated; approximate with stacked rings.
                val steps = 8
                for (i in 0 until steps) {
                    val f = (i + 0.5f) / steps
                    val grow = blurPx * (f - 0.5f)
                    val a = alpha / steps * 1.6f * (1f - f * 0.6f)
                    val rr = max(0f, rad + grow)
                    fillPaint.shader = null
                    fillPaint.color = color.copy(alpha = a.coerceIn(0f, 1f)).toArgb()
                    drawIntoCanvas {
                        it.nativeCanvas.drawRoundRect(
                            l - grow, t + offsetY - grow, r + grow, b + offsetY + grow, rr, rr, fillPaint,
                        )
                    }
                }
            }
        }
    }

    /**
     * Draws [sources] (positioned in this DrawScope's coordinates) through the optics, inside the
     * rounded rect (l, t, r, b). [sources] should be a long-lived lambda (no per-frame capture).
     */
    fun DrawScope.drawOptics(
        l: Float, t: Float, r: Float, b: Float,
        radius: Float,
        optics: OpticsPx,
        tier: LiquidFallback,
        sources: DrawScope.() -> Unit,
    ) {
        val rw = r - l
        val rh = b - t
        if (rw < 1f || rh < 1f) return
        val rad = min(radius, min(rw, rh) / 2f)
        val w = ceil(rw).toInt()
        val h = ceil(rh).toInt()
        val useShader = tier == LiquidFallback.Full && Build.VERSION.SDK_INT >= 33 && optics.hasRefraction
        val useBlur = tier != LiquidFallback.Solid && Build.VERSION.SDK_INT >= 31 && optics.blur > 0.5f
        recL = l; recT = t; recSources = sources
        recCx = (l + r) / 2f; recCy = (t + b) / 2f
        if (useShader) {
            recMag = 1f // the shader magnifies
            effectLayer.renderEffect = shaderEffect(rw, rh, rad, optics)
            effectLayer.record(IntSize(w, h), recordBlock)
            translate(l, t) { drawLayer(effectLayer) }
            recSources = null
            return
        }
        recMag = optics.magnification
        val clip = roundRectPath(l, t, r, b, rad)
        clipPath(clip) {
            if (useBlur) {
                effectLayer.renderEffect = blurEffect(optics.blur)
                effectLayer.record(IntSize(w, h), recordBlock)
                translate(l, t) { drawLayer(effectLayer) }
            } else {
                translate(l, t) { recordBlock() }
            }
        }
        recSources = null
    }

    private fun shaderEffect(w: Float, h: Float, r: Float, o: OpticsPx): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < 33) return null
        val opt = (optics33 as? LiquidOptics33) ?: LiquidOptics33().also { optics33 = it }
        return opt.effect(w, h, r, o.band, o.amount, o.magnification, o.caPx, o.lift, o.edgeW, o.blur)
    }

    private fun blurEffect(radius: Float): androidx.compose.ui.graphics.RenderEffect? {
        if (Build.VERSION.SDK_INT < 31) return null
        if (radius != blurFxRadius || blurFx == null) {
            blurFx = blurEffect31(radius)
            blurFxRadius = radius
        }
        return blurFx
    }

    /**
     * Vertical tint gradient: ×0.94 alpha at the top, ×1.06 and slightly whiter at the bottom.
     * [fallbackSolid] (if specified) draws a flat fill instead.
     */
    fun DrawScope.drawTint(
        l: Float, t: Float, r: Float, b: Float, radius: Float,
        tint: Color, alpha: Float, fallbackSolid: Color = Color.Unspecified,
    ) {
        val rad = min(radius, min(r - l, b - t) / 2f)
        if (fallbackSolid != Color.Unspecified) {
            fillPaint.shader = null
            fillPaint.color = fallbackSolid.toArgb()
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(l, t, r, b, rad, rad, fillPaint) }
            return
        }
        if (alpha <= 0.001f || b - t <= 0f) return
        val opaque = tint.copy(alpha = 1f)
        var sh = tintShader
        if (sh == null || opaque != tintShaderColor) {
            // top alpha 0.94/1.06 of the paint alpha (paint alpha = alpha × 1.06): exact gradient.
            val top = opaque.copy(alpha = 0.94f / 1.06f).toArgb()
            val bottom = Color(
                red = opaque.red + (1f - opaque.red) * 0.5f,
                green = opaque.green + (1f - opaque.green) * 0.5f,
                blue = opaque.blue + (1f - opaque.blue) * 0.5f,
            ).toArgb()
            sh = LinearGradient(0f, 0f, 0f, 1f, top, bottom, Shader.TileMode.CLAMP)
            tintShader = sh
            tintShaderColor = opaque
        }
        matrix.reset()
        matrix.setScale(1f, b - t)
        matrix.postTranslate(0f, t)
        sh.setLocalMatrix(matrix)
        fillPaint.shader = sh
        fillPaint.color = android.graphics.Color.WHITE
        fillPaint.alpha = (min(1f, alpha * 1.06f) * 255f).roundToInt().coerceIn(0, 255)
        drawIntoCanvas { it.nativeCanvas.drawRoundRect(l, t, r, b, rad, rad, fillPaint) }
        fillPaint.shader = null
    }

    /**
     * Specular highlight (angle-dependent additive white on the rim, brightest at the light
     * direction, secondary at +180° with 0.4×), then the uniform rim stroke, then (optionally) a
     * thin dark outer line just outside the shape. Lengths in px.
     */
    fun DrawScope.drawRim(
        l: Float, t: Float, r: Float, b: Float, radius: Float,
        widthPx: Float, rimAlpha: Float, intensity: Float, angleDeg: Float,
        density: Float,
        outerLineAlpha: Float = 0f,
        alphaScale: Float = 1f,
    ) {
        val rad = min(radius, min(r - l, b - t) / 2f)
        if (outerLineAlpha > 0f) {
            val ow = LiquidGlassTokens.BarOuterLineWidth.value * density
            strokePaint.shader = null
            strokePaint.strokeWidth = ow
            strokePaint.color = Color.Black.copy(alpha = (outerLineAlpha * alphaScale).coerceIn(0f, 1f)).toArgb()
            val h = ow / 2f
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(l - h, t - h, r + h, b + h, rad + h, rad + h, strokePaint) }
        }
        if (widthPx <= 0f) return
        // Specular
        if (intensity > 0.001f) {
            val sw = widthPx * 1.6f
            val h = sw / 2f
            var sh = rimShader
            if (sh == null || angleDeg != rimShaderAngle) {
                sh = buildRimShader(angleDeg)
                rimShader = sh
                rimShaderAngle = angleDeg
            }
            matrix.reset()
            matrix.setTranslate((l + r) / 2f, (t + b) / 2f)
            sh.setLocalMatrix(matrix)
            strokePaint.shader = sh
            strokePaint.strokeWidth = sw
            strokePaint.color = android.graphics.Color.WHITE
            strokePaint.alpha = (intensity * alphaScale * 255f).roundToInt().coerceIn(0, 255)
            val cr = max(0f, rad - h)
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(l + h, t + h, r - h, b - h, cr, cr, strokePaint) }
            strokePaint.shader = null
        }
        // Rim stroke
        if (rimAlpha > 0.001f) {
            val h = widthPx / 2f
            strokePaint.shader = null
            strokePaint.strokeWidth = widthPx
            strokePaint.color = Color.White.copy(alpha = (rimAlpha * alphaScale).coerceIn(0f, 1f)).toArgb()
            val cr = max(0f, rad - h)
            drawIntoCanvas { it.nativeCanvas.drawRoundRect(l + h, t + h, r - h, b - h, cr, cr, strokePaint) }
        }
    }

    private fun buildRimShader(angleDeg: Float): SweepGradient {
        val screenAngle = angleDeg - 90f // bearing (0 = up, clockwise) -> screen angle from +x
        val n = 36
        val colors = IntArray(n + 1)
        val positions = FloatArray(n + 1)
        for (i in 0..n) {
            val a = i * 360f / n
            val d1 = Math.toRadians((a - screenAngle).toDouble())
            val c1 = max(0.0, cos(d1))
            val c2 = max(0.0, -cos(d1))
            val v = (c1 * c1 * c1 + 0.4 * c2 * c2 * c2).toFloat().coerceIn(0f, 1f)
            colors[i] = Color.White.copy(alpha = v).toArgb()
            positions[i] = i.toFloat() / n
        }
        return SweepGradient(0f, 0f, colors, positions)
    }

    /** API < 33 fake chromatic aberration: two offset 1 dp strokes (pink left, blue right), spec §8. */
    fun DrawScope.drawFakeFringes(l: Float, t: Float, r: Float, b: Float, radius: Float, density: Float, strength: Float) {
        if (strength <= 0.001f) return
        val rad = min(radius, min(r - l, b - t) / 2f)
        val w = 1f * density
        val off = 0.75f * density
        val a = 0.35f * strength.coerceIn(0f, 1f)
        val h = w / 2f
        strokePaint.shader = null
        strokePaint.strokeWidth = w
        strokePaint.color = LiquidGlassTokens.ChromaticFallbackPink.copy(alpha = a).toArgb()
        drawIntoCanvas { it.nativeCanvas.drawRoundRect(l + h - off, t + h, r - h - off, b - h, rad, rad, strokePaint) }
        strokePaint.color = LiquidGlassTokens.ChromaticFallbackBlue.copy(alpha = a).toArgb()
        drawIntoCanvas { it.nativeCanvas.drawRoundRect(l + h + off, t + h, r - h + off, b - h, rad, rad, strokePaint) }
    }

    /** Keyboard focus ring (spec §8, BUG-007): [widthPx] stroke in [color], inside (l, t, r, b). */
    fun DrawScope.drawFocusRing(l: Float, t: Float, r: Float, b: Float, radius: Float, widthPx: Float, color: Color) {
        val h = widthPx / 2f
        val rad = max(0f, min(radius, min(r - l, b - t) / 2f) - h)
        strokePaint.shader = null
        strokePaint.strokeWidth = widthPx
        strokePaint.color = color.toArgb()
        drawIntoCanvas { it.nativeCanvas.drawRoundRect(l + h, t + h, r - h, b - h, rad, rad, strokePaint) }
    }
}

@androidx.annotation.RequiresApi(31)
private fun blurEffect31(radius: Float): androidx.compose.ui.graphics.RenderEffect =
    androidx.compose.ui.graphics.BlurEffect(radius, radius, androidx.compose.ui.graphics.TileMode.Clamp)

internal fun Size.toRect(): Rect = Rect(Offset.Zero, this)
