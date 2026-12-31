package io.liquidglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BUG-006 (RTL mapping), BUG-002 (dispersion numbers), BUG-013 (NaN), BUG-010 (GlassParams). */
class LiquidRtlAndRobustnessTest {

    private val w = 300f
    private val pad = 12f
    private val centers = LiquidMotion.tabCenters(w, pad, 4) // logical: 46.5, 115.5, 184.5, 253.5

    // ------------------------------------------------------------------ RTL mapping (BUG-006)

    @Test fun toLogical_isInvolution_andIdentityInLtr() {
        for (x in listOf(-10f, 0f, 46.5f, 150f, 299f, 330f)) {
            assertEquals(x, LiquidMotion.toLogical(x, w, rtl = false), 0f)
            assertEquals(x, LiquidMotion.toPhysical(LiquidMotion.toLogical(x, w, true), w, true), 1e-4f)
        }
        assertEquals(253.5f, LiquidMotion.toLogical(46.5f, w, true), 1e-4f)
    }

    @Test fun rtl_lensRestsOnSelectedTab() {
        // In RTL, item 0 (Home) is laid out on the right: its icon centre is at physical 300 - 46.5.
        for (i in 0..3) {
            val physical = LiquidMotion.toPhysical(LiquidMotion.tabCenter(w, pad, 4, i), w, rtl = true)
            assertEquals(w - centers[i], physical, 1e-4f)
        }
        assertEquals(253.5f, LiquidMotion.toPhysical(centers[0], w, true), 1e-4f) // Home on the right
        assertEquals(46.5f, LiquidMotion.toPhysical(centers[3], w, true), 1e-4f)  // Library on the left
    }

    @Test fun rtl_hitTesting_selectsTabUnderFinger() {
        fun hit(px: Float, rtl: Boolean) = LiquidMotion.slotIndexAt(LiquidMotion.toLogical(px, w, rtl), w, pad, 4)
        assertEquals(3, hit(20f, rtl = true))   // leftmost icon is Library in RTL
        assertEquals(0, hit(280f, rtl = true))  // rightmost icon is Home
        assertEquals(2, hit(115.5f, rtl = true))
        assertEquals(1, hit(184.5f, rtl = true))
        assertEquals(0, hit(20f, rtl = false))
        assertEquals(3, hit(280f, rtl = false))
    }

    @Test fun rtl_dragDirection_isMirrored() {
        // Finger moves physically left by 69 dp from Home in RTL: the lens moves one slot towards the end.
        val grabX = LiquidMotion.toLogical(w - centers[0], w, true)
        val nowX = LiquidMotion.toLogical(w - centers[0] - 69f, w, true)
        val od = LiquidMotion.overdrag(nowX - (grabX - centers[0]), centers.first(), centers.last(), 30f)
        assertEquals(centers[0] + 69f, od.lensX, 1e-3f)
        assertEquals(1, LiquidMotion.nearestIndex(od.lensX, centers))
        // and the drawn lens is 69 dp left of Home's physical position
        assertEquals(w - centers[0] - 69f, LiquidMotion.toPhysical(od.lensX, w, true), 1e-3f)
    }

    @Test fun rtl_rubberBand_stretchesThePhysicalRightEdgeAtTheStart() {
        // RTL: pulling past Home (physical right) by 80 dp. Logical desired x = first - 80.
        val desiredLogical = LiquidMotion.toLogical(w - centers[0] + 80f, w, true)
        val od = LiquidMotion.overdrag(desiredLogical, centers.first(), centers.last(), 30f)
        assertEquals(21.8f, od.stretchLeft, 0.1f) // start side
        assertEquals(0f, od.stretchRight, 0f)
        val half = 41f
        val e = LiquidMotion.barEdges(0f, w, od.stretchLeft, od.stretchRight, od.lensX - half, od.lensX + half, 4f)
        LiquidMotion.mirrorEdges(e, w, true)
        assertEquals(0f, e[0], 0f)               // physical left (end) edge unchanged
        assertEquals(w + 21.8f, e[1], 0.1f)      // physical right (start) edge stretched outward
        val lensPhysical = LiquidMotion.toPhysical(od.lensX, w, true)
        assertTrue(lensPhysical > w - centers[0]) // lens moved outward (to the right) by 0.35 x stretch
        assertEquals(0.35f * od.stretchLeft, lensPhysical - (w - centers[0]), 0.05f)
        assertTrue(e[1] - (lensPhysical + half) >= 4f - 1e-3f) // still inside with >= 4 dp
    }

    @Test fun rtl_mirrorEdges_ltrIsNoop() {
        val e = floatArrayOf(-5f, 310f)
        LiquidMotion.mirrorEdges(e, w, false)
        assertEquals(-5f, e[0], 0f); assertEquals(310f, e[1], 0f)
        LiquidMotion.mirrorEdges(e, w, true)
        assertEquals(-10f, e[0], 0f); assertEquals(305f, e[1], 0f)
    }

    @Test fun rtl_flingProjection_mirrorsAc21() {
        // AC-21 mirrored: release over New (physical 300-114) moving physically left (towards Library).
        // Logical positions increase, so the tracked logical velocity is positive.
        val x = LiquidMotion.toLogical(w - 114f, w, true)
        val vPhysical = -750f
        val vLogical = -vPhysical
        assertEquals(2, LiquidMotion.projectTarget(x, vLogical, centers))     // Radio
        assertEquals(3, LiquidMotion.projectTarget(x, 1500f, centers))        // Library
        assertEquals(1, LiquidMotion.projectTarget(x, 50f, centers))          // slow -> New
        // End-tab outward cap applies on the logical end, i.e. the physical left in RTL.
        assertEquals(180f, LiquidMotion.releaseVelocity(3000f, 3, 4), 0f)
    }

    // ------------------------------------------------------------------ AC-9 dispersion (BUG-002)

    @Test fun chromatic_pressedAndReleasedSeparation_meetAmendedAc9() {
        val pressed = LiquidGlassTokens.LensChromaticPressed
        val released = LiquidGlassTokens.LensChromaticReleased
        assertEquals(0.60f, pressed, 0f)
        assertEquals(0.35f, released, 0f)
        val bandP = LiquidGlassTokens.LensRefractionHeightPressed.value
        val bandR = LiquidGlassTokens.LensRefractionHeightReleased.value
        // At the rim, inside the 2 dp rim stroke: pressed >= 1.5 dp, released >= 0.5 dp and weaker
        val rimP = LiquidMotion.chromaticSeparation(pressed, 2f, bandP)
        val rimR = LiquidMotion.chromaticSeparation(released, 1.5f, bandR)
        assertTrue("pressed $rimP dp", rimP >= 1.5f)
        assertTrue("released $rimR dp", rimR >= 0.5f)
        assertTrue(rimR < rimP)
        // Still >= 1 dp 4 dp inside the rim when pressed (fringe band is several dp wide)
        assertTrue(LiquidMotion.chromaticSeparation(pressed, 4f, bandP) >= 1f)
        // On screen (what QA measures): rim compression divides the source separation.
        val ampP = LiquidGlassTokens.LensRefractionAmountPressed.value
        val ampR = LiquidGlassTokens.LensRefractionAmountReleased.value
        var dist = 0.5f
        while (dist <= 4f) {
            val sp = LiquidMotion.screenChromaticSeparation(pressed, dist, bandP, ampP, LiquidGlassTokens.LensMagnificationPressed)
            assertTrue("pressed on-screen $sp dp at $dist dp", sp >= 1.5f)
            dist += 0.25f
        }
        dist = 0.5f
        while (dist <= 3f) {
            val sr = LiquidMotion.screenChromaticSeparation(released, dist, bandR, ampR, LiquidGlassTokens.LensMagnificationReleased)
            val sp = LiquidMotion.screenChromaticSeparation(pressed, dist, bandP, ampP, LiquidGlassTokens.LensMagnificationPressed)
            assertTrue("released on-screen $sr dp at $dist dp", sr >= 0.5f && sr < sp)
            dist += 0.25f
        }
        // Reduced motion: CA 0
        assertEquals(0f, LiquidMotion.chromaticSeparation(0f, 0f, bandP), 0f)
    }

    // ------------------------------------------------------------------ NaN / Infinity (BUG-013)

    @Test fun sanitized_mapsNaNToDefaults_andClampsInfinity() {
        val s = LiquidGlassStyle(
            tintAlpha = Float.NaN,
            magnification = Float.NaN,
            chromaticAberration = Float.POSITIVE_INFINITY,
            blurRadius = Dp(Float.POSITIVE_INFINITY),
            refractionHeight = Dp(Float.NaN),
            refractionAmount = Dp(Float.POSITIVE_INFINITY),
            highlight = LiquidHighlight(width = Dp(Float.NaN), alpha = Float.NaN, intensity = Float.NEGATIVE_INFINITY, angleDeg = Float.NaN),
            shadow = LiquidShadow(alpha = Float.NaN, blur = Dp(Float.NaN), offsetY = Dp(Float.NEGATIVE_INFINITY)),
            cornerRadius = Dp(Float.POSITIVE_INFINITY),
        ).sanitized()
        assertEquals(0.85f, s.tintAlpha, 0f)
        assertEquals(1f, s.magnification, 0f)
        assertEquals(1f, s.chromaticAberration, 0f)
        assertEquals(50f, s.blurRadius.value, 0f)
        assertEquals(0f, s.refractionHeight.value, 0f)
        assertEquals(200f, s.refractionAmount.value, 0f)
        assertEquals(0f, s.highlight.width.value, 0f)
        assertEquals(LiquidGlassTokens.BarRimAlpha, s.highlight.alpha, 0f)
        assertEquals(0f, s.highlight.intensity, 0f)
        assertEquals(LiquidGlassTokens.HighlightAngleDeg, s.highlight.angleDeg, 0f)
        assertEquals(LiquidGlassTokens.BarShadowAlpha, s.shadow!!.alpha, 0f)
        assertEquals(0f, s.shadow!!.blur.value, 0f)
        assertEquals(-200f, s.shadow!!.offsetY.value, 0f)
        assertEquals(Dp.Unspecified, s.cornerRadius)
        listOf(s.tintAlpha, s.magnification, s.chromaticAberration, s.highlight.alpha, s.shadow!!.alpha).forEach {
            assertFalse(it.isNaN() || it.isInfinite())
        }
        assertEquals(0f, Float.NaN.safeIn(0f, 1f, 0f), 0f)
    }

    // ------------------------------------------------------------------ GlassParams (BUG-010)

    @Test fun glassParams_lerp_matchesLerpStyle() {
        val a = LiquidGlassDefaults.lensReleasedStyle().sanitized()
        val b = LiquidGlassDefaults.lensPressedStyle().sanitized()
        val gp = GlassParams()
        for (t in listOf(0f, 0.25f, 0.5f, 0.9f, 1f, -1f, 2f, Float.NaN)) {
            gp.lerp(a, b, t)
            val ref = lerpStyle(a, b, t)
            assertEquals(ref.tintAlpha, gp.tintAlpha, 1e-5f)
            assertEquals(ref.refractionAmount.value, gp.amountDp, 1e-4f)
            assertEquals(ref.refractionHeight.value, gp.bandDp, 1e-4f)
            assertEquals(ref.magnification, gp.magnification, 1e-5f)
            assertEquals(ref.chromaticAberration, gp.chromatic, 1e-5f)
            assertEquals(ref.highlight.width.value, gp.hlWidthDp, 1e-4f)
            assertEquals(ref.highlight.intensity, gp.hlIntensity, 1e-5f)
            assertEquals(ref.shadow?.alpha ?: 0f, gp.shadowAlpha, 1e-5f)
            assertEquals(Color.White, gp.tint)
        }
        gp.set(LiquidGlassDefaults.barStyle())
        assertEquals(LiquidGlassTokens.BarShadowAlpha, gp.shadowAlpha, 0f)
        assertTrue(gp.cornerRadiusDp.isNaN())
        gp.set(LiquidGlassStyle(cornerRadius = 10.dp))
        assertEquals(10f, gp.cornerRadiusDp, 0f)
    }

    // ------------------------------------------------------------------ Release velocity (BUG-004)

    @Test fun releaseVelocity_sparseInjectedSwipe_isNotZero() {
        // Recorded on the QA emulator: `input swipe` Home -> New in 90 ms delivered 3 moves 23 / 53 ms apart.
        val rv = ReleaseVelocity()
        rv.add(7899848, 46.5f) // down
        rv.add(7899858, 68.69f)
        rv.add(7899881, 86.32f)
        rv.add(7899934, 115.43f)
        rv.add(7899940, 115.43f) // up at the same position, right after
        val v = rv.velocity()
        assertTrue("v=$v", v in 500f..1200f)
        // AC-21: released over New at that speed lands on Radio
        assertEquals(2, LiquidMotion.projectTarget(115.43f, v, centers))
    }

    @Test fun releaseVelocity_restBeforeLift_isZero() {
        val rv = ReleaseVelocity()
        var t = 1000L; var x = 46.5f
        repeat(10) { rv.add(t, x); t += 8; x += 8f } // ~1000 dp/s drag
        rv.add(t + 120, x - 8f + 0.1f)                 // finger rested 120 ms, then lifted in place
        assertEquals(0f, rv.velocity(), 1f)
    }

    @Test fun releaseVelocity_uniformDrag_matchesSlope_andUpOnlyMove() {
        val rv = ReleaseVelocity()
        var t = 0L; var x = 0f
        repeat(20) { rv.add(t, x); t += 8; x += 6f } // 750 dp/s
        assertEquals(750f, rv.velocity(), 5f)
        // DOWN then UP 68 dp away 400 ms later, no MOVE (QA BUG-004 repro): slow -> nearest at lift
        val r2 = ReleaseVelocity()
        r2.add(0, 46.5f); r2.add(400, 114.5f)
        assertEquals(0f, r2.velocity(), 0f) // gap > 80 ms with movement: treated as a new segment
        assertEquals(1, LiquidMotion.projectTarget(114.5f, r2.velocity(), centers))
        // NaN / out-of-order samples are ignored
        r2.add(300, 0f); r2.add(410, Float.NaN)
        assertFalse(r2.velocity().isNaN())
    }
}
