/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.instagram.misc.reels

import app.crimera.patches.instagram.misc.extension.hooks.instagramInitHook
import app.crimera.patches.instagram.misc.settings.settingsPatch
import app.crimera.patches.instagram.utils.Constants.COMPATIBILITY_INSTAGRAM
import app.crimera.patches.instagram.utils.Constants.PATCHES_DESCRIPTOR
import app.crimera.patches.instagram.utils.enableSettings
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.patch
import app.morphe.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.Opcode

private const val EXTENSION_CLASS = "$PATCHES_DESCRIPTOR/ReelsFollowButton;"

@Suppress("unused")
val hideReelsFollowButtonPatch =
    patch(
        name = "Hide Reels follow button",
        description = "Removes the follow button from the Reels author row.",
        default = true,
    ) {
        dependsOn(settingsPatch)
        compatibleWith(COMPATIBILITY_INSTAGRAM)

        execute {
            // The extension finds the button in the view tree of every activity window, so only the app start
            // needs a hook. The Reels screen is built from obfuscated classes, the view ids are what stays stable.
            instagramInitHook.fingerprint.method.apply {
                val superIndex = indexOfFirstInstructionOrThrow(Opcode.INVOKE_SUPER)
                addInstruction(
                    superIndex + 1,
                    "invoke-static/range {p0 .. p0}, $EXTENSION_CLASS->init(Landroid/app/Application;)V",
                )
            }

            enableSettings("hideReelsFollowButton")
        }
    }
