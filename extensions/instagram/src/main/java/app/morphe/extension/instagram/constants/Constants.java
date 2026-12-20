/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */


package app.morphe.extension.instagram.constants;

import static app.morphe.extension.instagram.utils.IgStr.str;

import app.morphe.extension.crimera.constants.ExtensionStrings;
import app.morphe.extension.crimera.legacydownloader.StorageUtils;
import app.morphe.extension.instagram.settings.ActivityHook;

public class Constants {
    public static final String KIMO = "kimo";
    public static final String KIMO_SETTINGS = KIMO + "_settings";
    public static final String SHARED_PREF_NAME = KIMO_SETTINGS;
    public static final String DEFAULT_KIMO_FOLDER = "Kimo-Instagram";
    public static final String DEFAULT_AUDIO_FOLDER = "Audio";
    public static final String DEFAULT_DM_FOLDER = "DM";
    public static final String DEFAULT_GIF_FOLDER = "Gif";
    public static final String INSTAGRAM_SHARE_LINK = "https://www.instagram.com/%s/%s/";
    // https://www.instagram.com/p/<short code>/
    // https://www.instagram.com/reel/<short code>/
    // https://www.instagram.com/stories/<user name>/<post id>
    public static final String REC_FLAGS = KIMO + "_recommended_flags_v3";
    public static final String KIMO_MAPPINGS_PATH = "https://github.com/crimera/piko/raw/refs/heads/dev/docs/mappings/";

    public static final String AB_SETTINGS_ICON = "SETTINGS_ICON";
    public static final String AB_AUDIO_CALL_ICON = "AUDIO_CALL_ICON";
    public static final String AB_VIDEO_CALL_ICON = "VIDEO_CALL_ICON";
    public static final String AB_CREATE = "CREATE";
    public static final String AB_NOTIFICATIONS = "NOTIFICATIONS";
    public static final String AB_GHOST_MODE_ICON = "GHOST_MODE_ICON";
    public static final String AB_JUMP_OLDEST_ICON = "JUMP_OLDEST_ICON";
    public static final String AB_PROFILE_INFO_ICON = "PROFILE_INFO_ICON";

    public static final String KIMO_FRAGMENT_TITLE = "kimo_frag_title";
    public static final String KIMO_FRAGMENT_NAME = "kimo_frag_name";
    public static final String KIMO_SEARCH_TARGET_PREFERENCE_KEY = "kimo_search_target_preference_key";
    public static final String KIMO_APP_VERSION_PREFERENCE = "kimo_app_version_preference";
    public static final String KIMO_PATCH_VERSION_PREFERENCE = "kimo_patch_version_preference";
    public static final String KIMO_PATCH_INFO_PREFERENCE_CATEGORY = "kimo_patch_info_preference_category";

    public static final String KIMO_FRAGMENT_SETTINGS = "kimo_frag_settings";
    public static final String KIMO_FRAGMENT_ADS = "kimo_frag_ads";
    public static final String KIMO_FRAGMENT_GHOST = "kimo_frag_ghost";
    public static final String KIMO_FRAGMENT_STORY = "kimo_frag_story";
    public static final String KIMO_FRAGMENT_LINKS = "kimo_frag_links";
    public static final String KIMO_FRAGMENT_DISTRACTION_FREE = "kimo_frag_distraction_free";
    public static final String KIMO_FRAGMENT_FOCUS_LOCK = "kimo_frag_focus_lock";
    public static final String KIMO_FRAGMENT_APPEARANCE = "kimo_frag_appearance";
    public static final String KIMO_FRAGMENT_PROFILE = "kimo_frag_profile";
    public static final String KIMO_FRAGMENT_POSTS = "kimo_frag_posts";
    public static final String KIMO_FRAGMENT_REELS = "kimo_frag_reels";
    public static final String KIMO_FRAGMENT_DOWNLOAD_MEDIA = "kimo_frag_download_media";
    public static final String KIMO_FRAGMENT_NAV_BTNS = "kimo_frag_nav_btns";
    public static final String KIMO_FRAGMENT_DEV_OPTIONS = "kimo_frag_dev_options";
    public static final String KIMO_FRAGMENT_ABOUT = "kimo_frag_about";
    public static final String KIMO_FRAGMENT_ACTION_BAR = "kimo_frag_action_bar";
    public static final String KIMO_FRAGMENT_DM = "kimo_frag_dm";
    public static final String KIMO_FRAGMENT_FILTER_CONTENT = "kimo_frag_filter_content";
    public static final String KIMO_FRAGMENT_REC_FLAGS = "kimo_frag_rec_flags";
    public static final String KIMO_FRAGMENT_INSTANTS = "kimo_frag_instants";
    public static final String KIMO_FRAGMENT_FONT = "kimo_frag_font";
    public static final String KIMO_FRAGMENT_LIQUID_GLASS = "kimo_frag_liquid_glass";

    public static void load() {
        StorageUtils.setStorageAccessLauncher(ctx -> ActivityHook.launchFragment(ctx, "kimo_download_set_path"));
        ExtensionStrings.setDefaultKimoFolder(Constants.DEFAULT_KIMO_FOLDER);
        ExtensionStrings.setDownloadOngoing(str("kimo_downloading_media"));
        ExtensionStrings.setDownloadCompleted(str("kimo_downloaded_media"));
        ExtensionStrings.DOWNLOAD_MEDIA_EXISTS = str("kimo_download_media_exists");
        ExtensionStrings.setDownloadError(str("kimo_download_failed_media"));
        ExtensionStrings.setDownloadSetPathFailed(str("kimo_download_set_path_failed"));
        ExtensionStrings.setDownloadSetPathSuccess(str("kimo_download_set_path_success"));
        ExtensionStrings.setDownloadGrantPermission(str("kimo_download_choose_folder"));
        ExtensionStrings.setDownloadGrantPermissionFailed(str("kimo_download_choose_folder_failed"));
    }
}
