package io.liquidglass

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Design tokens for LiquidGlass. Every number comes from `docs/ux/ANIMATION_SPEC.md`
 * (the spec wins on conflicts with the contract).
 *
 * Spring units: position-like springs animate values expressed in **dp** (so a
 * `visibilityThreshold` of 0.5 means 0.5 dp).
 */
object LiquidGlassTokens {
    // ---- Bar geometry ----
    /** Reference width used by the spec; the bar fills its incoming width constraint. */
    val BarWidthReference: Dp = 300.dp
    val BarHeight: Dp = 68.dp
    /** = BarHeight / 2 (capsule). */
    val BarCornerRadius: Dp = 34.dp
    val BarHorizontalPadding: Dp = 12.dp
    val TabMinTouchTarget: Dp = 48.dp
    val IconSize: Dp = 28.dp
    /** Icon center as a fraction of [BarHeight]. */
    val IconCenterYFraction: Float = 0.40f
    /** Label center as a fraction of [BarHeight]. */
    val LabelCenterYFraction: Float = 0.74f
    /** FontWeight.Medium, maxLines 1. */
    val LabelFontSize: TextUnit = 11.sp
    /** At or above this font scale labels are hidden (icon-only bar). */
    val LabelHideFontScale: Float = 1.5f

    // ---- Lens geometry ----
    val LensReleasedWidth: Dp = 98.dp
    val LensReleasedHeight: Dp = 72.dp
    val LensPressedWidth: Dp = 82.dp
    val LensPressedHeight: Dp = 82.dp

    // ---- Velocity stretch ----
    /** dp/s, s = tanh(|v| / ref). */
    const val StretchVelocityRef: Float = 1200f
    /** scaleX = 1 + 0.18 s. */
    const val StretchMaxX: Float = 0.18f
    /** scaleY = 1 - 0.25 (scaleX - 1). */
    const val StretchYCoupling: Float = 0.25f
    const val MotionRefractionBoost: Float = 0.25f
    const val MotionChromaticBoost: Float = 0.50f

    // ---- Rubber band ----
    /** M in M*d/(d+M). */
    val RubberBandMax: Dp = 30.dp
    val RubberBandMaxReducedMotion: Dp = 8.dp
    const val RubberBandLensFollow: Float = 0.35f
    val RubberBandLensMargin: Dp = 4.dp
    val RubberBandHapticThreshold: Dp = 16.dp

    // ---- Gesture ----
    const val FlingProjectionSeconds: Float = 0.12f
    /** dp/s. */
    const val FlingVelocityClamp: Float = 3000f
    const val HapticDebounceMillis: Long = 60L

    // ---- Motion ----
    /** Lens center x after tap or release (values in dp). */
    val LensPositionSpring: SpringSpec<Float> = spring(dampingRatio = 0.78f, stiffness = 100f, visibilityThreshold = 0.5f)
    /** Released -> pressed morph (press fraction 0..1). */
    val LensPressSpring: SpringSpec<Float> = spring(dampingRatio = 0.60f, stiffness = 500f)
    /** Pressed -> released morph (press fraction 1..0). */
    val LensReleaseSpring: SpringSpec<Float> = spring(dampingRatio = 0.70f, stiffness = 400f)
    /** Velocity-stretch smoothing. */
    val LensStretchSpring: SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 600f)
    /** Bar edge back to rest after an overdrag (values in dp). */
    val BarRubberBandReturnSpring: SpringSpec<Float> = spring(dampingRatio = 0.70f, stiffness = 700f, visibilityThreshold = 0.5f)
    const val TintCrossfadeMillis: Int = 150
    const val FallbackFadeMillis: Int = 120

    // ---- Optics: bar ----
    val BarBlurRadius: Dp = 12.dp
    val BarRefractionHeight: Dp = 8.dp
    val BarRefractionAmount: Dp = 6.dp
    const val BarTintAlphaTop: Float = 0.80f
    const val BarTintAlphaBottom: Float = 0.90f
    val BarRimWidth: Dp = 1.dp
    const val BarRimAlpha: Float = 0.85f
    val BarOuterLineWidth: Dp = 0.5.dp
    /** Black. */
    const val BarOuterLineAlpha: Float = 0.06f
    const val BarHighlightIntensity: Float = 0.55f

    // ---- Optics: lens (released -> pressed) ----
    val LensRefractionHeightReleased: Dp = 16.dp
    val LensRefractionHeightPressed: Dp = 16.dp
    val LensRefractionAmountReleased: Dp = 26.dp
    val LensRefractionAmountPressed: Dp = 34.dp
    const val LensMagnificationReleased: Float = 1.04f
    const val LensMagnificationPressed: Float = 1.08f
    const val LensChromaticReleased: Float = 0.35f
    const val LensChromaticPressed: Float = 0.60f
    const val LensTintAlphaReleased: Float = 0.10f
    const val LensTintAlphaPressed: Float = 0.04f
    val LensHighlightWidthReleased: Dp = 1.dp
    val LensHighlightWidthPressed: Dp = 1.25.dp
    const val LensHighlightIntensityReleased: Float = 0.50f
    const val LensHighlightIntensityPressed: Float = 0.80f
    /** Top-left; a secondary highlight sits at +180 deg with 0.4x intensity. */
    const val HighlightAngleDeg: Float = 315f

    // ---- Shadows ----
    val BarShadowBlur: Dp = 48.dp; val BarShadowOffsetY: Dp = 16.dp; const val BarShadowAlpha: Float = 0.10f
    val BarContactShadowBlur: Dp = 6.dp; val BarContactShadowOffsetY: Dp = 2.dp; const val BarContactShadowAlpha: Float = 0.06f
    /** Pressed lens only. */
    val LensShadowBlur: Dp = 14.dp; val LensShadowOffsetY: Dp = 5.dp; const val LensShadowAlpha: Float = 0.13f
    /** Released lens: a softer lift shadow (UX amendment R3). */
    val LensShadowBlurReleased: Dp = 10.dp; val LensShadowOffsetYReleased: Dp = 3.dp; const val LensShadowAlphaReleased: Float = 0.09f
    /** Clear-glass brightening of light content inside the lens, 0..1 (UX amendment R3). */
    const val LensLift: Float = 0.6f
    /** Width of the soft inner edge shading of the lens (UX amendment R3). */
    val LensEdgeShadeWidth: Dp = 7.dp

    // ---- Colors ----
    val Background = Color(0xFFF2F2F2)
    val BarTint = Color(0xFFF7F7F8)
    /** API < 31, alpha 0.96. */
    val BarFallbackTint = Color(0xF5F7F7F8)
    val SelectedTint = Color(0xFFE5383B)
    val UnselectedIcon = Color(0xFF3C3C3C)
    val UnselectedLabel = Color(0xFF6B6B6B)
    val ChromaticFallbackPink = Color(0xFFFF4D8D)
    val ChromaticFallbackBlue = Color(0xFF4477B3)
}
