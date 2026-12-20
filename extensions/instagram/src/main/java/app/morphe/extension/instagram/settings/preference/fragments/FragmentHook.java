/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
*/

package app.morphe.extension.instagram.settings.preference.fragments;


import android.content.Context;

import app.morphe.extension.crimera.KimoUtils;
import app.morphe.extension.instagram.settings.ActivityHook;
import app.morphe.extension.instagram.constants.Constants;
import app.morphe.extension.instagram.settings.preference.RecommendedFlagsScreen;

@SuppressWarnings("deprecation")
public class FragmentHook {

    public static void startFragment(String key) {
        String titleKey = titleKeyForFragment(key);
        if (titleKey != null) {
            ActivityHook.startKimoActivity(key, titleKey);
        }
    }

    public static String titleKeyForFragment(String key) {
        String actionBarTitleKey = null;

        if(key.equals(Constants.KIMO_FRAGMENT_ADS)){
            actionBarTitleKey = "kimo_category_ads";
        }else if(key.equals(Constants.KIMO_FRAGMENT_GHOST)){
            actionBarTitleKey = "kimo_category_ghost";
        }else if(key.equals(Constants.KIMO_FRAGMENT_STORY)){
            actionBarTitleKey = "kimo_category_story";
        }else if(key.equals(Constants.KIMO_FRAGMENT_LINKS)){
            actionBarTitleKey = "kimo_category_links";
        }else if(key.equals(Constants.KIMO_FRAGMENT_DISTRACTION_FREE)){
            actionBarTitleKey = "kimo_category_distraction_free";
        }else if(key.equals(Constants.KIMO_FRAGMENT_FOCUS_LOCK)){
            actionBarTitleKey = "kimo_focus_lock";
        }else if(key.equals(Constants.KIMO_FRAGMENT_APPEARANCE)){
            actionBarTitleKey = "kimo_category_appearance";
        }else if(key.equals(Constants.KIMO_FRAGMENT_PROFILE)){
            actionBarTitleKey = "kimo_navigation_tab_profile";
        }else if(key.equals(Constants.KIMO_FRAGMENT_POSTS)){
            actionBarTitleKey = "kimo_category_posts";
        }else if(key.equals(Constants.KIMO_FRAGMENT_REELS)){
            actionBarTitleKey = "kimo_navigation_tab_reels";
        }else if(key.equals(Constants.KIMO_FRAGMENT_DOWNLOAD_MEDIA)){
            actionBarTitleKey = "kimo_category_downloads";
        }else if(key.equals(Constants.KIMO_FRAGMENT_NAV_BTNS)){
            actionBarTitleKey = "kimo_category_navigation_tabs";
        }else if(key.equals(Constants.KIMO_FRAGMENT_DEV_OPTIONS)){
            actionBarTitleKey = "kimo_category_dev_options";
        }else if(key.equals(Constants.KIMO_FRAGMENT_ABOUT)){
            actionBarTitleKey = "kimo_category_about";
        }else if(key.equals(Constants.KIMO_FRAGMENT_ACTION_BAR)){
            actionBarTitleKey = "kimo_category_action_bar";
        }else if(key.equals(Constants.KIMO_FRAGMENT_DM)){
            actionBarTitleKey = "kimo_category_dm";
        }else if(key.equals(Constants.KIMO_FRAGMENT_FILTER_CONTENT)){
            actionBarTitleKey = "kimo_category_filter_content";
        }else if(RecommendedFlagsScreen.isFlagsScreen(key)){
            actionBarTitleKey = RecommendedFlagsScreen.titleKey(key);
        }else if(key.equals(Constants.KIMO_FRAGMENT_INSTANTS)){
            actionBarTitleKey = "kimo_instants_title";
        }else if(key.equals(Constants.KIMO_FRAGMENT_FONT)){
            actionBarTitleKey = "kimo_category_font";
        }else if(key.equals(Constants.KIMO_FRAGMENT_LIQUID_GLASS)){
            actionBarTitleKey = "kimo_glass_navigation_bar_customize";
        }

        return actionBarTitleKey;
    }

    public static void startSettings(){
        ActivityHook.startKimoActivity(Constants.KIMO_FRAGMENT_SETTINGS,"kimo_title_settings");
    }

}
