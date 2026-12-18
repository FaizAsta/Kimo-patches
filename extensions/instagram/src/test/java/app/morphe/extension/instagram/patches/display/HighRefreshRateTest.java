package app.morphe.extension.instagram.patches.display;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HighRefreshRateTest {
    private static final int WIDTH = 1080;
    private static final int HEIGHT = 2400;

    /** Modes that all share the screen's current resolution. */
    private static int pick(float... rates) {
        int[] widths = new int[rates.length];
        int[] heights = new int[rates.length];
        java.util.Arrays.fill(widths, WIDTH);
        java.util.Arrays.fill(heights, HEIGHT);
        return HighRefreshRate.pickMode(widths, heights, rates, WIDTH, HEIGHT, HighRefreshRate.TARGET_REFRESH_RATE);
    }

    @Test
    public void picksTheTargetRateWhenTheDisplayHasIt() {
        assertEquals(2, pick(60f, 90f, 120f));
        assertEquals(0, pick(120f, 90f, 60f));
        // Real panels report rates such as 119.996 rather than exactly 120.
        assertEquals(1, pick(60f, 119.996f));
    }

    @Test
    public void picksTheFastestRateWhenTheDisplayCannotReachTheTarget() {
        assertEquals(1, pick(60f, 90f));
        assertEquals(0, pick(90f, 60f));
        assertEquals(0, pick(60f));
    }

    @Test
    public void prefersTheTargetOverFasterModes() {
        assertEquals(1, pick(60f, 120f, 144f));
        assertEquals(1, pick(144f, 120f, 60f, 165f));
    }

    @Test
    public void takesTheNearestRateWhenTheTargetIsMissing() {
        assertEquals(1, pick(60f, 144f));
        assertEquals(0, pick(110f, 60f));
    }

    @Test
    public void aTieGoesToTheFasterMode() {
        assertEquals(1, pick(100f, 140f));
        assertEquals(0, pick(140f, 100f));
    }

    @Test
    public void neverSwitchesResolution() {
        int[] widths = {WIDTH, 1440, 1440};
        int[] heights = {HEIGHT, 3200, 3200};
        float[] rates = {60f, 120f, 60f};
        assertEquals(0, HighRefreshRate.pickMode(widths, heights, rates, WIDTH, HEIGHT, 120f));
        assertEquals(1, HighRefreshRate.pickMode(widths, heights, rates, 1440, 3200, 120f));
    }

    @Test
    public void requestsNothingWhenNoModeHasTheCurrentResolution() {
        int[] widths = {1440, 1440};
        int[] heights = {3200, 3200};
        float[] rates = {60f, 120f};
        assertEquals(-1, HighRefreshRate.pickMode(widths, heights, rates, WIDTH, HEIGHT, 120f));
        assertEquals(-1, HighRefreshRate.pickMode(new int[0], new int[0], new float[0], WIDTH, HEIGHT, 120f));
    }
}
