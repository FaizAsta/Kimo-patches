/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.navigation.glass;

/**
 * Which children of a view group are painted before another one.
 *
 * Android does not paint the children of a group in the order of their index. It sorts them by Z (elevation plus
 * translationZ), and children with the same Z keep their order. A child with a lower index but a higher Z is painted on
 * top of the view, not under it. The glass has to record what is under it, so it has to follow the same rule: Instagram's
 * player layer can sit later in the child list than the bar and still be painted under it, and a plain "index is lower"
 * test never records that video.
 *
 * It has no Android imports on purpose, so it can be tested on the JVM.
 */
public final class DrawOrder {
    private DrawOrder() {
    }

    /** True if a child with this Z and index is painted before (under) the branch with the given Z and index. */
    public static boolean before(float z, int index, float branchZ, int branchIndex) {
        if (z < branchZ) return true;
        return z == branchZ && index < branchIndex;
    }
}
