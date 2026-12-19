/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.instagram.misc.display

import app.crimera.patches.instagram.misc.settings.settingsPatch
import app.crimera.patches.instagram.utils.Constants.COMPATIBILITY_INSTAGRAM
import app.crimera.patches.instagram.utils.addFlags
import app.crimera.patches.instagram.utils.enableSettings
import app.morphe.patcher.patch.patch

@Suppress("unused")
val maxMediaQualityPatch =
    patch(
        name = "Max media quality",
        description = "Plays video and loads photos at the highest resolution and quality Instagram offers, and uploads and sends media at higher quality.",
        default = true,
    ) {
        dependsOn(settingsPatch)
        compatibleWith(COMPATIBILITY_INSTAGRAM)

        execute {
            // The limits are set by Instagram's feature flags, so no app code needs fingerprinting.
            enableSettings("maxMediaQuality")
            addFlags("mediaQualityFlags")
        }
    }
