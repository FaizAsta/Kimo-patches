/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.display;

import static app.morphe.extension.crimera.constants.ExtensionStrings.KIMO_SETTINGS;

import android.app.Activity;
import android.app.Application;
import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;

import app.morphe.extension.instagram.settings.Settings;
import app.morphe.extension.shared.Logger;
import app.morphe.extension.shared.settings.preference.KimoSharedPrefCategory;

/**
 * Asks the system to run every Instagram window at 120 Hz.
 *
 * <p>Instagram does not request a refresh rate, so many phones keep it at 60 Hz or let the rate drop while
 * scrolling. Each window is given the display mode closest to 120 Hz at the screen's current resolution, which
 * also keeps video and animation frame votes from pulling the display below it. A display that cannot reach
 * 120 Hz runs at its fastest supported rate instead.
 */
@SuppressWarnings("unused")
public final class HighRefreshRate {
    static final float TARGET_REFRESH_RATE = 120f;

    private static boolean initialized;

    private HighRefreshRate() {
    }

    /** Called once from the application init hook. */
    public static synchronized void init(Application app) {
        if (initialized) return;
        try {
            if (!new KimoSharedPrefCategory(app, KIMO_SETTINGS).getBoolean(
                    Settings.HIGH_REFRESH_RATE.key, Settings.HIGH_REFRESH_RATE.defaultValue)) return;
            app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                // Created covers the first frame; resumed covers a window Instagram reset in the meantime.
                @Override public void onActivityCreated(Activity activity, Bundle state) { request(activity); }
                @Override public void onActivityResumed(Activity activity) { request(activity); }
                @Override public void onActivityStarted(Activity activity) { }
                @Override public void onActivityPaused(Activity activity) { }
                @Override public void onActivityStopped(Activity activity) { }
                @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
                @Override public void onActivityDestroyed(Activity activity) { }
            });
            initialized = true;
        } catch (Throwable t) {
            Logger.printException(() -> "HighRefreshRate init failed", t);
        }
    }

    @SuppressWarnings("deprecation")
    private static void request(Activity activity) {
        try {
            Window window = activity.getWindow();
            if (window == null) return;

            Display display = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? activity.getDisplay()
                    : activity.getWindowManager().getDefaultDisplay();
            if (display == null) return;

            Display.Mode current = display.getMode();
            Display.Mode[] modes = display.getSupportedModes();
            int[] widths = new int[modes.length];
            int[] heights = new int[modes.length];
            float[] rates = new float[modes.length];
            for (int i = 0; i < modes.length; i++) {
                widths[i] = modes[i].getPhysicalWidth();
                heights[i] = modes[i].getPhysicalHeight();
                rates[i] = modes[i].getRefreshRate();
            }

            int index = pickMode(widths, heights, rates,
                    current.getPhysicalWidth(), current.getPhysicalHeight(), TARGET_REFRESH_RATE);
            if (index < 0) return;

            Display.Mode mode = modes[index];
            WindowManager.LayoutParams params = window.getAttributes();
            if (params.preferredDisplayModeId == mode.getModeId()
                    && params.preferredRefreshRate == mode.getRefreshRate()) return;

            // The mode id is the strict request; the rate backs it up on builds that only read the rate.
            params.preferredDisplayModeId = mode.getModeId();
            params.preferredRefreshRate = mode.getRefreshRate();
            window.setAttributes(params);
        } catch (Throwable t) {
            Logger.printException(() -> "HighRefreshRate request failed", t);
        }
    }

    /**
     * Index of the mode to request: the one closest to {@code target} among those with the screen's current
     * resolution, so the request never switches resolution. A tie goes to the faster mode.
     *
     * @return the index, or -1 when no mode has the current resolution
     */
    static int pickMode(int[] widths, int[] heights, float[] rates,
                        int currentWidth, int currentHeight, float target) {
        int best = -1;
        for (int i = 0; i < rates.length; i++) {
            if (widths[i] != currentWidth || heights[i] != currentHeight) continue;
            if (best < 0) {
                best = i;
                continue;
            }
            float distance = Math.abs(rates[i] - target);
            float bestDistance = Math.abs(rates[best] - target);
            if (distance < bestDistance || (distance == bestDistance && rates[i] > rates[best])) best = i;
        }
        return best;
    }
}
