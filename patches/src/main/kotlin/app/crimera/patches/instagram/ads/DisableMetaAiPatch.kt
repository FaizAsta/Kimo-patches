/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.instagram.ads

import app.crimera.patches.instagram.misc.settings.settingsPatch
import app.crimera.patches.instagram.utils.Constants.COMPATIBILITY_INSTAGRAM
import app.crimera.patches.instagram.utils.addFlags
import app.crimera.patches.instagram.utils.enableSettings
import app.morphe.patcher.patch.patch

@Suppress("unused")
val disableMetaAiPatch =
    patch(
        name = "Disable Meta AI",
        description = "Disables Meta AI everywhere: search, chats, comments, Reels, sharing and AI creation tools.",
        default = true,
    ) {
        dependsOn(settingsPatch)
        compatibleWith(COMPATIBILITY_INSTAGRAM)

        execute {
            // Meta AI is switched off through Instagram's feature flags, so no app code needs fingerprinting.
            enableSettings("disableMetaAi")
            addFlags("metaAiFlags")
        }
    }
