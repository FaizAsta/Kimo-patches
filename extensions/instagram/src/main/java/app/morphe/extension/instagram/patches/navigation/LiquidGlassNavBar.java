/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.navigation;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import app.morphe.extension.crimera.KimoUtils;
import app.morphe.extension.instagram.patches.navigation.glass.LiquidGlassDrawable;
import app.morphe.extension.instagram.patches.sheet.LiquidGlassShareSheet;
import app.morphe.extension.instagram.utils.Pref;

/**
 * Liquid glass bottom navigation bar.
 *
 * The patch only calls init() once from Application.onCreate. Everything else happens here at run time, without any
 * bytecode hook in Instagram's own classes: an ActivityLifecycleCallbacks waits for the main activity, finds the bar in
 * the view tree (by the ids of its tabs, with a structural fallback) and gives it a LiquidGlassDrawable as its background.
 * That keeps it working when Instagram renames its classes, and when the bar is not found nothing at all changes.
 */
@SuppressWarnings("unused")
public final class LiquidGlassNavBar {
    private static final String MAIN_ACTIVITY_MARK = "MainActivity";
    private static final int MAX_SEARCHES = 80;
    private static final long SEARCH_GAP_MS = 350;
    private static final int MAX_DEPTH = 80;
    private static final int MAX_BAR_HEIGHT_DP = 130;
    private static final int MIN_BAR_HEIGHT_DP = 36;

    // Ids Instagram has used for the bar and its tabs. Only the names are matched, so a missing one costs nothing.
    private static final Set<String> CONTAINER_IDS = new HashSet<>(Arrays.asList(
            "tab_bar", "tab_bar_container", "bottom_tab_bar", "tab_bar_root", "floating_tab_bar",
            "bottom_navigation_bar", "bottom_navigation", "navigation_bar", "main_tab_bar"));
    private static final Set<String> TAB_IDS = new HashSet<>(Arrays.asList(
            "feed_tab", "clips_tab", "reels_tab", "search_tab", "explore_tab", "profile_tab", "direct_tab",
            "inbox_tab", "creation_tab", "news_tab", "activity_tab", "home_tab"));

    private static final Map<Activity, State> STATES = new WeakHashMap<>();
    private static boolean registered;
    private static boolean reportedMissing;

    private LiquidGlassNavBar() {
    }

    /** Called from Application.onCreate by the patch. */
    public static void init(Context context) {
        try {
            if (registered || context == null) return;
            Context app = context.getApplicationContext();
            if (!(app instanceof Application)) return;
            ((Application) app).registerActivityLifecycleCallbacks(new Callbacks());
            registered = true;
            // the share sheet is found the same way (at run time, in the view tree) and follows the same switch
            LiquidGlassShareSheet.init((Application) app);
        } catch (Throwable t) {
            KimoUtils.logger(t);
        }
    }

    // ------------------------------------------------------------------------------------------------ lifecycle

    private static final class Callbacks implements Application.ActivityLifecycleCallbacks {
        @Override
        public void onActivityResumed(Activity activity) {
            try {
                onResume(activity);
            } catch (Throwable t) {
                KimoUtils.logger(t);
            }
        }

        @Override
        public void onActivityDestroyed(Activity activity) {
            try {
                State state = STATES.remove(activity);
                if (state != null) state.detach();
            } catch (Throwable t) {
                KimoUtils.logger(t);
            }
        }

        @Override
        public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        }

        @Override
        public void onActivityStarted(Activity activity) {
        }

        @Override
        public void onActivityPaused(Activity activity) {
        }

        @Override
        public void onActivityStopped(Activity activity) {
        }

        @Override
        public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
        }
    }

    private static void onResume(Activity activity) {
        if (!activity.getClass().getName().contains(MAIN_ACTIVITY_MARK)) return;
        State state = STATES.get(activity);
        if (!Pref.liquidGlassNavBar()) {
            if (state != null) state.detach();
            return;
        }
        if (state == null) {
            state = new State(activity);
            STATES.put(activity, state);
        }
        state.searches = 0; // a new resume gets a fresh set of tries
        state.check();
    }

    // ------------------------------------------------------------------------------------------------ per activity

    private static final class State implements ViewTreeObserver.OnGlobalLayoutListener {
        private final Activity activity;
        private View host;
        private Drawable original;
        private LiquidGlassDrawable glass;
        private int searches;
        private long lastSearch;
        private ViewTreeObserver observer;
        private final List<View> plates = new ArrayList<>();
        private final List<Drawable> plateBackgrounds = new ArrayList<>();

        State(Activity activity) {
            this.activity = activity;
            View decor = activity.getWindow().getDecorView();
            observer = decor.getViewTreeObserver();
            if (observer.isAlive()) observer.addOnGlobalLayoutListener(this);
        }

        @Override
        public void onGlobalLayout() {
            try {
                check();
            } catch (Throwable t) {
                KimoUtils.logger(t);
            }
        }

        void check() {
            if (!Pref.liquidGlassNavBar()) {
                detach();
                return;
            }
            if (host != null) {
                if (host.isAttachedToWindow()) {
                    // Instagram can set its own background again (a theme change, a tab change)
                    if (host.getBackground() != glass && glass != null && !glass.isBroken()) {
                        host.setBackground(glass);
                    }
                    keepPlatesClear();
                    if (host instanceof ViewGroup) collectPlates(host, (ViewGroup) host, 0);
                    return;
                }
                release(); // the bar was thrown away and built again: find the new one
            }
            if (searches >= MAX_SEARCHES) return;
            long now = SystemClock.uptimeMillis();
            if (now - lastSearch < SEARCH_GAP_MS) return;
            lastSearch = now;
            searches++;

            View bar = locate(activity);
            if (bar == null) {
                if (searches == MAX_SEARCHES) reportMissing(activity);
                return;
            }
            attach(bar);
        }

        private void attach(View bar) {
            original = bar.getBackground();
            boolean dark = (activity.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            // a bar as wide as the screen is Instagram's classic one: the glass floats inside it as a pill
            int screenW = bar.getRootView().getWidth();
            boolean wide = screenW > 0 && bar.getWidth() >= screenW * 0.98f;
            float radius = wide ? -1f : radiusFor(original);
            glass = new LiquidGlassDrawable(bar, dark, radius, wide);
            host = bar;
            bar.setBackground(glass);
            clearPlates(bar);
            if (wide) clearWrappers(bar);
            KimoUtils.logger("LiquidGlass: attached to " + describe(activity.getResources(), bar));
        }

        /**
         * A plain view that fills the bar and has a background of its own (a solid plate behind the icons) would sit over
         * the glass. Take that background off, and put it back when the glass goes.
         */
        private void clearPlates(View bar) {
            if (!(bar instanceof ViewGroup)) return;
            collectPlates(bar, (ViewGroup) bar, 0);
        }

        /**
         * Looks for a solid fill that covers the bar, at any depth of its views: a plain view with any background, or a
         * view group with a plain colour or shape background (a ripple or a state list is left alone). Instagram can
         * put one back when a video starts to play under the bar, and then it sits over the glass as a solid bar.
         */
        private void collectPlates(View bar, ViewGroup group, int depth) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View c = group.getChildAt(i);
                Drawable bg = c.getBackground();
                boolean full = c.getWidth() >= bar.getWidth() * 0.9f && c.getHeight() >= bar.getHeight() * 0.9f;
                boolean solid = bg != null && (!(c instanceof ViewGroup)
                        || bg instanceof ColorDrawable || bg instanceof GradientDrawable);
                if (full && solid) {
                    if (!plates.contains(c)) {
                        plates.add(c);
                        plateBackgrounds.add(bg);
                        c.setBackground(null);
                    }
                } else if (c instanceof ViewGroup && depth < 4) {
                    collectPlates(bar, (ViewGroup) c, depth + 1);
                }
            }
        }

        /**
         * A solid wrapper around the bar (as tall as the bar, a little more) would show as a black strip around the
         * floating pill. Take its background off too.
         */
        private void clearWrappers(View bar) {
            int limit = bar.getHeight() + Math.round(80 * bar.getResources().getDisplayMetrics().density);
            ViewParent p = bar.getParent();
            for (int i = 0; i < 4 && p instanceof View; i++) {
                View wrapper = (View) p;
                if (wrapper.getHeight() > limit) break;
                Drawable bg = wrapper.getBackground();
                if (bg != null) {
                    plates.add(wrapper);
                    plateBackgrounds.add(bg);
                    wrapper.setBackground(null);
                }
                p = wrapper.getParent();
            }
        }

        /** Instagram can put a solid background back on a plate or wrapper: take it off again. */
        private void keepPlatesClear() {
            for (int i = 0; i < plates.size(); i++) {
                Drawable bg = plates.get(i).getBackground();
                if (bg != null) {
                    plateBackgrounds.set(i, bg);
                    plates.get(i).setBackground(null);
                }
            }
        }

        private void restorePlates() {
            for (int i = 0; i < plates.size(); i++) plates.get(i).setBackground(plateBackgrounds.get(i));
            plates.clear();
            plateBackgrounds.clear();
        }

        private void release() {
            plates.clear();
            plateBackgrounds.clear();
            if (glass != null) glass.release();
            glass = null;
            host = null;
            original = null;
        }

        /** Puts the bar's own background back and forgets it. */
        void detach() {
            if (host != null && glass != null && host.getBackground() == glass) host.setBackground(original);
            restorePlates();
            release();
        }
    }

    private static float radiusFor(Drawable original) {
        if (original instanceof GradientDrawable) {
            float r = ((GradientDrawable) original).getCornerRadius();
            if (r > 0f) return r;
        }
        return -1f; // a pill
    }

    // ------------------------------------------------------------------------------------------------ finding the bar

    /** The view that holds the tabs of the bottom bar, or null. */
    static View locate(Activity activity) {
        View decor = activity.getWindow().getDecorView();
        int screenW = decor.getWidth();
        int screenH = decor.getHeight();
        if (screenW <= 0 || screenH <= 0) return null;
        Resources res = activity.getResources();
        float density = res.getDisplayMetrics().density;

        Scan scan = new Scan(res, density, screenW, screenH);
        scan.walk(decor, 0);

        View bar = null;
        if (scan.container != null) bar = scan.container;
        if (bar == null && scan.tabs.size() >= 3) bar = commonAncestor(scan.tabs, 3);
        if (bar == null) bar = scan.bestStructural;
        if (bar == null) return null;
        bar = preferPill(bar, scan, screenW, density);
        return grow(bar, density, screenW);
    }

    /**
     * The floating bar is a pill with margins inside a wrapper as wide as the screen. If the view found is that wrapper,
     * the glass belongs on the pill: the highest view between the tabs and the wrapper that is narrower than the screen.
     */
    private static View preferPill(View bar, Scan scan, int screenW, float density) {
        if (!(bar instanceof ViewGroup) || bar.getWidth() < screenW * 0.95f) return bar;
        View row = scan.tabs.size() >= 3 ? commonAncestor(scan.tabs, 3) : scan.bestStructural;
        if (row == null || row == bar || !isInside((ViewGroup) bar, row)) return bar;
        float margin = 12 * density;
        View pill = null;
        View v = row;
        while (v != null && v != bar) {
            if (v.getWidth() >= screenW * 0.5f && v.getWidth() <= screenW - 2 * margin
                    && v.getHeight() >= MIN_BAR_HEIGHT_DP * density) pill = v;
            ViewParent p = v.getParent();
            v = p instanceof View ? (View) p : null;
        }
        return pill != null ? pill : bar;
    }

    /** If the view found is only a part of a wider pill (the tabs inside it), take the parent that is the pill. */
    private static View grow(View bar, float density, int screenW) {
        View current = bar;
        for (int i = 0; i < 3; i++) {
            if (current.getWidth() >= screenW * 0.6f) break;
            ViewParent p = current.getParent();
            if (!(p instanceof ViewGroup)) break;
            ViewGroup parent = (ViewGroup) p;
            if (parent.getHeight() > MAX_BAR_HEIGHT_DP * density || parent.getWidth() > screenW) break;
            current = parent;
        }
        return current;
    }

    private static View commonAncestor(List<View> views, int need) {
        View first = views.get(0);
        ViewParent p = first.getParent();
        while (p instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) p;
            int count = 0;
            for (View v : views) if (isInside(g, v)) count++;
            if (count >= need) return g;
            p = g.getParent();
        }
        return null;
    }

    private static boolean isInside(ViewGroup ancestor, View v) {
        ViewParent p = v.getParent();
        while (p != null) {
            if (p == ancestor) return true;
            p = p.getParent();
        }
        return false;
    }

    private static final class Scan {
        final Resources res;
        final float density;
        final int screenW;
        final int screenH;
        final int[] loc = new int[2];
        final List<View> tabs = new ArrayList<>();
        View container;
        View bestStructural;
        private int bestScore;

        Scan(Resources res, float density, int screenW, int screenH) {
            this.res = res;
            this.density = density;
            this.screenW = screenW;
            this.screenH = screenH;
        }

        void walk(View v, int depth) {
            if (depth > MAX_DEPTH || v.getVisibility() != View.VISIBLE) return;
            String name = idName(res, v);
            if (name != null) {
                if (container == null && v instanceof ViewGroup && CONTAINER_IDS.contains(name) && isBarSized(v)) {
                    container = v;
                } else if (TAB_IDS.contains(name)) {
                    tabs.add(v);
                }
            }
            if (!(v instanceof ViewGroup)) return;
            ViewGroup g = (ViewGroup) v;
            scoreStructural(g);
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), depth + 1);
        }

        private boolean isBarSized(View v) {
            if (v.getWidth() < screenW * 0.5f) return false;
            float hDp = v.getHeight() / density;
            if (hDp < MIN_BAR_HEIGHT_DP || hDp > MAX_BAR_HEIGHT_DP) return false;
            v.getLocationInWindow(loc);
            return loc[1] + v.getHeight() > screenH * 0.6f;
        }

        /** A row near the bottom, wide, not tall, with a handful of children that can be tapped. */
        private void scoreStructural(ViewGroup g) {
            int n = g.getChildCount();
            if (n < 3 || n > 8 || !isBarSized(g)) return;
            int tappable = 0;
            for (int i = 0; i < n; i++) {
                View c = g.getChildAt(i);
                if (c.getVisibility() == View.VISIBLE
                        && (c.isClickable() || c.getContentDescription() != null)) tappable++;
            }
            if (tappable < 3) return;
            // the most tappable children first, then the smallest box (the most specific row)
            int score = tappable * 100000 - (g.getWidth() * g.getHeight() / 100);
            if (bestStructural == null || score > bestScore) {
                bestStructural = g;
                bestScore = score;
            }
        }
    }

    private static String idName(Resources res, View v) {
        int id = v.getId();
        if (id == View.NO_ID || (id >>> 24) == 0) return null;
        try {
            return res.getResourceEntryName(id);
        } catch (Resources.NotFoundException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------------------------------------ diagnostics

    private static String describe(Resources res, View v) {
        String name = idName(res, v);
        return v.getClass().getName() + (name != null ? " #" + name : "")
                + " " + v.getWidth() + "x" + v.getHeight();
    }

    /** Once per run: say that the bar was not found and leave a list of what is at the bottom of the screen. */
    private static void reportMissing(Activity activity) {
        if (reportedMissing) return;
        reportedMissing = true;
        try {
            Resources res = activity.getResources();
            View decor = activity.getWindow().getDecorView();
            StringBuilder out = new StringBuilder("Liquid glass nav bar: bar not found. Views in the bottom third:\n");
            dump(res, decor, 0, decor.getHeight(), new int[2], new int[]{0}, out);
            KimoUtils.logger(out.toString());
            KimoUtils.kimoWriteFile("liquid_glass_debug.txt", out.toString(), false);
            KimoUtils.toast("Liquid glass: couldn't find the nav bar (details in Downloads/Kimo)");
        } catch (Throwable t) {
            KimoUtils.logger(t);
        }
    }

    private static void dump(Resources res, View v, int depth, int screenH, int[] loc, int[] lines, StringBuilder out) {
        if (lines[0] > 250 || depth > MAX_DEPTH || v.getVisibility() != View.VISIBLE) return;
        v.getLocationInWindow(loc);
        boolean low = loc[1] + v.getHeight() > screenH * 0.66f && v.getHeight() > 0;
        if (low) {
            lines[0]++;
            for (int i = 0; i < depth; i++) out.append("  ");
            out.append(describe(res, v)).append(" @").append(loc[0]).append(',').append(loc[1]);
            if (v.isClickable()) out.append(" clickable");
            if (v.getContentDescription() != null) out.append(" desc=\"").append(v.getContentDescription()).append('"');
            out.append('\n');
        }
        if (!(v instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) dump(res, g.getChildAt(i), depth + 1, screenH, loc, lines, out);
    }
}
