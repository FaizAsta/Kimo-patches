/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.navigation.glass;

/**
 * The glass of the nav bar as an AGSL shader (Android 13+).
 *
 * It is the "iOS 27" engine of Aula control (js/glass-engine27.js, on top of the shade() function of js/glass-gpu.js)
 * moved from GLSL to AGSL. What is the same:
 *
 *  - Lensing. The rim is a convex lens that bends the picture by Snell's law (lens() = GlassMath.lens, circle edge).
 *    The picture is read from further in at the rim, with a small fixed colour spread (red pulled a little further than blue).
 *  - Rim colours. The picture's own colours along the edge, richer and brighter, strongest where the edge faces the light.
 *  - Bevel. The side of the rim that faces the light (top left) is lit, the far side shaded.
 *  - Darkened edge. A thin shade just inside the rim all the way round.
 *  - Highlights. A crisp line a pixel inside the rim on the lit edges, a fainter one on the far side, and a soft glow.
 *
 * What is different on purpose:
 *
 *  - The frost is not read from three pre-blurred copies (RIM_MID / RIM_WIDE in glass-gpu.js). The blur is one RenderEffect
 *    blur that runs before this shader, so the rim reads the same blur as the rest of the glass.
 *  - Aula's tint is plain CSS above the canvas. Here it is mixed in before the darkened edge and the highlights, so the
 *    highlights are not dimmed by it.
 *  - Only the circle edge and a plain rounded box are drawn (no squircle, no corner exponent, no colour fringe setting).
 *
 * Units: everything the shader gets is in px of the recorded backdrop, except the rim sizes (dp, with uDpr to convert).
 */
public final class LiquidGlassShader {
    private LiquidGlassShader() {
    }

    public static final String CONTENT = "content";

    public static final String AGSL = """
            uniform shader content;
            uniform float2 uSize;     // px: the glass box (and the recorded backdrop)
            uniform float uRadius;    // px: corner radius
            uniform float uBezel;     // px: how deep the bend reaches
            uniform float uAmount;    // px: how far the rim pulls the picture
            uniform float uRimW;      // dp: how deep the rim colours reach (already times uRimK)
            uniform float uRimK;      // the Rim setting: thickness of the white rim, 1 = 100%, 0 = none
            uniform float uDpr;       // px per dp
            uniform float uDark;      // the darkened edge (0.3 dark theme, 0.22 light)
            uniform float uHi;        // the highlights (1)
            uniform float uSat;       // saturation of what is behind the glass
            uniform float4 uTint;     // rgb + how much of it

            const float IOR = 1.5;
            const float KH = 1.2;
            const float FADE = 1.5;
            const float PEAK = 0.2135;      // strongest raw move of the circle edge
            const float DISP = 0.07;        // fixed colour spread of the lens, as a share of its pull
            const float2 LIGHT = float2(-0.62226, -0.78282); // towards the light, top left (x right, y down)
            const float3 LUM = float3(0.2126, 0.7152, 0.0722);
            const float RIM_SAT = 1.5;
            const float RIM_GAIN = 2.2;
            const float RIM_LIFT = 0.12;
            const float RIM_FLOOR = 0.2;
            const float BEVEL = 0.14;
            const float REACH_DP = 8.0;
            const float HOLE_ALPHA = 0.55;  // how much of a tint-only glass covers what is really behind it

            float lens(float t) {
              float u = 1.0 - clamp(t, 0.0, 1.0);
              float q = max(1.0 - u * u, 0.0001);
              float h = sqrt(q);
              float s = u * pow(q, -0.5);
              float t1 = atan(s * KH);
              float t2 = asin(sin(t1) / IOR);
              return h * tan(t1 - t2) * pow(u, FADE) / PEAK;
            }

            // x y z: the colour behind the glass, w: how much of it was recorded (0 = a hole, 1 = all of it).
            // A video that is not in the recording (a surface that has no copy yet) is a hole. A hole gets the tint
            // as its colour and a see-through glass, so the real video shows through instead of a solid dark bar.
            float4 backdrop(float2 p) {
              half4 s = content.eval(clamp(p, float2(0.5), uSize - 0.5));
              float a = clamp(float(s.a), 0.0, 1.0);
              float3 c = uTint.rgb;
              if (a > 0.004) c = clamp(float3(s.rgb) / a, 0.0, 1.0);
              c = mix(float3(dot(c, LUM)), c, uSat);
              return float4(c, a);
            }

            float4 shade(float2 p, float2 centre, float depth, float2 n) {
              float dpx = max(depth, 0.0);
              float dpt = dpx / uDpr;
              float t = dpx / uBezel;
              float dl = dot(n, LIGHT);
              float slope = 0.0;
              float prof = 0.0;
              if (t < 1.0) {
                prof = lens(t);
                float ta = max(t - 0.02, 0.0);
                float tb = min(t + 0.02, 1.0);
                float dprof = (lens(tb) - lens(ta)) / (tb - ta);
                slope = abs(uAmount * dprof / uBezel);
              }
              float3 o;
              float cover;
              if (prof <= 0.0) {
                float4 b0 = backdrop(p);
                o = b0.rgb;
                cover = b0.a;
              } else {
                float2 d = -uAmount * prof * n;   // look from further in: the rim bends the picture inwards
                float4 bR = backdrop(p + d * (1.0 + DISP));
                float4 bG = backdrop(p + d);
                float4 bB = backdrop(p + d * (1.0 - DISP));
                o = float3(bR.r, bG.g, bB.b);
                cover = bG.a;
              }
              // the colours of the rim: the picture's own colours along the edge, richer and brighter
              float tt = clamp(1.0 - (dpt - 0.5) / max(uRimW, 0.001), 0.0, 1.0);
              float fade = tt * tt * (3.0 - 2.0 * tt);
              float lit = pow(max(dl, 0.0), 1.3);
              float back = 0.7 * pow(max(-dl, 0.0), 1.3);
              float mask = step(0.001, uRimK) * fade * min(1.0, RIM_FLOOR + lit + back);
              if (mask > 0.0) {
                float3 rc = clamp(mix(float3(dot(o, LUM)), o, RIM_SAT) * RIM_GAIN + RIM_LIFT, 0.0, 1.0);
                o = mix(o, rc, mask * 0.85);
              }
              // the bevel: the side that faces the light is lit, the far side shaded
              if (t < 1.0) o *= 1.0 + BEVEL * (slope / (1.0 + slope)) * dl * (1.0 - t);
              // the tint, under the edge and the highlights
              o = mix(o, uTint.rgb, uTint.a);
              // the darkened edge
              float ring = exp(-dpt / 1.25);
              float away = 0.7 + 0.3 * clamp(0.5 - 0.5 * dl, 0.0, 1.0);
              o *= 1.0 - uDark * ring * away;
              // the highlights: a crisp line just inside the rim, a fainter one on the far side, and a soft glow
              float sl = pow(max(dl, 0.0), 2.0) + 0.55 * pow(max(-dl, 0.0), 2.0) + 0.1;
              float rk = max(uRimK, 0.001);
              float line = step(0.001, uRimK) * exp(-pow((dpt / rk - 0.85) / 0.55, 2.0));
              float glow = step(0.001, uRimK) * exp(-dpt / (rk * 3.2));
              o = mix(o, float3(1.0), clamp(line * sl * 0.9 * uHi, 0.0, 1.0));
              o += (float3(1.0) - o) * clamp(glow * sl * 0.16 * uHi, 0.0, 1.0);
              return float4(o, cover);
            }

            half4 main(float2 fragCoord) {
              float2 hs = 0.5 * uSize;
              float2 p = fragCoord - hs;
              float r = min(uRadius, min(hs.x, hs.y));
              float2 q = abs(p) - (hs - r);
              float2 sg = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
              float sdf;
              float2 n;
              if (q.x > 0.0 && q.y > 0.0) {
                float len = length(q);
                sdf = len - r;
                n = sg * q / len;
              } else if (q.x > q.y) {
                sdf = q.x - r;
                n = float2(sg.x, 0.0);
              } else {
                sdf = q.y - r;
                n = float2(0.0, sg.y);
              }
              float cov = clamp(0.5 - sdf, 0.0, 1.0);
              if (cov <= 0.0) return half4(0.0);
              float depth = -sdf;
              float reach = max(uBezel, max(uRimW + 0.5, REACH_DP) * uDpr * max(uRimK, 1.0));
              float3 o;
              float cover;
              if (depth > reach) {
                float4 b = backdrop(fragCoord);
                o = mix(b.rgb, uTint.rgb, uTint.a);
                cover = b.a;
              } else {
                float4 sh = shade(fragCoord, hs, depth, n);
                o = sh.rgb;
                cover = sh.a;
              }
              o = clamp(o, 0.0, 1.0);
              // Where the backdrop is all there the glass is solid (as before). Where it is missing the glass is only
              // a tint, so what is really behind it (a playing video) shows through.
              float alpha = cov * mix(HOLE_ALPHA, 1.0, cover);
              return half4(half3(o * alpha), half(alpha));
            }
            """;
}
