/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.navigation.glass;

/**
 * The numbers behind the liquid glass nav bar. This is a straight port of the "iOS 27" glass engine of
 * Aula control (js/glass-engine27.js and the sizing rules of js/glass.js). It has no Android imports on purpose,
 * so the same numbers can be checked against the original JavaScript.
 *
 * All sizes here are in dp unless the name says px.
 */
public final class GlassMath {
    private GlassMath() {
    }

    /** Index of refraction of the glass. */
    public static final float IOR = 1.5f;
    /** Thickness of the glass as a multiple of the bezel width: how steep the rim is. */
    public static final float KH = 1.2f;
    /** The bend is faded out towards the end of the bezel, so it is gone before the inside of a corner. */
    public static final float FADE = 1.5f;
    /** Largest value of the raw lens profile for the circle edge (curve 2), so lens() tops out at 1. */
    public static final float PEAK_CIRCLE = 0.2135f;
    /** Same for the squircle edge (curve 4). */
    public static final float PEAK_SQUIRCLE = 0.4495f;

    /** Settings > Theme > Liquid glass defaults in Aula: Blur 2.5, Edge width 14, Refraction 60. */
    public static final float DEFAULT_BLUR_DP = 2.5f;
    public static final float DEFAULT_BEZEL_DP = 14f;
    public static final float DEFAULT_AMOUNT_DP = 60f;
    /** The strongest pull of a surface, as a share of its shorter side (js/glass.js REACH). */
    public static final float REACH = 0.3f;
    /**
     * Aula's "Rim" setting as a share (1 = 100%, Aula's default; 0 = no white rim). It is the thickness of the white rim:
     * how deep the rim colours reach, and where the crisp line and the soft glow sit and how wide they are.
     * 0.7 is a little thinner than Aula's, so the lit edge reads as a fine line of light and not as an outline.
     */
    public static final float RIM_K = 0.7f;
    /** How strong the white light on the edge is (the crisp line and the glow), 0 = none, 1 = Aula's full strength. */
    public static final float HIGHLIGHT = 0.6f;
    /** A soft light from the top across the body of the glass, 0 = none. Gives depth when there is nothing behind to bend. */
    public static final float SHEEN = 0.07f;
    /**
     * How much a see-through glass covers what is really behind it (a video that could not be recorded). Lower: more of
     * the video shows through. The old value was 0.55, which looked like a flat dark bar.
     */
    public static final float HOLE_ALPHA = 0.32f;
    /** How far a see-through glass is lifted from the dark tint towards a light frost, 0 = plain tint. */
    public static final float HOLE_FROST = 0.15f;

    /** The widest frost any surface gets (glass-engine27.js LIMIT_BLUR). */
    public static final float LIMIT_BLUR_DP = 18f;

    /**
     * How far the lens moves what you see at depth t (0 on the rim, 1 where the bezel ends), as a share of its
     * strongest move. Snell's law on a convex bezel; curve is the edge shape (2 circle, 4 squircle).
     */
    public static float lens(float t, float curve) {
        double n = curve < 3f ? 2.0 : 4.0;
        double u = 1.0 - Math.min(1.0, Math.max(0.0, t));
        double q = Math.max(1.0 - Math.pow(u, n), 0.0001);
        double h = Math.pow(q, 1.0 / n);
        double s = Math.pow(u, n - 1.0) * Math.pow(q, 1.0 / n - 1.0);
        double t1 = Math.atan(s * KH);
        double t2 = Math.asin(Math.sin(t1) / IOR);
        double peak = n < 3.0 ? PEAK_CIRCLE : PEAK_SQUIRCLE;
        return (float) (h * Math.tan(t1 - t2) * Math.pow(u, FADE) / peak);
    }

    /** The blur behind a surface: the Blur setting, a touch wider, with a little diffusion even at 0. */
    public static float diffuse(float blur) {
        float b = Float.isNaN(blur) || Float.isInfinite(blur) ? 0f : Math.max(0f, blur);
        float out = b * 1.15f + (b > 0f ? 1.4f : 0.6f);
        return Math.round(Math.min(LIMIT_BLUR_DP, out) * 100f) / 100f;
    }

    /** How strongly the rim pulls the picture, in dp (js/glass.js: min(Refraction, side * REACH)). */
    public static float amountDp(float widthDp, float heightDp) {
        float side = Math.min(widthDp, heightDp);
        return Math.min(DEFAULT_AMOUNT_DP, side * REACH);
    }

    /** How deep the bend reaches, in dp (js/glass.js: min(Edge width, shorter side / 2)). */
    public static float bezelDp(float widthDp, float heightDp) {
        return Math.min(DEFAULT_BEZEL_DP, Math.min(widthDp, heightDp) / 2f);
    }

    /** How deep the rim reflection reaches in from the edge, in dp: 5% of the shorter side, between 2 and 3. */
    public static float rimWidthDp(float widthDp, float heightDp) {
        float side = Math.min(widthDp, heightDp);
        return Math.min(3f, Math.max(2f, side * 0.05f));
    }
}
