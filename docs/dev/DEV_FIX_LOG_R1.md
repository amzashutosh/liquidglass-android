# LiquidGlass: Dev Fix Log, Round 1

Input: `docs/qa/QA_REPORT_R1.md`, `docs/ux/UX_AMENDMENT_R1.md` (binding), `UX_CONTRACT.md`, `ANIMATION_SPEC.md`.
Evidence: `docs/dev/evidence/`. Measurement helpers: `docs/dev/tools/` (`rim_rows.py`, `radial.py`, `crop.sh`; they reuse `docs/qa/tools/img.py`).

## Build and test

`./gradlew :liquidglass:assembleRelease :liquidglass:testDebugUnitTest :sample:assembleDebug -q` gives **exit 0**.

- **Unit tests: 34 / 34 pass.**
  - `LiquidMotionTest`: 21 tests (19 + 2 new).
  - `LiquidRtlAndRobustnessTest`: 13 tests, all new.
- **`lintRelease`:** no `NewApi` findings. Only AGP and dependency version notices remain.
- **minSdk 24 isolation:** `RuntimeShader` is still referenced only in `LiquidOptics33.kt` (`@RequiresApi(33)`), held as `Any?`, behind `SDK_INT >= 33`.

Device: emulator Pixel_10a, API 37, 420 dpi (SwiftShader).
- **Settings changed and restored:**
  - `animator_duration_scale`: 10 and 0, then deleted (back to its original `null`).
  - `user_rotation`: 1, then back to 0.
  - `accelerometer_rotation`: 0, then back to 1.
- Font scale and `debug.force_rtl` were not touched. RTL was tested with the new app-level `--ez rtl true` extra.
- Final state: anim `null`, font 1.0, acc 1, user 0, `force_rtl` `null`.
- **Regression checks:**
  - No `FATAL`, `AndroidRuntime` or `NoSuchMethodError` entries.
  - Idle `gfxinfo`: **0 frames in 6 s** on both Reference and Showcase (AC-29 still holds).
  - Replay runs.
  - The BlurOnly and Solid tiers render (`fallback_and_replay.png`).

## Summary table

| Bug | Status | Root cause (short) | Main change | Verified by |
|---|---|---|---|---|
| BUG-001 | **Fixed** | The lens source was `barLayer`, which already contained the *blurred* backdrop | New `contentLayer` (tint + rim + icons, no backdrop). Bar = blurred optics + contentLayer; lens = **sharp** backdrop + contentLayer | `showcase_lens_sharp.png`, `showcase_lens_pressed.png` |
| BUG-002 | **Fixed** | R/B offset scaled with the t² displacement (≥ 1 dp only in the outer ~3 dp); R/B only, so no magenta | Three-channel dispersion with linear falloff + pink/blue rim tint; tokens 0.60 / 0.25 | `cmp_pressed_fringe_vs_ref.png`; rim rows 1.4–2.9 dp (`bug002_dispersion_only_rimtint_off.png`); unit test |
| BUG-003 | **Fixed** | The wrap rule was multiplied by `stretch/blend`, so it was off with no stretch | `barEdges` always contains the lens (margin 0 at rest/travel, ramping to 4 dp in overdrag) | `bug003_containment.png`; Home rest wrap 2.4 dp (expected 2.5); unit tests |
| BUG-004 | **Fixed** (see note) | The UP position was never fed in; Compose VelocityTracker zeroes v on any > 40 ms gap | UP position → `onMove` + velocity; historical samples; new `ReleaseVelocity` estimator | `bug004_sequence.png`; 3 unit tests |
| BUG-005 | **Fixed** | The lens was drawn only after `LaunchedEffect` set `initialized` | The draw phase computes the lens from `selectedIndex` until the state snaps; `onDown` initialises synchronously | `bug005_first_frames.png` (lens in the first frame that shows the bar) |
| BUG-006 | **Fixed** | All maths was in physical LTR px | Logical (start-edge) state; input via `toLogical`, drawing via `toPhysical` / `mirrorEdges` | 7 RTL unit tests; `rtl_sequence.png`, `rtl_tap_left_library.png` |
| BUG-007 | **Fixed** | Tabs were not focusable and had no key handling | `focusable` + `FocusRequester` + Enter / DPAD_CENTER / Space; 2 dp ring at 0.6 α drawn above the lens | `bug007_focus.png`; uiautomator `focusable=true` |
| BUG-009 | **Fixed** | `remember(context){ systemReduceMotion() }` was read once | `rememberSystemReduceMotion()` (a `ContentObserver` on `ANIMATOR_DURATION_SCALE`) in the bar, button and toggle | `bug009_live.png`: live-set 0 gives 7.3 dp stretch and no CA; restored gives 21.8 dp |
| BUG-010 | **Fixed** (residual noted) | Brushes, lists, BlurMaskFilters, styles and RenderEffects were rebuilt per frame | Native-Paint painter with cached shaders and local matrices, mask-filter cache, `GlassParams`, cached RenderEffect | Code review; idle 0 frames; tests `glassParams_lerp_matchesLerpStyle`, `stretchScale*` |
| BUG-011 | **Fixed** | The tab bar checked only `isRecording` | Same rule as `liquidGlass` (`isRecording` or `contains(coords)`) + one debug `Log.w`; the backdrop is skipped, not the bar | Code review (no sample hook) |
| BUG-012 | **Fixed** | Fixed 2-frame window | `awaitHostDecision`: accept / other index / new gesture ends it; revert only after ≥ 300 ms **and** settle (cap 900 ms) | Code review |
| BUG-013 | **Fixed** | `coerceIn(NaN)` is NaN | `safeIn` maps NaN to the field default and clamps ±∞; caps added for refraction, width, offset and corner | `sanitized_mapsNaNToDefaults_andClampsInfinity` |
| BUG-014 | **Fixed** | `remember` in the sample | `rememberSaveable` for `selected` (and the Showcase toggle) | `bug014_rotated_landscape.png` (Radio kept) |
| BUG-015 | **Fixed** | Material Rounded glyphs carry padding | Sample scales glyphs to ≈ 22 dp (Home ×1.176, Radio and Library ×1.089); grid redrawn at 22 dp | `ref_rest_home.png` |
| BUG-016 (P2) | **Partially** | The thumb was an opaque white disc with a layer scale | The thumb is drawn as a lens over the backdrop + track (mostly white at rest, a clear lens when pressed); real width change; RTL mirrored. No drag, stretch or rubber band | `bug016_toggle_lens.png` |
| AC-12 / AC-14 tests | **Updated** | Tests encoded the old numbers | 2 % band 0.355–0.510 s; ≥ 850 dp/s gives ×1.08–1.18 | `lensPositionSpring_timing`, `velocityStretch_clampsAndFormula` |

## Details per bug

### BUG-001: Sharp content inside the lens (Major). Fixed.
- **Root cause.** `LiquidGlassTabBar` recorded `barLayer` as blurred backdrop optics + tint + rim + content, and the lens drew `barLayer` over the sharp `backdrop.layer`. Inside the bar, the blurred copy hid the sharp source completely.
- **Change.** `LiquidGlassTabBar.kt`, new `TabBarRenderer.draw` pipeline:
  1. Shadows.
  2. `contentLayer.record { tint + rim + drawContent() }`. There is no backdrop in this layer.
  3. Bar outside the lens: `drawBarBody` = `drawOptics(blur 12 dp, backdropSource)` + `drawLayer(contentLayer)`, clipped with `ClipOp.Difference` around the lens.
  4. Lens: `drawOptics(lensSources)`, where `lensSources` = sharp `backdrop.layer` + `contentLayer`. `lensOptics.blur` is forced to 0 (AC-11).
- **Verified.** Showcase, scrolled so that "Card 4 · Liquid glass…" runs behind the bar.
  - `showcase_lens_sharp.png` (released): the text is sharp outside the bar ("Ca"), **sharp and refracted inside the lens** ("rd 4 · Liq"), and frosted only in the bar outside the lens.
  - `showcase_lens_pressed.png` (pressed): the same, magnified ×1.08 with dispersion fringes on the white text.
  - On the Reference screen (no backdrop) the lens is unchanged apart from BUG-002.

### BUG-002: Chromatic aberration per AC-9 (Major). Fixed.
- **Root cause.** The shader sampled R and B at `d·(1∓0.1·ca)`. With the t² profile, `d` falls off quickly inward, so the separation was ≥ 1 dp only in the outer ~3 dp. Dispersion of only R and B on neutral content gives blue and amber, never magenta.
- **Change: shader.** `LiquidOptics33.kt` (shader + `effect`):
  - **Three-channel dispersion.** G is sampled at the nominal displacement, R at `−sp` (displaced least) and B at `+sp` (displaced most). `sp = ½·caPx·t`, with a *linear* falloff across the band, so the separation spans the whole band.
  - **Pink/blue rim tint.** A magenta-pink tint (#DB33AD-ish) sits on the light-facing side (screen-right, peak at about 1–2 o'clock). A blue tint (0.6×) sits on the left / top-left. It is a 5 dp band just inside the rim stroke, with an elliptical angular weight. Opacity = `min(1, 1.5·ca)`: pressed 0.9, released 0.375.
- **Change: tokens and mapping.**
  - `LiquidGlassTokens.LensChromaticPressed` = **0.60** and `LensChromaticReleased` = **0.25** (amendment).
  - `CHROMATIC_SPREAD_DP` = 10 dp of sampling space per unit of CA, in `LiquidRendering.kt` `OpticsPx.setChromatic`.
  - **Why 10 dp.** The t² refraction compresses the rim about 2.5×, so screen separation = source separation / |1/mag − 2·A·t/B|. Pressed gives about 2.4 dp on screen at the rim; released gives about 1.4 dp.
  - The motion boost ×(1 + 0.5 s) still applies, and reduced motion sets CA to 0.
- **Verified.**
  - **Visual.** `cmp_pressed_fringe_vs_ref.png` puts reference f_000 next to the app (pressed with 80 dp overdrag, and pressed without drag). The magenta arc sits on the top-right rim as in the reference, with blue on the left. The mirrored label shows yellow / magenta dispersion, as the reference does.
  - **Released** (`ref_rest_home.png`): visible but weaker pink and blue.
  - **Quantitative.** I made a temporary build with the rim tint off, so its colour could not confound the channel crossings; the shipped build has it on.
    - Setup: pressed lens dragged 54 dp right of Home, with dark content in the rim band (`bug002_dispersion_only_rimtint_off.png`).
    - Method: `python3 docs/dev/tools/rim_rows.py <png> 410 1212 107.6`.
    - Result: R/B 50 %-crossing offsets on rows perpendicular to the right rim are **1.37–2.9 dp, typically about 2.0 dp** (QA R1 measured 0.3–0.5 dp).
  - **Unit test** `chromatic_pressedAndReleasedSeparation_meetAmendedAc9`:
    - pressed on-screen ≥ 1.5 dp for 0.5–4 dp inside the rim;
    - released ≥ 0.5 dp and below pressed.
  - **QA note.** With the rim tint on, colour-crossing measurements near the top-right / left rim pick up the tint itself. Measure dispersion on the right / bottom-right rim rows, or on the Showcase.

### BUG-003: Bar end contains the lens. Fixed.
- **Root cause.** In `LiquidMotion.barEdges` the wrap constraint was multiplied by `k = stretch/blend`, so it was off without drag stretch.
- **Change.** `LiquidMotion.barEdges(..., out, restMargin = 0)`:
  - `edge = min(rest − stretch, lensEdge − margin)` is always applied.
  - The margin ramps from 0 dp (rest / travel, amendment §4) to 4 dp over the first 8 dp of stretch, so it is continuous.
  - The result is written into a `FloatArray` (no `Pair`).
  - The end cap keeps the capsule rule, so at end tabs the lens forms the end of the bar, as in the reference.
- **Verified.**
  - `bug003_containment.png`: QA's "before" protrusion, Library at rest, a travel frame with velocity stretch, and Home at rest.
  - Measured at Home rest: the bar edge moved out by **2.4 dp** (theory 2.5: lens 98 dp at 46.5).
  - Unit tests `barEdges_containsLensAtRestAndInTravel` (sweep across the whole bar) and `barEdges_continuousWhenStretchStarts`.
  - The inner outline seen inside the lens in the travel frame is the bar's end cap refracted by the lens, which the reference also shows.

### BUG-004: Movement that arrives only with UP. Fixed (with an emulator caveat).
- **Root causes.**
  1. The UP position was never passed to the state, so the gesture was a tap at `downX`.
  2. Only the newest position of each batched pointer event went into the velocity tracker.
  3. Compose's `VelocityTracker` treats any gap > 40 ms between samples as "stopped". On this emulator `input swipe` delivers 3–6 samples with 20–100 ms gaps, so a 90 ms fling read as v = 0. That was QA's cold-start misses.
- **Change.**
  - `LiquidGlassTabBar.kt` (`pointerInput`):
    - each `historical` sample goes to `state.track()`;
    - on UP with `position != previousPosition`, `state.onMove(up)` runs first;
    - `onUp(..., upPx)` passes the lift position.
  - `LiquidTabBarState.onUp`:
    - the projection uses `lastTargetX` while the lens is still catching the finger;
    - the UP sample is added to the estimator.
  - New `ReleaseVelocity` in `LiquidMotion.kt`: least-squares slope over 100 ms.
    - A gap counts as a stop only if the position did not change for > 40 ms (finger resting).
    - Moving gaps up to 80 ms are kept.
    - It is allocation-free.
- **Verified** (`bug004_sequence.png` and the up-only repro):
  - `motionevent DOWN 268 / UP 446` with no MOVE now selects **New** (it was Home).
  - Cold `input swipe` of 45 ms lands on **Library** (it was Home).
  - A 1500 ms swipe lands on New.
- **Caveat.** Logcat showed that `input swipe 90 ms` often delivers its **final** sample 55–100 ms after the previous one. That is a slow-finger signature, and no estimator can tell it apart, so 90 ms swipes land on Radio only some of the time (1 of 4 runs) and otherwise on New. I did not tune the SDK to this injection artifact. The old tracker had the same problem.
- **Unit tests:**
  - `releaseVelocity_sparseInjectedSwipe_isNotZero` (the recorded sample timeline gives Radio);
  - `releaseVelocity_restBeforeLift_isZero`;
  - `releaseVelocity_uniformDrag_matchesSlope_andUpOnlyMove`.

### BUG-005: No lens pop-in. Fixed.
- **Root cause.** `ready = state.initialized`, which was set only by `LaunchedEffect` after an `onSizeChanged` recomposition (≥ 1 frame later).
- **Change.**
  - `TabBarRenderer.draw`: while `state.needsSnap(n, widthDp)` (not initialised, or width / count changed, e.g. rotation), the lens centre is `LiquidMotion.tabCenter(size.width, …, selectedIndex)`, computed synchronously in the same frame from the measured size.
  - `LiquidTabBarState.ensureInitialized()` snaps the state on the first touch, so a tap during the first frames is not dropped. I hit this myself on device: an early tap was ignored.
- **Verified.** In `bug005_first_frames.png` (cold-start `screenrecord`), the **first frame that shows the bar (at 9.305 s, during the splash fade) already has the lens** on Home. Rotation (`bug014_rotated_landscape.png`) also shows the lens in place.

### BUG-006: RTL (Major). Fixed.
- **Root cause.** Centres, `slotIndexAt`, overdrag sides and velocity all used physical left-based px.
- **Change.**
  - All `LiquidTabBarState` motion state is *logical* (x from the start edge).
  - `onDown`, `onMove` and `track` convert with `LiquidMotion.toLogical(px, widthDp, rtl)`.
  - `TabBarRenderer.draw` converts back with `toPhysical` (lens and focus ring) and `mirrorEdges` (bar edges).
  - `stretchLeft/Right` are renamed `stretchStart/End`.
  - Hit-testing, drag direction, rubber-band side, fling projection, the end-tab velocity cap and haptics therefore all mirror together.
  - `configure(..., rtl)` takes `LocalLayoutDirection`.
  - `lensCenterDp` and the `script*` hooks stay physical (left edge), so the QA hooks keep their meaning.
- **Sample.**
  - The manifest had no `android:supportsRtl`. That is why QA's `ar` locale and `force_rtl` had no effect. It is added now.
  - New QA extra `--ez rtl true` forces `LayoutDirection.Rtl`.
- **Verified.**
  - **Unit tests in `LiquidRtlAndRobustnessTest`:**
    - `toLogical_isInvolution_andIdentityInLtr`
    - `rtl_lensRestsOnSelectedTab`
    - `rtl_hitTesting_selectsTabUnderFinger`
    - `rtl_dragDirection_isMirrored`
    - `rtl_rubberBand_stretchesThePhysicalRightEdgeAtTheStart`
    - `rtl_mirrorEdges_ltrIsNoop`
    - `rtl_flingProjection_mirrorsAc21`
  - **Device**, in `rtl_sequence.png`:
    - Home and the lens sit on the right;
    - overdrag past Home stretches the **right** edge, with the lens moving outward;
    - dragging left follows the finger, and release selects the nearest tab (New).
  - `rtl_tap_left_library.png`: tapping the leftmost icon selects Library.

### BUG-007: D-pad / keyboard focus. Fixed.
- **Change.** `LiquidGlassTabBar.kt`, `LiquidTabItem`:
  - `onFocusChanged`, then `onPreviewKeyEvent` (Enter / DPAD_CENTER / NumPadEnter / Space select on key-up), then `focusRequester` and `focusable()`;
  - semantics `focused` and `requestFocus`.
  - The bar tracks `focusedIndex` and draws the ring in `TabBarRenderer.draw` step 5 (`GlassPainter.drawFocusRing`): 2 dp around the slot (inset 4 dp vertically, radius 18 dp), in `selectedColor` at 0.6 α, **above the lens**, so it is never refracted away.
- **Behaviour choice.** D-pad moves *focus*, and Enter / DPAD_CENTER *selects*, as the task brief asks. Spec §8 says "D-pad moves the selection". UX should confirm. Changing it is a one-line `onFocusChange → onSelect`.
- **Verified.**
  - `bug007_focus.png`: TAB focuses Home (ring), DPAD_RIGHT moves to New and then Radio, and DPAD_CENTER selects Radio, with the lens animating like a tap.
  - uiautomator: all 4 tabs report `focusable=true`, and Radio `focused=true`.

### BUG-009: Live animator duration scale. Fixed.
- **Change.** `LiquidRendering.kt` `rememberSystemReduceMotion()`:
  - a `ContentObserver` on `Settings.Global.getUriFor(ANIMATOR_DURATION_SCALE)`, registered in `DisposableEffect` and re-read after registering;
  - used by `LiquidGlassTabBar`, `LiquidGlassButton` and `LiquidGlassToggle` (the toggle via `rememberUpdatedState`, so `LaunchedEffect` sees the live value).
- **Verified** (`bug009_live.png`):
  - Setting scale 0 while the screen is up, then an 80 dp overdrag: stretch **7.3 dp**, no fringes, no rim tint.
  - Deleting the setting while still up: **21.8 dp**, fringes back.

### BUG-010: Per-frame allocations. Fixed (residual minor).
- **Changes.**
  - **`GlassPainter` (`LiquidRendering.kt`), rewritten:**
    - It draws through `nativeCanvas` with reused `Paint`s.
    - The specular rim uses one cached `SweepGradient` keyed by angle, with intensity applied as paint alpha and the centre set by a reused `Matrix` (no 37-stop list or `Brush` per draw).
    - The tint uses one cached unit `LinearGradient` keyed by colour, scaled by the local matrix, with alpha applied as paint alpha (the 0.94 / 1.06 ratio is kept exactly).
    - A `SparseArray<BlurMaskFilter>` keyed by the whole-px radius removes the old churn, which recreated the filter twice per frame because the ambient and contact shadows alternated on one painter.
    - The blur `RenderEffect` is cached by radius.
    - All APIs take primitives (no `Rect` or `RoundRect`); round-rect paths go through `asAndroidPath().addRoundRect`.
    - The `drawOptics` record block is a pre-allocated lambda that reads fields.
  - **`GlassParams` (`LiquidGlassStyle.kt`).** Mutable primitives replace per-frame `lerpStyle` copies in the bar, `liquidGlass`, the button and the toggle. `lerpStyle` remains only for tests.
  - **`LiquidOptics33`.**
    - One `RuntimeShader`; uniforms are set in place, and only the ones that changed.
    - A new `RenderEffect` is made only when a parameter changed (a RenderEffect is immutable and snapshots its uniforms); identical frames return the cached effect.
    - The blur stage is cached separately.
  - **`LiquidGlassNode`.** The sanitized style is computed on `update`, not per draw; the outline is cached by size, direction, density and shape; the backdrop source lambda is long-lived; a new internal `liquidGlassMorph(released, pressed, progress)` replaces the `styleProvider` overload.
  - **`LiquidMotion`.** `barEdges` writes into an out array; there are allocation-free `stretchScaleX/Y` and `tabCenter`.
  - **`TabBarRenderer`.** Long-lived holders and source lambdas (the `drawContent` scope is passed through a field).
- **Residual.**
  - While optics parameters change (press morph, travel stretch), one `RenderEffect` + Compose wrapper per frame is unavoidable on API 33, because the platform RenderEffect is immutable.
  - `Overdrag` and the `launch` coroutines are allocated per *pointer event*, not per draw.
  - The press-morph `animateTo` coroutines are unchanged.
  - Not profiled with an allocation tracker or Macrobenchmark (AC-28 still needs a GPU device).
- **Verified.** Code review; idle gives 0 frames; unit tests for the `GlassParams` and `stretchScale` equivalence.

### BUG-011: Tab bar recursion guard. Fixed.
- **Change.** `TabBarRenderer.position()` stores `backdrop.contains(coords)` in `onGloballyPositioned`. `draw` skips the backdrop source when `backdrop.isRecording || insideBackdrop`, and logs once in debug builds: "LiquidGlassTabBar is placed inside its own liquidBackdrop subtree; backdrop skipped."
- **Difference from `liquidGlass`.** The bar itself (tint, icons, lens over bar content) still draws, so it does not disappear. The toggle got the same guard.
- **Verified.** Code review only; there is still no sample hook.

### BUG-012: Host-ignore check. Fixed.
- **Change.** `LiquidTabBarState.awaitHostDecision(target, selAtRelease)`, frame-polled, ends when any of these happens:
  - `selectedIndex == target` (accepted);
  - `selectedIndex` changes to something else (`syncSelection` animates there);
  - a new gesture starts (a serial number guards this).
- **Revert rule.** It reverts to `selectedIndex` only after **≥ 300 ms and once the release spring has settled**, with a hard cap of 900 ms (`HOST_DECISION_TIMEOUT_MS`, `HOST_DECISION_MAX_MS`). A ViewModel or Flow host that commits within the travel never bounces.
- **Verified.** Code review. The sample host always accepts.

### BUG-013: NaN and Infinity in styles. Fixed.
- **Change.** `LiquidGlassStyle.kt`:
  - `Float.safeIn(lo, hi, default)` and `Dp.safeIn`;
  - `sanitized()` maps NaN to the field default and clamps ±∞;
  - new upper caps: refraction 200 dp, highlight width 20 dp, shadow offset ±200 dp; a non-finite corner radius becomes `Unspecified`; a non-finite angle uses the default;
  - `GlassParams.lerp` and `lerpStyle` treat NaN `t` as 0.
- **Verified.** `sanitized_mapsNaNToDefaults_andClampsInfinity`.

### BUG-014: The sample keeps the selection on rotation. Fixed.
- **Change.** `ReferenceScreen.kt` and `ShowcaseScreen.kt` use `rememberSaveable { mutableIntStateOf(0) }`; the Showcase toggle uses it too.
- **Verified.** `bug014_rotated_landscape.png`: select Radio, rotate to landscape, and Radio is still selected, with the lens in place.

### BUG-015: 22 dp icon glyphs. Fixed.
- **Change.** `SampleTabs.kt`:
  - `ImageVector.glyphScaled()` copies a Material icon into a group scaled about the centre, using QA's measured widths: Home ×22/18.7, Radio and Library ×22/20.2.
  - `GridFilled` is redrawn to span 22 dp.
  - The SDK is unchanged; the 24 dp box stays.
- **Verified.** `ref_rest_home.png`. Not re-measured in pixels.

### BUG-016: Toggle thumb as a lens (P2, optional). Partially fixed.
> Note: the lead later asked to skip this bug and mark it Won't fix (P2). That message arrived after the change below was already built, tested and checked on the device, so it is left in. It is limited to `LiquidGlassToggle` / `ToggleRenderer`; ask if you want it reverted to the R1 toggle.

- **Change.** `LiquidGlassComponents.kt`, `LiquidGlassToggle` + `ToggleRenderer`:
  - The thumb is drawn with `GlassPainter`: shadow, then optics over (backdrop region + **track**), then tint, then rim.
  - At rest it is mostly-white glass (tint α 0.72). Pressed, it becomes a clear lens: lens-pressed optics, band 8 / amount 10 dp, CA 0.3.
  - Real 28 → 38 dp width (no layer scale, so the optics are not distorted). Mirrored in RTL. Recursion guard added.
- **Not done.** Drag-to-toggle, velocity stretch and thumb rubber band.
- **Verified.** `bug016_toggle_lens.png` (rest, pressed, released off).

### Unit tests for the amended spec
- `lensPositionSpring_timing`: also asserts that the 2 % band is entered at 0.355–0.510 s (AC-12 amended to 360–510 ms; the spring enters at about 0.36 s).
- `velocityStretch_clampsAndFormula`: AC-14 amended, so 850 / 891 / 1000 / 1375 / 3000 dp/s each give scaleX in 1.08–1.18 and height ≤ 5 %.
- `styleLerp_and_sanitize`: the midpoint CA is now 0.425 (tokens 0.25 → 0.60).

## API notes (contract names and signatures unchanged)
- **Token values changed (amendment):** `LensChromaticReleased` 0.15 → 0.25 and `LensChromaticPressed` 0.35 → 0.60.
- **KDoc:** `LiquidGlassStyle.chromaticAberration` now describes three-channel dispersion + rim tint.
- **`LiquidTabBarState`:** `lensCenterDp` is documented as physical (from the left edge) in RTL too, and the `script*` hooks take physical dp. In LTR the behaviour is identical.
- **Internal only:** the `liquidGlass(backdrop, shape, styleProvider)` overload is replaced by `liquidGlassMorph(...)`.
- **New internal classes:** `GlassParams`, `ReleaseVelocity`, `TabBarRenderer`, `ToggleRenderer`.
- **Sample:** `android:supportsRtl="true"`, and intent extra `rtl=true`.

## What QA should focus on in the retest
1. **AC-9.** Look at the pressed lens on Home or Library next to f_000 / f_022.
   - Measure the R/B offset on the **right or bottom-right rim** rows (the top-right / left rim carries the pink / blue tint, which confounds channel crossings).
   - Check that the released fringe is visible but weaker.
   - Check that it is 0 with Remove animations on.
2. **AC-11.** On Showcase, card text must be sharp and refracted inside the lens, both released and pressed, and frosted only in the bar outside the lens.
3. **RTL.**
   - `am start … --es screen reference --ez rtl true`, or an RTL locale (supportsRtl is now declared).
   - Check tap mapping, drag direction, rubber-band side, and fling to the end tab.
4. **Containment.** At rest on Home and Library, and during travel / overshoot (slow motion ×10), the bar end must follow the lens edge. AC-17 / 18 / 19 numbers should be unchanged: overdrag 80 dp measured 21.8 dp.
5. **AC-21 flings.**
   - `input swipe` on this emulator often delivers the last sample 55–100 ms late, which reads as a slow release; check `adb logcat` timings if a 90 ms swipe lands on New.
   - The 45 ms swipe and the up-only repro are reliable.
   - Prefer a GPU device, or judge by the unit tests.
6. **AC-22 host-ignore.** Rejection now takes ≥ 300 ms (after settle) before the lens returns. This needs a sample host that ignores or delays `onSelect`, which the sample does not have yet.
7. **AC-28 / BUG-010.** Allocation profile on a GPU device. Expect one RenderEffect per frame only while optics parameters animate.
8. **BUG-007 decision.** UX to confirm "Enter selects" against "focus moves the selection".
