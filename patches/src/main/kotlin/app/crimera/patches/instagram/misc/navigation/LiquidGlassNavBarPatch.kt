/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.instagram.misc.navigation

import app.crimera.patches.instagram.misc.extension.hooks.instagramInitHook
import app.crimera.patches.instagram.misc.settings.settingsPatch
import app.crimera.patches.instagram.utils.Constants.COMPATIBILITY_INSTAGRAM
import app.crimera.patches.instagram.utils.Constants.PATCHES_DESCRIPTOR
import app.crimera.patches.instagram.utils.enableSettings
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.patch
import app.morphe.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.Opcode

private const val LIQUID_GLASS_NAV_BAR_CLASS = "$PATCHES_DESCRIPTOR/navigation/LiquidGlassNavBar;"

/**
 * The bar is found and restyled at run time (LiquidGlassNavBar looks for it in the view tree), so the only bytecode this
 * patch touches is Application.onCreate, to start that. If the bar is not found nothing changes.
 */
@Suppress("unused")
val liquidGlassNavBarPatch =
    patch(
        name = "Liquid glass navigation bar",
        description =
            "Makes the bottom navigation bar liquid glass: it blurs and bends what is behind it, with lit edges " +
                "(the glass engine of Aula control). The floating settings button on the profile and the + and heart " +
                "buttons of the home header become glass too, and so does the share sheet (its frame, search bar and " +
                "buttons). " +
                "Full effect on Android 13+, blur only on Android 12.",
        default = true,
    ) {
        dependsOn(settingsPatch)
        compatibleWith(COMPATIBILITY_INSTAGRAM)

        execute {
            instagramInitHook.fingerprint.method.apply {
                val superIndex = indexOfFirstInstructionOrThrow(Opcode.INVOKE_SUPER)

                addInstruction(
                    superIndex + 1,
                    "invoke-static/range {p0 .. p0}, $LIQUID_GLASS_NAV_BAR_CLASS->init(Landroid/content/Context;)V",
                )
            }

            enableSettings("liquidGlassNavBar")
        }
    }
