package io.liquidglass

import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * API 33+ optics: AGSL rounded-rect refraction (squared edge profile, approved deviation),
 * magnification and three-channel chromatic dispersion (UX amendment R3: no painted rim tint — the
 * only colour on the rim is the lens's own content, mirrored by the edge refraction and split by
 * dispersion, as on iOS), optionally chained after a blur. Kept in its own class so that API 24–32 class verification
 * never touches [RuntimeShader]; callers hold it as `Any?` behind an SDK_INT check.
 *
 * Allocation policy (BUG-010): one [RuntimeShader] per instance whose uniforms are updated in place.
 * A RenderEffect snapshots its shader's uniforms at creation and is immutable, so a new effect is
 * created only when a parameter actually changed; identical parameters return the cached effect.
 * The blur stage is cached separately and re-created only when the blur radius changes.
 */
@RequiresApi(33)
internal class LiquidOptics33 {
    private val shader = RuntimeShader(SHADER)
    private val key = FloatArray(10) { Float.NaN }
    private var cached: RenderEffect? = null
    private var blurRadius = Float.NaN
    private var blurFx: android.graphics.RenderEffect? = null

    /**
     * All lengths in px. The shape fills the effect layer (0,0,w,h).
     * @param caPx R/B separation at the rim (R displaced least, B most, G in between).
     * @param lift 0..1 "clear glass" brightening of light content (lens body); 0 for plain glass.
     * @param edgeW width of the soft inner edge shading that gives the lens thickness (0 = none).
     */
    fun effect(
        w: Float, h: Float, radius: Float,
        band: Float, amount: Float, magnification: Float,
        caPx: Float, lift: Float, edgeW: Float,
        blur: Float,
    ): RenderEffect {
        val k = key
        val same = k[0] == w && k[1] == h && k[2] == radius && k[3] == band && k[4] == amount &&
            k[5] == magnification && k[6] == caPx && k[7] == lift && k[8] == edgeW && k[9] == blur
        cached?.let { if (same) return it }
        if (k[0] != w || k[1] != h) shader.setFloatUniform("size", w, h)
        if (k[2] != radius) shader.setFloatUniform("radius", radius)
        if (k[3] != band) shader.setFloatUniform("band", band)
        if (k[4] != amount) shader.setFloatUniform("amount", amount)
        if (k[5] != magnification) shader.setFloatUniform("mag", magnification)
        if (k[6] != caPx) shader.setFloatUniform("caPx", caPx)
        if (k[7] != lift) shader.setFloatUniform("lift", lift)
        if (k[8] != edgeW) shader.setFloatUniform("edgeW", edgeW)
        k[0] = w; k[1] = h; k[2] = radius; k[3] = band; k[4] = amount; k[5] = magnification
        k[6] = caPx; k[7] = lift; k[8] = edgeW; k[9] = blur
        val refraction = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
        val fx = if (blur > 0.5f) {
            if (blur != blurRadius || blurFx == null) {
                blurFx = android.graphics.RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
                blurRadius = blur
            }
            android.graphics.RenderEffect.createChainEffect(refraction, blurFx!!)
        } else refraction
        return fx.asComposeRenderEffect().also { cached = it }
    }

    companion object {
        // NOTE: content.eval() takes coordinates in the effect layer's local px space.
        private const val SHADER = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float band;
uniform float amount;
uniform float mag;
uniform float caPx;
uniform float lift;
uniform float edgeW;
const float CIRC_MIX = 0.0;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 gradRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    float2 s = float2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
    float2 g;
    if (q.x > 0.0 && q.y > 0.0) {
        g = normalize(q);
    } else if (q.x > q.y) {
        g = float2(1.0, 0.0);
    } else {
        g = float2(0.0, 1.0);
    }
    return g * s;
}

half4 main(float2 coord) {
    float2 hs = size * 0.5;
    float2 p = coord - hs;
    float r = min(radius, min(hs.x, hs.y));
    float sd = sdRoundRect(p, hs, r);
    if (sd > 1.0) { return half4(0.0); }
    float dist = -sd;
    float disp = 0.0;
    float tl = 0.0;
    if (band > 0.0 && dist < band) {
        tl = 1.0 - max(dist, 0.0) / band;
        float circ = 1.0 - sqrt(max(0.0, 1.0 - tl * tl));
        disp = amount * mix(tl * tl, circ, CIRC_MIX);
    }
    float2 g = gradRoundRect(p, hs, r);
    float2 base = hs + p / mag;
    float2 d = g * disp;
    half4 cg = content.eval(base - d);
    half4 o = cg;
    // Three-channel dispersion: R displaced least, G at the nominal displacement, B most. The
    // separation falls off linearly across the band (not with the t^2 displacement), so it stays
    // visible over the whole rim band rather than only the outer ~3 dp.
    if (caPx > 0.01 && tl > 0.0) {
        float2 sp = g * (0.5 * caPx * tl);
        half4 cr = content.eval(base - d + sp);
        half4 cb = content.eval(base - d - sp);
        o = half4(cr.r, cg.g, cb.b, max(cg.a, max(cr.a, cb.a)));
    }
    if (lift > 0.001) {
        // Clear-glass body: light content (bar tint, page background) is lifted towards white,
        // saturated / dark content (icons, labels) keeps its colour. Premultiplied.
        half a0 = o.a;
        half luma = dot(o.rgb, half3(0.299, 0.587, 0.114));
        half k = half(lift) * smoothstep(half(0.55) * a0, half(0.97) * a0, luma);
        o.rgb += (half3(a0) - o.rgb) * k;
        // Nothing behind the lens (overflow outside the bar, no backdrop): milky white glass.
        o += half4(1.0) * half(lift) * (1.0 - o.a);
        // Soft inner edge shading: the thickness of the drop.
        if (edgeW > 0.0) {
            float es = 1.0 - clamp(dist / edgeW, 0.0, 1.0);
            o.rgb *= half(1.0 - 0.085 * es * es);
        }
    }
    float aa = clamp(0.5 - sd, 0.0, 1.0);
    return o * half(aa);
}
"""
    }
}
