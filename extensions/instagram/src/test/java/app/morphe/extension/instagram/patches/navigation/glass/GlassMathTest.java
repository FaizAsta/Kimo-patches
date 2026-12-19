/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.navigation.glass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The expected numbers were produced by running lens() and diffuse() of Aula control's js/glass-engine27.js (Node), so a
 * change here that drifts from the original engine fails.
 */
public class GlassMathTest {
    private static final float EPS = 1e-5f;

    @Test
    public void lensCircleMatchesAula() {
        assertEquals(0.051500f, GlassMath.lens(0.00f, 2f), EPS);
        assertEquals(0.999749f, GlassMath.lens(0.10f, 2f), EPS);
        assertEquals(0.315371f, GlassMath.lens(0.50f, 2f), EPS);
        assertEquals(0.000000f, GlassMath.lens(1.00f, 2f), EPS);
    }

    @Test
    public void lensSquircleMatchesAula() {
        assertEquals(0.248312f, GlassMath.lens(0.00f, 4f), EPS);
        assertEquals(0.723652f, GlassMath.lens(0.10f, 4f), EPS);
        assertEquals(0.040506f, GlassMath.lens(0.50f, 4f), EPS);
        assertEquals(0.000000f, GlassMath.lens(1.00f, 4f), EPS);
    }

    @Test
    public void diffuseMatchesAula() {
        assertEquals(0.60f, GlassMath.diffuse(0f), EPS);
        assertEquals(4.28f, GlassMath.diffuse(2.5f), 0.01f);
        assertEquals(11.75f, GlassMath.diffuse(9f), EPS);
        assertEquals(18.00f, GlassMath.diffuse(20f), EPS); // capped
    }

    @Test
    public void rimAndEdgeLightAreOn() {
        // the glass must keep its lit edge: without it the bar is a flat tinted box (the old "simple transparent" look)
        assertTrue(GlassMath.RIM_K > 0f && GlassMath.RIM_K <= 1f);
        assertTrue(GlassMath.HIGHLIGHT > 0f && GlassMath.HIGHLIGHT <= 1f);
    }

    @Test
    public void seeThroughGlassLetsTheVideoShow() {
        assertTrue(GlassMath.HOLE_ALPHA > 0f && GlassMath.HOLE_ALPHA < 0.5f);
        assertTrue(GlassMath.HOLE_FROST >= 0f && GlassMath.HOLE_FROST <= 1f);
    }

    @Test
    public void sizesFollowAulaRules() {
        // a 56 dp high, 340 dp wide pill: pull 0.3 of the shorter side, bezel 14 (half the height is 28), rim 2.8
        assertEquals(16.8f, GlassMath.amountDp(340f, 56f), EPS);
        assertEquals(14f, GlassMath.bezelDp(340f, 56f), EPS);
        assertEquals(2.8f, GlassMath.rimWidthDp(340f, 56f), EPS);
        // a small control: the bezel can never be more than half of its shorter side
        assertEquals(10f, GlassMath.bezelDp(60f, 20f), EPS);
    }
}
