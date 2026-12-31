# UX Amendment R1 (after QA Round 1)

Binding. Where this conflicts with UX_CONTRACT.md or ANIMATION_SPEC.md, this file wins.

## Approved UI deviations (from IMPLEMENTATION_NOTES)
1. Squared refraction profile (in place of circular): approved.
2. Tab centers use the symmetric slot formula `(W − 2·12dp)/n`. AC-1 tolerance is now ±0.02 W.
3. Outward fling velocity capped at 180 dp/s at end tabs: approved.
4. Highlight angle 315° means top-left: approved.
5. Shadow blur ×1.25 and a faint lens outline: approved.
6. Unspecified corner radius is derived from the shape: approved.
7. Tab semantics in place of `selectable`: approved.
8. Public `LiquidTabBarState` / `rememberLiquidTabBarState()`: approved.

## Spec corrections (QA report §5)
| AC | Change |
|---|---|
| AC-9 | Chromatic dispersion must use three channels: R displaced least, B displaced most, G in between, with an additional magenta-pink rim tint on the side facing the light (screen-right in the reference). Pressed lens: R/B offset **≥ 1.5 dp** at the rim, with a visible pink/magenta fringe on one side and a blue fringe on the other. Released lens: visible, ≥ 0.5 dp, weaker than pressed. Raise `LensChromaticPressed` to **0.60** and `LensChromaticReleased` to **0.25**. |
| AC-11 | Clarified: the lens must show **sharp** (unblurred) backdrop plus bar content. Blur applies only to the bar's own glass. |
| AC-12 | Within the 2% band by **360–510 ms**. Overshoot 1–3% is unchanged. |
| AC-14 | The peak-speed threshold becomes **≥ 850 dp/s**. Width ×1.08–1.18 at that peak. |
| AC-16 | "≤ 2%" means overshoot measured relative to the size change (released − pressed). |
| AC-31 | The reference contains finger-driven segments with irregular timing. New criterion: **mean error ≤ 0.035 W and max error ≤ 0.07 W** over the 0.50–0.95 s and 2.00–2.50 s samples. Spring tokens are NOT retuned, because AC-12/13 already match. |
| §4 containment | At rest and while travelling, the bar end must contain the lens, i.e. bar end ≥ lens edge + 0 dp. The bar may extend locally (wrap) around the lens at end tabs with the same capsule rule as overdrag. This matches the reference, where the lens forms the end of the bar. |

## R2 rulings (after QA Round 2)
| AC | Ruling |
|---|---|
| AC-16 | Overshoot is measured against **lens size**: ≤ 2% of lens width/height (the shipped 0.74 dp is 0.9%). `LensReleaseSpring` is unchanged. Closes BUG-018. |
| AC-31 | Max error limit raised to **≤ 0.10 W** (mean ≤ 0.035 W unchanged). The reference's drag segments are finger-driven and cannot be reproduced by a spring. Closes BUG-017. |
| Spec §8 | D-pad moves focus; Enter / D-pad centre / Space selects. |

## R3 rulings (after user review against the iPhone effect)
Full-resolution frames of the reference show that the lens has **no painted colour ring**. The colour on its rim is the tab's own icon and label, mirrored by deep edge refraction and split by dispersion.

| Item | Ruling |
|---|---|
| AC-9 | Replaced. No rim tint. Fringes come only from three-channel dispersion of the mirrored content. Over neutral content the rim is colourless. `LensChromaticReleased` = 0.35, `LensChromaticPressed` = 0.60. |
| Lens refraction | Band 16 dp for both states. Rim displacement 26 dp released, 34 dp pressed, so the rim mirrors the icon (top) and the label (bottom), as in frames 0.00 s and 2.45 s. |
| Lens body | Clear glass: light content is lifted toward white (`LensLift` 0.6) and the inner edge is softly shaded over 7 dp. No dark outline on the shader path. Rim highlight thinned to 1 / 1.25 dp. |
| Lens shadow | Released lens also casts a soft shadow (9 % black, 10 dp blur, 3 dp down). Pressed: 13 %, 14 dp, 5 dp. |
| Icons and labels | `IconSize` 28 dp. Labels are SemiBold. The sample draws its own filled glyphs to match the reference. |
| Buttons and toggle | Keep the earlier, gentler optics (`controlStyle`), because the deep lens refraction is sized for a 72–82 dp drop. |
