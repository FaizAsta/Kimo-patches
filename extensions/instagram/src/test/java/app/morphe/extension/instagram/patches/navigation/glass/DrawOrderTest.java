/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.navigation.glass;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DrawOrderTest {
    @Test
    public void sameZFollowsTheIndex() {
        assertTrue(DrawOrder.before(0f, 0, 0f, 3));
        assertFalse(DrawOrder.before(0f, 5, 0f, 3));
        assertFalse(DrawOrder.before(0f, 3, 0f, 3));
    }

    @Test
    public void aLowerZIsUnderEvenWithAHigherIndex() {
        // a player layer after the bar in the child list but lower in Z is still painted under the bar
        assertTrue(DrawOrder.before(0f, 9, 8f, 1));
    }

    @Test
    public void aHigherZIsOverEvenWithALowerIndex() {
        // a sibling before the bar in the child list but higher in Z is painted over it, so it is not behind the glass
        assertFalse(DrawOrder.before(12f, 0, 8f, 1));
    }
}
