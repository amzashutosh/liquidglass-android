# LiquidGlass SDK: QA Report, Round 2 (targeted retest)

Scope: retest of the Round 1 defects (BUG-001..016), re-evaluation of the R1 FAIL/PARTIAL acceptance criteria against `docs/ux/UX_AMENDMENT_R1.md` (binding), and a regression smoke of the areas touched by the refactor. Inputs: `docs/qa/QA_REPORT_R1.md`, `docs/ux/UX_AMENDMENT_R1.md`, `docs/dev/DEV_FIX_LOG_R1.md`. QA changed no source or build files. Dev's claims were treated as claims and re-measured independently.

## 1. Verdict

**PASS WITH KNOWN LIMITATIONS, conditional on a UX ruling for AC-16 and AC-31.**

- Every SDK defect from Round 1 that could be exercised on the device is verified fixed. No crash, no regression in geometry, colours, rubber band, haptics, idle or fallback tiers.
- **Two acceptance criteria still fail as literally written in the amendment (AC-31 and AC-16).** Both are conflicts between the amended threshold and the spec's own spring tokens, which the SDK implements exactly. Neither needs an SDK change, but neither can be signed off by QA as written. **If ACs are a hard gate, read this verdict as FAIL on those two items until UX rules.**
- Seven ACs stay PARTIAL and one stays NOT TESTABLE because of the test environment (software-rendered emulator at about 3 fps, API 37 only, no TalkBack run, no sample hooks for host-ignore and recursion). Section 6 says exactly what is not verifiable and why.

| Result | R1 | R2 | ACs (R2) |
|---|---|---|---|
| PASS | 20 | **21** | 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 17, 18, 23, 25, 26, 29 |
| FAIL | 3 | **2** | 16 (as amended), 31 (as amended) |
| PARTIAL | 7 | **7** | 19, 20, 21, 22, 24, 27, 30 |
| NOT TESTABLE | 1 | **1** | 28 |

Changes from R1: AC-9, AC-11, AC-25 moved to PASS. AC-16 moved from PASS to FAIL only because the amendment fixed its meaning to the stricter reading. AC-21 moved from PASS to PARTIAL because the 750 dp/s case could not be reproduced with a valid input on this emulator (section 6).

| R1 defects (16) | Count | IDs |
|---|---|---|
| Verified fixed (device and/or unit test) | 11 | 001, 002, 003, 004, 005, 006, 007, 009, 013, 014, 015 |
| Verified by code review only | 3 | 010, 011, 012 |
| Partially fixed (accepted, P2) | 1 | 016 |
| Not resolved by the amendment | 1 | 008 (continues as BUG-017) |

Open defects after R2: **BUG-017 (Major, spec/sample, AC-31)**, **BUG-018 (Minor, spec wording, AC-16)**, BUG-016 (Cosmetic P2, partial, accepted), BUG-010 residual (Minor, not profiled). 0 Blocker, 0 Critical.

## 2. Environment and build

| Item | Value |
|---|---|
| Emulator | AVD `Pixel_10a`, API 37, 1080×2424, 420 dpi (dp = px / 2.625), SwiftShader, about 3 fps |
| Build | `./gradlew :liquidglass:assembleRelease :liquidglass:testDebugUnitTest :sample:assembleDebug -q` gives **exit 0** |
| Unit tests | **34 / 34 pass**, 0 failed, 0 skipped. Forced re-run by QA (`cleanTestDebugUnitTest` + `testDebugUnitTest`, result files stamped 15:48:07): `LiquidMotionTest` 21, `LiquidRtlAndRobustnessTest` 13 |
| Install | `sample-debug.apk` installed with `adb install -r`: Success |
| Settings changed and restored | `animator_duration_scale` 0 and 10, then deleted (original null); `accelerometer_rotation` 0 then 1; `user_rotation` 1 then 0. Final check: anim null, transition/window 1.0, font 1.0, user_rotation 0, accelerometer 1, `debug.force_rtl` null. Font scale and system RTL were not touched |
| Logcat | No `FATAL EXCEPTION`, ANR or `NoSuchMethodError` from `io.liquidglass.sample` in the whole session; crash buffer empty |

Methods are the R1 methods (pixel measurement on screenshots, ×10 slow motion with `screenrecord` for timing, spring maths in Python). New R2 scripts are in `docs/qa/tools_r2/` (they contain absolute scratch paths). Evidence is in `docs/qa/evidence_r2/`.

## 3. Per-bug retest

| Bug | R1 severity | R2 result | Measurement | Evidence |
|---|---|---|---|---|
| BUG-001 lens showed frosted backdrop | Major | **Verified fixed** | Showcase, card text scrolled behind the bar. Max edge gradient of the card text: **37–41 luma/px inside the lens** (released and pressed), **≤ 1.0 luma/px in the bar outside the lens** (frosted), 123 luma/px outside the bar. The lower figure inside the lens is the white lens tint reducing contrast, not blur. Text is readable and refracted in the lens | `bug001_showcase_lens_sharp.png` |
| BUG-002 chromatic fringe weak, no magenta | Major | **Verified fixed** (amended AC-9) | See section 4, AC-9. Pressed R/B offset 3.0–4.3 dp (R1: 0.3–0.5 dp); pink arc on the right, blue on the left; released 1.85 dp and weaker | `ac9_chromatic_r2.png`, `cmp_pressed_home_r2.png`, `zoom_pressed_lens_r2.png` |
| BUG-003 lens past the bar end cap | Minor | **Verified fixed** (code + unit test + device silhouette) | `LiquidMotion.barEdges` now applies `min(rest − stretch, lensEdge − margin)` unconditionally, margin 0 at rest. Unit test `barEdges_containsLensAtRestAndInTravel` passes. Device: Home and Library at rest and every frame of a ×10 slow-motion Home→Library travel (overshoot peak +4.2 dp) show one clean silhouette; where the lens is inside the bar end (travel, pressed on Library) the bar end is visible beyond it. **Limit:** when the bar end coincides with the lens edge it is hidden under the taller lens, so the bar-end position at rest cannot be measured directly | `bug003_containment_travel_r2.png` |
| BUG-004 movement carried only by UP ignored | Minor | **Verified fixed** | `DOWN 268` then `UP 446` with no MOVE: hold ≥ 0.25 s gives **New 7/7** (R1: Home). With the two events < 80 ms apart it gives Library 3/3, which is the correct fling result (68 dp in < 80 ms is ≥ 850 dp/s). DOWN/UP at the same point stays a tap (Home). Fast swipes: **0 of 29 LTR swipes ended on the down tab** (R1: 2 of 8). 45 ms and 30 ms swipes gave Library 4/4, 1500 ms gave New. The 90 ms case is discussed under AC-21 | `bug004_bug009_states.png` |
| BUG-005 lens pop-in on first frames | Minor | **Verified fixed** | Cold-start recording: last splash frame at 9.613 s, **first frame showing the bar (9.733 s) already has the lens on Home** (lens overflow rows luma 252 against 233 without lens; Home tinted). One cold start recorded | `bug005_cold_start_first_frames.png` |
| BUG-006 RTL | Major | **Verified fixed** | `--ez rtl true`: Home and lens on the right. Tap x=268 (leftmost) selects Library, x=449 selects Radio, x=811 selects Home. Drag from Home to x=630: lens centre 630 (follows the finger). Overdrag past Home: **right** edge stretches 22.0 dp, left edge 0 px. Overdrag past Library: **left** edge 22.0 dp, right edge 0 px; release selects Library. Haptics fire (4 ticks, 2 thresholds). The pink arc stays on screen-right, which matches the light direction. 7 RTL unit tests pass | `bug006_rtl_sequence.png` |
| BUG-007 no keyboard focus | Minor | **Verified fixed** (UX-approved behaviour: D-pad moves focus, Enter/center/space select) | uiautomator: all four tabs `focusable=true`. TAB focuses Home; DPAD_RIGHT moves focus to New then Radio while Home stays selected; **ENTER selects Radio**; DPAD_LEFT ×2 then **DPAD_CENTER selects Home**; DPAD_RIGHT ×3 then **SPACE selects Library**. Ring: 5.2 px = **2.0 dp**, colour #EB8486 (selected colour at 0.6 α), drawn above the lens. DPAD_RIGHT on the last tab moves focus out to the next focusable ("Showcase →"), which is normal focus search | `bug007_keyboard_focus.png` |
| BUG-008 AC-31 not achievable | Major | **Not resolved by the amendment** | The amended criterion still fails on the analytic method: mean 0.030 W (limit 0.035, OK), **max 0.091 W (limit 0.07)**. See BUG-017 | section 5 |
| BUG-009 Remove animations not live | Minor | **Verified fixed** | Scale set to 0 while the screen is up, then 80 dp overdrag: stretch **7.5 dp** (limit 8), **0 chromatic pixels** in the lens (4 199 with motion on), no rim tint. Tap and drag-release still select. Setting deleted while still up: **22.0 dp**, 4 199 chromatic pixels again | `bug004_bug009_states.png` |
| BUG-010 per-frame allocations | Minor | **Verified by code review** (residual) | `GlassPainter` now uses reused native `Paint`s, a cached sweep gradient with a local matrix, a mask-filter cache and primitive arguments; `GlassParams` replaces `lerpStyle` copies; `barEdges` writes into an out array; one cached `RuntimeShader`. Residual, as Dev states: one `RenderEffect` per frame while optics parameters animate. Not profiled (needs a GPU device). Idle is still 0 frames | code |
| BUG-011 tab bar recursion guard | Minor | **Verified by code review** | `TabBarRenderer` stores `backdrop.contains(coords)` and skips the backdrop source when `isRecording \|\| insideBackdrop`, with one debug `Log.w`. Same guard in the toggle. Not run: the sample has no hook | code |
| BUG-012 2-frame host-ignore window | Minor | **Verified by code review** | `awaitHostDecision` ends on accept, on another index, or on a new gesture; it reverts only after ≥ 300 ms and a settled spring (cap 900 ms). Not run: the sample host always accepts | code |
| BUG-013 NaN in styles | Minor | **Verified fixed** | `safeIn` maps NaN to the field default and clamps ±∞. Unit test `sanitized_mapsNaNToDefaults_andClampsInfinity` exists and passes | unit test |
| BUG-014 selection lost on rotation | Minor | **Verified fixed** | Radio selected, rotate to landscape: uiautomator reports Radio `selected=true`, lens on Radio; rotate back: still Radio | `bug014_rotation_keeps_tab.png` |
| BUG-015 small icon glyphs | Cosmetic | **Verified fixed** | Glyph widths: Home 21.7 dp, New 21.0 dp, Radio 21.7 dp, Library 21.7 dp (R1: 18.7 / 17.9 / 20.2 / 20.2; target 22) | `cmp_released_r2.png` |
| BUG-016 toggle thumb not a lens | Cosmetic, P2 | **Partially fixed (accepted)** | The thumb becomes a clear, wider lens while pressed and toggles on release. No drag, stretch or rubber band | `bug016_toggle_partial.png` |

## 4. Acceptance criteria matrix (R2)

"Re-measured" means measured again in R2. "Carried" means the R1 result stands because the area was not touched or cannot be measured better here. Evidence paths are relative to `docs/qa/evidence_r2/`.

| AC | R1 | R2 | Evidence and measurement |
|---|---|---|---|
| AC-1 bar 68±2 dp, capsule, centres ±0.02 W | PASS | **PASS** (re-measured) | Height 180 px = 68.6 dp. Icon centres 0.1546 / 0.3844 / 0.6143 / 0.8441 W, identical to R1 |
| AC-2 released lens 98±6 × 72±3 | PASS | **PASS** (re-measured) | Home 258.5 × 189 px = 98.5 × 72.0 dp, centre 46.5 dp. Library 98.3 × 72.4 dp, centre 253.8 dp. Height 1.05 H |
| AC-3 pressed lens 82±4, overflow 7±2 | PASS | **PASS** (re-measured) | 216 × 216 px = 82.3 dp = 1.20 H. Overflow 18 px = 6.9 dp |
| AC-4 colours ΔE ≤ 5 | PASS | **PASS** (spot check) | Background ΔE 0; bar fill 0.58 / 0.66; unselected icon 0; label 0; selected icon under the lens #E84C4E, ΔE 4.11 (still marginal) |
| AC-5 bright rim ≥ interior + 3 | PASS | **PASS** (spot check) | Top rim 254 against 246 (+7.9); bottom rim 254 against 250 (+3.9) |
| AC-6 shadow 5–10 %, fade 80–110 dp | PASS | **PASS** (re-measured) | 9.5 % at the bar bottom; back to background at 86 dp |
| AC-7 magnification 1.08±0.03 | PASS | **PASS** (re-measured) | Home glyph 57 px (no lens), 59 px released (1.035), 61 px pressed (**1.070**, ±0.035 quantisation) |
| AC-8 mirrored label | PASS | **PASS** (re-checked) | Mirrored "Home" / "Library" along the lower rim when pressed. `zoom_pressed_lens_r2.png` |
| AC-9 (amended) pressed R/B ≥ 1.5 dp, pink one side, blue the other; released ≥ 0.5 dp and weaker | FAIL | **PASS** | Measured on the shipped build at the bottom rim, where the rim tint is absent (tint chroma by angle: 0–1 at 4–7 o'clock), using a straight card edge on Showcase. **Pressed: R/B 50 %-crossing offset 3.0 dp** at 3.4–6.5 dp inside the rim, **4.3 dp** at 6–10 dp inside, ≥ 2.1 dp at 2–4 dp inside. **Released: 1.85 dp** at 3–5 dp inside (62 % of pressed). Rim tint: pink (230,116,199) from 12 to 3:30 o'clock, peak 1–2 o'clock; blue (142–201,160–214,199–242) from 9 to 11:30 o'clock. Released tint chroma 54 against 114 pressed. Remove animations: 0. Dev's `rim_rows.py` on the shipped build is confounded by the tint, as Dev warned (0.0–2.1 dp), so it was not used. `ac9_chromatic_r2.png` |
| AC-10 specular brightest top-left | PASS | **PASS** (carried, smoke) | Pressed-lens rim peak luma 254 at bearing 300–330°, 249 at top-right. Near saturation, so low contrast |
| AC-11 (amended) bar blur 12±3 dp; lens content sharp | FAIL | **PASS** | Lens clause verified (BUG-001). Bar outside the lens is frosted (≤ 1.0 luma/px). The ±3 dp radius is still not measurable precisely (R1 edge fit about 12 dp, inconclusive) |
| AC-12 (amended) 95 % at 330±50, 2 % band by 360–510, overshoot 1–3 % | PASS | **PASS** (re-measured) | ×10 slow motion Home→Library: **peak overshoot 4.2 dp = 2.0 %**; settle phase fits the token spring within 1 dp (19 frames). Maths: 95 % at 328 ms, band entered at about 360 ms; unit test asserts 355–510 ms. Fast phase scatter is 3 fps timestamp jitter |
| AC-13 one slot | PASS | **PASS** (carried) | Spring unchanged |
| AC-14 (amended) ×1.08–1.18 at ≥ 850 dp/s | PASS | **PASS** (smoke) | Mid-travel frame: lens 289.5 px against 259 px = **×1.12**; height 0.968 (3.2 %). Unit test covers 850–3000 dp/s |
| AC-15 press morph | PASS | **PASS** (carried) | Spring unchanged |
| AC-16 (amended) release morph 150±40 ms, overshoot ≤ 2 % **of the size change** | PASS | **FAIL as amended** | `LensReleaseSpring` (ζ 0.70, k 400, the spec's own token) overshoots **4.6 % of the size change** by maths; R1 device measurement 4.8 % (2 px of 42 px, ±2.4 %). That is 0.74 dp, 0.8 % of the lens size, and no bounce is visible. 95 % at 145 ms is fine. See BUG-018 |
| AC-17 80 dp overdrag gives 22±3 dp | PASS | **PASS** (re-measured) | Left 22.0 dp, right 22.0 dp. Opposite edge 0 px |
| AC-18 lens 0.35 × stretch, ≥ 4 dp inside | PASS | **PASS** (re-measured) | Lens offset 7.5 dp (left), 7.9 dp (right). Margin 19.8 / 19.4 dp |
| AC-19 bar returns within 1 dp in ≤ 130 ms | PARTIAL | **PARTIAL** | Maths unchanged (111 ms, 1.0 dp overshoot). ×10 slow motion: the bar end collapses from +22 dp onto the lens edge within about 60–80 ms (unscaled), no outward bounce. The last 3 dp are hidden because the bar end now stops at the lens edge (containment), so "within 1 dp of rest" is not observable. Not verifiable further here |
| AC-20 drag tracking ≤ 1 dp, ≤ 1 frame | PARTIAL | **PARTIAL** | Drift re-measured: lens centre 410.3 px at finger 410 and 520.3 px at finger 520, i.e. 0.1 dp. Latency not measurable at 3 fps |
| AC-21 fling projection | PASS | **PARTIAL** | 1 500 dp/s case: Library 4/4. Slow case: New. **750 dp/s case: Radio only 4/10**, New 6/10. `dumpsys input` shows why: on this emulator `input swipe … 90` delivers 0–2 MOVE events and the UP arrives 100–360 ms after the DOWN, so the injected gesture is not a 750 dp/s fling. Unit tests `projectTarget_ac21`, `rtl_flingProjection_mirrorsAc21` and three `releaseVelocity_*` tests pass. Needs a real device (section 6) |
| AC-22 onSelect once; host ignore | PARTIAL | **PARTIAL** | Code review: still one `onSelect` per tap-up or drag release; host-ignore path reworked (BUG-012). The sample neither logs `onSelect` nor has a rejecting host |
| AC-23 haptics | PASS | **PASS** (re-checked) | Left overdrag, drag across to Library, right overdrag: 4 `SegmentTick` (Home, New, Radio, Library centres) and 2 `GestureThresholdActivate` (one per overdrag) |
| AC-24 TalkBack | PARTIAL | **PARTIAL** | uiautomator: 4 tab nodes, `selected=true` only on the current one, tabs now focusable. TalkBack speech not verified. The selected tab is still `clickable=false` (R1 note) |
| AC-25 Remove animations | PARTIAL | **PASS** | Before launch: tap jumps in one frame (recording), overdrag 7.5 dp, 0 chromatic pixels. Live toggle: 7.5 dp, 0 chromatic pixels, selection works (BUG-009) |
| AC-26 fontScale 2.0 | PASS | **PASS** (carried) | Not re-run |
| AC-27 minSdk 24, fallbacks | PARTIAL | **PARTIAL** | Forced BlurOnly and Solid render on Reference and Showcase; lens edges and the 22.0 dp stretch are pixel-identical to Full. Not run on API 24/26/31. `fallback_tiers_r2.png` |
| AC-28 60 fps | NOT TESTABLE | **NOT TESTABLE** | Software GPU |
| AC-29 idle | PASS | **PASS** (re-measured) | `gfxinfo`: 0 frames in 6 s on Reference; 0 frames in 6 s (twice) and in 10 s on Showcase |
| AC-30 liquidGlass inside its own backdrop | PARTIAL | **PARTIAL** | Code review only. The tab bar and toggle now have the same guard (BUG-011). No sample hook |
| AC-31 (amended) mean ≤ 0.035 W and max ≤ 0.07 W | FAIL | **FAIL as amended** (analytic) | R1 method (replay script lift times 0.48 s / 2.00 s, unchanged, combined with the token spring): **mean 0.030 W (pass), max 0.091 W at 2.10 s and 0.078 W at 0.75 s (fail; 2 of 21 samples over 0.07)**. With 1 frame of host latency: mean 0.036, max 0.143. Not measurable on the device (replay cannot hold wall-clock time at 3 fps; it runs without errors). See BUG-017 |

## 5. New defects

### BUG-017: Amended AC-31 is still not met, and cannot be met by retiming alone
- **Severity:** Major (continues BUG-008). Type: spec / sample replay. No SDK change needed.
- **Repro:** `python3 docs/qa/tools_r2/ac31_r2.py` and `ac31_fine.py` (replay script from `ReferenceScreen.kt` + `LensPositionSpring`, compared with ANIMATION_SPEC §1).
- **Expected (amendment):** mean error ≤ 0.035 W **and** max error ≤ 0.07 W over the 0.50–0.95 s and 2.00–2.50 s samples.
- **Actual:** mean 0.030 W, **max 0.091 W** (2.10 s: model 0.660, reference 0.569; 0.75 s: +0.078 W). Scanning the lift time in 1 ms steps, the best possible result is **max 0.075 W** (segment 1 at 0.482 s gives 0.075; segment 2 at 1.990 s gives 0.060), so the 0.07 limit is out of reach with the token spring. Any host latency makes it worse (+17 ms: mean 0.036, max 0.143).
- **Suggested resolution (UX decides):** set the max limit to ≥ 0.10 W for the script as shipped, or move the segment-2 lift to about 1.99 s and set the limit to ≥ 0.08 W. The reference samples in question are finger-driven and irregular, as the amendment itself says.

### BUG-018: Amended AC-16 contradicts the `LensReleaseSpring` token
- **Severity:** Minor. Type: spec wording. No visible defect.
- **Expected (amendment):** release-morph overshoot ≤ 2 % "relative to the size change (released − pressed)".
- **Actual:** the token spring in ANIMATION_SPEC §2 (ζ 0.70, k 400), which the SDK uses unchanged, overshoots 4.6 % of the size change (0.74 dp in width). R1 measured 4.8 % on the device. Relative to lens size this is 0.8 %.
- **Suggested resolution (UX decides):** either word the AC as "≤ 2 % of the lens size" (current behaviour passes), or raise the damping ratio to ≥ 0.78 (overshoot 2.0 % of the change, 95 % at 164 ms, still inside 150±40 ms).

## 6. Not verifiable in this environment

| Item | Why | What would close it |
|---|---|---|
| AC-28 frame pacing; BUG-010 allocation profile | Software renderer, about 3 fps | GPU device with Macrobenchmark and an allocation tracker |
| AC-31 on device | The replay uses wall-clock delays and cannot keep time at 3 fps | 60 fps recording on a GPU device (after BUG-017 is ruled on) |
| AC-21, 750 dp/s case | `input swipe` waits for the app between events, so a "90 ms" swipe arrives as DOWN, 0–2 MOVEs and an UP 100–360 ms later. The gesture under test is not the one specified | Real finger or a GPU device with a proper injected gesture |
| AC-20 latency, AC-19 last 3 dp, AC-15/16 on-device timing | 3 fps; bar end hidden under the lens at the end tabs | High-speed capture on a GPU device |
| AC-22 host ignore; BUG-012 | Sample host always accepts and does not log `onSelect` | A sample toggle that rejects or delays `onSelect` |
| AC-30; BUG-011 | No sample screen places glass inside its own backdrop | A sample hook |
| AC-24 TalkBack speech | TalkBack was not run | Manual TalkBack pass |
| AC-27 on API 24 / 26 / 31 | Only an API 37 image is available | Emulator images for those levels |
| BUG-003 bar-end position at rest | The bar end coincides with the lens edge and is hidden by the taller lens | Covered by unit test and code review |

## 7. Regression smoke

| Area | Result |
|---|---|
| Geometry AC-1/2/3, colours AC-4, rim AC-5, shadow AC-6, magnification AC-7, mirrored label AC-8 | Unchanged from R1 within 1 px |
| Rubber band AC-17/18 at 80 dp | 22.0 dp both sides, lens offset 7.5 / 7.9 dp |
| Tap travel overshoot AC-12 | 4.2 dp (2.0 %) |
| Idle AC-29 | 0 frames |
| Fallback tiers | BlurOnly and Solid render with identical geometry |
| 30-tap stress | 30 taps in about 1 s, lens ended on New (the last tap), process alive, no crash. 10 fast alternating swipes: no crash |
| Rotation | No crash; selection kept |
| Replay | Runs and loops, haptics fire, no crash |
| LiquidGlassButton, LiquidGlassToggle | Press and toggle work |

## 8. Side-by-side composites (reference vs app R2)

Reference frames are the full-resolution frames for 0.00 s, 1.10 s and 2.45 s (the same instants as `f_000_0.00s`, `f_022_1.10s`, `f_049_2.45s`), at the same dp scale as the app.

| State | File | Notes |
|---|---|---|
| Pressed Home | `cmp_pressed_home_r2.png`, `zoom_pressed_lens_r2.png` | Geometry matches. The pink arc at the top-right and the dispersed mirrored "Home" are now present |
| Overdrag right | `cmp_overdrag_right_r2.png` | 22 dp stretch matches; rainbow fringes on the mirrored label are present |
| Released | `cmp_released_r2.png` | Size and position match; icons are now reference-sized |

Remaining visual differences, for UAT to judge:
1. The app's pink and blue rim tint are long, even-width arcs (pink over about 100°, blue over about 90°). The reference shows a short tapered pink arc at 1–2 o'clock and no continuous blue arc at 0.00 s. This meets the amended AC-9 wording but reads more like a coloured ring than the reference.
2. The app's lens has a clear white rim ring all round; the reference lens outline is subtler.
3. The released reference lens shows a mirrored label at the lower rim; the app's released lens does not (weaker released refraction, as in R1), but now carries faint tint arcs.
4. The reference shows the bar's end cap refracted inside the pressed lens during overdrag; the app's lens interior is plain white there.

## 9. Residual risks for UAT

1. **AC-31 and AC-16 need a UX ruling** (BUG-017, BUG-018). Until then the two ACs fail as written.
2. **Fling at moderate speed (AC-21) is unproven on real hardware.** The new `ReleaseVelocity` estimator drops all earlier samples when two samples are more than 80 ms apart. On this emulator that turned a DOWN→UP of 68 dp in 117 ms into a zero-velocity release. Real touch streams should not have such gaps, but please try 500–1 000 dp/s flicks on a device, including under load.
3. **One unexplained RTL swipe result.** 1 of 10 RTL `input swipe` runs (45 ms, Home toward the left) left the selection on Home. Four attempts to reproduce it gave the expected results. Likely an injection artefact; worth a few manual RTL flicks.
4. **Performance is untested** (AC-28). Dev reports one `RenderEffect` allocation per frame while the lens morphs or travels on API 33+.
5. **Fringe look** (section 8, points 1–3) is a design judgement against the reference video.
6. **Accessibility:** TalkBack speech not verified; the selected tab is not clickable for accessibility services, so "tap selected tab to scroll to top" is not reachable by TalkBack. D-pad at the last tab moves focus out of the bar.
7. **Selected tint under the lens** is still ΔE 4.1 from the token (limit 5).
8. **Lower API levels** (24–32) were exercised only through forced fallback tiers on API 37.
9. **Host-ignore and recursion-guard paths** (AC-22, AC-30) have never run on a device.

## 10. Artefacts

- Report: `docs/qa/QA_REPORT_R2.md`
- Evidence (14 images): `docs/qa/evidence_r2/`
- R2 measurement scripts: `docs/qa/tools_r2/` (R1 scripts remain in `docs/qa/tools/`)
- Raw screenshots, recordings and frames (scratch, not persistent): `/private/tmp/claude-501/s/146904592453/scratchpad/qa2/`
