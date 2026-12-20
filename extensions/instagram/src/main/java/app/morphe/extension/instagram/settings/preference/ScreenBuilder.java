/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */


package app.morphe.extension.instagram.settings.preference;

import static app.morphe.extension.instagram.utils.IgStr.str;

import android.content.Context;
import android.preference.PreferenceScreen;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import java.util.TreeMap;
import java.util.Map;
import java.util.List;
import app.morphe.extension.instagram.patches.devFlags.Flag;
import app.morphe.extension.instagram.patches.devFlags.RecommendedFlags;


import app.morphe.extension.crimera.legacydownloader.StorageUtils;
import app.morphe.extension.crimera.sharedPreference.SharedPref;
import app.morphe.extension.instagram.patches.Links;
import app.morphe.extension.instagram.patches.customise.font.FontStorage;
import app.morphe.extension.instagram.patches.focusLock.FocusLock;
import app.morphe.extension.instagram.patches.focusLock.FocusLockTargets;
import app.morphe.extension.instagram.settings.SettingsStatus;
import app.morphe.extension.instagram.settings.BooleanSetting;
import app.morphe.extension.instagram.settings.Settings;
import app.morphe.extension.instagram.settings.preference.fragments.FragmentHook;
import app.morphe.extension.instagram.settings.preference.widgets.*;
import app.morphe.extension.shared.Utils;
import app.morphe.extension.instagram.utils.Pref;
import app.morphe.extension.instagram.constants.Constants;
import app.morphe.extension.instagram.theme.MaterialYouTheme;

public class ScreenBuilder {
    private final Context context;
    private final PreferenceScreen screen;
    private final Helper helper;
    // The "Experimental" glass group is collapsed on screen, but the settings search has to find what is in it.
    private boolean forSearch;

    public ScreenBuilder(Context context, PreferenceScreen screen, Helper helper) {
        this.context = context;
        this.screen = screen;
        this.helper = helper;
    }

    public void buildFragment(String fragmentName) {
        if (Constants.KIMO_FRAGMENT_SETTINGS.equals(fragmentName)) {
            buildSettingsPage();
        } else if (Constants.KIMO_FRAGMENT_ADS.equals(fragmentName)) {
            buildAdsSection();
        } else if (Constants.KIMO_FRAGMENT_GHOST.equals(fragmentName)) {
            ghostSection();
        } else if (Constants.KIMO_FRAGMENT_STORY.equals(fragmentName)) {
            storySection();
        } else if (Constants.KIMO_FRAGMENT_LINKS.equals(fragmentName)) {
            linksSection();
        } else if (Constants.KIMO_FRAGMENT_DISTRACTION_FREE.equals(fragmentName)) {
            distractionFreeSection();
        } else if (Constants.KIMO_FRAGMENT_APPEARANCE.equals(fragmentName)) {
            buildAppearanceSection();
        } else if (Constants.KIMO_FRAGMENT_PROFILE.equals(fragmentName)) {
            buildProfileSection();
        } else if (Constants.KIMO_FRAGMENT_POSTS.equals(fragmentName)) {
            buildPostsSection();
        } else if (Constants.KIMO_FRAGMENT_REELS.equals(fragmentName)) {
            buildReelsSection();
        } else if (Constants.KIMO_FRAGMENT_DOWNLOAD_MEDIA.equals(fragmentName)) {
            buildDownloadSection();
        } else if (Constants.KIMO_FRAGMENT_NAV_BTNS.equals(fragmentName)) {
            buildNavigationSection();
        } else if (Constants.KIMO_FRAGMENT_DEV_OPTIONS.equals(fragmentName)) {
            buildDeveloperSection();
        } else if (Constants.KIMO_FRAGMENT_ABOUT.equals(fragmentName)) {
            aboutSection(SettingsStatus.FLAGS);
        } else if (Constants.KIMO_FRAGMENT_ACTION_BAR.equals(fragmentName)) {
            buildActionBarSection();
        } else if (Constants.KIMO_FRAGMENT_DM.equals(fragmentName)) {
            dmSection();
        } else if (Constants.KIMO_FRAGMENT_FILTER_CONTENT.equals(fragmentName)) {
            filterContentSection();
        } else if (RecommendedFlagsScreen.isFlagsScreen(fragmentName)) {
            RecommendedFlagsScreen.build(context, screen, fragmentName, false, RecommendedFlags.getFlags(false));
        } else if (Constants.KIMO_FRAGMENT_FOCUS_LOCK.equals(fragmentName)) {
            buildFocusLockSection();
        } else if (Constants.KIMO_FRAGMENT_INSTANTS.equals(fragmentName)) {
            buildInstantsSection();
        } else if (Constants.KIMO_FRAGMENT_FONT.equals(fragmentName)) {
            buildFontSection();
        } else if (Constants.KIMO_FRAGMENT_LIQUID_GLASS.equals(fragmentName)) {
            buildGlassNavigationBarSection();
        }
    }

    public void buildFragmentForSearch(String fragmentName, List<Flag> flags) {
        forSearch = true;
        try {
            if (RecommendedFlagsScreen.isFlagsScreen(fragmentName)) {
                RecommendedFlagsScreen.build(context, screen, fragmentName, true, flags);
            } else {
                buildFragment(fragmentName);
            }
        } finally {
            forSearch = false;
        }
    }

    public void buildGlassNavigationBarSection() {
        if (!SettingsStatus.liquidGlassNavBar) return;

        PreferenceCategory behavior = addCategory(str("kimo_glass_cat_behavior"));
        addPreference(behavior, helper.switchPreference(
                str("kimo_glass_solid"),
                str("kimo_glass_solid_desc"),
                Settings.GLASS_SOLID
        ));
        addPreference(behavior, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_style"),
                        str("kimo_glass_style_desc"),
                        Settings.GLASS_SOUTHSTAR21_STYLE
                ),
                () -> !SharedPref.getBooleanPref(Settings.GLASS_SOLID)
        ));
        addPreference(behavior, helper.switchPreference(
                str("kimo_glass_extend_content"),
                str("kimo_glass_extend_content_desc"),
                Settings.GLASS_EXTEND_CONTENT
        ));
        addPreference(behavior, helper.switchPreference(
                str("kimo_glass_shrink_on_scroll"),
                str("kimo_glass_shrink_on_scroll_desc"),
                Settings.GLASS_SHRINK_ON_SCROLL
        ));
        addPreference(behavior, helper.switchPreference(
                str("kimo_glass_switch_after_glide"),
                str("kimo_glass_switch_after_glide_desc"),
                Settings.GLASS_SWITCH_AFTER_GLIDE
        ));
        addPreference(behavior, helper.switchPreference(
                str("kimo_glass_haptics"),
                str("kimo_glass_haptics_desc"),
                Settings.GLASS_HAPTICS
        ));
        addPreference(behavior, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_blur_videos"),
                        str("kimo_glass_blur_videos_desc"),
                        Settings.GLASS_BLUR_VIDEOS
                ),
                () -> !SharedPref.getBooleanPref(Settings.GLASS_SOLID)
        ));
        addPreference(behavior, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_bottom_blur"),
                        str("kimo_glass_bottom_blur_desc"),
                        Settings.GLASS_BOTTOM_BLUR
                ),
                () -> !SharedPref.getBooleanPref(Settings.GLASS_SOLID)
        ));

        PreferenceCategory effects = addCategory(str("kimo_glass_cat_effects"));
        addPreference(effects, helper.switchPreference(
                str("kimo_glass_effects"),
                str("kimo_glass_effects_desc"),
                Settings.GLASS_EFFECTS
        ));
        addPreference(effects, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_header_blur"),
                        str("kimo_glass_header_blur_desc"),
                        Settings.GLASS_HEADER_BLUR
                ),
                () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
        ));
        addPreference(effects, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_header_buttons"),
                        str("kimo_glass_header_buttons_desc"),
                        Settings.GLASS_HEADER_BUTTONS
                ),
                () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                        && SharedPref.getBooleanPref(Settings.GLASS_HEADER_BLUR)
        ));
        addPreference(effects, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_white_header_title"),
                        str("kimo_glass_white_header_title_desc"),
                        Settings.GLASS_WHITE_HEADER_TITLE
                ),
                () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                        && SharedPref.getBooleanPref(Settings.GLASS_HEADER_BLUR)
        ));
        addPreference(effects, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_share_menu"),
                        str("kimo_glass_share_menu_desc"),
                        Settings.GLASS_SHARE_MENU
                ),
                () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
        ));
        addPreference(effects, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_share_buttons"),
                        str("kimo_glass_share_buttons_desc"),
                        Settings.GLASS_SHARE_BUTTONS
                ),
                () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                        && SharedPref.getBooleanPref(Settings.GLASS_SHARE_MENU)
        ));
        addPreference(effects, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_comments"),
                        str("kimo_glass_comments_desc"),
                        Settings.GLASS_COMMENTS
                ),
                () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
        ));
        addPreference(effects, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_comments_field"),
                        str("kimo_glass_comments_field_desc"),
                        Settings.GLASS_COMMENTS_FIELD
                ),
                () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                        && SharedPref.getBooleanPref(Settings.GLASS_COMMENTS)
        ));
        Preference[] experimentalPrefs = new Preference[]{
                helper.availableWhen(
                        helper.switchPreference(
                                str("kimo_glass_other_sheets"),
                                str("kimo_glass_other_sheets_desc"),
                                Settings.GLASS_OTHER_SHEETS
                        ),
                        () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                ),
                helper.availableWhen(
                        helper.switchPreference(
                                str("kimo_glass_modal_sheets"),
                                str("kimo_glass_modal_sheets_desc"),
                                Settings.GLASS_MODAL_SHEETS
                        ),
                        () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                                && (SharedPref.getBooleanPref(Settings.GLASS_SHARE_MENU)
                                || SharedPref.getBooleanPref(Settings.GLASS_COMMENTS)
                                || SharedPref.getBooleanPref(Settings.GLASS_OTHER_SHEETS))
                ),
                helper.availableWhen(
                        helper.switchPreference(
                                str("kimo_glass_explore_search"),
                                str("kimo_glass_explore_search_desc"),
                                Settings.GLASS_EXPLORE_SEARCH
                        ),
                        () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                ),
                helper.availableWhen(
                        helper.switchPreference(
                                str("kimo_glass_extra_headers"),
                                str("kimo_glass_extra_headers_desc"),
                                Settings.GLASS_EXTRA_HEADERS
                        ),
                        () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                ),
                helper.availableWhen(
                        helper.switchPreference(
                                str("kimo_glass_dm_thread"),
                                str("kimo_glass_dm_thread_desc"),
                                Settings.GLASS_DM_THREAD
                        ),
                        () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                ),
                helper.availableWhen(
                        helper.switchPreference(
                                str("kimo_glass_story_bar"),
                                str("kimo_glass_story_bar_desc"),
                                Settings.GLASS_STORY_BAR
                        ),
                        () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                ),
                helper.availableWhen(
                        helper.switchPreference(
                                str("kimo_glass_feed_pills"),
                                str("kimo_glass_feed_pills_desc"),
                                Settings.GLASS_FEED_PILLS
                        ),
                        () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                ),
                helper.availableWhen(
                        helper.switchPreference(
                                str("kimo_glass_ambient_light"),
                                str("kimo_glass_ambient_light_desc"),
                                Settings.GLASS_AMBIENT_LIGHT
                        ),
                        () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
                                && (SharedPref.getBooleanPref(Settings.GLASS_COMMENTS)
                                || SharedPref.getBooleanPref(Settings.GLASS_SHARE_MENU))
                )
        };

        if (forSearch) {
            for (Preference p : experimentalPrefs) addPreference(effects, p);
        } else {
            final boolean[] expanded = {false};
            Preference expToggle = helper.buttonPreference(
                    "▸ " + str("kimo_glass_experimental_toggle"),
                    str("kimo_glass_experimental_expand"),
                    "kimo_glass_experimental_toggle"
            );
            expToggle.setOnPreferenceClickListener(pref -> {
                expanded[0] = !expanded[0];
                pref.setTitle((expanded[0] ? "▾ " : "▸ ") + str("kimo_glass_experimental_toggle"));
                pref.setSummary(str(expanded[0] ? "kimo_glass_experimental_collapse" : "kimo_glass_experimental_expand"));
                for (Preference child : experimentalPrefs) {
                    if (expanded[0]) effects.addPreference(child);
                    else effects.removePreference(child);
                }
                helper.updateDependencies(screen);
                return true;
            });
            addPreference(effects, helper.availableWhen(
                    expToggle,
                    () -> SharedPref.getBooleanPref(Settings.GLASS_EFFECTS)
            ));
        }

        PreferenceCategory look = addCategory(str("kimo_glass_cat_look"));
        addPreference(look, helper.availableWhen(
                helper.listPreference(
                        str("kimo_glass_blur_radius"),
                        str("kimo_glass_blur_radius_desc"),
                        Settings.GLASS_BLUR_RADIUS
                ),
                () -> !SharedPref.getBooleanPref(Settings.GLASS_SOLID)
        ));
        addPreference(look, helper.availableWhen(
                helper.listPreference(
                        str("kimo_glass_refraction"),
                        str("kimo_glass_refraction_desc"),
                        Settings.GLASS_REFRACTION
                ),
                () -> !SharedPref.getBooleanPref(Settings.GLASS_SOLID)
        ));
        addPreference(look, helper.availableWhen(
                helper.listPreference(
                        str("kimo_glass_opacity"),
                        str("kimo_glass_opacity_desc"),
                        Settings.GLASS_OPACITY
                ),
                () -> !SharedPref.getBooleanPref(Settings.GLASS_SOLID)
        ));
        addPreference(look, helper.listPreference(
                str("kimo_glass_tint"),
                str("kimo_glass_tint_desc"),
                Settings.GLASS_TINT
        ));
        addPreference(look, helper.availableWhen(
                helper.switchPreference(
                        str("kimo_glass_tilt_light"),
                        str("kimo_glass_tilt_light_desc"),
                        Settings.GLASS_TILT_LIGHT
                ),
                () -> !SharedPref.getBooleanPref(Settings.GLASS_SOLID)
        ));
        addPreference(look, helper.listPreference(
                str("kimo_glass_height"),
                str("kimo_glass_height_desc"),
                Settings.GLASS_PILL_HEIGHT
        ));
        addPreference(look, helper.listPreference(
                str("kimo_glass_side_margin"),
                str("kimo_glass_side_margin_desc"),
                Settings.GLASS_SIDE_MARGIN
        ));
        addPreference(look, helper.listPreference(
                str("kimo_glass_roundness"),
                str("kimo_glass_roundness_desc"),
                Settings.GLASS_ROUNDNESS
        ));
    }

    private void addPreference(Preference pref) {
        addPreference(null, pref);
    }

    private void addPreference(PreferenceCategory category, Preference pref) {
        if (category != null) {
            category.addPreference(pref);
        } else {
            screen.addPreference(pref);
        }
    }

    private PreferenceCategory addCategory(String title) {
        CategoryPref preferenceCategory = new CategoryPref(context);
        preferenceCategory.setFirstCategory(screen.getPreferenceCount() == 0);
        preferenceCategory.setTitle(title);
        screen.addPreference(preferenceCategory);
        return preferenceCategory;
    }

    public void buildAdsSection() {
        if (!(SettingsStatus.adsSection())) return;

        if (SettingsStatus.disableAds) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_disable_ads"),
                            "",
                            Settings.DISABLE_ADS
                    )
            );
        }
        if (SettingsStatus.hideSuggestedContent) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_hide_suggested_content"),
                            str("kimo_hide_suggested_content_desc"),
                            Settings.HIDE_SUGGESTED_CONTENT
                    )
            );
        }
        if (SettingsStatus.disableMetaAi) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_disable_meta_ai"),
                            str("kimo_disable_meta_ai_desc"),
                            Settings.DISABLE_META_AI
                    )
            );
        }
    }

    public void buildFontSection() {
        if (SettingsStatus.customFont) {
            // Written here rather than left to the preference framework, which persists only after
            // this listener has run - FontStorage.useSystemFont() has to read the new value straight
            // away, from load() on the next start up.
            SwitchPref useSystemFont = new SwitchPref(context);
            useSystemFont.setTitle(str("kimo_use_system_font"));
            useSystemFont.setSummary(str("kimo_use_system_font_desc"));
            useSystemFont.setKey(Settings.USE_SYSTEM_FONT.key);
            useSystemFont.setPersistent(false);
            useSystemFont.setChecked(FontStorage.useSystemFont());
            useSystemFont.setOnPreferenceChangeListener((preference, newValue) -> {
                FontStorage.setUseSystemFont(Boolean.TRUE.equals(newValue));
                return true;
            });
            addPreference(useSystemFont);

            addPreference(helper.buttonPreference(
                    str("kimo_pref_add_font"),
                    str("kimo_pref_add_font_desc"),
                    "kimo_pref_add_font"
            ));

            addPreference(helper.buttonPreference(
                    str("kimo_pref_delete_font"),
                    "",
                    "kimo_pref_delete_font"
            ));
        }
        if (SettingsStatus.customEmojiFont) {
            addPreference(helper.buttonPreference(
                    str("kimo_pref_add_emoji"),
                    str("kimo_pref_add_font_desc"),
                    "kimo_pref_add_emoji"
            ));
            addPreference(helper.buttonPreference(
                    str("kimo_pref_delete_emoji"),
                    "",
                    "kimo_pref_delete_emoji"
            ));
        }
    }

    public void buildDeveloperSection() {
        if (!(SettingsStatus.developerOptionsSection())) return;

        if (SettingsStatus.recommendedFlags) {
            addPreference(
                    helper.buttonPreference(
                            str("kimo_category_rec_flags"),
                            str("kimo_category_rec_flags_desc"),
                            Constants.KIMO_FRAGMENT_REC_FLAGS
                    )
            );
        }

        if (SettingsStatus.enableDeveloperOptions) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_enable_dev_options"),
                            str("kimo_enable_dev_options_desc"),
                            Settings.DEVELOPER_OPTIONS
                    )
            );
            addPreference(
                    helper.availableWhen(
                            helper.switchPreference(
                                    str("kimo_directly_open_metaconfig"),
                                    str("kimo_directly_open_metaconfig_desc"),
                                    Settings.DIRECTLY_OPEN_METACONFIG
                            ),
                            () -> SharedPref.getBooleanPref(Settings.DEVELOPER_OPTIONS)
                    )
            );
            addPreference(
                    helper.buttonPreference(
                            str("kimo_export_dev_overrides"),
                            "",
                            "kimo_export_dev_overrides"
                    )
            );
            addPreference(
                    helper.buttonPreference(
                            str("kimo_import_dev_overrides"),
                            "",
                            "kimo_import_dev_overrides"
                    )
            );
            addPreference(
                    helper.buttonPreference(
                            str("kimo_import_id_mapping"),
                            "",
                            "kimo_import_id_mapping"
                    )
            );
            addPreference(
                    helper.buttonPreference(
                            str("kimo_download_id_mapping"),
                            "",
                            "kimo_download_id_mapping"
                    )
            );

            if(Pref.kimoDebug()) {
                addPreference(
                        helper.buttonPreference(
                                str("kimo_export_experiment_list"),
                                "",
                                "kimo_export_experiment_list"
                        )
                );

                addPreference(
                        helper.buttonPreference(
                                str("kimo_export_experiment_mappings"),
                                "",
                                "kimo_export_experiment_mappings"
                        )
                );
            }
        }
    }

    public void dmSection() {
        if (!(SettingsStatus.dmSection())) return;

        if (SettingsStatus.disableDisappearingMessagesGesture) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_disable_disappearing_messages_gesture"),
                            str("kimo_disable_disappearing_messages_gesture_desc"),
                            Settings.DISABLE_DISAPPEARING_MESSAGES_GESTURE
                    )
            );
        }

        if (SettingsStatus.sendKeyboardGifs) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_send_keyboard_gifs"),
                            str("kimo_send_keyboard_gifs_desc"),
                            Settings.SEND_KEYBOARD_GIFS
                    )
            );
        }

        if (SettingsStatus.unlimitedReplaysOnEphemeralMedia) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_unlimited_replays"),
                            str("kimo_unlimited_replays_desc"),
                            Settings.UNLIMITED_REPLAYS
                    )
            );
            addPreference(
                    helper.switchPreference(
                            str("kimo_ephemeral_caption"),
                            str("kimo_ephemeral_caption_desc"),
                            Settings.EPHEMERAL_MEDIA_CAPTION
                    )
            );
        }

        if (SettingsStatus.markChatAsRead) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_enable_mark_chat_as_read"),
                            str("kimo_enable_mark_chat_as_read_desc"),
                            Settings.ENABLE_MARK_CHAT_AS_READ
                    )
            );
        }

        if (SettingsStatus.inboxLock) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_inbox_lock"),
                            str("kimo_inbox_lock_desc"),
                            Settings.INBOX_LOCK
                    )
            );
            addPreference(
                    helper.availableWhen(
                            helper.switchPreference(
                                    str("kimo_inbox_lock_notifications"),
                                    str("kimo_inbox_lock_notifications_desc"),
                                    Settings.INBOX_LOCK_NOTIFICATIONS
                            ),
                            () -> SharedPref.getBooleanPref(Settings.INBOX_LOCK)
                    )
            );
        }

        if (SettingsStatus.hiddenChats) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_hidden_chats"),
                            str("kimo_hidden_chats_desc"),
                            Settings.HIDDEN_CHATS
                    )
            );
            addPreference(
                    helper.availableWhen(
                            helper.buttonPreference(
                                    str("kimo_view_hidden_chats"),
                                    "",
                                    "view_hidden_chats"
                            ),
                            () -> SharedPref.getBooleanPref(Settings.HIDDEN_CHATS)
                    )
            );
            addPreference(
                    helper.availableWhen(
                            helper.switchPreference(
                                    str("kimo_hidden_chats_mute"),
                                    str("kimo_hidden_chats_mute_desc"),
                                    Settings.HIDDEN_CHATS_MUTE
                            ),
                            () -> SharedPref.getBooleanPref(Settings.HIDDEN_CHATS)
                    )
            );
        }

        if (SettingsStatus.saveDeletedMessages) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_save_deleted_messages"),
                            str("kimo_save_deleted_messages_desc"),
                            Settings.SAVE_DELETED_MESSAGES
                    )
            );
            addPreference(
                    helper.buttonPreference(
                            str("kimo_view_deleted_messages"),
                            "",
                            "view_deleted_messages"
                    )
            );
        }
    }

    public void ghostSection() {
        if (!(SettingsStatus.ghostSection())) return;

        addPreference(
                helper.switchPreference(
                        str("kimo_turn_on_all_ghost_modes"),
                        "",
                        Settings.TURN_ON_ALL_GHOST_MODES
                )
        );

        if (SettingsStatus.viewStoriesAnonymously) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_view_stories_anonymously"),
                            "",
                            Settings.VIEW_STORIES_ANONYMOUSLY
                    )
            );
        }
        if (SettingsStatus.pauseReelsWatchHistory) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_pause_reels_watch_history"),
                            "",
                            Settings.PAUSE_REELS_WATCH_HISTORY
                    )
            );
        }
        if (SettingsStatus.viewLiveAnonymously) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_view_live_anonymously"),
                            "",
                            Settings.VIEW_LIVE_ANONYMOUSLY
                    )
            );
        }
        if (SettingsStatus.disableTypingStatus) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_disable_typing_status"),
                            "",
                            Settings.DISABLE_TYPING_STATUS
                    )
            );
        }
        if (SettingsStatus.disableScreenshotDetection) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_disable_screenshot_detection"),
                            "",
                            Settings.DISABLE_SCREENSHOT_DETECTION
                    )
            );
        }
        if (SettingsStatus.viewDmAnonymously) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_view_dm_anonymously"),
                            str("kimo_view_dm_anonymously_desc"),
                            Settings.VIEW_DM_ANONYMOUSLY
                    )
            );
        }
        if (SettingsStatus.markAsReadAfterReply) {
            addPreference(
                    helper.availableWhen(
                            helper.switchPreference(
                                    str("kimo_mark_as_read_after_reply"),
                                    str("kimo_mark_as_read_after_reply_desc"),
                                    Settings.MARK_AS_READ_AFTER_REPLY
                            ),
                            () -> SharedPref.getBooleanPref(Settings.VIEW_DM_ANONYMOUSLY)
                                    || SharedPref.getBooleanPref(Settings.TURN_ON_ALL_GHOST_MODES)
                    )
            );
        }

    }

    public void linksSection() {
        if (!(SettingsStatus.linksSection())) return;

        if (SettingsStatus.openLinksExternally) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_open_links_externally"),
                            str("kimo_open_links_externally_desc"),
                            Settings.OPEN_LINKS_EXTERNALLY
                    )
            );
        }
        if (SettingsStatus.sanitizeShareLinks) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_sanitize_share_links"),
                            "",
                            Settings.SANITIZE_SHARE_LINKS
                    )
            );
        }
        if (SettingsStatus.customSharingDomain) {
            addPreference(
                    helper.editTextPreference(
                            str("kimo_custom_sharing_domain"),
                            Links.customSharingDomainSummary(Pref.customSharingDomain()),
                            Settings.CUSTOM_SHARING_DOMAIN
                    )
            );
        }
    }

    public void distractionFreeSection() {
        if (!(SettingsStatus.distractionFreeSection())) return;

        if (SettingsStatus.focusLock) {
            addPreference(
                    helper.buttonPreference(
                            str("kimo_focus_lock"),
                            FocusLock.statusSummary(),
                            Constants.KIMO_FRAGMENT_FOCUS_LOCK
                    )
            );
        }

        if (SettingsStatus.disableStories) {
            addLockableSwitch(
                    str("kimo_disable_stories"),
                    "",
                    Settings.DISABLE_STORIES
            );
        }
        if (SettingsStatus.hideStoriesTray) {
            addLockableSwitch(
                    str("kimo_hide_stories_tray"),
                    str("kimo_hide_stories_tray_desc"),
                    Settings.HIDE_STORIES_TRAY
            );
        }
        if (SettingsStatus.hideHiddenRequests) {
            addLockableSwitch(
                    str("kimo_hide_hidden_requests"),
                    str("kimo_hide_hidden_requests_desc"),
                    Settings.HIDE_HIDDEN_REQUESTS
            );
        }
        if (SettingsStatus.disableHighlights) {
            addLockableSwitch(
                    str("kimo_disable_highlights"),
                    "",
                    Settings.DISABLE_HIGHLIGHTS
            );
        }
        if (SettingsStatus.hideNotesTray) {
            addLockableSwitch(
                    str("kimo_hide_notes_tray"),
                    str("kimo_hide_notes_tray_desc"),
                    Settings.HIDE_NOTES_TRAY
            );
        }
        if (SettingsStatus.disableExplore) {
            addLockableSwitch(
                    str("kimo_disable_explore"),
                    "",
                    Settings.DISABLE_EXPLORE
            );
        }
        if (SettingsStatus.disableComments) {
            addLockableSwitch(
                    str("kimo_disable_comments"),
                    "",
                    Settings.DISABLE_COMMENTS
            );
        }
        if (SettingsStatus.hideFeedPosts) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_hide_feed_posts"),
                            str("kimo_hide_feed_posts_desc"),
                            Settings.HIDE_FEED_POSTS
                    )
            );
        }
        if (SettingsStatus.limitFollowingFeed) {
            addLockableSwitch(
                    str("kimo_limit_following_feed"),
                    str("kimo_limit_following_feed_desc"),
                    Settings.LIMIT_FOLLOWING_FEED
            );
        }
        if (SettingsStatus.disableDiscoverPeople || SettingsStatus.recommendedFlags) {
            BooleanSetting setting = Settings.hideSuggestedAccounts();
            SwitchPref hideSuggested = new SwitchPref(context);
            hideSuggested.setKey(setting.key);
            hideSuggested.setTitle(str("kimo_disable_discover_people"));
            // A framework default would be saved on first display and outlive this patch configuration.
            hideSuggested.setChecked(setting.defaultValue);
            addPreference(hideSuggested);
        }
        if (SettingsStatus.disableReelsScrolling) {
            addLockableSwitch(
                    str("kimo_disable_reels_scrolling"),
                    str("kimo_disable_reels_scrolling_desc"),
                    Settings.DISABLE_REELS_SCROLLING
            );
        }
        if (SettingsStatus.disableSwipeToCreate) {
            addLockableSwitch(
                    str("kimo_disable_swipe_to_create"),
                    str("kimo_disable_swipe_to_create_desc"),
                    Settings.DISABLE_SWIPE_TO_CREATE
            );
        }
        if (SettingsStatus.hideGroupCreationOnSharesheet) {
            addLockableSwitch(
                    str("kimo_hide_group_creation_button_on_sharesheet"),
                    "",
                    Settings.HIDE_GROUP_CREATION_BUTTON_ON_SHARESHEET
            );
        }
        if (SettingsStatus.hideReelsFollowButton) {
            addLockableSwitch(
                    str("kimo_hide_reels_follow_button"),
                    str("kimo_hide_reels_follow_button_desc"),
                    Settings.HIDE_REELS_FOLLOW_BUTTON
            );
            addPreference(helper.buttonPreference(
                    str("kimo_copy_reels_layout"),
                    str("kimo_copy_reels_layout_desc"),
                    "kimo_copy_reels_layout"
            ));
        }
        if (SettingsStatus.hideLikes) {
            addPreference(
                    helper.multiSelectListPref(
                            str("kimo_hide_likes"),
                            "",
                            Settings.HIDE_LIKE_BUTTON_SURFACES
                    )
            );
        }
        if (SettingsStatus.hideShareButton) {
            addPreference(
                    helper.multiSelectListPref(
                            str("kimo_hide_share_button"),
                            "",
                            Settings.HIDE_SHARE_BUTTON_SURFACES
                    )
            );
        }
        if (SettingsStatus.hideSaveButtons) {
            addPreference(
                    helper.multiSelectListPref(
                            str("kimo_hide_save_buttons"),
                            "",
                            Settings.HIDE_SAVE_BUTTON_SURFACES
                    )
            );
        }
        if (SettingsStatus.hideReshareButton) {
            addPreference(
                    helper.multiSelectListPref(
                            str("kimo_hide_reshare_button"),
                            "",
                            Settings.HIDE_RESHARE_BUTTON_SURFACES
                    )
            );
        }
        if (SettingsStatus.disableVideoAutoplay) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_disable_video_autoplay"),
                            "",
                            Settings.DISABLE_VIDEO_AUTOPLAY
                    )
            );
        }
        if (SettingsStatus.disableDoubleTapLike) {
            addLockableSwitch(
                    str("kimo_disable_double_tap_like_post"),
                    "",
                    Settings.DISABLE_DOUBLE_TAP_LIKE_POST
            );

            addLockableSwitch(
                    str("kimo_disable_double_tap_like_reel"),
                    "",
                    Settings.DISABLE_DOUBLE_TAP_LIKE_REEL
            );

            addLockableSwitch(
                    str("kimo_disable_double_tap_like_comment"),
                    "",
                    Settings.DISABLE_DOUBLE_TAP_LIKE_COMMENT
            );

            addLockableSwitch(
                    str("kimo_disable_double_tap_like_message"),
                    "",
                    Settings.DISABLE_DOUBLE_TAP_LIKE_MESSAGE
            );
        }
    }

    /** Adds a Distraction free switch, shown forced on while Focus Lock holds it. */
    private void addLockableSwitch(String title, String summary, BooleanSetting setting) {
        addPreference(
                helper.forcedSwitchPreference(
                        title,
                        summary,
                        setting,
                        FocusLock.isForced(setting),
                        str("kimo_focus_lock_enforced")
                )
        );
    }

    /**
     * The picker offers only targets this build can lock. While a lock is active, its duration
     * and selected targets stay fixed so the lock cannot be weakened from this screen.
     */
    public void buildFocusLockSection() {
        if (!SettingsStatus.focusLock) return;

        boolean locked = FocusLock.isActive();

        addPreference(
                helper.buttonPreference(
                        FocusLock.buttonTitle(),
                        FocusLock.statusSummary(),
                        "kimo_focus_lock_action"
                )
        );

        FocusLockDurationPreference duration = new FocusLockDurationPreference(context);
        duration.setTitle(str("kimo_focus_lock_duration"));
        duration.setEnabled(!locked);
        addPreference(duration);

        PreferenceCategory targets = addCategory(str("kimo_focus_lock_targets"));
        for (FocusLockTargets.Target target : FocusLockTargets.available()) {
            Preference pref = helper.switchPreference(
                    str(target.titleKey),
                    target.summaryKey == null ? "" : str(target.summaryKey),
                    Pref.focusLockSelection(target.key)
            );
            if (locked && pref instanceof SwitchPref) {
                ((SwitchPref) pref).setSwitchInteractionEnabled(false);
            }
            addPreference(targets, pref);
        }
    }

    private void buildAppearanceSection() {
        if (SettingsStatus.changeAppIcon) {
            addPreference(new AppIconPreference(context));
        }
        if (MaterialYouTheme.isAmoledAvailable()) {
            addPreference(
                    helper.availableWhen(
                            helper.switchPreference(
                                    str("kimo_amoled_title"),
                                    "",
                                    Settings.AMOLED_THEME
                            ),
                            () -> MaterialYouTheme.canEnableAmoled(context)
                    )
            );
        }
        if (MaterialYouTheme.isMaterialYouAvailable()) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_material_you_title"),
                            "",
                            Settings.MATERIAL_YOU_THEME
                    )
            );
        }
        if (SettingsStatus.fontSection()) {
            addPreference(
                    helper.buttonPreference(
                            str("kimo_category_font"),
                            "",
                            Constants.KIMO_FRAGMENT_FONT
                    )
            );
        }
        if (SettingsStatus.changeLikeAnimation) {
            addPreference(
                    helper.listPreference(
                            str("kimo_change_like_animation"),
                            str("kimo_change_like_animation_desc"),
                            Settings.CHANGE_LIKE_ANIMATION
                    )
            );
        }
        if (SettingsStatus.removeEmptyBottomSpace) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_remove_empty_bottom_space"),
                            "",
                            Settings.REMOVE_EMPTY_BOTTOM_SPACE
                    )
            );
        }
        if (SettingsStatus.highRefreshRate) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_high_refresh_rate"),
                            str("kimo_high_refresh_rate_desc"),
                            Settings.HIGH_REFRESH_RATE
                    )
            );
        }
        if (SettingsStatus.maxMediaQuality) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_max_media_quality"),
                            str("kimo_max_media_quality_desc"),
                            Settings.MAX_MEDIA_QUALITY
                    )
            );
        }
    }

    private void buildProfileSection() {
        if (SettingsStatus.followBackIndicator) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_follow_back_indicator"),
                            str("kimo_follow_back_indicator_desc"),
                            Settings.FOLLOW_BACK_INDICATOR
                    )
            );
        }
        if (SettingsStatus.followBackIndicator || SettingsStatus.followListNonFollowerBadge) {
            addPreference(
                    helper.availableWhen(
                            helper.switchPreference(
                                    str("kimo_fbi_color_indicator"),
                                    "",
                                    Settings.FOLLOW_BACK_COLOR_INDICATOR
                            ),
                            () -> (SettingsStatus.followBackIndicator
                                    && SharedPref.getBooleanPref(Settings.FOLLOW_BACK_INDICATOR))
                                    || (SettingsStatus.followListNonFollowerBadge
                                    && SharedPref.getBooleanPref(Settings.FOLLOW_LIST_NON_FOLLOWER_BADGE))
                    )
            );
        }
        if (SettingsStatus.followListNonFollowerBadge) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_follow_list_non_follower_badge"),
                            str("kimo_follow_list_non_follower_badge_desc"),
                            Settings.FOLLOW_LIST_NON_FOLLOWER_BADGE
                    )
            );
        }
    }

    private void buildPostsSection() {
        if (SettingsStatus.moreOptionsOnPost) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_enable_more_options_on_post"),
                            str("kimo_enable_more_options_on_post_desc"),
                            Settings.ENABLE_MORE_OPTIONS_ON_POST
                    )
            );
        }
        if (SettingsStatus.improveImageViewing) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_improve_image_viewing"),
                            str("kimo_improve_image_viewing_desc"),
                            Settings.IMPROVE_IMAGE_VIEWING
                    )
            );
        }
        if (SettingsStatus.copyCommentButton) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_copy_comment"),
                            str("kimo_copy_comment_desc"),
                            Settings.COMMENT_COPY_BUTTON
                    )
            );
        }
    }

    private void buildReelsSection() {
        if (SettingsStatus.resumeReelsAfterScrolling) {
            addPreference(helper.switchPreference(
                    str("kimo_resume_reels_after_scrolling"),
                    str("kimo_resume_reels_after_scrolling_desc"),
                    Settings.RESUME_REELS_AFTER_SCROLLING
            ));
        }
        if (SettingsStatus.hideReelsCommentBar) {
            addPreference(helper.switchPreference(
                    str("kimo_hide_reels_comment_bar"),
                    str("kimo_hide_reels_comment_bar_desc"),
                    Settings.HIDE_REELS_COMMENT_BAR
            ));
        }
    }

    public void buildInstantsSection() {
        if (SettingsStatus.instantsDownload) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_instants_download"),
                            str("kimo_instants_download_desc"),
                            Settings.INSTANTS_DOWNLOAD
                    )
            );
            addPreference(
                    helper.buttonPreference(
                            str("kimo_view_saved_instants"),
                            "",
                            "kimo_view_saved_instants"
                    )
            );
        }
    }

    public void buildDownloadSection() {
        boolean mediaDownloads = SettingsStatus.downloadMedia || SettingsStatus.saveMediaCommentButton;
        if (mediaDownloads) {
            addInternalDownloadPreferences();
        }
        if (mediaDownloads || SettingsStatus.downloadVoiceMessage) {
            addDownloadFilePreferences(mediaDownloads);
        }
        if (!SettingsStatus.downloadWithExternalDownloader) return;

        addPreference(
                helper.switchPreference(
                        str("kimo_download_with_external_downloader"),
                        "",
                        Settings.DOWNLOAD_WITH_EXTERNAL_DOWNLOADER
                )
        );
        addPreference(
                helper.availableWhen(
                        helper.editTextPreference(
                                str("kimo_external_downloader_package_name"),
                                Pref.externalDownloaderPackageName(),
                                Settings.EXTERNAL_DOWNLOADER_PACKAGE_NAME
                        ),
                        () -> SharedPref.getBooleanPref(Settings.DOWNLOAD_WITH_EXTERNAL_DOWNLOADER)
                )
        );
    }

    private void addInternalDownloadPreferences() {
        addPreference(
                helper.switchPreference(
                        str("kimo_enable_download"),
                        "",
                        Settings.ENABLE_DOWNLOAD
                )
        );

        if (SettingsStatus.feedDownloadButton || SettingsStatus.reelDownloadButton
                || SettingsStatus.storyDownloadButton) {
            addPreference(
                    helper.availableWhen(
                            new DownloadButtonPreference(context),
                            () -> SharedPref.getBooleanPref(Settings.ENABLE_DOWNLOAD)
                    )
            );
        }
        if (SettingsStatus.saveMediaCommentButton) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_save_media_comment"),
                            str("kimo_save_media_comment_desc"),
                            Settings.COMMENT_SAVE_MEDIA_BUTTON
                    )
            );
        }

        if (SettingsStatus.downloadMedia) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_enable_direct_download"),
                            str("kimo_enable_direct_download_desc"),
                            Settings.ENABLE_DIRECT_DOWNLOAD
                    )
            );
        }

        addPreference(
                helper.switchPreference(
                        str("kimo_download_username_folder"),
                        str("kimo_download_username_folder_desc"),
                        Settings.DOWNLOAD_USERNAME_FOLDER
                )
        );

        addPreference(
                helper.switchPreference(
                        str("kimo_prefer_dash_format"),
                        str("kimo_prefer_dash_format_desc"),
                        Settings.PREFER_DASH_FORMAT
                )
        );

        addPreference(
                helper.availableWhen(
                        helper.switchPreference(
                                str("kimo_dash_audio_aac_lc"),
                                str("kimo_dash_audio_aac_lc_desc"),
                                Settings.DASH_AUDIO_AAC_LC
                        ),
                        () -> SharedPref.getBooleanPref(Settings.PREFER_DASH_FORMAT)
                )
        );

        addPreference(
                helper.switchPreference(
                        str("kimo_embed_download_metadata"),
                        str("kimo_embed_download_metadata_desc"),
                        Settings.EMBED_DOWNLOAD_METADATA
                )
        );
    }

    private void addDownloadFilePreferences(boolean showNameTemplate) {
        addPreference(
                helper.listPreference(
                        str("kimo_download_conflict_policy"),
                        str("kimo_download_conflict_policy_desc"),
                        Settings.DOWNLOAD_CONFLICT_POLICY
                )
        );

        if (showNameTemplate) {
            addPreference(
                    helper.downloadFileNameTemplatePreference(
                            str("kimo_download_file_name_template"),
                            Pref.downloadFileNameTemplate(),
                            Settings.DOWNLOAD_FILE_NAME_TEMPLATE
                    )
            );
        }

        addPreference(
                helper.buttonPreference(
                        str("kimo_download_set_path"),
                        StorageUtils.getCustomPathForDisplay(),
                        "kimo_download_set_path"
                )
        );

    }

    public void buildActionBarSection() {

        addPreference(
                helper.switchPreference(
                        str("kimo_floating_home_buttons"),
                        str("kimo_floating_home_buttons_desc"),
                        Settings.FLOATING_HOME_BUTTONS
                )
        );

        addPreference(
                helper.multiSelectListPref(
                        str("kimo_action_bar_main_feed"),
                        "",
                        Settings.ACTION_BAR_MAIN_FEED
                )
        );

        addPreference(
                helper.multiSelectListPref(
                        str("kimo_action_bar_user_profile"),
                        "",
                        Settings.ACTION_BAR_USER_PROFILE
                )
        );

        addPreference(
                helper.multiSelectListPref(
                        str("kimo_action_bar_inbox"),
                        "",
                        Settings.ACTION_BAR_INBOX
                )
        );

        addPreference(
                helper.multiSelectListPref(
                        str("kimo_action_bar_chat"),
                        str("kimo_action_bar_chat_desc"),
                        Settings.ACTION_BAR_CHAT
                )
        );
    }

    public void filterContentSection() {
        if(!SettingsStatus.filterContentSection()) return;

        if(SettingsStatus.storyFilters) {
            PreferenceCategory category = addCategory(str("kimo_filter_story"));

            addPreference(
                    category,
                    helper.multiSelectListPref(
                            str("kimo_filter_story_types_to_hide"),
                            "",
                            Settings.FILTER_STORY_BY_TYPE
                    )
            );

            addPreference(
                    category,
                    helper.multiSelectListPref(
                            str("kimo_filter_story_user_types_to_hide"),
                            "",
                            Settings.FILTER_STORY_BY_USER_TYPE
                    )
            );

            addPreference(category, new StoryItemCountPreference(context, Settings.FILTER_STORY_MIN_STORY_ITEMS,
                    str("kimo_filter_story_minimum_item_count"), str("kimo_filter_story_minimum_item_count_desc")));
            addPreference(category, new StoryItemCountPreference(context, Settings.FILTER_STORY_MAX_STORY_ITEMS,
                    str("kimo_filter_story_maximum_item_count"), str("kimo_filter_story_maximum_item_count_desc")));
        }
    }

    public void buildNavigationSection() {
        if (SettingsStatus.liquidGlassNavBar) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_liquid_glass_nav_bar"),
                            str("kimo_liquid_glass_nav_bar_desc"),
                            Settings.LIQUID_GLASS_NAV_BAR
                    )
            );
            addPreference(
                    helper.availableWhen(
                            helper.buttonPreference(
                                    str("kimo_glass_navigation_bar_customize"),
                                    str("kimo_glass_navigation_bar_customize_desc"),
                                    Constants.KIMO_FRAGMENT_LIQUID_GLASS
                            ),
                            () -> SharedPref.getBooleanPref(Settings.LIQUID_GLASS_NAV_BAR)
                    )
            );
        }

        if (!(SettingsStatus.hideNavigationButtons)) return;

        addPreference(
                helper.navigationBarPreference(
                        str("kimo_navigation_tabs_title"),
                        str("kimo_navigation_tabs_summary")
                )
        );

        addPreference(
                helper.navigationStartupPreference(
                        str("kimo_navigation_startup_tab"),
                        str("kimo_navigation_startup_tab_summary")
                )
        );
    }

    public void aboutSection(TreeMap<String, Boolean> flags) {

        String appVersionText = String.format(str("kimo_app_version"), Utils.getAppVersionName());
        String patchVersionText = String.format(str("kimo_patch_version"), Utils.getPatchesReleaseVersion());

        addPreference(
                helper.buttonPreference(
                        appVersionText,
                        "",
                        Constants.KIMO_APP_VERSION_PREFERENCE
                )
        );

        addPreference(
                helper.buttonPreference(
                        patchVersionText,
                        "",
                        Constants.KIMO_PATCH_VERSION_PREFERENCE
                )
        );

        addPreference(
                helper.buttonPreference(
                        str("kimo_export_pref"),
                        "",
                        "kimo_export_pref"
                )
        );

        addPreference(
                helper.buttonPreference(
                        str("kimo_import_pref"),
                        "",
                        "kimo_import_pref"
                )
        );

        addPreference(
                helper.buttonPreference(
                        str("kimo_reset_pref"),
                        "",
                        "kimo_reset_pref"
                )
        );

        addPreference(
                helper.switchPreference(
                        str("kimo_debug"),
                        str("kimo_debug_desc"),
                        Settings.KIMO_DEBUG
                )
        );

        PreferenceCategory category = addCategory(str("kimo_patch_info_title"));
        category.setKey(Constants.KIMO_PATCH_INFO_PREFERENCE_CATEGORY);
        String enabledStr = str("kimo_patch_enabled");
        String disabledStr = str("kimo_patch_disabled");

        for (Map.Entry<String, Boolean> entry : flags.entrySet()) {
            String resName = entry.getKey();
            boolean sts = (boolean) entry.getValue();
            String status = sts ? enabledStr : disabledStr;

            addPreference(category,
                    helper.buttonPreference(
                            resName,
                            status,
                            resName
                    )
            );
        }

    }

    public void storySection() {
        if (!SettingsStatus.storySection()) return;

        if (SettingsStatus.hideStoryFollowButton) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_hide_story_follow_button"),
                            str("kimo_hide_story_follow_button_desc"),
                            Settings.HIDE_STORY_FOLLOW_BUTTON
                    )
            );
        }
        if (SettingsStatus.viewStoryMentions) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_view_story_mentions"),
                            "",
                            Settings.VIEW_STORY_MENTIONS
                    )
            );
        }
        if (SettingsStatus.disableStoryFlipping) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_disable_story_flipping"),
                            str("kimo_disable_story_flipping_desc"),
                            Settings.DISABLE_STORY_FLIPPING
                    )
            );
        }
        if (SettingsStatus.disableStorySwipeUpReply) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_disable_story_swipe_up_reply"),
                            "",
                            Settings.DISABLE_STORY_SWIPE_UP_REPLY
                    )
            );
        }
        if (SettingsStatus.loopStory) {
            addPreference(
                    helper.switchPreference(
                            str("kimo_loop_story"),
                            str("kimo_loop_story_desc"),
                            Settings.LOOP_STORY
                    )
            );
        }
        if (SettingsStatus.customiseStoryTimestamp) {
            addPreference(
                    helper.listPreference(
                            str("kimo_customise_story_timestamp"),
                            str("kimo_customise_story_timestamp_desc"),
                            Settings.CUSTOMISE_STORY_TIMESTAMP
                    )
            );
        }
        if (SettingsStatus.customiseStoryRingSize) {
            addPreference(
                    new StoryRingSizePreference(context,
                            str("kimo_customise_story_ring_size"),
                            str("kimo_customise_story_ring_size_desc")
                    )
            );
        }
    }

    private void addHomeCategory(String key) {
        addPreference(helper.categoryPreference(str(FragmentHook.titleKeyForFragment(key)), "", key));
    }

    public void buildSettingsPage() {
        if (SettingsStatus.adsSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_ADS);
        }

        if (SettingsStatus.filterContentSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_FILTER_CONTENT);
        }

        if (SettingsStatus.distractionFreeSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_DISTRACTION_FREE);
        }

        if (SettingsStatus.ghostSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_GHOST);
        }

        if (SettingsStatus.dmSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_DM);
        }

        if (SettingsStatus.profileSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_PROFILE);
        }

        if (SettingsStatus.postsSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_POSTS);
        }

        if (SettingsStatus.resumeReelsAfterScrolling || SettingsStatus.hideReelsCommentBar) {
            addHomeCategory(Constants.KIMO_FRAGMENT_REELS);
        }

        if (SettingsStatus.storySection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_STORY);
        }

        if (SettingsStatus.instantsDownload){
            addHomeCategory(Constants.KIMO_FRAGMENT_INSTANTS);
        }

        if (SettingsStatus.linksSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_LINKS);
        }

        if (SettingsStatus.downloadSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_DOWNLOAD_MEDIA);
        }

        if (SettingsStatus.appearanceSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_APPEARANCE);
        }

        addHomeCategory(Constants.KIMO_FRAGMENT_ACTION_BAR);

        if (SettingsStatus.hideNavigationButtons || SettingsStatus.liquidGlassNavBar){
            addHomeCategory(Constants.KIMO_FRAGMENT_NAV_BTNS);
        }

        if (SettingsStatus.developerOptionsSection()){
            addHomeCategory(Constants.KIMO_FRAGMENT_DEV_OPTIONS);
        }

        addHomeCategory(Constants.KIMO_FRAGMENT_ABOUT);

    }
}
