# LiquidGlass — UX Contract (v1.0)

Package `io.liquidglass`. minSdk 24, targetSdk 35, Compose BOM ≥ 2025.01 (GraphicsLayer API).
The numbers here come from `ANIMATION_SPEC.md`. If the two documents conflict, the spec wins. Names and signatures below are **binding**. Any change needs UX sign-off.

## 1. Tokens

```kotlin
package io.liquidglass

object LiquidGlassTokens {
    // ---- Bar geometry ----
    val BarWidthReference: Dp = 300.dp          // reference only; bar fills given width
    val BarHeight: Dp = 68.dp
    val BarCornerRadius: Dp = 34.dp             // = BarHeight / 2 (capsule)
    val BarHorizontalPadding: Dp = 12.dp
    val TabMinTouchTarget: Dp = 48.dp
    val IconSize: Dp = 24.dp
    val IconCenterYFraction: Float = 0.40f      // of BarHeight
    val LabelCenterYFraction: Float = 0.74f
    val LabelFontSize: TextUnit = 11.sp         // FontWeight.Medium, maxLines 1
    val LabelHideFontScale: Float = 1.5f

    // ---- Lens geometry ----
    val LensReleasedWidth: Dp = 98.dp
    val LensReleasedHeight: Dp = 72.dp
    val LensPressedWidth: Dp = 82.dp
    val LensPressedHeight: Dp = 82.dp

    // ---- Velocity stretch ----
    const val StretchVelocityRef: Float = 1200f // dp/s, s = tanh(|v|/ref)
    const val StretchMaxX: Float = 0.18f        // scaleX = 1 + 0.18 s
    const val StretchYCoupling: Float = 0.25f   // scaleY = 1 - 0.25 (scaleX-1)
    const val MotionRefractionBoost: Float = 0.25f
    const val MotionChromaticBoost: Float = 0.50f

    // ---- Rubber band ----
    val RubberBandMax: Dp = 30.dp               // M in M*d/(d+M)
    val RubberBandMaxReducedMotion: Dp = 8.dp
    const val RubberBandLensFollow: Float = 0.35f
    val RubberBandLensMargin: Dp = 4.dp
    val RubberBandHapticThreshold: Dp = 16.dp

    // ---- Gesture ----
    const val FlingProjectionSeconds: Float = 0.12f
    const val FlingVelocityClamp: Float = 3000f // dp/s
    const val HapticDebounceMillis: Long = 60L

    // ---- Motion ----
    val LensPositionSpring  = spring<Float>(dampingRatio = 0.78f, stiffness = 100f)
    val LensPressSpring     = spring<Float>(dampingRatio = 0.60f, stiffness = 500f)
    val LensReleaseSpring   = spring<Float>(dampingRatio = 0.70f, stiffness = 400f)
    val LensStretchSpring   = spring<Float>(dampingRatio = 0.55f, stiffness = 600f)
    val BarRubberBandReturnSpring = spring<Float>(dampingRatio = 0.70f, stiffness = 700f)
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
    const val BarOuterLineAlpha: Float = 0.06f  // black
    const val BarHighlightIntensity: Float = 0.55f

    // ---- Optics: lens (released -> pressed) ----
    val LensRefractionHeightReleased: Dp = 10.dp
    val LensRefractionHeightPressed: Dp = 14.dp
    val LensRefractionAmountReleased: Dp = 14.dp
    val LensRefractionAmountPressed: Dp = 24.dp
    const val LensMagnificationReleased: Float = 1.04f
    const val LensMagnificationPressed: Float = 1.08f
    const val LensChromaticReleased: Float = 0.15f
    const val LensChromaticPressed: Float = 0.35f
    const val LensTintAlphaReleased: Float = 0.10f
    const val LensTintAlphaPressed: Float = 0.04f
    val LensHighlightWidthReleased: Dp = 1.5.dp
    val LensHighlightWidthPressed: Dp = 2.dp
    const val LensHighlightIntensityReleased: Float = 0.45f
    const val LensHighlightIntensityPressed: Float = 0.85f
    const val HighlightAngleDeg: Float = 315f   // top-left; secondary at +180 deg, 0.4x

    // ---- Shadows ----
    val BarShadowBlur: Dp = 48.dp;  val BarShadowOffsetY: Dp = 16.dp;  const val BarShadowAlpha: Float = 0.10f
    val BarContactShadowBlur: Dp = 6.dp; val BarContactShadowOffsetY: Dp = 2.dp; const val BarContactShadowAlpha: Float = 0.06f
    val LensShadowBlur: Dp = 12.dp; val LensShadowOffsetY: Dp = 4.dp;  const val LensShadowAlpha: Float = 0.08f // pressed only

    // ---- Colors ----
    val Background = Color(0xFFF2F2F2)
    val BarTint = Color(0xFFF7F7F8)
    val BarFallbackTint = Color(0xF5F7F7F8)    // API < 31, alpha 0.96
    val SelectedTint = Color(0xFFE5383B)
    val UnselectedIcon = Color(0xFF3C3C3C)
    val UnselectedLabel = Color(0xFF6B6B6B)
    val ChromaticFallbackPink = Color(0xFFFF4D8D)
    val ChromaticFallbackBlue = Color(0xFF4477B3)
}
```

## 2. Style

```kotlin
@Immutable
data class LiquidGlassStyle(
    val tint: Color = LiquidGlassTokens.BarTint,
    val tintAlpha: Float = 0.85f,                       // bar: gradient 0.80->0.90 around this
    val blurRadius: Dp = LiquidGlassTokens.BarBlurRadius,
    val refractionHeight: Dp = LiquidGlassTokens.BarRefractionHeight,
    val refractionAmount: Dp = LiquidGlassTokens.BarRefractionAmount,
    val magnification: Float = 1f,
    val chromaticAberration: Float = 0f,                 // 0..1
    val highlight: LiquidHighlight = LiquidHighlight(),
    val shadow: LiquidShadow? = LiquidShadow(),
    val cornerRadius: Dp = Dp.Unspecified,               // Unspecified = fully rounded (h/2)
    val reduceMotion: Boolean? = null,                   // null = follow system animator scale
    val forceFallback: LiquidFallback? = null,           // QA: force a rendering tier
)

@Immutable data class LiquidHighlight(
    val width: Dp = LiquidGlassTokens.BarRimWidth,
    val alpha: Float = LiquidGlassTokens.BarRimAlpha,
    val intensity: Float = LiquidGlassTokens.BarHighlightIntensity,
    val angleDeg: Float = LiquidGlassTokens.HighlightAngleDeg,
)
@Immutable data class LiquidShadow(
    val color: Color = Color.Black,
    val alpha: Float = LiquidGlassTokens.BarShadowAlpha,
    val blur: Dp = LiquidGlassTokens.BarShadowBlur,
    val offsetY: Dp = LiquidGlassTokens.BarShadowOffsetY,
)
enum class LiquidFallback { Full /*33+*/, BlurOnly /*31-32*/, Solid /*24-30*/ }

object LiquidGlassDefaults {
    fun barStyle(): LiquidGlassStyle            // bar column of spec §6
    fun lensReleasedStyle(): LiquidGlassStyle   // lens released column
    fun lensPressedStyle(): LiquidGlassStyle    // lens pressed column
    fun surfaceStyle(): LiquidGlassStyle = barStyle()
    fun buttonStyle(): LiquidGlassStyle         // = lensReleasedStyle with blurRadius 8.dp, tintAlpha 0.6
}
```

Rules:
- `LiquidGlassStyle` is a value type. Changing any field animates nothing; it applies on the next frame. The components animate between released and pressed styles internally (`lerp` of every numeric field).
- Every numeric field has a validated range: alphas/intensity/CA in [0,1], magnification in [1, 1.5], blur in [0, 50 dp]. Out-of-range values are clamped, never thrown.

## 3. Backdrop API

```kotlin
@Stable
class LiquidBackdrop internal constructor() {
    val layer: GraphicsLayer               // recorded content
    val coordinates: LayoutCoordinates?    // of the recorded node
}

@Composable fun rememberLiquidBackdrop(): LiquidBackdrop

/** Records this node's content into backdrop.layer each frame, then draws it normally. */
fun Modifier.liquidBackdrop(backdrop: LiquidBackdrop): Modifier

/** Draws the region of backdrop under this node with blur + refraction, clipped to shape. */
fun Modifier.liquidGlass(
    backdrop: LiquidBackdrop,
    shape: Shape = CircleShape,
    style: LiquidGlassStyle = LiquidGlassDefaults.surfaceStyle(),
): Modifier
```

Rules:
1. Usage pattern: `Box { Content(Modifier.liquidBackdrop(b)); Glass(Modifier.liquidGlass(b, ...)) }`. A glass node **must not** be inside the recorded subtree. If it is, glass is skipped for that frame (no recursion) and a single `Log.w` is emitted in debug builds.
2. `liquidBackdrop` uses `rememberGraphicsLayer()` + `drawWithContent { layer.record { drawContent() }; drawLayer(layer) }`. It records only while ≥ 1 glass node is attached, and costs nothing otherwise.
3. `liquidGlass` computes its offset with `backdropCoordinates.localPositionOf(glassCoordinates)` every layout pass. It is correct under scroll, translation, and the stretched bar shape.
4. Draw order inside `liquidGlass`: shadow (outside the clip), then the backdrop region (blur, then refraction/magnification/chromatic aberration), then the tint, then the specular rim, then the rim stroke, then the node's own content.
5. Rendering tier is chosen by `SDK_INT` per spec §8. All tiers keep the same geometry and motion.
6. Multiple glass nodes may share one backdrop.

## 4. Components

```kotlin
@Immutable
data class LiquidTab(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector? = null,
    val contentDescription: String? = null,   // defaults to label
)

@Composable
fun LiquidGlassTabBar(
    items: List<LiquidTab>,                   // 2..5 supported; 4 = reference
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LiquidBackdrop? = null,         // null: bar frosts nothing behind (tint only), lens still refracts bar content
    style: LiquidGlassStyle = LiquidGlassDefaults.barStyle(),
    lensStyle: LiquidGlassStyle = LiquidGlassDefaults.lensReleasedStyle(),
    lensPressedStyle: LiquidGlassStyle = LiquidGlassDefaults.lensPressedStyle(),
    selectedColor: Color = LiquidGlassTokens.SelectedTint,
    unselectedIconColor: Color = LiquidGlassTokens.UnselectedIcon,
    unselectedLabelColor: Color = LiquidGlassTokens.UnselectedLabel,
    showLabels: Boolean = true,
    hapticsEnabled: Boolean = true,
)
```

TabBar rules:
- Height = `BarHeight` (68 dp). Width = incoming constraint (fillMaxWidth is the caller's choice). Slots = (W − 2·12 dp) / n.
- `selectedIndex` is the single source of truth (hoisted state). The lens rests on `selectedIndex` and animates whenever it changes, whatever the cause (tap, drag, or programmatic).
- The lens refracts the **composite of bar backdrop + bar tint + icons/labels**. The bar records its own content into an internal layer for this. The lens overflows the bar vertically and is not clipped by the bar's shape. Its parent must not clip either (document: give the bar ≥ 8 dp vertical room).
- Gestures, haptics, rubber-band, press morph, velocity stretch: exactly as in spec §3–§7.
- `selectedIndex` out of range is clamped. If `items` changes size, the lens snaps (no animation).

```kotlin
@Composable
fun LiquidGlassSurface(
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LiquidGlassTokens.BarCornerRadius),
    style: LiquidGlassStyle = LiquidGlassDefaults.surfaceStyle(),
    content: @Composable BoxScope.() -> Unit,
)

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
)
// Button: press -> scale 1.06 (LensPressSpring) + optics lerp to pressed column; release -> LensReleaseSpring.
// Disabled: alpha 0.5, no press. Min size 48x48 dp. Role.Button.

// P2 (not required for v1)
@Composable
fun LiquidGlassToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedTrackColor: Color = Color(0xFF34C759),
    style: LiquidGlassStyle = LiquidGlassDefaults.lensReleasedStyle(),
)
// Track 52x32 dp. Thumb is a lens: rest 28x28 dp, pressed 38x28 dp; travels with LensPositionSpring,
// velocity stretch + rubber-band (M = 6 dp) apply. Role.Switch.
```

## 5. Acceptance criteria

QA measures on a Pixel 7 emulator (API 34, 1080×2400, 420 dpi) with a 300 dp bar at 4 tabs, using a 60 fps screen recording. The sample app must provide a "Reference" screen that reproduces the video layout (background #F2F2F2, 4 tabs). Tolerances include measurement error.

**Layout / static look**
- AC-1: Bar is 68 ± 2 dp tall, a full capsule (corner = H/2), with tab centers at 0.152 / 0.380 / 0.605 / 0.830 × W (± 0.01).
- AC-2: Released lens at rest is 98 ± 6 × 72 ± 3 dp, centered on the selected tab (± 2 dp), with lens height 1.02–1.10 × bar height.
- AC-3: Pressed lens is 82 ± 4 × 82 ± 4 dp, with height **1.15–1.25 × bar height**, overflowing the bar top and bottom by 7 ± 2 dp each.
- AC-4: Colors (ΔE2000 ≤ 5 on solid areas): background #F2F2F2, bar fill #F5F5F5 to #FCFCFC (top to bottom), selected #E5383B, unselected icon #3C3C3C, label #6B6B6B.
- AC-5: A 1 dp bright rim is visible on the bar outline (rim luma ≥ interior luma + 3).
- AC-6: The shadow below the bar darkens the background by 5–10 % directly under the bar bottom and fades out within 80–110 dp below it.

**Optics (API ≥ 33)**
- AC-7: Content under the pressed lens is magnified 1.08 ± 0.03 at the center (measured on icon width).
- AC-8: Near the lens rim, content is visibly displaced and mirrored. With the lens on Home, the label "Home" appears reflected along the lower rim, as in reference frame 0.00 s.
- AC-9: A chromatic fringe is visible at the pressed lens rim. Separate pink/magenta and blue fringes, with ≥ 1 dp R/B channel offset. Fringes are weaker (≤ 50 %) on the released lens.
- AC-10: A specular highlight appears on the lens rim, brightest on the top-left quadrant (315° ± 30°).
- AC-11: Bar backdrop blur: an app element passing behind the bar is blurred (12 dp radius ± 3 dp). Content inside the lens is not blurred.

**Motion**
- AC-12: Tap Home→Library (released travel): lens center reaches 95 % of travel at **330 ± 50 ms**, is inside the 2 % band by **450 ± 60 ms**, and overshoots by 1–3 % of travel (2–6 dp).
- AC-13: One-slot tap travel (69 dp): 95 % at 330 ± 50 ms (the spring is distance-independent), overshoot ≤ 2.5 dp.
- AC-14: During travel the lens width grows to ×1.10–1.18 of its base at peak speed (≥ 1 000 dp/s), and height changes by ≤ 5 %. At v = 0 the scale returns to 1.00 ± 0.01 within 200 ms.
- AC-15: Press morph (released → pressed) completes (≥ 95 %) within 120 ± 30 ms of touch-down. A ≤ 10 % size overshoot is allowed.
- AC-16: Release morph completes within 150 ± 40 ms of lift, with no visible bounce (≤ 2 %).
- AC-17: Overdrag of 80 dp past the end tab gives a bar end stretch of **22 ± 3 dp**. The stretch never exceeds 30 dp for any overdrag. The opposite bar end moves ≤ 1 dp.
- AC-18: During overdrag the lens moves outward by 0.35 × stretch (± 3 dp) and always stays ≥ 4 dp inside the stretched bar edge.
- AC-19: After release from max overdrag, the bar edge returns within 1 dp of rest in ≤ 130 ms, with no overshoot past rest > 2 dp.
- AC-20: Drag tracking: lens center follows the finger with ≤ 1 dp offset drift (excluding the initial grab offset) and ≤ 1 frame latency, from touch slop until release.
- AC-21: Release with fling: target = nearest tab to x + 0.12 s × v. Releasing over New (x = 114 dp) at 750 dp/s toward Library lands on Radio (projected 204 dp; Radio center 181 dp). At 1 500 dp/s it lands on Library (projected 294 dp). Releasing slowly (< 100 dp/s) selects the nearest tab.
- AC-22: `onSelect` fires exactly once per committed change, on tap-up or drag release, never during the drag. If the host ignores it, the lens returns to `selectedIndex`.
- AC-23: Haptic `SegmentTick` fires once per tab center crossed during drag (verified by the haptics log), plus one threshold haptic per overdrag past 16 dp.

**Accessibility / robustness**
- AC-24: TalkBack announces "<label>, Tab, n of 4, Selected/Not selected". Double-tap selects. The lens is not focusable.
- AC-25: With "Remove animations" on, the lens jumps with no spring or stretch, rubber-band is ≤ 8 dp, and chromatic aberration is 0. Selection still works.
- AC-26: At fontScale 2.0, labels are hidden, bar height is unchanged, and nothing is clipped.

**Platform / performance**
- AC-27: Works with minSdk 24. API 31–32 shows blur + magnified-lens fallback with fake fringes. API 24–30 shows solid tint without blur. Geometry and motion are identical (AC-1–AC-3 and AC-12–AC-22 pass on API 26, 31, and 34 emulators). No crash or `NoSuchMethodError` on any of these API levels.
- AC-28: 60 fps. Over a scripted 10 s drag/tap loop on the Pixel 7 emulator (API 34), ≥ 95 % of frames are < 16.7 ms and **no frame exceeds 32 ms** (`FrameMetrics`/Macrobenchmark `frameDurationCpuMs` P99 < 16 ms).
- AC-29: Idle (no touch, no animation): zero recompositions per frame and no continuous redraw unless the backdrop content changes (Layout Inspector recomposition count stays flat over 5 s).
- AC-30: `liquidGlass` placed inside its own backdrop subtree does not crash or recurse. It logs one warning in debug builds.
- AC-31: Side-by-side with the reference video at matching timestamps (sample "Reference replay" uses scripted input), the lens center is within ± 0.03 W of the timeline in spec §1 for every 50 ms sample from 0.50–0.95 s and 2.00–2.50 s.
