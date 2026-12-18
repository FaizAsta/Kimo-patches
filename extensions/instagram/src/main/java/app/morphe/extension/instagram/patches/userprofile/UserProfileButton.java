/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.userprofile;

import android.view.ViewGroup;
import java.util.Set;

import app.morphe.extension.shared.Logger;
import app.morphe.extension.instagram.entity.ProfileInfo;
import app.morphe.extension.instagram.utils.Pref;
import app.morphe.extension.instagram.constants.Constants;
import app.morphe.extension.instagram.patches.userprofile.ProfileMoreOption;

public class UserProfileButton {
    private static boolean isSettingsInActionBar;
    private static Set userProfileABPref;

    static {
        userProfileABPref = Pref.userProfileActionBarButtons();
        if(userProfileABPref.contains(Constants.AB_SETTINGS_ICON)){
            isSettingsInActionBar = true;
        } else if(Pref.mainFeedActionBarButtons().contains(Constants.AB_SETTINGS_ICON)){
            isSettingsInActionBar = true;
        } else if(Pref.chatActionBarButtons().contains(Constants.AB_SETTINGS_ICON)){
            isSettingsInActionBar = true;
        } else if(Pref.inboxActionBarButtons().contains(Constants.AB_SETTINGS_ICON)){
            isSettingsInActionBar = true;
        } else{
            isSettingsInActionBar = false;
        }
    }

    public static void addButtons(ViewGroup viewGroup, Object object) {
        try {
            ProfileInfo profileInfo = new ProfileInfo(object);
            Boolean isSelfProfile = profileInfo.isSelfProfile();

            boolean showSettings = !isSettingsInActionBar && isSelfProfile;
            boolean showProfileOptions = !userProfileABPref.contains(Constants.AB_PROFILE_INFO_ICON)
                    && Pref.isMoreOptionsOnProfilePatched();

            if (showSettings){
                // Floats at the bottom right of the profile instead of sitting in the header.
                KimoSettingsFab.attach(viewGroup);
            }
            if(showProfileOptions){
                ProfileMoreOption.addProfileMoreOptionsButton(viewGroup, profileInfo);
            }
        } catch (Exception e) {
            Logger.printException(() -> "Failed to add kimo button: ", e);
        }

    }
}

