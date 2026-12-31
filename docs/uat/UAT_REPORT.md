# LiquidGlass SDK 1.0.0: UAT Report

**Date:** 2026-12-29
**Verdict:** ACCEPTED WITH KNOWN LIMITATIONS. The SDK reproduces the reference video's look and behaviour on the test emulator. It is not yet proven on a physical phone or on Android versions below 17 (API 37).

## What was accepted
Run on a clean build, on the Pixel_10a emulator (API 37, 420 dpi, software rendering).

| Check | Result | Evidence |
|---|---|---|
| Clean build of library, sample and Maven publication | Pass | `liquidglass/build/outputs/aar/liquidglass-release.aar`, `~/.m2/repository/io/liquidglass/liquidglass/1.0.0/` |
| Unit tests | 34 of 34 pass | `liquidglass/build/test-results/testDebugUnitTest/` |
| Pressed lens on Home with leftward pull vs reference 0.00 s | Matches: round lens overflowing the bar, mirrored label on the lower rim, pink fringe on the right, bar's left end stretched | `evidence/uat_compare.png` |
| Pressed lens on Library with rightward pull vs reference 1.10 s | Matches: bar's right end stretched, label refracted at the rim | `evidence/uat_compare.png` |
| Released lens at rest vs reference 2.45 s | Matches: wide capsule, slightly taller than the bar | `evidence/uat_ref_rest.png` |
| Tap Home → Library | Lens travels and Library becomes selected | `evidence/uat_library_selected.png` |
| Glass over arbitrary content (Showcase) | Surface, buttons, toggle and tab bar blur and refract scrolling content; content inside the lens stays sharp | `evidence/uat_showcase.png`, `evidence/uat_showcase_scrolled.png` |
| Stability | No crash or ANR in logcat across all scenarios | n/a |

QA Round 2 status carried into UAT: 21 ACs pass, 7 partial, 1 not testable; AC-16 and AC-31 are closed by the R2 UX rulings in `docs/ux/UX_AMENDMENT_R1.md`. All 4 major and 11 of 12 minor/cosmetic Round 1 defects are fixed; BUG-016 (toggle polish, P2) is partial.

## Differences from the reference seen in UAT (cosmetic, accepted)
- The pressed lens shows a complete pink-and-blue ring. The reference shows a shorter pink arc on one side.
- The released lens keeps a faint pastel ring; the reference's released lens has almost none.
- The mirrored label at the bottom rim of the released lens is tinted yellow; the reference's is red.
- Sample icons are Material icons, not the reference's icon set.

These can be tuned through `LiquidGlassStyle.chromaticAberration` and the lens styles without code changes.

## Not verified (needs a physical device or other emulator images)
- 60 fps and per-frame allocations (AC-28). The emulator renders at about 3 fps in software.
- Android 7–12 (API 24–32) on real system images (AC-27). Only the forced fallback modes were run, on API 37.
- TalkBack speech output (AC-24).
- Medium-speed flings (AC-21 at 750 dp/s). The emulator delivers touch samples late; 1 500 dp/s and slow releases pass.
- Host-ignores-selection behaviour (AC-22) and glass nested inside its own backdrop (AC-30): code review only.
- One unexplained right-to-left swipe result in QA (1 of 10 runs, not reproduced).

## Recommended before production release
1. Run the sample on a physical Android 13+ phone and check smoothness and flings.
2. Run on an Android 12 and an Android 8 device or emulator image.
3. Have a designer tune the fringe strength against the reference on a real screen.
