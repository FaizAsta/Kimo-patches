/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.instagram.misc.settings

import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.packageMetadata
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.patch
import app.morphe.util.ResourceGroup
import app.morphe.util.copyResources
import org.w3c.dom.Element

val settingsResourcePatch =
    patch(
        description = "Settings resource patch.",
    ) {
        execute {
            // Add kimo settings to the launcher icon long-press shortcuts
            document("res/xml/shortcuts.xml").use {
                val existing = it.getElementsByTagName("shortcut")
                for (index in 0 until existing.length) {
                    val sc = existing.item(index) as? Element ?: continue
                    if (sc.getAttribute("android:shortcutId") == "kimo_settings") return@use
                }

                val kimoExtra =
                    it.createElement("extra").apply {
                        setAttribute("android:name", "kimo")
                        setAttribute("android:value", "true")
                    }
                val launchTypeExtra =
                    it.createElement("extra").apply {
                        setAttribute("android:name", "kimo_launch_type")
                        setAttribute("android:value", "settings")
                    }
                val shortcutExtra =
                    it.createElement("extra").apply {
                        setAttribute("android:name", "shortcut")
                        setAttribute("android:value", "settings")
                    }
                val intentElement =
                    it.createElement("intent").apply {
                        setAttribute("android:targetPackage", packageMetadata.packageName)
                        setAttribute("android:action", "android.intent.action.VIEW")
                        setAttribute("android:targetClass", "com.instagram.modal.ModalActivity")
                        appendChild(kimoExtra)
                        appendChild(launchTypeExtra)
                        appendChild(shortcutExtra)
                    }
                val shortcutElement =
                    it.createElement("shortcut").apply {
                        setAttribute("android:icon", "@drawable/kimo_settings_shortcut_icon")
                        setAttribute("android:enabled", "true")
                        setAttribute("android:shortcutId", "kimo_settings")
                        setAttribute("android:shortcutShortLabel", "@string/kimo_title_settings")
                        setAttribute("android:shortcutLongLabel", "@string/kimo_title_settings")
                        appendChild(intentElement)
                    }
                it.documentElement.insertBefore(shortcutElement, it.documentElement.firstChild)
            }

            copyResources(
                "instagram/settings",
                ResourceGroup(
                    "drawable",
                    "kimo_settings_shortcut_icon.xml",
                    "kimo_settings_shortcut_foreground.xml",
                    "kimo_ghost_icon.xml",
                ),
                ResourceGroup("color", "kimo_settings_shortcut_gradient.xml"),
                ResourceGroup(
                    "raw",
                    "kimo_tabler_icons_license.txt",
                ),
            )
        }
    }
