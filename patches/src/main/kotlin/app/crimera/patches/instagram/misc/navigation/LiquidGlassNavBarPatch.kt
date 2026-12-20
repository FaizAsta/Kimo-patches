/*
 * Copyright (C) 2026 kimo
 *
 * The Liquid Glass hooks below are carried over from Melo's "Glass navigation bar" patch, which ported them from
 * southstar21-patches (https://github.com/southstar21dev/southstar21-patches).
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.instagram.misc.navigation

import app.crimera.patches.instagram.misc.extension.hooks.instagramInitHook
import app.crimera.patches.instagram.misc.settings.settingsPatch
import app.crimera.patches.instagram.utils.Constants.COMPATIBILITY_INSTAGRAM
import app.crimera.patches.instagram.utils.Constants.PATCHES_DESCRIPTOR
import app.crimera.patches.instagram.utils.enableSettings
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.morphe.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val GLASS_EXTENSION_CLASS = "$PATCHES_DESCRIPTOR/navigation/GlassNavigationBar;"

/**
 * The video player's "play in a SurfaceView" check (IgGrootPlayer).
 *
 * A SurfaceView is a separate layer: its pixels never pass through the view tree, so the glass cannot record them and
 * a playing video is a hole in what the glass looks at. That is why glass over a video used to turn see-through. When
 * Liquid glass is on, this check is redirected so Instagram plays the video in a TextureView instead, whose pixels are
 * part of the view tree and can be blurred and bent like everything else.
 *
 * If this fingerprint does not match a version of Instagram the patch still applies (see below): the bar, headers and
 * sheets are glass, only a playing video stays unblurred behind the glass.
 */
private object UseSurfaceViewFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    custom = { method, _ ->
        method.implementation?.instructions?.any { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? MethodReference)
                ?.name == "getEnforceTextureView"
        } == true
    },
)

/**
 * Meta/Instagram CDS DialogFragment bottom sheets ({@code FoaCdsContainer}, e.g. Account Switcher) run inside a
 * separate Dialog window outside {@code bottom_sheet_container}, so they need their own hook to get glass.
 */
private object IgCdsBottomSheetDialogFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Landroid/app/Dialog;",
    parameters = listOf("Landroid/os/Bundle;"),
    strings = listOf("onCreateDialog() is not supported for CDS full screen."),
)

/**
 * Almost all of this is found and restyled at run time, from the view tree, without bytecode hooks in Instagram's own
 * classes. The bytecode this patch touches is: Application.onCreate (to start watching activities), the video player's
 * SurfaceView check, and the CDS bottom sheet's onStart. The last two are optional: a fingerprint that does not match
 * is skipped, and nothing else changes.
 */
@Suppress("unused")
val liquidGlassNavBarPatch =
    patch(
        name = "Liquid glass navigation bar",
        description =
            "Makes the bottom bar a floating iOS 26 style Liquid Glass pill that blurs and bends what is behind it, " +
                "also over playing videos. Headers and their buttons, the share and comments sheets, other sheets and " +
                "dialogs, the DM thread, stories, Explore search and the media badges become glass too, and so do " +
                "Kimo's floating buttons. Full effect on Android 13+, blur only on Android 12.",
        default = true,
    ) {
        dependsOn(settingsPatch)
        compatibleWith(COMPATIBILITY_INSTAGRAM)

        execute {
            instagramInitHook.fingerprint.method.apply {
                val superIndex = indexOfFirstInstructionOrThrow(Opcode.INVOKE_SUPER)

                addInstruction(
                    superIndex + 1,
                    "invoke-static/range {p0 .. p0}, $GLASS_EXTENSION_CLASS->register(Landroid/content/Context;)V",
                )
            }

            enableSettings("liquidGlassNavBar")

            // Video: play in a TextureView while glass is on, so the glass has pixels to blur.
            runCatching { UseSurfaceViewFingerprint.method }.getOrNull()?.apply {
                val returns =
                    instructions.withIndex()
                        .filter { it.value.opcode == Opcode.RETURN }
                        .map { it.index }
                if (returns.isNotEmpty()) {
                    returns.asReversed().forEach { index ->
                        val register = (instructions[index] as OneRegisterInstruction).registerA
                        replaceInstruction(
                            index,
                            "invoke-static { v$register }, $GLASS_EXTENSION_CLASS->useSurfaceView(Z)Z",
                        )
                        addInstructions(
                            index + 1,
                            """
                                move-result v$register
                                return v$register
                            """.trimIndent(),
                        )
                    }
                }
            }

            // Account Switcher and the other CDS sheets live in their own Dialog window.
            runCatching { IgCdsBottomSheetDialogFingerprint.classDefOrNull }.getOrNull()?.let { cdsClass ->
                mutableClassDefBy(cdsClass.type).methods
                    .firstOrNull { it.name == "onStart" && it.parameters.isEmpty() && it.returnType == "V" }
                    ?.apply {
                        val returns =
                            instructions.withIndex()
                                .filter { it.value.opcode == Opcode.RETURN_VOID }
                                .map { it.index }
                        returns.asReversed().forEach { index ->
                            addInstructions(
                                index,
                                "invoke-static { p0 }, $GLASS_EXTENSION_CLASS->onCdsBottomSheetStart(Ljava/lang/Object;)V",
                            )
                        }
                    }
            }
        }
    }
