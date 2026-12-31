package io.liquidglass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LiquidMotionTest {

    private val w = 300f
    private val pad = 12f
    private val centers = LiquidMotion.tabCenters(w, pad, 4)

    // ---- Rubber band (AC-17) ----
    @Test fun rubberBand_80dp_gives_22pm3() {
        val s = LiquidMotion.rubberBand(80f, 30f)
        assertEquals(22f, s, 3f)
        assertEquals(21.818f, s, 0.01f)
    }

    @Test fun rubberBand_specTable() {
        val table = mapOf(10f to 7.5f, 20f to 12f, 40f to 17.14f, 80f to 21.8f, 120f to 24f)
        table.forEach { (d, e) -> assertEquals("d=$d", e, LiquidMotion.rubberBand(d, 30f), 0.1f) }
    }

    @Test fun rubberBand_neverExceedsMax_andIsSigned() {
        var d = 0.1f
        while (d < 1e7f) {
            val s = LiquidMotion.rubberBand(d, 30f)
            assertTrue(s < 30f && s >= 0f)
            assertEquals(-s, LiquidMotion.rubberBand(-d, 30f), 1e-4f)
            d *= 1.7f
        }
        assertTrue(LiquidMotion.rubberBand(1e6f, 8f) <= 8f) // reduced motion cap (AC-25)
        assertEquals(0f, LiquidMotion.rubberBand(0f, 30f), 0f)
    }

    // ---- Overdrag: only pulled end moves, lens follow 0.35 (AC-17, AC-18) ----
    @Test fun overdrag_left80_stretchesLeftOnly_lensFollows035() {
        val od = LiquidMotion.overdrag(centers.first() - 80f, centers.first(), centers.last(), 30f)
        assertEquals(21.8f, od.stretchLeft, 0.1f)
        assertEquals(0f, od.stretchRight, 0f) // opposite end moves <= 1 dp
        assertEquals(0.35f * od.stretchLeft, centers.first() - od.lensX, 3f)
        assertEquals(7.64f, centers.first() - od.lensX, 0.05f)
    }

    @Test fun overdrag_right_and_inside() {
        val od = LiquidMotion.overdrag(centers.last() + 40f, centers.first(), centers.last(), 30f)
        assertEquals(0f, od.stretchLeft, 0f)
        assertEquals(17.14f, od.stretchRight, 0.05f)
        assertEquals(centers.last() + 0.35f * 17.14f, od.lensX, 0.05f)
        val inside = LiquidMotion.overdrag(150f, centers.first(), centers.last(), 30f)
        assertEquals(150f, inside.lensX, 0f)
        assertEquals(0f, inside.stretchLeft + inside.stretchRight, 0f)
    }

    @Test fun lensAlwaysInsideStretchedBar_by4dp() {
        // pressed lens (82 dp) with max velocity scale (1.18) is the worst case
        val half = 82f * 1.18f / 2f
        var d = 15f // stretch >= 8 dp: wrap rule fully engaged (it blends in over the first 8 dp of stretch)
        while (d < 2000f) {
            val od = LiquidMotion.overdrag(centers.first() - d, centers.first(), centers.last(), 30f)
            val (l, _) = LiquidMotion.barEdges(0f, w, od.stretchLeft, od.stretchRight, od.lensX - half, od.lensX + half, 4f)
            assertTrue("d=$d", od.lensX - half - l >= 4f - 1e-3f)
            assertTrue(l >= -(30f + half)) // bounded
            val odr = LiquidMotion.overdrag(centers.last() + d, centers.first(), centers.last(), 30f)
            val (_, r) = LiquidMotion.barEdges(0f, w, odr.stretchLeft, odr.stretchRight, odr.lensX - half, odr.lensX + half, 4f)
            assertTrue("d=$d", r - (odr.lensX + half) >= 4f - 1e-3f)
            d += 5f
        }
    }

    // ---- Containment at rest / while travelling (UX amendment R1 §4, BUG-003) ----
    @Test fun barEdges_containsLensAtRestAndInTravel() {
        // Released lens (98 dp) resting on Home: lens left = 46.5 - 49 = -2.5 dp -> bar end wraps to it.
        val e = LiquidMotion.barEdges(0f, w, 0f, 0f, centers[0] - 49f, centers[0] + 49f, 4f)
        assertEquals(-2.5f, e[0], 1e-4f)
        assertEquals(w, e[1], 0f)
        // Library at rest: right end wraps to 253.5 + 49 = 302.5
        val e2 = LiquidMotion.barEdges(0f, w, 0f, 0f, centers[3] - 49f, centers[3] + 49f, 4f)
        assertEquals(302.5f, e2[1], 1e-4f)
        assertEquals(0f, e2[0], 0f)
        // Travel overshoot past Library with velocity stretch (half width 57 dp, +4 dp overshoot)
        val e3 = LiquidMotion.barEdges(0f, w, 0f, 0f, centers[3] + 4f - 57f, centers[3] + 4f + 57f, 4f)
        assertTrue(e3[1] >= centers[3] + 4f + 57f)
        // Sweep the lens across the whole bar: bar end >= lens edge + 0 dp, always
        var x = -20f
        while (x <= w + 20f) {
            val ee = LiquidMotion.barEdges(0f, w, 0f, 0f, x - 49f, x + 49f, 4f)
            assertTrue(ee[0] <= x - 49f + 1e-4f && ee[1] >= x + 49f - 1e-4f)
            assertTrue(ee[0] <= 0f && ee[1] >= w)
            x += 0.5f
        }
    }

    @Test fun barEdges_continuousWhenStretchStarts() {
        // margin ramps 0 -> 4 dp over the first 8 dp of stretch: no jump at stretch = 0+
        val lensL = centers[0] - 49f // released lens at Home protrudes 2.5 dp past the rest edge
        val a = LiquidMotion.barEdges(0f, w, 0f, 0f, lensL, lensL + 98f, 4f)[0]
        val b = LiquidMotion.barEdges(0f, w, 0.01f, 0f, lensL - 0.0035f, lensL + 98f - 0.0035f, 4f)[0]
        assertEquals(a, b, 0.02f)
    }

    @Test fun barEdges_atRest_unchanged() {
        val (l, r) = LiquidMotion.barEdges(0f, w, 0f, 0f, 0f, 98f, 4f)
        assertEquals(0f, l, 0f); assertEquals(w, r, 0f)
        val (l2, r2) = LiquidMotion.barEdges(0f, w, 21.8f, 0f, 46.5f - 7.6f - 41f, 46.5f - 7.6f + 41f, 4f)
        assertEquals(-21.8f, l2, 0.01f); assertEquals(w, r2, 0f)
    }

    // ---- Fling projection (AC-21) ----
    @Test fun projectTarget_ac21() {
        assertEquals(2, LiquidMotion.projectTarget(114f, 750f, centers))   // projected 204 -> Radio
        assertEquals(3, LiquidMotion.projectTarget(114f, 1500f, centers))  // projected 294 -> Library
        assertEquals(1, LiquidMotion.projectTarget(114f, 50f, centers))    // slow -> nearest (New)
        assertEquals(1, LiquidMotion.projectTarget(114f, -90f, centers))
        // clamp at 3000 dp/s
        assertEquals(LiquidMotion.projectTarget(46f, 3000f, centers), LiquidMotion.projectTarget(46f, 90000f, centers))
    }

    @Test fun releaseVelocity_capsOutwardAtEnds() {
        assertEquals(180f, LiquidMotion.releaseVelocity(3000f, 3, 4), 0f)
        assertEquals(-180f, LiquidMotion.releaseVelocity(-3000f, 0, 4), 0f)
        assertEquals(-3000f, LiquidMotion.releaseVelocity(-3000f, 3, 4), 0f) // inward: untouched
        assertEquals(3000f, LiquidMotion.releaseVelocity(3000f, 2, 4), 0f)   // middle: untouched
        // simulate overshoot past the end target with the capped velocity: <= 8 dp
        val st = floatArrayOf(centers[3], 180f)
        var peak = 0f
        repeat(120) { LiquidMotion.springStep(st, centers[3], 1f / 120f, 100f, 0.78f); peak = maxOf(peak, st[0] - centers[3]) }
        assertTrue("peak $peak", peak <= 8f)
    }

    // ---- Tab centers (AC-1) ----
    @Test fun tabCenters_formula() {
        assertEquals(46.5f, centers[0], 1e-4f)
        assertEquals(115.5f, centers[1], 1e-4f)
        assertEquals(184.5f, centers[2], 1e-4f)
        assertEquals(253.5f, centers[3], 1e-4f)
        val ref = floatArrayOf(0.152f, 0.380f, 0.605f, 0.830f)
        for (i in 0..2) assertEquals(ref[i], centers[i] / w, 0.0101f)
        // Known deviation (see IMPLEMENTATION_NOTES): the binding slot formula puts the last center at 0.845 W.
        assertEquals(0.845f, centers[3] / w, 0.001f)
    }

    @Test fun slotIndexAt_clamps() {
        assertEquals(0, LiquidMotion.slotIndexAt(-10f, w, pad, 4))
        assertEquals(0, LiquidMotion.slotIndexAt(80f, w, pad, 4))
        assertEquals(1, LiquidMotion.slotIndexAt(82f, w, pad, 4))
        assertEquals(3, LiquidMotion.slotIndexAt(400f, w, pad, 4))
    }

    // ---- Velocity stretch (spec §3, AC-14) ----
    @Test fun velocityStretch_table() {
        val table = mapOf(0f to (1.00f to 1.00f), 300f to (1.04f to 0.99f), 600f to (1.08f to 0.98f),
            1000f to (1.12f to 0.97f), 1375f to (1.15f to 0.96f), 2500f to (1.18f to 0.955f))
        table.forEach { (v, e) ->
            val s = LiquidMotion.velocityStretch(v)
            assertEquals("sx v=$v", e.first, s.scaleX, 0.006f)
            assertEquals("sy v=$v", e.second, s.scaleY, 0.006f)
        }
        val s = LiquidMotion.velocityStretch(-1000f)
        assertEquals(LiquidMotion.velocityStretch(1000f), s) // symmetric
    }

    @Test fun velocityStretch_clampsAndFormula() {
        val s = LiquidMotion.velocityStretch(1e9f)
        assertTrue(s.scaleX <= 1.18f + 1e-6f && s.scaleY >= 0.955f - 1e-6f)
        for (v in listOf(0f, 123f, 800f, 1200f, 2000f)) {
            val st = LiquidMotion.velocityStretch(v)
            assertEquals(kotlin.math.tanh(v / 1200f), st.s, 1e-5f)
            assertEquals(1f + 0.18f * st.s, st.scaleX, 1e-5f)
            assertEquals(1f - 0.25f * (st.scaleX - 1f), st.scaleY, 1e-5f)
        }
        // AC-14 as amended: peak travel speed >= 850 dp/s -> width x1.08..1.18, height change <= 5 %
        for (v in listOf(850f, 891f, 1000f, 1375f, 3000f)) {
            val peak = LiquidMotion.velocityStretch(v)
            assertTrue("v=$v sx=${peak.scaleX}", peak.scaleX in 1.08f..1.18f)
            assertTrue(abs(1f - peak.scaleY) <= 0.05f)
        }
        // allocation-free draw-path helpers agree with the data-class version
        for (sv in listOf(0f, 0.3f, 0.7f, 1f, 2f, Float.NaN)) {
            val ref = LiquidMotion.stretchFromS(sv)
            assertEquals(ref.scaleX, LiquidMotion.stretchScaleX(sv), 1e-6f)
            assertEquals(ref.scaleY, LiquidMotion.stretchScaleY(LiquidMotion.stretchScaleX(sv)), 1e-6f)
        }
    }

    // ---- Springs (AC-12 timing: 95 % at 330 +- 50 ms, overshoot 1-3 %) ----
    @Test fun lensPositionSpring_timing() {
        var t95 = -1f
        var peak = 0f
        var t = 0f
        while (t < 1.5f) {
            val x = LiquidMotion.springStepResponse(t, 100f, 0.78f)
            if (t95 < 0 && x >= 0.95f) t95 = t
            peak = maxOf(peak, x)
            t += 0.001f
        }
        assertEquals(0.330f, t95, 0.05f)
        assertTrue("overshoot ${peak - 1}", peak - 1f in 0.01f..0.03f)
        // AC-12 as amended (UX_AMENDMENT_R1): inside the 2 % band by 360–510 ms
        var tBand = -1f
        t = 0f
        while (t < 1.5f) {
            var stays = true
            var u = t
            while (u < 2.0f) { if (abs(LiquidMotion.springStepResponse(u, 100f, 0.78f) - 1f) > 0.02f) { stays = false; break }; u += 0.005f }
            if (stays) { tBand = t; break }
            t += 0.001f
        }
        assertTrue("2 % band entered at $tBand s", tBand in 0.355f..0.510f)
    }

    @Test fun springStep_matchesAnalytic() {
        val st = floatArrayOf(0f, 0f)
        var t = 0f
        while (t < 0.3f) { LiquidMotion.springStep(st, 1f, 1f / 60f, 100f, 0.78f); t += 1f / 60f }
        assertEquals(LiquidMotion.springStepResponse(t, 100f, 0.78f), st[0], 0.03f)
    }

    // ---- Haptic crossings (AC-23) ----
    @Test fun crossedCenters_counts() {
        assertEquals(0, LiquidMotion.crossedCenters(50f, 100f, centers))
        assertEquals(1, LiquidMotion.crossedCenters(100f, 120f, centers))
        assertEquals(2, LiquidMotion.crossedCenters(100f, 190f, centers))
        assertEquals(2, LiquidMotion.crossedCenters(190f, 100f, centers))
        assertEquals(0, LiquidMotion.crossedCenters(120f, 120f, centers))
    }

    // ---- Refraction profile ----
    @Test fun refractionProfile_specCircular() {
        assertEquals(24f, LiquidMotion.refractionProfile(0f, 14f, 24f, circularMix = 1f), 1e-4f) // max at rim
        assertEquals(0f, LiquidMotion.refractionProfile(14f, 14f, 24f, circularMix = 1f), 0f)     // 0 at band
        assertEquals(0f, LiquidMotion.refractionProfile(30f, 14f, 24f, circularMix = 1f), 0f)
        val mid = LiquidMotion.refractionProfile(7f, 14f, 24f, circularMix = 1f)
        assertEquals(24f * (1f - kotlin.math.sqrt(0.75f)), mid, 1e-3f)
    }

    @Test fun refractionProfile_shaderDefault_mirrorsLabel() {
        // Shader profile (t^2): max at rim, 0 at band
        assertEquals(24f, LiquidMotion.refractionProfile(0f, 14f, 24f), 1e-4f)
        assertEquals(6f, LiquidMotion.refractionProfile(7f, 14f, 24f), 1e-4f)
        // Pressed lens on Home (bar coords, dp): lens 82 tall centered at y 34 -> bottom rim at 75.
        // The label (center 50.3, ~44..57) must map onto >= 3 dp of the lower rim (AC-8 "mirrored label").
        fun sampleY(y: Float): Float {
            val dist = 75f - y
            return 34f + (y - 34f) / 1.08f - LiquidMotion.refractionProfile(dist, 14f, 24f)
        }
        var y = 61f; var rows = 0f
        while (y <= 75f) { if (sampleY(y) in 44f..57f) rows += 0.05f; y += 0.05f }
        assertTrue("mirror band $rows dp", rows >= 3f)
        assertTrue(sampleY(75f) < sampleY(70f)) // inverted (mirrored) near the rim
    }

    // ---- Style lerp / clamp ----
    @Test fun styleLerp_and_sanitize() {
        val a = LiquidGlassDefaults.lensReleasedStyle()
        val b = LiquidGlassDefaults.lensPressedStyle()
        val m = lerpStyle(a, b, 0.5f)
        assertEquals(1.06f, m.magnification, 1e-4f)
        assertEquals(30f, m.refractionAmount.value, 1e-4f)
        assertEquals(0.475f, m.chromaticAberration, 1e-4f) // amended tokens 0.25 -> 0.60
        assertEquals(0.11f, m.shadow!!.alpha, 1e-4f)
        assertEquals(a, lerpStyle(a, b, -1f))
        assertEquals(b, lerpStyle(a, b, 2f))
        val bad = LiquidGlassStyle(tintAlpha = 3f, magnification = 9f, chromaticAberration = -1f,
            blurRadius = androidx.compose.ui.unit.Dp(500f)).sanitized()
        assertEquals(1f, bad.tintAlpha, 0f); assertEquals(1.5f, bad.magnification, 0f)
        assertEquals(0f, bad.chromaticAberration, 0f); assertEquals(50f, bad.blurRadius.value, 0f)
        val btn = LiquidGlassDefaults.buttonStyle()
        assertEquals(8f, btn.blurRadius.value, 0f); assertEquals(0.6f, btn.tintAlpha, 0f)
    }
}
