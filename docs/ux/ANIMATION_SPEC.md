# LiquidGlass — Animation & Optics Spec (v1.0)

Owner: UX. Audience: UI (implements exactly), QA (tests against it).
Companion: `UX_CONTRACT.md` (public API + acceptance criteria).

## 0. Measurement basis

- Reference: 3.45 s, 60 fps, 1600x1200 video. Measured on 480x360 frames every 50 ms (1 frame-px = 3.33 source px).
- Bar at rest: x 102–378, y 148–211 frame-px, so **276 x 63 px**. Scale used throughout: **bar = 300 dp wide**, so **1 frame-px ≈ 1.09 dp**.
- Expect ±2 px (±2 dp) measurement error, more on frames with motion blur. Tolerances in the ACs allow for this.

### Corrections to the earlier observations

| Earlier assumption | Measured / corrected |
|---|---|
| The lens is pressed the whole time | There are **two lens states**. **Pressed** (finger down and holding): a near-circle **82 x 82 dp** with a strong colored rim. **Released** (after lift, including the travel after lift): a capsule **98 x 72 dp** with a weak rim. Both have about the same area (6.7k vs 7.1k dp²), so pressing *morphs* the drop rather than simply scaling it up. |
| On press the lens scales up uniformly | Pressing makes the lens **taller** (72 → 82 dp, ×1.14) and **narrower** (98 → 82 dp, ×0.84). |
| Velocity stretch makes the lens taller/thinner | During travel the width grows to ≤ 114 dp (×1.16 of released) while the height stays at 72–76 dp, almost unchanged. Stretch is mostly in X. |
| Lens stays centered on the tab during overdrag | The lens moves only a fraction of the bar stretch: −3 dp at the left end, +11 dp at the right end, while the bar end stretches 21–22 dp. |
| Selection tint moves with the lens | In the reference, Home stays red even when the lens rests on Library (it is demo content). **Our spec:** the tint follows `selectedIndex` (see §7). QA must not flag this as a deviation. |
| Background #F2F2F2 | Measured #EFEFEF (center) to #F5F5F5 (edges), a light vignette. Token: `#F2F2F2`. |
| Selected red #E5383B | Measured icon #E04748 (after JPEG/AA). Token kept at `#E5383B`. |

### Bar geometry (measured)

| Item | frame-px | dp | Ratio |
|---|---|---|---|
| Bar width / height | 276 / 63 | 300 / 68 | aspect 4.4 |
| Corner | full | 34 (= H/2) | capsule |
| Horizontal content padding | 11 | 12 | — |
| Tab slot width | 62.3 | 69 | (W − 24) / 4 |
| Tab centers (x / W) | 144, 207, 269, 331 | — | **0.152, 0.380, 0.605, 0.830** |
| Icon center y / label center y | +25 / +48 from top | 27 / 50 | 0.40 H / 0.74 H |
| Icon box / label size | ~20 px glyph | 24 dp box (22 dp glyph) / 11 sp Medium | — |
| Pressed lens | 75 x 76 | **82 x 82** | 1.21 H, 1.19 slot. Overflows the bar by 7 dp at top and bottom |
| Released lens | 88–93 x 66–68 | **98 x 72** | 1.06 H, 1.42 slot. Overflows by 2 dp |
| Max moving lens width | 105 | 114 | ×1.16 released |
| Rubber-band stretch (observed max) | 19–20 | **21–22** | 0.07 W |
| Shadow visible extent below bar | ~85 | ~92 | max darkening 7.5 % right at the bar bottom |

## 1. Reference timeline

`cx` = lens center x as a fraction of the **rest** bar width, measured from the rest left edge (frame-px 102). Lens w×h in dp. Bar L/R = change of each bar edge from rest in dp (− = outward left, + = outward right).

| t (s) | State | cx | Lens w×h (dp) | Bar L / R (dp) |
|---|---|---|---|---|
| 0.00–0.45 | Pressed on Home, pulled left (overdrag), held | 0.141 | 82×83 | −21 / 0 |
| 0.50 | Lift: lens morphs to released capsule, bar end snaps back | ~0.16 | ~100×74 | 0 / 0 |
| 0.55 | Travel Home→Library (released, velocity stretch) | 0.319 | 98×74 | 0 / 0 |
| 0.60 | Travel | 0.402 | 101×74 | 0 / 0 |
| 0.65 | Travel (peak speed ≈ 1 025 dp/s) | 0.572 | 100×74 | 0 / 0 |
| 0.70 | Travel | 0.630 | 84–100×74 | 0 / 0 |
| 0.75 | Travel | 0.670 | ~95×74 | 0 / 0 |
| 0.80 | Travel, widest | 0.797 | 114×76 | 0 / 0 |
| 0.85 | Overshoot/settle | 0.790 | 97×74 | 0 / 0 |
| 0.90–1.00 | Settled on Library (target 0.830), released capsule | 0.830–0.837 | 101×72 | 0 / +2 |
| 1.05–1.95 | Pressed on Library, pulled right, held | 0.866 | 82×82 | 0 / +21 |
| 2.00 | Lift: morph to capsule, right end snaps back | 0.855 | 99×74 | 0 / +7 |
| 2.05 | Travel Library→Home starts (lag from rest) | 0.797 | 94×74 | 0 / 0 |
| 2.10 | Travel (peak speed ≈ 1 375 dp/s) | 0.569 | 99×74 | 0 / 0 |
| 2.15 | Travel | 0.533 | 97×74 | 0 / 0 |
| 2.20 | Travel | 0.391 | 98×74 | 0 / 0 |
| 2.25 | Travel | 0.326 | 100×74 | 0 / 0 |
| 2.30 | Travel | 0.264 | 103×74 | 0 / 0 |
| 2.35 | 95 % of travel | 0.188 | 101×74 | 0 / 0 |
| 2.40–2.45 | Settle | 0.178–0.170 | 100×74 | 0 / 0 |
| 2.50 | Small overshoot past Home (target 0.152) | 0.141 | 96×74 | 0 / 0 |
| 2.55 | Pressed again: morph to circle, overdrag left begins | 0.141 | 82×82 | −11 / 0 |
| 2.60 / 2.65 | Pulling | 0.141 | 82×82 | −15 / −16 |
| 2.70–3.45 | Held at overdrag | 0.141 | 82×83 | −21 / 0 |

Derived travel kinematics (Library→Home, 0.678 W ≈ 203 dp):

| Progress | 8 % | 41 % | 66 % | 84 % | 95 % | ~100 % | Overshoot |
|---|---|---|---|---|---|---|---|
| Time after lift | 50 ms | 100 ms | 200 ms | 300 ms | **350 ms** | 450 ms | ≈ 1.5–3 % at ~500 ms |

Home→Library (after lift at 0.45 s) matches: 95 % at about 350 ms, settled at about 450–500 ms.

## 2. Motion tokens (Compose)

All springs use `androidx.compose.animation.core.spring`. Units: stiffness in N/m (Compose convention, mass 1), visibility thresholds as listed.

| Token | Value | Drives | Measured target |
|---|---|---|---|
| `LensPositionSpring` | `spring(dampingRatio = 0.78f, stiffness = 100f, visibilityThreshold = 0.5.dp)` | lens center x after tap or release | 95 % at 330±50 ms, overshoot 1–3 % |
| `LensPressSpring` | `spring(dampingRatio = 0.60f, stiffness = 500f)` | released → pressed morph (w, h, optics) | morph is complete within 1 frame-pair (≤ 100 ms) |
| `LensReleaseSpring` | `spring(dampingRatio = 0.70f, stiffness = 400f)` | pressed → released morph | ≤ 150 ms |
| `LensStretchSpring` | `spring(dampingRatio = 0.55f, stiffness = 600f)` | velocity-stretch scaleX/scaleY smoothing | ~120 ms lag, slight wobble |
| `BarRubberBandReturnSpring` | `spring(dampingRatio = 0.70f, stiffness = 700f, visibilityThreshold = 0.5.dp)` | bar edge back to rest after release | +21 dp → +7 dp in 50 ms → 0 at 100 ms |
| `LensOverdragReturnSpring` | same as `LensPositionSpring` | lens offset from overdrag back to tab center | — |
| `TintCrossfade` | `tween(durationMillis = 150, easing = FastOutSlowInEasing)` | selected and unselected icon/label color | — |
| `FallbackFade` | `tween(120, easing = LinearEasing)` | reduced-motion shape/optics crossfade | — |

### Derivation (lens position)

The underdamped step response is x(t) = 1 − e^(−ζωt)·[cos ω_d t + (ζ/√(1−ζ²)) sin ω_d t], with ω = √k and ω_d = ω√(1−ζ²).

- Overshoot = e^(−ζπ/√(1−ζ²)). Measured 1.5–3 %, giving **ζ ≈ 0.75–0.80**. Pick ζ = 0.78 (1.9 %).
- With ζ = 0.78, simulated 95 % times are: k = 80 → 367 ms, **k = 100 → 328 ms**, k = 130 → 288 ms. Measured 95 % is about 350 ms, including the ~1 frame touch-up latency. Pick **k = 100**.
- Result: 95 % at 328 ms, inside the 2 % band at 360 ms, peak overshoot at about 450 ms, motion below 0.5 dp/frame by about 700 ms.
- The press/release morphs complete between two 50 ms samples (2.50 → 2.55, 0.45 → 0.50). ζ 0.6 / k 500 gives 95 % at about 120 ms with a 9 % "pop" (the liquid feel). ζ 0.7 / k 400 gives about 150 ms with no visible bounce.
- Bar return: +21 → +7 dp within 50 ms after lift (2.00 s) and 0 by 2.05 s. ζ 0.7 / k 700 gives 95 % at about 110 ms.

## 3. Velocity → lens deformation

Input: `v` = smoothed horizontal lens velocity in dp/s. Use `VelocityTracker` during drag and `Animatable.velocity` during spring travel.

```
s      = tanh(|v| / 1200f)                 // 0..1
scaleX = 1f + 0.18f * s                    // clamp [1.00, 1.18]
scaleY = 1f - 0.25f * (scaleX - 1f)        // clamp [0.955, 1.00]  (partial volume preservation)
```

| v (dp/s) | 0 | 300 | 600 | 1 000 | 1 375 (ref peak) | ≥ 2 500 |
|---|---|---|---|---|---|---|
| scaleX | 1.00 | 1.04 | 1.08 | 1.12 | 1.15 | 1.18 |
| scaleY | 1.00 | 0.99 | 0.98 | 0.97 | 0.96 | 0.955 |

- Apply the scale to the lens base size of the current state (released 98×72 or pressed 82×82), around the lens center. Smooth the target with `LensStretchSpring`.
- Stretch is symmetric about the center: no leading/trailing bias in v1. P2: a leading-edge bulge of 4 dp.
- Optics boost while moving: `refractionAmount *= 1 + 0.25f*s` and `chromaticAberration *= 1 + 0.5f*s`. The reference shows stronger fringes mid-travel.
- When the lens is in `snap()` mode (reduced motion), scale is 1.

## 4. Rubber-band (overdrag)

`d` = finger distance beyond the allowed lens range, in dp (≥ 0). The range is the Home center to the Library center.

```
stretch(d) = M * (1f - 1f / (d / M + 1f))     // = M·d/(d+M),  M = 30.dp
lensOffset = 0.35f * stretch                   // lens moves outward this much
```

| d (dp) | 10 | 20 | 40 | 80 | 120 | ∞ |
|---|---|---|---|---|---|---|
| stretch (dp) | 7.5 | 12 | 17 | **22** (ref) | 24 | 30 (asymptote) |
| lensOffset (dp) | 2.6 | 4.2 | 6.0 | 7.7 | 8.4 | 10.5 |

- **Only the pulled end moves.** The opposite edge is fixed (measured: R stays at rest while L is pulled, and the reverse). Bar width = W + stretch. Height and corner radius are unchanged, and the end cap stays a semicircle.
- **Wrap rule:** the stretched bar must always contain the lens horizontally with a margin of ≥ 4 dp. That is, the pulled bar edge = min(rest edge − stretch, lens outer edge − 4 dp). The measured margin is about 21 dp, so the rule rarely binds. It guarantees the lens never leaves the bar.
- The shadow, the frosted backdrop region, and the rim stroke follow the stretched shape every frame. Re-evaluate the shape; do not scale the bar, because that would distort the icons.
- Tab content does not move with the stretch: icons stay at their rest positions.
- On release, `stretch → 0` with `BarRubberBandReturnSpring`, and `lensOffset → 0` with `LensOverdragReturnSpring`.

## 5. Press / release

| Phase | Lens size (w×h) | Rim / optics | Timing |
|---|---|---|---|
| Rest, idle (released) | 98 × 72 dp, capsule (corner = h/2) | released optics (§6) | — |
| Touch-down on the lens, or drag start | → 82 × 82 dp (circle) | → pressed optics | `LensPressSpring`. Starts on the down event (no slop wait) |
| Held / dragging | 82 × 82 × velocity scale | pressed optics + motion boost | — |
| Lift | → 98 × 72 dp | → released optics | `LensReleaseSpring`. Starts at the same time as the position spring |
| Tap on another tab (no drag) | stays released (98×72) and travels | released optics | `LensPositionSpring` only. No press morph (matches 0.45–0.95 s) |

- Interpolate the vertical center at the bar center (y = H/2) in every state. The lens overflows the bar symmetrically.
- Morph w and h independently. Corner = min(w, h)/2 at all times.
- The lens is drawn **above** the bar content and refracts it (icons and labels appear warped inside the lens).

## 6. Optics (shader parameters)

Values are in dp at 1x. The shader receives px (`dp * density`). "Edge band" = the distance from the shape edge inward where refraction ramps from 0 (inside) to max (at the rim). Use a circular profile: `displacement = amount * (1 - sqrt(1 - (1 - dist/band)^2))`, pointing inward along the SDF gradient. This produces the mirrored content near the rim seen in the reference (the "Home" label is flipped along the lower rim).

| Param | Bar | Lens released | Lens pressed | Notes |
|---|---|---|---|---|
| Backdrop blur radius | 12 dp | 0 dp | 0 dp | content inside the lens is sharp in the reference |
| Refraction edge band | 8 dp | 10 dp | 14 dp | ≈ 1/3 of the lens radius when pressed |
| Refraction amount (max displacement) | 6 dp | 14 dp | 24 dp | ×(1 + 0.25·s) while moving |
| Center magnification | 1.00 | 1.04 | 1.08 | uniform zoom about the lens center |
| Chromatic aberration (0–1) | 0.0 | 0.15 | 0.35 | R sampled at disp·(1 − ca·0.1), B at disp·(1 + ca·0.1). At pressed, ≈ 1.5 dp R/B separation at the rim. Fringes: magenta/pink on one side, blue (#4477B3–#88B6E1 measured) on the other |
| Tint | white α 0.80 → 0.90 vertical gradient (top → bottom) | white α 0.10 | white α 0.04 | measured bar fill #F5F5F5 at top → #FCFCFC at bottom |
| Specular rim width / intensity | 1 dp / 0.55 | 1.5 dp / 0.45 | 2 dp / 0.85 | additive white, masked to rim |
| Specular light angle | 315° (top-left), secondary 135° at 0.4× | same | same | angle measured clockwise from +x in screen space |
| Rim stroke | 1 dp white α 0.85 + 0.5 dp black α 0.06 just outside | 1 dp white α 0.6 | 1 dp white α 0.9 | measured edge 250 vs interior 245 vs outside 239 (luma) |
| Shadow (ambient) | black α 0.10, blur 48 dp, offsetY 16 dp | none | black α 0.08, blur 12 dp, offsetY 4 dp | ref: 7.5 % darkening at the bar bottom, fading over about 90 dp |
| Shadow (contact) | black α 0.06, blur 6 dp, offsetY 2 dp | — | — | — |

Colors: background `#F2F2F2`. Selected tint `#E5383B`. Unselected icon `#3C3C3C`. Unselected label `#6B6B6B`.

Optics interpolate linearly between the released and pressed columns using the press-morph progress `p` (0..1, driven by the press/release springs). Overshoot in `p` is allowed for size but clamped to [0,1] for optics.

## 7. Gestures

| Gesture | Behavior |
|---|---|
| Tap tab i ≠ selected | On up: `onSelect(i)` fires immediately. When `selectedIndex` changes, the lens animates to tab i with `LensPositionSpring`, in the released state with velocity stretch. Tint crossfades in 150 ms, starting when the lens passes 50 % of travel. |
| Tap the selected tab | No movement. The press/release morph plays (down → up). `onSelect(i)` still fires, so the host can implement scroll-to-top. |
| Drag (start on the lens or anywhere on the bar) | Touch-down triggers the press morph. Once past touch slop, the lens center follows the finger x **1:1**, keeping the grab offset. If the drag started off the lens, the lens springs to the finger with `LensPositionSpring` and then tracks 1:1. Vertical motion is ignored. Moving > 48 dp vertically outside the bar does not cancel. |
| Release after drag | Projected x = x + v·0.12 s (v in dp/s, clamp ±3 000). Snap to the **nearest tab center** to the projected x. Call `onSelect(target)` if it changed. Animate with `LensPositionSpring` using `initialVelocity = v`. The release morph runs in parallel. |
| Overdrag past Home / Library centers | §4 rubber-band. The lens moves at 0.35× the stretch, and the bar's pulled end stretches. |
| Haptics | `HapticFeedbackType.SegmentTick` each time the lens center crosses a tab center during drag. Debounce 60 ms. `HapticFeedbackType.GestureThresholdActivate` once when the overdrag stretch first exceeds 16 dp. None on tap. Use `TextHandleMove` as the fallback where newer types are unavailable. |
| Host rejects the selection (does not update `selectedIndex`) | The lens springs back to the current `selectedIndex` with `LensPositionSpring`. |
| Multi-touch | Only the first pointer is tracked. Others are ignored. |
| Cancel (parent intercepts, e.g. vertical scroll) | Treat as release with v = 0 and no `onSelect`. The lens returns to `selectedIndex`. |

## 8. Accessibility, reduced motion, fallbacks

**Reduced motion:** applies when `Settings.Global.ANIMATOR_DURATION_SCALE == 0` or `LiquidGlassStyle.reduceMotion = true`.
- Lens position: `snap()`. The release morph is replaced by `FallbackFade` (120 ms crossfade of size/optics).
- Velocity stretch disabled (scale 1). Rubber-band max M = 8 dp, return `snap()`. Haptics are kept.
- Chromatic aberration is set to 0. Refraction amount ×0.5.

**Accessibility**
- The bar uses `Modifier.selectableGroup()`. Each tab uses `Modifier.selectable(selected, role = Role.Tab)`, with contentDescription = label and stateDescription "Selected".
- Touch target ≥ 48×48 dp (slot 69×68 dp). The lens is decorative (`clearAndSetSemantics {}`).
- The focus/keyboard (D-pad) moves the selection and animates the lens like a tap. Show a focus ring of 2 dp in the selected color around the slot.
- Font scale: labels are 1 line with ellipsis. At fontScale ≥ 1.5, labels hide and the bar becomes icon-only, keeping H = 68 dp.
- Contrast: unselected label `#6B6B6B` on the bar fill (≈ `#F7F7F8`) has contrast ≈ 5.0:1, which passes AA.

**Platform fallbacks** (the same motion everywhere; only the rendering degrades)

| API | Bar | Lens |
|---|---|---|
| ≥ 33 | `RenderEffect` blur(12 dp) chained with an AGSL `RuntimeShader` (refraction/specular) | full AGSL refraction, magnification, chromatic aberration, specular |
| 31–32 | `RenderEffect.createBlurEffect` on the backdrop layer + tint + rim | No AGSL. Draw the backdrop clipped to the lens, scaled ×magnification about the center. Add a gradient rim highlight and fake chromatic aberration: two 1 dp strokes, `#FF4D8D` α0.35 offset (−0.75 dp, 0) and `#4477B3` α0.35 offset (+0.75 dp, 0), when pressed only |
| 24–30 | No blur: solid tint `#F7F7F8` α 0.96 + rim + shadow | Same as 31–32 without blur (magnified clip + rim + fake chromatic aberration) |

- Fallback selection is automatic by `Build.VERSION.SDK_INT`, with no API flag needed. `LiquidGlassStyle.forceFallback` exists for QA.
- Shadows on all APIs: draw with `Modifier.dropShadow` or a blurred `Paint` (`BlurMaskFilter`) under the shape. Do not use `elevation`, because it produces the wrong look.
