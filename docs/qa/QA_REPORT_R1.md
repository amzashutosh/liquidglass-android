# LiquidGlass SDK: QA Report, Round 1

QA scope: `:liquidglass` library and the `:sample` app, tested against `docs/ux/UX_CONTRACT.md` (AC-1 to AC-31) and `docs/ux/ANIMATION_SPEC.md`. The reference video is `70f040ec76bbd15f8eae1b1aaaf9669f.mp4` (3.45 s, 60 fps, 1600×1200). QA changed no source or build files.

## 1. Summary verdict

**Not ready for release (round 1): FAIL with 3 failing ACs, 7 partial, 1 not testable.**

The static geometry, colours, rubber band, press/release morph, spring tokens, fling projection, haptics, fallback tiers and robustness are solid, and most of them match the reference closely. Four problems block sign-off:

1. **The lens shows frosted content (BUG-001, AC-11).** Inside the lens the backdrop is blurred, so it is not the clear lens the spec asks for.
2. **The chromatic fringe is too weak and the wrong colour (BUG-002, AC-9).** The measured R/B offset is 0.3–0.5 dp. The AC requires at least 1 dp, and there is no pink/magenta fringe on neutral content.
3. **RTL layouts are broken (BUG-006).** Found by code review: the lens and tap mapping assume left-to-right.
4. **AC-31 cannot be met with the spec's own spring tokens (BUG-008).** This is a conflict inside the spec and needs a UX decision.

| Result | Count | ACs |
|---|---|---|
| PASS | 20 | 1, 2, 3, 4, 5, 6, 7, 8, 10, 12, 13, 14, 15, 16, 17, 18, 21, 23, 26, 29 |
| FAIL | 3 | 9, 11, 31 |
| PARTIAL | 7 | 19, 20, 22, 24, 25, 27, 30 |
| NOT TESTABLE | 1 | 28 |

Defects: 0 Blocker, 0 Critical, 4 Major, 10 Minor, 2 Cosmetic (section 4).

## 2. Environment and build

| Item | Value |
|---|---|
| Host | macOS (Darwin 27.2), Xcode Swift toolchain (used for frame extraction and image composites) |
| Emulator | AVD `Pixel_10a`, API 37, `sdk_gphone16k_arm64`, 1080×2424, **420 dpi, so dp = px / 2.625** |
| Renderer | SwiftShader (software GPU). The replay screen runs at about 3 fps: `gfxinfo` median frame 700 ms, P95 1 600 ms, 100 % "slow UI thread". |
| Deviation from the contract's test rig | The contract specifies a Pixel 7 on API 34 with a 60 fps recording. Neither was available, and there are no API 24/26/31 images. |
| Reference measurement | Full-resolution reference frames were extracted at 0.00 / 0.55–0.80 / 1.00 / 1.10 / 2.10 / 2.15 / 2.45 / 2.70 s. Reference bar = 920 px wide, so 3.067 px/dp. |
| Build command | `./gradlew :liquidglass:assembleRelease :liquidglass:testDebugUnitTest :sample:assembleDebug -q` (also re-run with `--rerun-tasks`) |
| Build result | **Exit 0, no errors.** `liquidglass-release.aar` (166 KB) and `sample-debug.apk` were produced. |
| Unit tests | **19 / 19 pass**, 0 failures, 0 skipped (`LiquidMotionTest`, 0.095 s) |
| Settings changed during QA, all restored | `system font_scale` 2.0 → 1.0; `global animator_duration_scale` 10 and 0 → deleted (original null); `system user_rotation` 1 → 0; `system accelerometer_rotation` 0 → 1; `global debug.force_rtl` 1 → deleted (original null); per-app locale `ar` → `[]`. Final state was checked. |

### How timing was measured on a 3 fps emulator

Real-time frame timing cannot be measured on this emulator, so the motion ACs use two independent kinds of evidence:

- **Spring math.** QA re-derived the token springs in Python (`docs/qa/tools/fit.py`), independently of the developer's unit tests.
- **On-device "slow-motion" trajectories.** With `animator_duration_scale = 10`, Compose stretches every spring ×10. A `screenrecord` then captures 15–30 frames per transition, each with a presentation timestamp. QA measured the lens centre or width in every frame and least-squares fitted it to the token spring with a time-scale of 10 and a free start time. Settling and overshoot fit to < 0.5 dp. The fast phase shows ±12 dp scatter, which comes from the timestamp jitter of a 3 fps recording, not from the motion.

This shows that the **on-device animation follows the token springs**. It does not prove real-time frame pacing, so AC-28 stays NOT TESTABLE. Confidence for the timing ACs is labelled *medium*.

The fallback tiers were exercised with the intent extra `--es fallback BlurOnly|Solid`, which maps to `LiquidGlassStyle.forceFallback`.

## 3. Acceptance criteria matrix

Evidence paths are relative to `docs/qa/evidence/`. "Ref" means the reference video.

| AC | Result | Evidence (measurement + image) | Confidence |
|---|---|---|---|
| AC-1 Bar 68±2 dp, capsule, tab centres | **PASS** | Height 180 px = **68.6 dp**; corner = H/2 (code `barRadius = h/2`, visual capsule). Icon centres **0.1546 / 0.3844 / 0.6143 / 0.8441 W**. Against the formula (0.155/0.385/0.615/0.845): max Δ 0.001. Against the measured fractions (0.152/0.380/0.605/0.830): max Δ 0.014. Both are within the lead-amended ±0.02 W. `app_rest_home_full.png`, `cmp_released.png` | High |
| AC-2 Released lens 98±6 × 72±3, centred ±2 dp, 1.02–1.10 H | **PASS** | 259 × 190 px = **98.7 × 72.4 dp**. Centre 46.4 dp (Home, target 46.5) and 253.5 dp (Library). Height 1.055 H. Overflows the bar by 1.9 dp. `app_rest_home_full.png`, `app_rest_library_full.png` | High |
| AC-3 Pressed lens 82±4 × 82±4, 1.15–1.25 H, overflow 7±2 | **PASS** | 216 × 216 px = **82.3 × 82.3 dp** = 1.20 H. Overflow 18 px = **6.9 dp** at top and at bottom. `app_pressed_home_full.png`, `cmp_pressed_home.png` | High |
| AC-4 Colours ΔE2000 ≤ 5 | **PASS** | Background #F2F2F2 (ΔE 0). Bar fill #F6F6F7 → #F9F9FA against #F5F5F5 → #FCFCFC (ΔE 0.58 / 0.80). Unselected icon #3C3C3C (0). Label #6B6B6B (0). Selected icon as seen under the released lens: #E84C4E against #E5383B, **ΔE 4.1 (marginal; the white lens tint lightens it)**. Ref icon measures #E74653. | High |
| AC-5 1 dp bright rim, luma ≥ interior + 3 | **PASS** | Rim luma 253–254 against interior 246–249 (+5 to +7), at top and bottom (column scans). | High |
| AC-6 Shadow 5–10 % darkening, fade within 80–110 dp | **PASS** | 0.6 dp below the bar: luma 219 against background 242, i.e. **9.5 %**. Returns to background at **86 dp**. The app's shadow is darker than the reference in the first ~12 dp (cosmetic; see section 6). | High |
| AC-7 Pressed magnification 1.08±0.03 | **PASS** | Home glyph width: 49 px with no lens, 51 px released (1.04), 53 px pressed (**1.082**). ±2 % quantisation. | Medium |
| AC-8 Mirrored label along the lower rim | **PASS** | Mirrored red "Home" is visible along the lower rim when pressed, as in ref 0.00 s. `zoom_pressed_lens.png`, `cmp_pressed_home.png` | High (visual) |
| AC-9 Pink/magenta and blue fringes, ≥ 1 dp R/B offset; released ≤ 50 % | **FAIL** | With dark content in the rim band (lens dragged 54 dp right of Home), the fringes are **blue/cyan and amber**, not pink/magenta. The R/B 50 %-crossing offset is **0.3–0.5 dp** (rows y = 1186/1204: 0.8–1.2 px). The ref shows wide magenta/blue/yellow fringes (several dp). With neutral content near the rim, no fringe is visible at all. Released fringes are effectively invisible. `zoom_chromatic_fringe.png`, `zoom_pressed_lens.png`. See BUG-002. | Medium-High |
| AC-10 Specular brightest top-left (315°±30°) | **PASS** | Showcase lens (over green content): rim-minus-interior luma excess by screen angle (clockwise from +x) peaks at 240° (+41.6) and 210° (+35.7), i.e. compass bearing 300–330°. Other angles: +20 to +31. Code: `drawRim` peaks at bearing 315. | Medium |
| AC-11 Bar blur 12±3 dp; content inside lens not blurred | **FAIL** | Bar blur is present: text under the bar is unreadable (`showcase_overview.png`). A quantitative edge fit (card edge behind the bar, `app_showcase_blur_edge_full.png`) is confounded by nearby text and the tint gradient: 10–90 % width ≈ 12 dp, inconclusive against 12±3. **Content inside the lens is blurred:** card text that is sharp right outside the bar disappears inside the lens (`showcase_lens_blurred.png`). See BUG-001. | High (lens clause) |
| AC-12 Home→Library: 95 % at 330±50 ms, 2 % band by 450±60, overshoot 1–3 % (2–6 dp) | **PASS** | Math: 95 % at **328 ms**, overshoot **1.99 % = 4.1 dp** at 502 ms. Device (×10 slow-mo, fitted): **peak overshoot 3.9 dp (1.9 %)**; 95 % crossed between 305 and 345 ms; settle tail matches the model within 0.5 dp. 2 % band entered at ~360 ms, earlier than the AC's 450±60. ANIMATION_SPEC §2 itself derives "inside 2 % band at 360 ms", and the spec takes precedence, so this counts as PASS; the AC text should be fixed (section 5). `slowmo_tap_travel.png` | Medium |
| AC-13 One slot: 95 % at 330±50, overshoot ≤ 2.5 dp | **PASS** | Math: distance-independent, 328 ms; overshoot 1.37 dp. Device (slow-mo Library→Radio): overshoot **1.6 dp**, fit RMS 2.4 dp. | Medium |
| AC-14 Width ×1.10–1.18 at peak speed, height ≤ 5 %, back to 1.00±0.01 within 200 ms of v=0 | **PASS** | With the token spring, Home→Library peaks at **891 dp/s** (never reaches the AC's ≥ 1 000 dp/s). Simulated scaleX peak 1.12, scaleY 0.97 (3 %). At v = 0 (502 ms), scaleX = 1.002. Device slow-mo: lens chord grows 209 → 237.5 px, about **×1.13–1.14**; back to rest width by the overshoot peak. One slot: ×1.05 (math 1.044). | Medium |
| AC-15 Press morph ≥ 95 % within 120±30 ms, overshoot ≤ 10 % | **PASS** | Math (ζ 0.6, k 500): 95 % at **114 ms**, overshoot 9.5 %. Device slow-mo width fit RMS 2.5 px; measured narrowest 213 px, settled 217 px (pop ≈ 5 % of the morph). | Medium |
| AC-16 Release morph within 150±40 ms, no visible bounce (≤ 2 %) | **PASS** | Math (ζ 0.7, k 400): 95 % at **145 ms**. Device: width overshoot 261 against 259 px = 0.76 dp, which is **0.8 % of lens size** (4.8 % of the morph delta; the AC's "2 %" was read as relative to size). | Medium |
| AC-17 80 dp overdrag gives 22±3 dp; never > 30; far end ≤ 1 dp | **PASS** | Left: **22.0 dp**. Right: **22.1 dp**. ~102 dp overdrag: 23.4 dp. Opposite edge moved 0 px. Unit test covers the 30 dp asymptote. `cmp_pressed_home.png`, `cmp_overdrag_right.png` | High |
| AC-18 Lens moves 0.35 × stretch (±3), ≥ 4 dp inside the stretched edge | **PASS** | Left: lens offset **7.6 dp** (0.345 × 22.0); right: 7.5 dp. Margin to the stretched edge **19.8 dp**. (Outside overdrag the lens can pass the *rest* edge; see BUG-003.) | High |
| AC-19 Bar returns within 1 dp in ≤ 130 ms, overshoot ≤ 2 dp | **PARTIAL** | Math (ζ 0.7, k 700): from 22 dp, first within 1 dp at **111 ms**; overshoot past rest 1.01 dp (24 dp: 112 ms / 1.10 dp). On device the returning bar end is hidden behind the widening released lens (`slow4` frames), so it could not be measured directly. | Medium (math only) |
| AC-20 Drag tracking ≤ 1 dp drift, ≤ 1 frame latency | **PARTIAL** | Lens centre against finger at two held positions: **0.2 dp** and 0.0–0.5 px. Latency cannot be measured at 3 fps. | Medium |
| AC-21 Fling projection | **PASS** | `input swipe` Home → New (114 dp). 90 ms (750 dp/s) → **Radio** ×2; 45 ms (1 500 dp/s) → **Library**; 1 500 ms (slow) → **New**. Extra: 100 / 120 ms → Radio; 60 ms → Library. The first two cold-start runs (90 ms and 45 ms) ended on Home, traced to BUG-004. `fling_results.png` | High (logic) |
| AC-22 onSelect exactly once; host ignore → lens returns | **PARTIAL** | Code review: `onSelect` is called only in `onUp` (tap) and after a drag release when the target changes, never in `onMove`. The host-ignore path re-targets after 2 frames. The sample host always accepts and nothing logs `onSelect` calls, so this could not be counted on device. See BUG-012. | Medium (code review) |
| AC-23 SegmentTick per centre crossed + 1 threshold haptic | **PASS** | Drag Home → past Library with 80 dp overdrag: logcat shows **3 × `haptic SegmentTick`** (New, Radio, Library) and **1 × `GestureThresholdActivate`**. | High |
| AC-24 TalkBack "<label>, Tab, n of 4, Selected"; double-tap selects; lens not focusable | **PARTIAL** | uiautomator: 4 tab nodes with content-desc Home/New/Radio/Library, `selected=true` only on the current tab, 181 px (69 dp) slots, no lens node. Role Tab / stateDescription / collectionInfo are confirmed in code only. **TalkBack speech was not verified.** Note: the selected tab is reported `clickable=false` (standard Compose behaviour for a selected Role.Tab), so TalkBack users cannot trigger the scroll-to-top tap from spec §7. Tabs are not keyboard-focusable (BUG-007). | Medium |
| AC-25 Remove animations: jump, no stretch, rubber band ≤ 8 dp, CA 0, selection works | **PARTIAL** | Setting ON **before launch**: tap → lens jumps in one frame (no intermediate frames in the recording); overdrag 80 dp → **7.6 dp**; 0 chromatic pixels in the lens (against 733 with motion on); drag-release selects Radio. Setting **toggled while the screen is up**: rubber band **22.2 dp** and CA still on (BUG-009). `reduced_motion.png` | High |
| AC-26 fontScale 2.0: labels hidden, height unchanged, no clipping | **PASS** | Labels hidden, icons centred, bar 180 px = 68.6 dp, nothing clipped; tapping Radio works. `font_scale_2.png` | High |
| AC-27 minSdk 24; fallbacks; identical geometry; no NoSuchMethodError | **PARTIAL** | Forced BlurOnly and Solid both render, with fake pink/blue fringes on the pressed lens. Lens edges are pixel-identical to Full (pressed right edge 377 px; rest 397–398 px). No crash. Code review of SDK_INT guards is clean (section 7). **Not run on real API 24/26/31.** `fallback_reference.png`, `fallback_reference_rest.png`, `fallback_showcase.png` | Medium |
| AC-28 60 fps, no frame > 32 ms | **NOT TESTABLE** | Software GPU: replay frames have a median of 700 ms. Needs a GPU device and Macrobenchmark. Per-frame allocation risks are listed in BUG-010. | n/a |
| AC-29 Idle: zero recompositions/redraws | **PASS** | `dumpsys gfxinfo` after reset: **0 frames over 6 s idle** on both the Reference and Showcase screens. Layout Inspector recomposition counts were not checked. | Medium-High |
| AC-30 liquidGlass inside its own backdrop: no crash, one warning | **PARTIAL** | Code review only: `LiquidGlassNode` checks `isRecording` and `backdrop.contains(coords)` and calls `Log.w` once per node in debug builds. The sample has no hook for this, so it was not run on device. `LiquidGlassTabBar` lacks the ancestor check (BUG-011). | Medium (code review) |
| AC-31 Replay within ±0.03 W of the §1 timeline (0.50–0.95 s, 2.00–2.50 s) | **FAIL** | Analytic (the replay script's lift times combined with the token spring): **8 of 21 samples outside ±0.03 W, max error 0.091 W** (at 0.55, 0.70, 0.75, 0.85, 2.10, 2.25, 2.30, 2.45 s). Adding 1–2 frames of lag makes it worse (max 0.14–0.19 W). On device the replay cannot hold wall-clock time at 3 fps: scripted events bunch up (travel plus the next press within ~0.28 s). See BUG-008. | Medium |

## 4. Defect list

### BUG-001: The lens shows frosted (blurred) backdrop instead of clear content
- **Severity:** Major
- **AC / spec:** AC-11 ("Content inside the lens is not blurred"); ANIMATION_SPEC §6 (lens backdrop blur 0 dp, "content inside the lens is sharp in the reference").
- **Steps:** `adb shell am start -n io.liquidglass.sample/.MainActivity --es screen showcase`, scroll so card text runs behind the tab bar, then compare the text outside the bar with the text inside the lens.
- **Expected:** Inside the lens the backdrop is sharp, then refracted and magnified. Only the bar area outside the lens is frosted (12 dp).
- **Actual:** The text "Card 4 · …" is sharp up to the lens edge ("Ca") and is not visible inside the lens. The lens shows the same blurred band as the bar.
- **Evidence:** `showcase_lens_blurred.png`, `showcase_overview.png`
- **Suggested fix:** In `LiquidGlassTabBar.kt` (`drawWithContent`, steps 2 and 4), `barLayer` contains the bar's *blurred* backdrop optics, and the lens draws `barLayer` on top of the sharp `backdrop.layer`. Inside the bar this hides the sharp source completely. Record a second layer for the lens with tint, rim and `drawContent()` but **without** the blurred backdrop, and use the sharp `backdrop.layer` plus that layer as the lens source.

### BUG-002: Chromatic fringes are too weak and narrow, with no magenta fringe
- **Severity:** Major
- **AC / spec:** AC-9 (pink/magenta and blue fringes, ≥ 1 dp R/B offset); spec §6 ("≈ 1.5 dp R/B separation at the rim", magenta on one side, blue on the other).
- **Steps:** Reference screen. Press on Home and drag right about 35–55 dp so the New icon enters the rim band. Zoom on the rim.
- **Expected:** Clearly separated pink/magenta and blue fringes, ≥ 1 dp channel offset, as in ref 0.00 s and 1.10 s.
- **Actual:** Faint blue/cyan and amber edges. Measured R vs B 50 %-crossing offset 0.8–1.2 px = **0.3–0.5 dp**. Where the rim content is neutral bar fill (most of the time) there is no fringe at all. Released-lens CA is invisible. The ref's pink arcs come from red content seen through strong CA, and the app produces neither the width nor the colour.
- **Evidence:** `zoom_chromatic_fringe.png`, `zoom_pressed_lens.png`, `cmp_overdrag_right.png`
- **Suggested fix:** In `LiquidOptics33.kt` the shader offsets R and B by `d·(1∓ca)` with `ca = chromatic·0.1`. With the approved t² profile, the displacement `d` falls off quickly inward, so the offset is ≥ 1 dp only in the outer ~3 dp, where there is rarely any content. Options:
  - drive the dispersion from `amount·t` or the profile slope instead of `disp`;
  - raise `chromaticK`;
  - add a minimum px offset across the band.

  UX should confirm the target look, including whether a magenta tint should be added on the opposite side.

### BUG-003: Lens extends past the bar's rest end cap (§4 wrap rule not enforced outside overdrag)
- **Severity:** Minor
- **AC / spec:** ANIMATION_SPEC §4 wrap rule ("the stretched bar must **always** contain the lens horizontally with a margin of ≥ 4 dp"); related to AC-18.
- **Steps:**
  1. At rest on Home or Library, measure the lens edge against the bar edge.
  2. Tap Home → Library and watch the overshoot.
  3. Overdrag Library and release.
- **Expected:** The bar edge moves out so it encloses the lens with ≥ 4 dp margin. Spec §1 records Bar R = +2 dp at 0.90–1.00 s.
- **Actual:** The bar edge stays at rest and the lens passes it: **2.7 dp** (Library rest, lens edge 941 px against bar edge 934 px) and **2.95 dp** (Home). During tap overshoot with velocity stretch it reaches **~7 dp** (lens edge 952 px); after overdrag release, **~6 dp** while the lens widens back.
- **Visual impact:** Small. The taller lens hides the bar cap, and the reference silhouette at 1.00 s is also formed by the lens. UX should confirm whether "always" is meant to apply at rest.
- **Evidence:** `wrap_rule_protrusion.png`, `cmp_released_library.png`, `slowmo_tap_travel.png`
- **Suggested fix:** In `LiquidMotion.barEdges`, the wrap constraint is multiplied by `k = stretch/blend`, so with zero drag stretch the rule is off. Apply `min(restLeft − stretch, lensLeft − margin)` unconditionally, smoothed with a spring, or at least whenever the lens is beyond rest edge − margin.

### BUG-004: Final displacement carried only by the pointer UP event is ignored (treated as a tap)
- **Severity:** Minor
- **AC / spec:** AC-21, AC-22; spec §7 (release after drag uses the release position and velocity).
- **Steps:**
  1. `adb shell input motionevent DOWN 268 1212`
  2. `adb shell input motionevent UP 446 1212` (lift 68 dp away, no MOVE).

  Also seen in 2 of 8 fast `input swipe` runs (90 ms and 45 ms, first runs after cold start) that ended on Home instead of Radio or Library.
- **Expected:** The movement up to the lift point counts as a drag release (projected target New), or at least the tap is not committed at the down slot.
- **Actual:** Home stays selected: the gesture is treated as a tap at `downX`. The up position is never added to the `VelocityTracker`.
- **Evidence:** `up_event_ignored.png`, `fling_results.png` (4th panel)
- **Suggested fix:** In the `LiquidGlassTabBar.kt` `pointerInput` loop, on `changedToUpIgnoreConsumed()` with `ch.position != ch.previousPosition`, call `state.onMove(...)` with the up position first. In `LiquidTabBarState.onUp`, add the final position to `tracker`.

### BUG-005: The first frame(s) draw the bar without the lens (lens pop-in)
- **Severity:** Minor
- **AC / spec:** Contract §4 ("the lens rests on selectedIndex"); visual polish on screen entry and configuration change.
- **Steps:** Cold-start the Reference screen while recording.
- **Expected:** The lens is visible on the selected tab from the first frame.
- **Actual:** The first rendered frames show the bar with Home tinted and no lens. The lens then appears without animation. On this emulator that lasts about 1 s (2.38–2.98 s in the recording, ≈ 2 frames). On real hardware expect 1–2 frames. A screenshot taken during a font-scale configuration change also showed no lens (`font2.png`, scratch).
- **Evidence:** `first_frame_no_lens.png`
- **Suggested fix:** `state.initialized` is set only in `LaunchedEffect(sel, n, widthDp)` after `onSizeChanged` has caused a recomposition. In the draw phase, when `!initialized`, derive the lens x from `tabCenters(size.width, …)[sel]`, or snap synchronously in a layout or `onSizeChanged` callback.

### BUG-006: RTL layouts: lens position and tap mapping assume left-to-right
- **Severity:** Major
- **AC / spec:** Contract §4 (lens rests on `selectedIndex`; tap selects the tab under the finger). Not explicitly covered by an AC.
- **Steps (code review):** Under an RTL locale, the tab `Row` places item 0 at the right. `LiquidTabBarState` computes `centers` and `slotIndexAt` from the left edge in physical px, and nothing forces `LayoutDirection.Ltr`.
- **Expected:** The lens sits under the selected tab's icon, and tapping an icon selects that tab.
- **Actual (predicted):** With Home selected, the lens is drawn on the leftmost slot, which shows Library. Tapping the leftmost icon (Library) selects index 0 (Home).
- **Verification status:** QA could not force RTL on this emulator without a system-wide locale change: `debug.force_rtl` and the per-app locale `ar` had no effect on the sample. The code is unambiguous.
- **Evidence:** Code: `LiquidGlassTabBar.kt` `Row(...)`; `LiquidMotion.tabCenters` and `slotIndexAt`.
- **Suggested fix:** Either mirror the index↔x mapping when `LocalLayoutDirection.current == Rtl` (centers, `slotIndexAt`, overdrag sides), or decide that the bar is LTR-only, force LTR, and document it.

### BUG-007: Tabs cannot be focused with D-pad or keyboard, and there is no focus ring
- **Severity:** Minor
- **AC / spec:** Spec §8 ("focus/keyboard (D-pad) moves the selection and animates the lens like a tap; focus ring 2 dp"); AC-24 context.
- **Steps:** uiautomator dump of the Reference screen.
- **Expected:** Tabs are focusable, D-pad moves the selection, and a 2 dp ring in the selected colour is drawn.
- **Actual:** `focusable=false` on all tab nodes; no key handling. This is acknowledged as a known gap in IMPLEMENTATION_NOTES §5 but was not lead-approved.
- **Evidence:** `ui_ref.xml` (scratch), section 3 AC-24
- **Suggested fix:** Add `focusable()`, `onKeyEvent` and a focus-ring draw to `LiquidTabItem` in `LiquidGlassTabBar.kt`.

### BUG-008: AC-31 is not achievable with the spec's spring tokens (spec conflict)
- **Severity:** Major. Needs a UX or lead decision.
- **AC / spec:** AC-31 against ANIMATION_SPEC §1/§2.
- **Steps:** Compare the replay script (lift 0.48 s / 2.00 s, `LensPositionSpring`) with the §1 samples (`docs/qa/tools/ac31.py`).
- **Expected:** Within ±0.03 W at every 50 ms sample.
- **Actual:**
  - Analytic: 8 of 21 samples out of tolerance, max 0.091 W. The reference samples are irregular (0.572 → 0.630 → 0.670 → 0.797 W) and cannot come from a single critically tuned spring.
  - On device: the replay coroutine cannot keep wall-clock time at 3 fps.
- **Suggested fix:** UX should either relax AC-31 (for example to ±0.06 W or "95 % of samples"), or approve a fitted replay (for example a lift-time offset or keyframes). No SDK change is recommended until that decision is made.

### BUG-009: "Remove animations" is not applied while the screen is running
- **Severity:** Minor
- **AC / spec:** AC-25; spec §8 ("applies when ANIMATOR_DURATION_SCALE == 0").
- **Steps:**
  1. Open the Reference screen.
  2. `adb shell settings put global animator_duration_scale 0`.
  3. Press Home and drag 80 dp to the left.
- **Expected:** Rubber band ≤ 8 dp, CA 0, refraction ×0.5.
- **Actual:** Stretch **22.2 dp** (left edge 88 px), the same as with motion on. The setting is honoured only after the bar leaves composition (relaunch: 7.6 dp).
- **Evidence:** `reduced_motion.png`
- **Suggested fix:** `remember(context) { systemReduceMotion(context) }` in `LiquidGlassTabBar.kt`, `LiquidGlassButton` and `LiquidGlassToggle` caches the value. Observe the setting with a `ContentObserver` on `Settings.Global.ANIMATOR_DURATION_SCALE`, or read `MotionDurationScale` from the coroutine context. (IMPLEMENTATION_NOTES §4.11 documents this, but it is not on the lead-approved list.)

### BUG-010: Per-frame allocations and native-object churn in the draw path
- **Severity:** Minor (performance risk for AC-28)
- **AC / spec:** AC-28. Found by code review.
- **Findings:**
  - `GlassPainter.drawRim` builds a 37-stop `ArrayList<Pair<Float, Color>>` (boxed floats), `toTypedArray()` and a new `Brush.sweepGradient` on **every** draw. It runs twice per frame: inside the bar recording and for the lens.
  - `drawTint` allocates `listOf` plus a `Brush.verticalGradient` per call.
  - `lerpStyle` allocates three data-class instances per frame.
  - `LiquidMotion.barEdges` returns a boxed `Pair`; `stretchFromS` returns a data class; several `Rect`/`RoundRect` objects are created per draw.
  - `LiquidOptics33.effect` creates a new `RuntimeShader` effect chain plus `asComposeRenderEffect` whenever any parameter changes, which is every frame during morph, stretch or travel.
  - `drawShadow` re-creates `BlurMaskFilter` whenever the blur changes, which is every frame during the press morph because the lens shadow blur is lerped.
  - `LiquidGlassNode.draw` calls `sanitized()` (copies) and `shape.createOutline` on every draw.
- **Expected:** No allocation in steady-state animation frames.
- **Suggested fix:** Precompute the sweep-gradient stops and shader per size and angle (or use a cached `SweepGradient` with a local matrix). Keep mutable optics instead of `lerpStyle`. Quantise or reuse the RenderEffect (or set uniforms on a cached shader per frame). Quantise the shadow blur.

### BUG-011: TabBar recursion guard has no ancestor check (latent RenderNode cycle)
- **Severity:** Minor. Found by code review, not reproduced.
- **AC / spec:** AC-30 (contract §3 rule 1).
- **Finding:** `Modifier.liquidGlass` skips drawing when `backdrop.isRecording || backdrop.contains(coords)`. `LiquidGlassTabBar` only checks `!backdrop.isRecording`. If a tab bar with `backdrop = b` is placed inside `b`'s recorded subtree and its node is re-recorded on its own (for example the host wraps it in `graphicsLayer {}` and only the bar invalidates), `barLayer` draws `backdrop.layer`, which contains the bar's own RenderNode. That forms a cycle. The bar also never logs the debug warning.
- **Suggested fix:** Reuse `backdrop.contains(coords)` (store the coordinates in `onGloballyPositioned`) and the one-time `Log.w` in `LiquidGlassTabBar.kt`.

### BUG-012: The host-ignore check uses a fixed 2-frame window
- **Severity:** Minor. Found by code review.
- **AC / spec:** AC-22; spec §7 (host rejects → spring back).
- **Finding:** `LiquidTabBarState.onUp` waits two `withFrameNanos` frames and, if `selectedIndex` still differs from the target, animates back. A host that commits the selection asynchronously (ViewModel or Flow, more than 2 frames) gets a visible bounce: forward, back, then forward again.
- **Suggested fix:** Return only when the host has had a composition pass. For example, observe `selectedIndex` with a timeout, or treat "no recomposition with a new selectedIndex within N ms" as a rejection.

### BUG-013: NaN style values pass `sanitized()` unclamped
- **Severity:** Minor. Found by code review; the effect was not verified.
- **AC / spec:** Contract §2 ("Out-of-range values are clamped, never thrown").
- **Finding:** `Float.coerceIn` returns NaN for NaN input, so `tintAlpha`, `magnification`, `chromaticAberration`, alphas and intensities can reach the painter or shader as NaN. Only Dp fields go through `orZero()`.
- **Suggested fix:** Map NaN to the field default before clamping in `LiquidGlassStyle.sanitized()`.

### BUG-014: Sample screens lose the selection on rotation
- **Severity:** Minor (sample only)
- **Steps:** Reference screen, tap Radio, then rotate to landscape (`user_rotation 1`).
- **Expected:** Radio stays selected.
- **Actual:** The bar comes back on Home, because `selected` uses `remember` and not `rememberSaveable` in `ReferenceScreen.kt` and `ShowcaseScreen.kt`. No crash, and the bar renders correctly in landscape.
- **Evidence:** `robustness_rotation_stress.png`
- **Suggested fix:** Use `rememberSaveable { mutableIntStateOf(0) }` in the sample.

### BUG-015: Sample icon glyphs are smaller than spec §0
- **Severity:** Cosmetic
- **Finding:** The spec gives a 24 dp box with a 22 dp glyph, and the reference glyph is about 20 frame-px (≈ 22 dp). The app's glyphs measure Home 18.7 dp, New 17.9 dp, Radio and Library 20.2 dp wide (Material Rounded icons have built-in padding). The bar looks emptier than the reference.
- **Evidence:** `cmp_released.png`, `zoom_pressed_lens.png`
- **Suggested fix:** Use glyphs closer to 22 dp in `SampleTabs.kt`, or document that the glyph size depends on the icon asset.

### BUG-016: LiquidGlassToggle thumb is an opaque white disc, not a lens (P2)
- **Severity:** Cosmetic. P2, not required for v1.
- **Finding:** The thumb style forces `tint = White` and `tintAlpha = 1`, so it does not refract. There is no drag, velocity stretch or rubber band. The press widening uses a layer scale. This matches the documented simplification. Logged for tracking only.
- **Evidence:** `showcase_button_toggle.png`

## 5. Spec and AC issues found (not SDK defects)

- **AC-12 vs spec §2:** The AC says "inside the 2 % band by 450 ± 60 ms". The spec's own derivation, and the implementation, settle at about 360 ms, and 450 ms is the overshoot-peak time. Suggest rewording to "≤ 450 ms".
- **AC-14:** With `LensPositionSpring` (k 100), the Home→Library peak speed is 891 dp/s, so the "≥ 1 000 dp/s" condition is never reached by a tap. The reference peaked at 1 025–1 375 dp/s.
- **AC-16 "≤ 2 %":** It is unclear whether this is relative to size or to the morph delta. The token spring (ζ 0.7) overshoots 4.6 % of the delta, which is 0.8 % of size.
- **AC-9 colours:** R/B-only aberration on neutral content cannot produce magenta; it produces blue and amber. The reference magenta comes from red content plus strong CA. UX should state the expected colours for neutral content.
- **AC-31:** See BUG-008.

## 6. Visual comparison (reference vs app)

All composites are scaled to the same dp scale (reference 3.067 px/dp, app 2.625 px/dp; window = bar ±40 dp horizontally, −50/+60 dp vertically).

| State | Composite | Notes |
|---|---|---|
| Pressed on Home, pulled left (ref 0.00 s) | `cmp_pressed_home.png` (ref / app with 80 dp overdrag / app pressed with no drag); zoom: `zoom_pressed_lens.png` | Geometry matches: 82 dp circle, 7 dp overflow, 22 dp stretch, lens offset 7.6 dp, mirrored "Home" along the lower rim. Differences: no magenta arc at the top-right rim (BUG-002); the ref shows the bar's left cap refracted through the lens, while the app lens looks like a uniform white disc; ref glyphs are larger (BUG-015). |
| Pressed on Library, pulled right (ref 1.10 s) | `cmp_overdrag_right.png` | Stretch 22.1 dp matches. The ref has strong rainbow (blue/magenta/yellow) fringes on the rim and the mirrored label; the app has red mirroring with faint fringes. The ref keeps Library grey; the app tints it red, as spec §0 allows. |
| Released (ref 2.45 s Home; 1.00 s Library) | `cmp_released.png`, `cmp_released_library.png` | Size and position match. The ref's released lens still shows visible refraction and fringes; the app's released lens is nearly flat, so released-state optics read weaker than the ref. The ref's selected red is more saturated (the app's white lens tint lightens it, ΔE 4.1). |
| Mid-travel (ref 0.65 s / 0.80 s) | `cmp_mid_travel.png` (app frames from ×10 slow motion) | Velocity stretch is visible (app ×1.05–1.13). The ref's travelling lens has strong fringes; the app lens is faint. Late in the travel the app lens passes the bar's rest edge (BUG-003). Tint crossfade is in progress, as specified. |
| Fallback tiers | `fallback_reference.png`, `fallback_reference_rest.png`, `fallback_showcase.png` | Identical geometry; fake pink/blue fringe rings on the pressed lens; Solid is opaque. |
| Showcase | `showcase_overview.png`, `showcase_lens_blurred.png`, `showcase_button_toggle.png` | The surface frosts and refracts scrolling content; the button press scales ×1.059 (152 → 161 px) and the click counter increments; the toggle switches on and off. The lens inside the bar is frosted (BUG-001). |

Other observation: the app's bar shadow is darker than the reference in the first ~12 dp below the bar (luma 215–229 against the ref's flat 232). AC-6 still passes.

## 7. Code review summary (read-only, `liquidglass/src/main/kotlin`)

- **SDK_INT guards: clean.**
  - `RuntimeShader` and `android.graphics.RenderEffect` are isolated in `@RequiresApi(33) LiquidOptics33`, held as `Any?`, and created only when `SDK_INT >= 33`.
  - The blur `RenderEffect` is created only on 31+ (`blurEffect31`).
  - `BlurMaskFilter` is used on 28+; stacked rings are used below that.
  - `SEGMENT_TICK` and `GESTURE_THRESHOLD_ACTIVATE` are gated at 34, `TEXT_HANDLE_MOVE` at 27, otherwise `CLOCK_TICK`.
  - No API-26+ framework calls were found unguarded.
  - Not exercised on real API 24/26/31.
- **Recomposition in the animation loop: OK.**
  - Lens x, press, stretch and stretchS are read only in the draw phase.
  - `visualSelected` recomposes the tab items once per selection change.
  - The stretch loop is event-driven, and idle produces 0 frames (AC-29).
- **Leaks and threading: no issues found.**
  - Graphics layers are released (`releaseGraphicsLayer`, `rememberGraphicsLayer`).
  - `LiquidBackdrop.coordinates` is cleared in `onDetach`.
  - The state holds a `View` but has composition lifetime.
  - Everything runs on the main thread, with one `GlassPainter` per node.
- **Public API against the contract:** Signatures match the contract, plus the approved `LiquidTabBarState` overload. `LiquidBackdrop(layer)` has an internal constructor and `coordinates` has an internal setter, which is publicly read-only as required. The sample has `targetSdk` 36 where the contract says 35 (informational).
- **Issues raised:** BUG-001 (lens source), BUG-003 (wrap blend), BUG-004 (UP handling), BUG-005 (initialisation), BUG-006 (RTL), BUG-009 (reduced-motion cache), BUG-010 (allocations), BUG-011 (recursion guard), BUG-012 (host-ignore window), BUG-013 (NaN).

## 8. Robustness results

| Test | Result |
|---|---|
| Logcat during the whole session (crash buffer, `FATAL`, `AndroidRuntime`, `NoSuchMethodError`, ANR) | **None** from `io.liquidglass.sample`. Only emulator HWUI/EGL warnings. |
| Rotation to landscape and back | No crash; the bar renders centred in landscape. Selection resets because of the sample (BUG-014). |
| Rapid tapping: 30 taps (29 in about 4.4 s from background `input tap` jobs, then a final tap on New; 6.7 s wall-clock, limited by adb `input` start-up) | No crash or ANR; process alive; **lens ended on New, the last tapped tab**. |
| Fallback tiers (BlurOnly, Solid) on the Reference and Showcase screens | Render correctly; no errors. |
| Idle | 0 frames over 6 s (Reference and Showcase). |

## 9. Artefacts

- Evidence images (persistent): `docs/qa/evidence/`, 27 files (composites plus full screenshots `app_*_full.png`).
- QA measurement tools (persistent copies): `docs/qa/tools/`:
  - `img.py`: BMP/PNG pixel access and CIEDE2000
  - `measure.py`, `lens.py`, `lensdim.py`: edge detection
  - `fit.py`, `fit2.py`: spring fits
  - `ac31.py`: replay analysis
  - `sbs.swift`: side-by-side composites
  - `vframes.swift`: every frame of an MP4 with timestamps
  - `frames_at.swift`: full-resolution reference frames

  The scripts contain absolute scratchpad paths, so adjust them before re-running.
- Raw recordings and frames (scratch, not persistent): `/private/tmp/claude-501/s/146904592453/scratchpad/qa/` (`tap1/`, `slow1/` to `slow4/`, `rm/`, `rep/`, `vref/`, `*.mp4`).
