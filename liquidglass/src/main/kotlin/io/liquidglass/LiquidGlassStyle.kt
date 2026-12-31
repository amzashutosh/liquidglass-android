package io.liquidglass

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Visual parameters of a glass element. A plain value type: changing a field animates nothing and
 * applies on the next frame. Components animate between their released and pressed styles
 * internally (linear interpolation of every numeric field).
 *
 * Every numeric field has a validated range: alphas / intensity / chromatic aberration in [0, 1],
 * magnification in [1, 1.5], blur in [0, 50 dp]. Out-of-range values are clamped, never thrown.
 *
 * @property tint tint color laid over the backdrop.
 * @property tintAlpha tint opacity; rendered as a vertical gradient (×0.94 at the top -> ×1.06 at the bottom).
 * @property blurRadius backdrop blur radius.
 * @property refractionHeight width of the refracting edge band, measured inward from the shape edge.
 * @property refractionAmount maximum displacement at the rim.
 * @property magnification uniform zoom about the shape center.
 * @property chromaticAberration 0..1; three-channel dispersion at the rim (R displaced least, B most,
 * G in between; R/B separation ≈ ca × 10 dp in sampling space at the rim) plus a pink/blue rim tint (UX amendment R1, AC-9).
 * @property highlight rim stroke + specular highlight.
 * @property shadow drop shadow drawn outside the shape, or null for none.
 * @property cornerRadius corner radius used by the optics. [Dp.Unspecified] derives it from the
 * shape passed to the modifier (CircleShape = fully rounded, h/2).
 * @property reduceMotion null follows the system animator duration scale; true/false overrides it.
 * @property forceFallback QA: force a (lower) rendering tier. A tier above the device capability
 * cannot be forced; the device tier is used instead.
 */
@Immutable
data class LiquidGlassStyle(
    val tint: Color = LiquidGlassTokens.BarTint,
    val tintAlpha: Float = 0.85f,
    val blurRadius: Dp = LiquidGlassTokens.BarBlurRadius,
    val refractionHeight: Dp = LiquidGlassTokens.BarRefractionHeight,
    val refractionAmount: Dp = LiquidGlassTokens.BarRefractionAmount,
    val magnification: Float = 1f,
    val chromaticAberration: Float = 0f,
    val highlight: LiquidHighlight = LiquidHighlight(),
    val shadow: LiquidShadow? = LiquidShadow(),
    val cornerRadius: Dp = Dp.Unspecified,
    val reduceMotion: Boolean? = null,
    val forceFallback: LiquidFallback? = null,
)

/**
 * Rim stroke and specular highlight.
 * @property width rim width.
 * @property alpha opacity of the uniform white rim stroke.
 * @property intensity peak opacity of the specular highlight (additive white, masked to the rim).
 * @property angleDeg light direction. 315 = top-left (see IMPLEMENTATION_NOTES); a secondary
 * highlight sits at +180° with 0.4× intensity.
 */
@Immutable
data class LiquidHighlight(
    val width: Dp = LiquidGlassTokens.BarRimWidth,
    val alpha: Float = LiquidGlassTokens.BarRimAlpha,
    val intensity: Float = LiquidGlassTokens.BarHighlightIntensity,
    val angleDeg: Float = LiquidGlassTokens.HighlightAngleDeg,
)

/** Blurred drop shadow drawn under (and outside) the glass shape. */
@Immutable
data class LiquidShadow(
    val color: Color = Color.Black,
    val alpha: Float = LiquidGlassTokens.BarShadowAlpha,
    val blur: Dp = LiquidGlassTokens.BarShadowBlur,
    val offsetY: Dp = LiquidGlassTokens.BarShadowOffsetY,
)

/** Rendering tiers (spec §8). Chosen automatically by `Build.VERSION.SDK_INT`. */
enum class LiquidFallback {
    /** API 33+: blur + AGSL refraction, magnification, chromatic aberration. */
    Full,
    /** API 31–32: blur RenderEffect; lens = magnified clip + fake fringes. */
    BlurOnly,
    /** API 24–30: solid tint, no blur; lens = magnified clip + fake fringes. */
    Solid,
}

/** Default styles: the columns of spec §6. */
object LiquidGlassDefaults {
    /** Bar column of spec §6. */
    fun barStyle(): LiquidGlassStyle = LiquidGlassStyle()

    /** Lens released column of spec §6. */
    fun lensReleasedStyle(): LiquidGlassStyle = LiquidGlassStyle(
        tint = Color.White,
        tintAlpha = LiquidGlassTokens.LensTintAlphaReleased,
        blurRadius = 0.dp,
        refractionHeight = LiquidGlassTokens.LensRefractionHeightReleased,
        refractionAmount = LiquidGlassTokens.LensRefractionAmountReleased,
        magnification = LiquidGlassTokens.LensMagnificationReleased,
        chromaticAberration = LiquidGlassTokens.LensChromaticReleased,
        highlight = LiquidHighlight(
            width = LiquidGlassTokens.LensHighlightWidthReleased,
            alpha = 0.45f,
            intensity = LiquidGlassTokens.LensHighlightIntensityReleased,
        ),
        shadow = LiquidShadow(
            alpha = LiquidGlassTokens.LensShadowAlphaReleased,
            blur = LiquidGlassTokens.LensShadowBlurReleased,
            offsetY = LiquidGlassTokens.LensShadowOffsetYReleased,
        ),
    )

    /** Lens pressed column of spec §6. */
    fun lensPressedStyle(): LiquidGlassStyle = LiquidGlassStyle(
        tint = Color.White,
        tintAlpha = LiquidGlassTokens.LensTintAlphaPressed,
        blurRadius = 0.dp,
        refractionHeight = LiquidGlassTokens.LensRefractionHeightPressed,
        refractionAmount = LiquidGlassTokens.LensRefractionAmountPressed,
        magnification = LiquidGlassTokens.LensMagnificationPressed,
        chromaticAberration = LiquidGlassTokens.LensChromaticPressed,
        highlight = LiquidHighlight(
            width = LiquidGlassTokens.LensHighlightWidthPressed,
            alpha = 0.6f,
            intensity = LiquidGlassTokens.LensHighlightIntensityPressed,
        ),
        shadow = LiquidShadow(
            alpha = LiquidGlassTokens.LensShadowAlpha,
            blur = LiquidGlassTokens.LensShadowBlur,
            offsetY = LiquidGlassTokens.LensShadowOffsetY,
        ),
    )

    /** Same as [barStyle]. */
    fun surfaceStyle(): LiquidGlassStyle = barStyle()

    /** = [lensReleasedStyle] with blurRadius 8.dp and tintAlpha 0.6. */
    fun buttonStyle(): LiquidGlassStyle = controlStyle().copy(blurRadius = 8.dp, tintAlpha = 0.6f)

    /** Default thumb style of [LiquidGlassToggle]. */
    fun toggleStyle(): LiquidGlassStyle = controlStyle()

    /**
     * Small controls (buttons, toggle thumbs) use gentler optics than the tab-bar lens: the lens's
     * deep rim refraction is sized for a 72–82 dp drop and would fold a 28–48 dp control inside out.
     */
    private fun controlStyle(): LiquidGlassStyle = lensReleasedStyle().copy(
        refractionHeight = 10.dp, refractionAmount = 14.dp, chromaticAberration = 0.2f,
        tintAlpha = 0.10f, shadow = null,
    )

    /** Pressed optics for small controls; see [controlStyle]. */
    internal fun controlPressedStyle(): LiquidGlassStyle = lensPressedStyle().copy(
        refractionHeight = 14.dp, refractionAmount = 20.dp, chromaticAberration = 0.4f,
    )
}

// ---------------------------------------------------------------------------------------------
// Internal helpers
// ---------------------------------------------------------------------------------------------

private val DEFAULT_STYLE = LiquidGlassStyle()
private val DEFAULT_HIGHLIGHT = LiquidHighlight()
private val DEFAULT_SHADOW = LiquidShadow()

/** NaN → [default]; ±Infinity and other out-of-range values are clamped to [lo]..[hi] (BUG-013). */
internal fun Float.safeIn(lo: Float, hi: Float, default: Float): Float =
    if (isNaN()) default.coerceIn(lo, hi) else coerceIn(lo, hi)

/** Unspecified / NaN → [default]; otherwise clamped to [lo]..[hi] (Infinity included). */
private fun Dp.safeIn(lo: Dp, hi: Dp, default: Dp = 0.dp): Dp =
    if (this == Dp.Unspecified || value.isNaN()) default else coerceIn(lo, hi)

private fun Dp.orZero(): Dp = if (this == Dp.Unspecified || value.isNaN()) 0.dp else this

/** Returns a copy with every numeric field clamped to its validated range. NaN maps to the field default. */
internal fun LiquidGlassStyle.sanitized(): LiquidGlassStyle = copy(
    tintAlpha = tintAlpha.safeIn(0f, 1f, DEFAULT_STYLE.tintAlpha),
    blurRadius = blurRadius.safeIn(0.dp, 50.dp),
    refractionHeight = refractionHeight.safeIn(0.dp, 200.dp),
    refractionAmount = refractionAmount.safeIn(0.dp, 200.dp),
    magnification = magnification.safeIn(1f, 1.5f, DEFAULT_STYLE.magnification),
    chromaticAberration = chromaticAberration.safeIn(0f, 1f, DEFAULT_STYLE.chromaticAberration),
    highlight = highlight.copy(
        width = highlight.width.safeIn(0.dp, 20.dp),
        alpha = highlight.alpha.safeIn(0f, 1f, DEFAULT_HIGHLIGHT.alpha),
        intensity = highlight.intensity.safeIn(0f, 1f, DEFAULT_HIGHLIGHT.intensity),
        angleDeg = if (highlight.angleDeg.isFinite()) highlight.angleDeg else DEFAULT_HIGHLIGHT.angleDeg,
    ),
    shadow = shadow?.copy(
        alpha = shadow.alpha.safeIn(0f, 1f, DEFAULT_SHADOW.alpha),
        blur = shadow.blur.safeIn(0.dp, 100.dp),
        offsetY = shadow.offsetY.safeIn((-200).dp, 200.dp),
    ),
    cornerRadius = if (cornerRadius == Dp.Unspecified || !cornerRadius.value.isFinite()) Dp.Unspecified
    else cornerRadius.coerceIn(0.dp, 10_000.dp),
)

private fun lerpDp(a: Dp, b: Dp, t: Float): Dp = Dp(LiquidMotion.lerp(a.orZero().value, b.orZero().value, t))

private fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = LiquidMotion.lerp(a.red, b.red, t).coerceIn(0f, 1f),
    green = LiquidMotion.lerp(a.green, b.green, t).coerceIn(0f, 1f),
    blue = LiquidMotion.lerp(a.blue, b.blue, t).coerceIn(0f, 1f),
    alpha = LiquidMotion.lerp(a.alpha, b.alpha, t).coerceIn(0f, 1f),
)

/**
 * Linear interpolation of every numeric field (t clamped to [0, 1]). Allocates; kept for API-level
 * tests and one-off use. Draw paths use [GlassParams.lerp] instead (BUG-010).
 */
internal fun lerpStyle(a: LiquidGlassStyle, b: LiquidGlassStyle, t: Float): LiquidGlassStyle {
    val f = t.safeIn(0f, 1f, 0f)
    if (f == 0f) return a
    if (f == 1f) return b
    val shadow = when {
        a.shadow == null && b.shadow == null -> null
        else -> {
            val sa = a.shadow ?: b.shadow!!.copy(alpha = 0f)
            val sb = b.shadow ?: a.shadow!!.copy(alpha = 0f)
            LiquidShadow(
                color = lerpColor(sa.color, sb.color, f),
                alpha = LiquidMotion.lerp(sa.alpha, sb.alpha, f),
                blur = lerpDp(sa.blur, sb.blur, f),
                offsetY = lerpDp(sa.offsetY, sb.offsetY, f),
            )
        }
    }
    return LiquidGlassStyle(
        tint = lerpColor(a.tint, b.tint, f),
        tintAlpha = LiquidMotion.lerp(a.tintAlpha, b.tintAlpha, f),
        blurRadius = lerpDp(a.blurRadius, b.blurRadius, f),
        refractionHeight = lerpDp(a.refractionHeight, b.refractionHeight, f),
        refractionAmount = lerpDp(a.refractionAmount, b.refractionAmount, f),
        magnification = LiquidMotion.lerp(a.magnification, b.magnification, f),
        chromaticAberration = LiquidMotion.lerp(a.chromaticAberration, b.chromaticAberration, f),
        highlight = LiquidHighlight(
            width = lerpDp(a.highlight.width, b.highlight.width, f),
            alpha = LiquidMotion.lerp(a.highlight.alpha, b.highlight.alpha, f),
            intensity = LiquidMotion.lerp(a.highlight.intensity, b.highlight.intensity, f),
            angleDeg = LiquidMotion.lerp(a.highlight.angleDeg, b.highlight.angleDeg, f),
        ),
        shadow = shadow,
        cornerRadius = if (a.cornerRadius == Dp.Unspecified || b.cornerRadius == Dp.Unspecified) {
            if (f < 0.5f) a.cornerRadius else b.cornerRadius
        } else lerpDp(a.cornerRadius, b.cornerRadius, f),
        reduceMotion = if (f < 0.5f) a.reduceMotion else b.reduceMotion,
        forceFallback = if (f < 0.5f) a.forceFallback else b.forceFallback,
    )
}

/**
 * Mutable, allocation-free resolved style used by the draw paths (BUG-010). All lengths in dp.
 * Inputs are expected to be [sanitized] already.
 */
internal class GlassParams {
    var tintR = 1f; var tintG = 1f; var tintB = 1f; var tintA = 1f
    var tintAlpha = 0f
    var blurDp = 0f
    var bandDp = 0f
    var amountDp = 0f
    var magnification = 1f
    var chromatic = 0f
    var hlWidthDp = 0f
    var hlAlpha = 0f
    var hlIntensity = 0f
    var hlAngle = LiquidGlassTokens.HighlightAngleDeg
    var shadowAlpha = 0f // 0 = no shadow
    var shadowR = 0f; var shadowG = 0f; var shadowB = 0f
    var shadowBlurDp = 0f
    var shadowOffsetDp = 0f
    var cornerRadiusDp = Float.NaN // NaN = derive from the shape
    var forceFallback: LiquidFallback? = null

    val tint: Color get() = Color(tintR, tintG, tintB, tintA)
    val shadowColor: Color get() = Color(shadowR, shadowG, shadowB)
    val hasShadow: Boolean get() = shadowAlpha > 0.001f

    fun set(s: LiquidGlassStyle): GlassParams = lerp(s, s, 0f)

    /** Interpolates [a] → [b] at [t] (clamped to [0, 1]) into this holder without allocating. */
    fun lerp(a: LiquidGlassStyle, b: LiquidGlassStyle, t: Float): GlassParams {
        val f = t.safeIn(0f, 1f, 0f)
        fun l(x: Float, y: Float) = x + (y - x) * f
        tintR = l(a.tint.red, b.tint.red); tintG = l(a.tint.green, b.tint.green)
        tintB = l(a.tint.blue, b.tint.blue); tintA = l(a.tint.alpha, b.tint.alpha)
        tintAlpha = l(a.tintAlpha, b.tintAlpha)
        blurDp = l(a.blurRadius.orZero().value, b.blurRadius.orZero().value)
        bandDp = l(a.refractionHeight.orZero().value, b.refractionHeight.orZero().value)
        amountDp = l(a.refractionAmount.orZero().value, b.refractionAmount.orZero().value)
        magnification = l(a.magnification, b.magnification)
        chromatic = l(a.chromaticAberration, b.chromaticAberration)
        hlWidthDp = l(a.highlight.width.orZero().value, b.highlight.width.orZero().value)
        hlAlpha = l(a.highlight.alpha, b.highlight.alpha)
        hlIntensity = l(a.highlight.intensity, b.highlight.intensity)
        hlAngle = l(a.highlight.angleDeg, b.highlight.angleDeg)
        val sa = a.shadow
        val sb = b.shadow
        if (sa == null && sb == null) {
            shadowAlpha = 0f
        } else {
            val ca = (sa ?: sb)!!.color
            val cb = (sb ?: sa)!!.color
            shadowR = l(ca.red, cb.red); shadowG = l(ca.green, cb.green); shadowB = l(ca.blue, cb.blue)
            shadowAlpha = l(sa?.alpha ?: 0f, sb?.alpha ?: 0f)
            shadowBlurDp = l((sa ?: sb)!!.blur.orZero().value, (sb ?: sa)!!.blur.orZero().value)
            shadowOffsetDp = l((sa ?: sb)!!.offsetY.orZero().value, (sb ?: sa)!!.offsetY.orZero().value)
        }
        val cra = a.cornerRadius
        val crb = b.cornerRadius
        cornerRadiusDp = when {
            cra == Dp.Unspecified || crb == Dp.Unspecified -> (if (f < 0.5f) cra else crb).let { if (it == Dp.Unspecified) Float.NaN else it.value }
            else -> l(cra.value, crb.value)
        }
        forceFallback = if (f < 0.5f) a.forceFallback else b.forceFallback
        return this
    }
}
