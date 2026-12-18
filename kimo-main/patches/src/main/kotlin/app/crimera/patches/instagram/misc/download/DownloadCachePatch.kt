/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.instagram.misc.download

import app.morphe.patcher.patch.patch

// Shared media cache hooks used by the "Save deleted messages" patch.
internal val downloadCachePatch = patch {
    dependsOn(instagramImageCachePatch, instagramVideoCachePatch)
}
