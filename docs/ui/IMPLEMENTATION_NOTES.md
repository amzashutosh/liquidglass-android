# LiquidGlass — UI Implementation Notes (v1.0)

Implements `docs/ux/UX_CONTRACT.md` and `docs/ux/ANIMATION_SPEC.md`.

**Build:** `./gradlew :liquidglass:assembleRelease :liquidglass:testDebugUnitTest :sample:assembleDebug -q`.
It passes with 0 errors, and all 19 JVM unit tests pass.

**Device check:** emulator Pixel_10a, API 37, 1080×2424, 420 dpi. The emulator renders through
SwiftShader (a software GPU), which matters for every timing statement below.

## 1. File map

| File | Contents |
|---|---|
| `liquidglass/src/main/kotlin/io/liquidglass/LiquidGlassTokens.kt` | `LiquidGlassTokens`, verbatim from contract §1. Position springs carry `visibilityThreshold = 0.5f` (dp), per spec §2. |
| `LiquidGlassStyle.kt` | `LiquidGlassStyle`, `LiquidHighlight`, `LiquidShadow`, `LiquidFallback`, `LiquidGlassDefaults`. Internal helpers: `sanitized()` (range clamping) and `lerpStyle()`. |
| `LiquidMotion.kt` | Pure math, no Compose: `rubberBand`, `velocityStretch`, `tabCenters`, `slotIndexAt`, `projectTarget`, `releaseVelocity`, `overdrag`, `barEdges` (wrap rule), `crossedCenters`, `refractionProfile`, `springStep`, `springStepResponse`. |
| `LiquidBackdrop.kt` | `LiquidBackdrop` (a `GraphicsLayer` plus coordinates), `rememberLiquidBackdrop()`, and `Modifier.liquidBackdrop` (a Modifier.Node). Records only while there is at least one consumer. Recursion flag. |
| `LiquidGlassModifier.kt` | `Modifier.liquidGlass` (Modifier.Node: draw + global position + composition local), plus an internal overload that takes a lazy style provider. |
| `LiquidRendering.kt` | Tier resolution, the system reduced-motion check, `OpticsPx`, and `GlassPainter`. The painter owns the shared drawing: blurred shadow, optics layer, tint gradient, specular rim, rim stroke and fake fringes. |
| `LiquidOptics33.kt` | `@RequiresApi(33)`: the AGSL `RuntimeShader` (rounded-rect SDF, edge refraction, magnification, R/B chromatic aberration), chained after a blur, with the effect cached per parameter set. |
| `LiquidTabBarState.kt` | `LiquidTabBarState` (public QA hook) and `rememberLiquidTabBarState()`. Holds the Animatables (lens x, press, bar stretch left/right), the velocity-stretch loop, the gesture state machine, haptics, and the `script*` hooks. |
| `LiquidGlassTabBar.kt` | `LiquidGlassTabBar`: the contract signature, plus an overload with `state`. Single draw pipeline and tab items. |
| `LiquidGlassComponents.kt` | `LiquidGlassSurface`, `LiquidGlassButton`, `LiquidGlassToggle` (P2, simplified). |
| `LiquidTab.kt`, `LiquidGlass.kt` | `LiquidTab` data class; the `LiquidGlass.VERSION` marker. |
| `liquidglass/src/test/kotlin/io/liquidglass/LiquidMotionTest.kt` | 19 JUnit tests. |
| `liquidglass/README.md` | Install and usage. |
| `sample/.../MainActivity.kt` | Intent extras: `screen=reference\|showcase`, `replay=true`, `fallback=Full\|BlurOnly\|Solid`. Edge-to-edge. |
| `sample/.../ReferenceScreen.kt` | #F2F2F2 background with a 300 dp bar centered. With `replay=true` it loops the spec §1 timeline through `LiquidTabBarState.script*`. |
| `sample/.../ShowcaseScreen.kt` | Scrolling gradient cards under `liquidBackdrop`; glass tab bar, surface card, two buttons and a toggle on top. |
| `sample/.../SampleTabs.kt` | The 4 reference tabs. The "New" icon is a custom filled 2×2 grid vector. |

Dependency change: `material-icons-extended` is added to the **sample only**.

## 2. Rendering architecture

- **Backdrop:** `drawWithContent`-style node: `layer.record { drawContent() }; drawLayer(layer)`. It only
  records while `consumers > 0`; glass nodes and tab bars increment and decrement the count. The root
  position is snapshot state, so glass redraws when the backdrop node moves.
- **Glass:** one offscreen `GraphicsLayer` per node, sized to the glass rect.
  - API 33+: the backdrop region is drawn translated into the layer. `renderEffect` is
    `RuntimeShader(refraction) ∘ Blur(CLAMP)`. The shader outputs transparent outside the rounded-rect
    SDF, so no clip is needed.
  - API 31–32: blur effect, clipped with `clipPath`.
  - API 24–30: no backdrop; solid tint α ≥ 0.96.
  - Shadows use `BlurMaskFilter` on API 28+ and stacked rings below that. The shadow is clipped *out*
    of the shape so it never greys the glass.
- **Tab bar:** a single `drawWithContent` on the bar draws, in order:
  1. Ambient and contact shadow of the *stretched* bar shape.
  2. The bar composite recorded into `barLayer`: backdrop optics, tint, rim, and icons and labels via
     `drawContent()`.
  3. `barLayer`, drawn with the lens shape cut out (`ClipOp.Difference`).
  4. The lens: shadow (pressed), then optics over the backdrop plus `barLayer`, then tint, then
     specular and rim, then fake fringes (API < 33).

  Every animated value is read in the draw phase, so there is no recomposition per frame. The lens is
  drawn outside the bar bounds and is never clipped.
- **Motion:** Compose `Animatable`s use the spec springs. The velocity stretch is a spring integrator
  (k 600, ζ 0.55) driven by `lensX.velocity` during travel, or by the frame-differentiated lens
  velocity during a drag. It is woken by a conflated channel, so it requests no frames while idle.

## 3. Acceptance criteria

Legend:

- **V** = verified (measured on device or by unit test)
- **I** = implemented per spec but not measured, usually because the emulator is too slow for timing
- **D** = deviation
- **G** = gap

| AC | Status | How |
|---|---|---|
| AC-1 | V / **D** | Measured bar height 68.2 dp, capsule. Centers follow the **binding** slot formula `(W−24)/n`: 0.155 / 0.385 / 0.615 / 0.845 W. The last center misses AC-1's 0.830 ± 0.01 by 0.005, because the contract's formula and its measured fractions disagree (the measured spacing is 67.7 dp, not 69 dp). Unit test `tabCenters_formula` documents this. UX must choose one. |
| AC-2 | I | Released base 98×72 dp centered on the tab; height 72/68 = 1.06 H. |
| AC-3 | I | Pressed base 82×82 dp (1.21 H), vertically centered, overflowing 7 dp at top and bottom. |
| AC-4 | V | Measured bar fill #F6F6F7 (top) → #F9F9FA (bottom) over #F2F2F2. The gradient is tint α×0.94 → α×1.06, and the bottom is lifted 50 % toward white. Background, selected, icon and label colors are the tokens. |
| AC-5 | V | Rim luma 254 vs interior 246. |
| AC-6 | V | 8.7 % darkening at the bar bottom, fading to 0 at about 85–90 dp. The `BlurMaskFilter` radius is ×1.25 the token to match the reference extent; see §4. |
| AC-7 | I | Shader samples `center + p/mag`; magnification 1.08 when pressed. Not measured. |
| AC-8 | V (visual) / **D** | The mirrored label shows along the lower rim (see `ui_replay_stack.png`). This needed a **profile change**; see §4. |
| AC-9 | I | R and B sampled at displacement ×(1 ∓ 0.1·ca). Pressed: about 1.7 dp R/B separation at the rim. Released CA 0.15 = 43 % of pressed. Fringes are faint on this content: the reference's pink arcs come largely from the red icon being mirrored, which we reproduce (red arcs on the rim). |
| AC-10 | I | Sweep-gradient specular, brightest top-left with a 0.4× secondary bottom-right. **Angle interpretation:** 315° is read as a compass bearing (0 = up, clockwise), which gives top-left as the AC's label says. Read as "clockwise from +x", 315° would be top-*right*. |
| AC-11 | I | Bar blur uses `BlurEffect(12 dp in px)`; lens blur is 0. Android blur-radius semantics apply (radius → sigma ≈ 0.57·r). Not measured. |
| AC-12 / 13 | V (math) / I | `LensPositionSpring` ζ 0.78, k 100. The unit test confirms 95 % at 0.33 s and 1.9 % overshoot. On-device timing can't be measured here (2–10 fps). |
| AC-14 | V (math) | Formula and clamps unit-tested; spring-smoothed; scale is 1 in reduced motion. |
| AC-15 / 16 | I | `LensPressSpring` and `LensReleaseSpring`. Press starts on the down event when it lands on the lens; for a drag that starts off the lens, it starts at touch slop. |
| AC-17 | V | `rubberBand(80, 30)` = 21.8 dp, asymptote 30 dp. Only the pulled end moves (unit-tested). |
| AC-18 | V | Lens follows 0.35 × stretch. Wrap rule keeps ≥ 4 dp margin; it blends in over the first 8 dp of stretch so the edge never jumps. |
| AC-19 | I | `BarRubberBandReturnSpring`. |
| AC-20 | I | Every pointer event calls `snapTo(finger − grabOffset)` (undispatched launch), so tracking is 1:1. A drag that starts off the lens springs to the finger, then tracks 1:1. |
| AC-21 | V | `projectTarget`: 114 dp @ 750 → Radio, @ 1500 → Library, slow → nearest. Uses the **lens center** as x. |
| AC-22 | I | `onSelect` fires on tap-up or drag release only. If the host ignores it, the lens springs back to `selectedIndex` after 2 frames. |
| AC-23 | V (partly) | SegmentTick on each center crossing (60 ms debounce). GestureThresholdActivate once per overdrag past 16 dp. Fallback is TEXT_HANDLE_MOVE (API 27+), else CLOCK_TICK. Debug builds log `haptic SegmentTick` / `haptic GestureThresholdActivate` under tag `LiquidGlass`; a crossing was seen on device. |
| AC-24 | I / **D** | Tabs use semantics: role Tab, `selected`, contentDescription, stateDescription "Selected"/"Not selected", `collectionItemInfo`, and an onClick action. The row has `selectableGroup` and `collectionInfo(1, n)`. The lens is draw-only (no node). This is **semantics instead of `Modifier.selectable`**, deliberately: a second pointer-input node per tab would compete with the bar's gesture detector. uiautomator shows the right content-desc and `selected`. **Not checked with TalkBack.** |
| AC-25 | V (smoke) | Remove-animations on device: no crash. Rubber band capped at 8 dp, no CA, refraction ×0.5, no stretch, lens `snapTo`. Press and release use the 120 ms `FallbackFade` tween. |
| AC-26 | I | At fontScale ≥ 1.5 labels are hidden and the icon is vertically centered; H stays 68 dp. Not device-tested. |
| AC-27 | V (partly) | All three tiers checked visually on API 37 with `forceFallback`. `RuntimeShader` is isolated in an `@RequiresApi(33)` class and held as `Any?`; blur is API 31-guarded; `BlurMaskFilter` is used only on API 28+. **Not run on real API 24, 26 or 31 images**: none was available. |
| AC-28 | **G** (unmeasurable) | The emulator uses SwiftShader; even the stock Settings app scrolls at about 350 ms per frame. Our replay: Solid tier about 500 ms per frame, Full about 1.3 s per frame (software AGSL). Needs a GPU device or Macrobenchmark run. Known per-frame allocations: `drawRim` builds a 37-stop sweep `Brush`; `lerpStyle` allocates copies. Both are candidates for caching. |
| AC-29 | V | Idle Reference screen: `dumpsys gfxinfo` shows **0 frames** over 5 s. There are no idle frame requests. |
| AC-30 | I | `isRecording` flag plus an ancestor check (`parentCoordinates` chain). The glass is skipped with one `Log.w` in debug builds. Not device-tested. |
| AC-31 | I / **G** | The replay script follows spec §1 (lift-and-tap at 0.48 s and 2.00 s, fitted). Analytic comparison of the token spring against the §1 samples: mean error about 0.03 W, **max about 0.08–0.09 W**. The reference samples are irregular (0.572 → 0.630 → 0.670 → 0.797), and the bar's last center sits +0.015 W off (AC-1), so strict ±0.03 W at every sample is not achievable with the spec tokens. Wall-clock replay on this emulator also stutters. |

## 4. Deviations from contract or spec (UX sign-off needed)

1. **Refraction profile (spec §6).** The shader uses `amount · t²` (t = 1 − dist/band) rather than the
   circular `amount · (1 − √(1 − t²))`.
   - With the circular profile and the spec numbers (band 14, amount 24), the mirrored label fits in
     the outer ≈ 1.4 dp of the rim, so AC-8 is essentially invisible.
   - t² keeps the same band, amount and maximum at the rim, and spreads the mirror over ≈ 5 dp. It
     matches reference frame 0.00 s.
   - The circular profile is one constant away: `CIRC_MIX` in the shader and `SHADER_CIRCULAR_MIX`.
2. **Tab centers vs AC-1.** See AC-1: the formula is followed and the AC is missed by 0.005 W.
3. **Release velocity cap at end tabs (new).** When the release target is the first or last tab and v
   points outward, the spring's initial velocity is capped at 180 dp/s.
   - Without the cap, a 3000 dp/s fling at Library overshoots about 70 dp past the bar end. The lens
     leaves the bar, which violates the §4 wrap rule. This was seen on device.
   - Projection still uses the full velocity.
4. **Highlight angle convention.** See AC-10.
5. **Shadow spread.** The `BlurMaskFilter` radius is 1.25 × `LiquidShadow.blur`, to hit the measured
   ≈ 90 dp fade (AC-6).
6. **Lens outer line (new).** A 0.5 dp black line just outside the lens: α 0.05 on the full tier, α 0.09
   on fallback tiers. Without it, the released lens on Solid/BlurOnly is invisible against the bar.
   The reference shows a faint gray outline.
7. **Corner radius.** When `style.cornerRadius` is `Dp.Unspecified`, the optics take the corner from
   the `shape` passed to `liquidGlass`. CircleShape gives h/2, so this matches the contract for the
   default; other shapes keep their corners instead of becoming capsules. Generic path shapes are
   clipped to the path, with the optics modelled as a rounded rect of radius min(w, h)/2.
8. **Public additions (non-breaking):**
   - A `LiquidGlassTabBar(..., state: LiquidTabBarState)` overload, with `state` required, so the
     contract signature is untouched.
   - The public `LiquidTabBarState` (`lensCenterDp`, `isPressed`, `scriptDown/Move/Up/Cancel`) and
     `rememberLiquidTabBarState()`.
9. **`LiquidBackdrop`.** The internal constructor takes the layer. `coordinates` is a `var` with an
   internal setter, so it is read-only publicly, as in the contract.
10. **`LiquidGlassButton` pressed optics.** Uses the lens-pressed refraction, magnification, CA and
    highlight, keeps the button's blur and tint, and sets tint α ×0.6.
11. **Reduced motion.** The system animator scale is read when the component enters composition. It
    does not live-update while the screen stays composed.

## 5. Known gaps

- **Not implemented:** D-pad / keyboard focus navigation with a 2 dp focus ring (spec §8). Leading-edge
  bulge (spec §3; P2 anyway).
- **`LiquidGlassToggle` (P2) is simplified:** tap to toggle, press widening 28 → 38 dp, position
  spring. There is no drag-to-toggle, velocity stretch or thumb rubber band. The thumb widening uses
  a layer scale, which slightly distorts the thumb's optics.
- **Not verified:**
  - TalkBack wording (AC-24)
  - fontScale 2.0 (AC-26)
  - real API 24/26/31 devices (AC-27)
  - frame timing (AC-28)
  - AC-30 on device
- **Spec §7 vertical tap cancel.** A tap that turns into a vertical gesture (|dy| > slop before any
  horizontal slop) is treated as not-a-tap: no `onSelect`, press released. True parent-intercept
  cancellation (pointer stream ends) maps to `onCancel()`, which returns the lens to `selectedIndex`.
- **Screen-recording caveat.** `adb screenrecord` on this emulator delivers 2–8 fps with unreliable
  timestamps, and some recordings appeared to show stale tab tints. Draw-phase logging confirmed the
  rendered tint switches within 2–3 frames of the lens passing 50 % of travel. Judge timing on a GPU
  device.

## 6. QA quick reference

```bash
adb shell am start -n io.liquidglass.sample/.MainActivity --es screen reference                 # static reference
adb shell am start -n io.liquidglass.sample/.MainActivity --es screen reference --es replay true # looped timeline
adb shell am start -n io.liquidglass.sample/.MainActivity --es screen showcase                  # glass over content
adb shell am start -n io.liquidglass.sample/.MainActivity --es screen reference --es fallback Solid  # BlurOnly | Solid
adb logcat -s LiquidGlass                                                                       # haptics log (debug)
```
