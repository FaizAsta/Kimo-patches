/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.sheet;

import android.app.Activity;
import android.app.Application;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.AbsListView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import app.morphe.extension.crimera.KimoUtils;
import app.morphe.extension.instagram.constants.UI;
import app.morphe.extension.instagram.patches.navigation.glass.LiquidGlassDrawable;
import app.morphe.extension.instagram.utils.Pref;

/**
 * Liquid glass for the share sheet (the sheet that opens from the share button of a reel or a post): the frame of the
 * sheet, its search bar, the round button next to the search bar, and the round buttons of the row at the bottom
 * (copy link, add to story, share and so on).
 *
 * <p>Like the nav bar, this needs no bytecode hook of its own. {@link app.morphe.extension.instagram.patches.navigation.LiquidGlassNavBar#init}
 * calls {@link #init}, an ActivityLifecycleCallbacks waits for Instagram's activities, and a layout listener on each
 * window looks for the sheet in the view tree. It follows the same switch as the bottom bar.
 *
 * <p>Instagram's ids for the sheet are not known here (and change between versions), so the sheet is found by what it is
 * made of, not by name:
 * <ul>
 *   <li>the <b>frame</b> is a panel as wide as the screen that ends at the bottom of it, between a quarter and nine tenths
 *   of its height, that has a <b>search field</b> in its upper part (an EditText, or a text that says "search"), or a
 *   <b>row of four or more round-ish views</b> (28 to 72 dp, about square, with no text) in its lower part;</li>
 *   <li>the <b>search bar</b> is the highest parent of the search field that is still a thin pill (up to 72 dp tall) and
 *   does not also hold another button;</li>
 *   <li>the <b>round button</b> next to it is an about square view in the same row, with a circle behind it;</li>
 *   <li>the <b>bottom buttons</b> are the views of that bottom row that have a circle of their own. An app icon that is
 *   drawn as a picture (the green WhatsApp circle) has no circle behind it, so it is left as it is.</li>
 * </ul>
 *
 * <p>Glass is see-through, so any original fill left under it would show through and the sheet would look unchanged (the
 * same reason the real heart and plus buttons of the home header are made transparent under their glass copies). So while
 * the glass is on, every original fill that would sit under it is taken off, and put back when the glass goes:
 * <ul>
 *   <li>around the sheet: the wrapper views about as tall as the sheet (not the dimmed screen behind it, which stays);</li>
 *   <li>inside the sheet: every view as wide as the sheet that has a solid fill of the sheet's own colour (or a fill of an
 *   unknown kind that is not tappable), at any depth, not inside lists. A coloured button (the blue Send) is left alone;</li>
 *   <li>inside each glass part: the fills of its inner views (the field's own background, a circle drawn on a child).</li>
 * </ul>
 * Every background is put back when the switch is off or when the sheet closes.
 *
 * <p>What it sees is written to Downloads/Kimo/liquid_glass_debug.txt (a few dozen lines per run, no more): that it is
 * watching a window, the bottom panels it did not take for the sheet, what it found in the sheet it took, and the views of
 * a sheet that ended up with fewer than three glass parts. If Instagram puts the sheet in a window of its own (a dialog),
 * the log says the window lost focus: the sheet is then not in the activity's view tree and this cannot reach it.
 */
@SuppressWarnings("unused")
public final class LiquidGlassShareSheet {
    private static final String ACTIVITY_PREFIX = "com.instagram.";
    private static final String DEBUG_FILE = "liquid_glass_debug.txt";

    private static final long SCAN_GAP_MS = 300;       // looking for a sheet: at most this often
    private static final long KEEP_GAP_MS = 150;       // keeping a sheet's glass in place: at most this often
    private static final int MAX_DEPTH = 40;
    private static final int MAX_NODES = 4000;         // views looked at per search for a sheet, so a big tree costs little
    private static final int LIST_CHILDREN = 30;       // a group with more children than this is a list

    // the frame
    private static final float PANEL_MIN_W = 0.95f;    // of the window
    private static final float PANEL_MIN_H = 0.25f;
    private static final float PANEL_MAX_H = 0.90f;
    private static final float PANEL_BOTTOM = 0.90f;   // the panel ends this far down the window or lower
    private static final float PANEL_TOP = 0.10f;      // and starts this far down or lower
    private static final float RADIUS_DEFAULT_DP = 24f;
    private static final float RADIUS_MIN_DP = 12f;
    private static final float RADIUS_MAX_DP = 40f;
    private static final float TINT_SCALE = 1.8f;      // a sheet has text on it: a stronger tint than the bar
    private static final float WRAPPER_EXTRA_DP = 80f; // a parent up to this much taller than the sheet is a wrapper of it
    private static final int WRAPPER_LEVELS = 5;

    // the parts
    private static final float SEARCH_MIN_W = 0.15f;   // of the panel (a field that wraps its hint is not wide)
    private static final float SEARCH_ZONE = 0.40f;    // the search field is in this top share of the panel
    private static final float PILL_MAX_DP = 72f;
    private static final float PILL_MAX_W = 0.97f;     // of the panel: a view this wide is the row, not the pill
    private static final float ROW_ZONE = 0.65f;       // the bottom row is in the share of the panel below this
    private static final float ROW_TOLERANCE_DP = 10f; // views whose centres are this close are in one row
    private static final int ROW_MIN_ITEMS = 3;        // a row for the glass parts
    private static final int ROW_SURE_ITEMS = 4;       // a row that is enough to take a panel for the sheet (no search field)
    private static final float CIRCLE_MIN_DP = 28f;
    private static final float CIRCLE_MAX_DP = 72f;
    private static final float LAYER_SHARE = 0.5f;     // a layer this big (of its button) is part of the button

    // fills
    private static final float PLATE_MIN_W = 0.9f;     // of the panel
    private static final float PLATE_MIN_H_DP = 24f;   // a thin line (the divider above the bottom row) is not a plate
    private static final int FILL_MIN_ALPHA = 0xB0;    // a fill that is more see-through than this does not hide the glass
    private static final int COLOR_NEAR = 24;          // per channel: the same colour as the sheet's own

    // the log
    private static final int MAX_NOTES = 30;
    private static final int MAX_DUMPS = 4;
    private static final int MAX_PANEL_LINES = 8;
    private static final int MAX_FOCUS_NOTES = 4;
    private static final int SETTLE_AFTER = 4;         // maintain passes after which what was found is written down

    private static final Map<Activity, State> STATES = new WeakHashMap<>();
    private static final Set<View> DUMPED = Collections.newSetFromMap(new WeakHashMap<View, Boolean>());
    private static final Set<String> PANELS = new HashSet<>();
    private static boolean registered;
    private static int notes;
    private static int dumps;
    private static int focusNotes;
    private static int watchNotes;

    private LiquidGlassShareSheet() {
    }

    /** Called once from LiquidGlassNavBar.init (which the patch calls from Application.onCreate). */
    public static void init(Application app) {
        try {
            if (registered || app == null) return;
            app.registerActivityLifecycleCallbacks(new Callbacks());
            registered = true;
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
                if (state != null) state.destroy();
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
        if (!activity.getClass().getName().startsWith(ACTIVITY_PREFIX)) return;
        State state = STATES.get(activity);
        if (!Pref.liquidGlassNavBar()) {
            if (state != null) state.detach();
            return;
        }
        if (state == null) {
            state = new State(activity);
            STATES.put(activity, state);
        }
        state.request();
    }

    // ------------------------------------------------------------------------------------------------ per window

    private static final class State implements ViewTreeObserver.OnGlobalLayoutListener,
            ViewTreeObserver.OnWindowFocusChangeListener {
        private final String name;
        private final View decor;
        private ViewTreeObserver observer;
        private Sheet sheet;
        private long last;
        private boolean trailingPosted;
        private final Runnable trailing = this::onTrailing;

        State(Activity activity) {
            this.name = activity.getClass().getName();
            this.decor = activity.getWindow().getDecorView();
            bind();
            if (watchNotes < 3) {
                watchNotes++;
                note("share sheet glass is watching " + name);
            }
        }

        private void bind() {
            observer = decor.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.addOnGlobalLayoutListener(this);
                observer.addOnWindowFocusChangeListener(this);
            }
        }

        private void unbind() {
            if (observer != null && observer.isAlive()) {
                observer.removeOnGlobalLayoutListener(this);
                observer.removeOnWindowFocusChangeListener(this);
            }
            observer = null;
        }

        @Override
        public void onGlobalLayout() {
            try {
                request();
            } catch (Throwable t) {
                KimoUtils.logger(t);
            }
        }

        /** A window that is open over this one takes its focus: a sheet in a dialog of its own is out of reach from here. */
        @Override
        public void onWindowFocusChanged(boolean hasFocus) {
            try {
                if (hasFocus || focusNotes >= MAX_FOCUS_NOTES || !Pref.liquidGlassNavBar()) return;
                focusNotes++;
                note("window focus lost in " + name + ": a dialog, a popup or another window is open over it ("
                        + (sheet != null ? "the share sheet glass is on" : "no share sheet found in this window") + ")");
            } catch (Throwable t) {
                KimoUtils.logger(t);
            }
        }

        private void onTrailing() {
            trailingPosted = false;
            try {
                request();
            } catch (Throwable t) {
                KimoUtils.logger(t);
            }
        }

        /**
         * Does the work now, or a little later: layout passes come in bursts (an animation, a scroll), and a sheet that is
         * still being filled in settles on the last one. So a pass that is too soon after the last work leaves one
         * delayed call behind, and a window that is not changing costs nothing.
         */
        void request() {
            long now = SystemClock.uptimeMillis();
            long gap = sheet != null ? KEEP_GAP_MS : SCAN_GAP_MS;
            long since = now - last;
            if (since < gap) {
                if (!trailingPosted) {
                    trailingPosted = true;
                    decor.postDelayed(trailing, gap - since + 20);
                }
                return;
            }
            last = now;
            run();
        }

        private void run() {
            if (!Pref.liquidGlassNavBar()) {
                detach();
                return;
            }
            if (observer != decor.getViewTreeObserver()) {
                unbind();
                bind();
            }
            if (sheet != null) {
                if (sheet.alive()) {
                    sheet.maintain();
                    return;
                }
                sheet.release(); // closed (taken out of the window, or hidden): look for the next one
                sheet = null;
            }
            Finder found = locate(decor);
            if (found != null) {
                sheet = new Sheet(found);
                sheet.attach();
            }
        }

        /** Puts every background back and forgets the sheet (the switch is off). */
        void detach() {
            if (sheet != null) {
                sheet.release();
                sheet = null;
            }
        }

        void destroy() {
            detach();
            unbind();
            decor.removeCallbacks(trailing);
            trailingPosted = false;
        }
    }

    // ------------------------------------------------------------------------------------------------ the sheet

    /** A glass on a part of the sheet: what to put back, and the glass itself. */
    private static final class Part {
        final View view;
        final Drawable original;
        final LiquidGlassDrawable glass;
        final boolean dark;
        final List<View> layers = new ArrayList<>();
        final List<Drawable> layerBackgrounds = new ArrayList<>();

        Part(View view, boolean dark) {
            this.view = view;
            this.dark = dark;
            this.original = view.getBackground();
            // the radius the part had (a rounded search bar stays one), a pill (a circle on a square) if it had none
            this.glass = new LiquidGlassDrawable(view, dark, radiusFor(original), false);
        }

        void attach() {
            view.setBackground(glass);
            clearLayers();
            KimoUtils.logger("LiquidGlass: share sheet part " + describe(view));
        }

        void keep() {
            if (!glass.isBroken() && view.getBackground() != glass) view.setBackground(glass);
            clearLayers();
        }

        /** A fill on an inner view about as big as the part would sit over the glass: take it off (and keep it). */
        private void clearLayers() {
            for (int i = 0; i < layers.size(); i++) {
                Drawable bg = layers.get(i).getBackground();
                if (bg != null) {
                    layerBackgrounds.set(i, bg);
                    layers.get(i).setBackground(null);
                }
            }
            if (view instanceof ViewGroup) collectLayers((ViewGroup) view, 0);
        }

        private void collectLayers(ViewGroup group, int depth) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                boolean big = child.getWidth() >= view.getWidth() * LAYER_SHARE
                        && child.getHeight() >= view.getHeight() * LAYER_SHARE;
                Drawable bg = child.getBackground();
                if (big && isFill(child, bg) && !layers.contains(child)) {
                    layers.add(child);
                    layerBackgrounds.add(bg);
                    child.setBackground(null);
                }
                if (child instanceof ViewGroup && depth < 3) collectLayers((ViewGroup) child, depth + 1);
            }
        }

        void restore() {
            glass.release();
            if (view.getBackground() == glass) view.setBackground(original);
            for (int i = 0; i < layers.size(); i++) layers.get(i).setBackground(layerBackgrounds.get(i));
            layers.clear();
            layerBackgrounds.clear();
        }
    }

    private static final class Sheet {
        private final Finder finder;
        private final View root;
        private final Drawable original;
        private final Integer sheetColor;   // the colour of the sheet's own fill, if it is a plain one
        private final LiquidGlassDrawable glass;
        private final boolean dark;
        private final List<Part> parts = new ArrayList<>();
        private final List<View> plates = new ArrayList<>();
        private final List<Drawable> plateBackgrounds = new ArrayList<>();
        private int wrappers;
        private int maintains;
        private boolean reported;

        Sheet(Finder finder) {
            this.finder = finder;
            this.root = finder.panel;
            this.dark = UI.isDarkMode();
            this.original = root.getBackground();
            this.sheetColor = fillColor(original);
            float r = topRadius(original, finder.density);
            // the glass box goes on below the view, so only the top corners are rounded and the bottom rim is off screen
            this.glass = new LiquidGlassDrawable(root, dark, r, false, 2f * r, TINT_SCALE);
        }

        boolean alive() {
            return root.isAttachedToWindow() && root.isShown();
        }

        void attach() {
            root.setBackground(glass);
            refreshPlates();
            updateParts();
            note("share sheet glass on " + describe(root) + ", parts: " + parts.size());
        }

        /** Runs after every burst of layout passes while the sheet is open. */
        void maintain() {
            // Instagram can set its own background again (a theme change, a new page of the sheet)
            if (!glass.isBroken() && root.getBackground() != glass) root.setBackground(glass);
            keepPlatesClear();
            refreshPlates();
            updateParts();
            maintains++;
            if (!reported && maintains >= SETTLE_AFTER) {
                reported = true;
                report();
            }
        }

        /** What was found, once the sheet has had time to fill in; the views of the sheet if a lot is missing. */
        private void report() {
            note("share sheet glass settled: frame " + describe(root) + "; " + finder.summary() + "; glass on "
                    + parts.size() + " parts; " + plates.size() + " original fills taken off (" + wrappers
                    + " around the sheet)");
            if (parts.size() < 3) {
                dump("share sheet: glass is on the frame but on fewer than 3 parts. The views of the sheet:", root);
            }
        }

        private void updateParts() {
            List<View> wanted = new ArrayList<>();
            finder.findParts(wanted);
            for (int i = parts.size() - 1; i >= 0; i--) {
                Part p = parts.get(i);
                if (!wanted.contains(p.view) || !p.view.isAttachedToWindow() || p.dark != dark) {
                    p.restore();
                    parts.remove(i);
                }
            }
            for (int i = 0; i < wanted.size(); i++) {
                View v = wanted.get(i);
                Part p = partOf(v);
                if (p == null) {
                    p = new Part(v, dark);
                    parts.add(p);
                    p.attach();
                } else {
                    p.keep();
                }
            }
        }

        private Part partOf(View v) {
            for (int i = 0; i < parts.size(); i++) if (parts.get(i).view == v) return parts.get(i);
            return null;
        }

        private boolean isPart(View v) {
            return partOf(v) != null;
        }

        // ---------------------------------------------------------------------------------------- original fills

        private void refreshPlates() {
            collectWrappers();
            if (root instanceof ViewGroup) collectPlates((ViewGroup) root, 0);
        }

        private void takeOff(View v, Drawable bg) {
            plates.add(v);
            plateBackgrounds.add(bg);
            v.setBackground(null);
        }

        /**
         * The parents of the sheet that are about as tall as it are its wrappers: the rounded fill of the sheet is often on
         * one of them, not on the view that was found. It would sit under the glass, so it is taken off (any fill, as
         * the nav bar does). The dimmed screen behind the sheet is far taller, and stays.
         */
        private void collectWrappers() {
            float limit = root.getHeight() + WRAPPER_EXTRA_DP * finder.density;
            ViewParent p = root.getParent();
            for (int i = 0; i < WRAPPER_LEVELS && p instanceof View; i++) {
                View w = (View) p;
                if (w.getHeight() > limit) break;
                Drawable bg = w.getBackground();
                if (bg != null && !isInteractionBg(bg) && !plates.contains(w)) {
                    takeOff(w, bg);
                    wrappers++;
                }
                p = w.getParent();
            }
        }

        /**
         * A fill that covers the sheet from inside (the colour of the frame on an inner view, the plate behind the bottom
         * row) would sit over the glass. Look for them below the frame, in its groups (not inside lists), at any depth up
         * to six, and take them off.
         */
        private void collectPlates(ViewGroup group, int depth) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View c = group.getChildAt(i);
                if (c.getVisibility() != View.VISIBLE || isPart(c)) continue;
                Drawable bg = c.getBackground();
                boolean wide = c.getWidth() >= root.getWidth() * PLATE_MIN_W;
                boolean tall = c.getHeight() >= PLATE_MIN_H_DP * finder.density;
                if (wide && tall && isPlate(c, bg) && !plates.contains(c)) takeOff(c, bg);
                if (c instanceof ViewGroup && depth < 6 && !isList((ViewGroup) c)) collectPlates((ViewGroup) c, depth + 1);
            }
        }

        /**
         * Whether a fill on a view as wide as the sheet is the sheet's own. A fill of the sheet's colour is. A fill of
         * another colour (the blue Send button) is not, and neither is one that is see-through anyway. A fill whose colour
         * cannot be read is, unless the view is tappable (then it is probably a button).
         */
        private boolean isPlate(View c, Drawable bg) {
            if (bg == null || isInteractionBg(bg)) return false;
            Integer color = fillColor(bg);
            if (color != null) {
                if (Color.alpha(color) < FILL_MIN_ALPHA) return false;
                if (sheetColor != null) return near(color, sheetColor);
            }
            return !c.isClickable();
        }

        /** Instagram can put a fill back on a view that was cleared: take it off again. */
        private void keepPlatesClear() {
            for (int i = 0; i < plates.size(); i++) {
                Drawable bg = plates.get(i).getBackground();
                if (bg != null) {
                    plateBackgrounds.set(i, bg);
                    plates.get(i).setBackground(null);
                }
            }
        }

        void release() {
            for (int i = 0; i < parts.size(); i++) parts.get(i).restore();
            parts.clear();
            for (int i = 0; i < plates.size(); i++) plates.get(i).setBackground(plateBackgrounds.get(i));
            plates.clear();
            plateBackgrounds.clear();
            glass.release();
            if (root.getBackground() == glass) root.setBackground(original);
        }
    }

    // ------------------------------------------------------------------------------------------------ finding the sheet

    /** Looks for the share sheet in the window. Null if there is none. */
    private static Finder locate(View decor) {
        int screenW = decor.getWidth();
        int screenH = decor.getHeight();
        if (screenW <= 0 || screenH <= 0 || !(decor instanceof ViewGroup)) return null;
        Walk walk = new Walk(screenW, screenH);
        return walk.find(decor, 0);
    }

    private static final class Walk {
        final int screenW;
        final int screenH;
        final int[] loc = new int[2];
        int budget = MAX_NODES;

        Walk(int screenW, int screenH) {
            this.screenW = screenW;
            this.screenH = screenH;
        }

        /**
         * The outermost panel in the tree that has the shape of a bottom sheet and is made like the share sheet. The
         * children are looked at from the last one (painted on top, where a sheet is) to the first. A panel with the
         * shape that is not the share sheet is searched inside (the sheet can be in a taller wrapper), and written to
         * the log once.
         */
        Finder find(View v, int depth) {
            if (budget-- <= 0 || depth > MAX_DEPTH || v.getVisibility() != View.VISIBLE) return null;
            if (!(v instanceof ViewGroup)) return null;
            ViewGroup g = (ViewGroup) v;
            if (isPanelShaped(g)) {
                Finder finder = new Finder(g);
                if (finder.isShareSheet()) return finder;
                logPanel(finder);
            }
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                Finder found = find(g.getChildAt(i), depth + 1);
                if (found != null) return found;
            }
            return null;
        }

        /** As wide as the window, ends at the bottom of it, and between a quarter and nine tenths of its height. */
        private boolean isPanelShaped(ViewGroup g) {
            int w = g.getWidth();
            int h = g.getHeight();
            if (w < screenW * PANEL_MIN_W || h < screenH * PANEL_MIN_H || h > screenH * PANEL_MAX_H) return false;
            g.getLocationInWindow(loc);
            return loc[1] + h >= screenH * PANEL_BOTTOM && loc[1] >= screenH * PANEL_TOP;
        }

        /**
         * A bottom panel that was not taken for the sheet: one line in the log (once per kind and size, a few per run),
         * and its views if it has an input field or a row of buttons, which a share sheet that is made in another way
         * would also have.
         */
        private void logPanel(Finder f) {
            if (PANELS.size() >= MAX_PANEL_LINES) return;
            String key = f.panel.getClass().getName() + " " + f.panel.getWidth() + "x" + f.panel.getHeight();
            if (!PANELS.add(key)) return;
            boolean editText = hasEditText(f.panel, 0, new int[]{400});
            int row = f.row().size();
            note("bottom panel not taken for the share sheet: " + describe(f.panel) + " children=" + f.panel.getChildCount()
                    + " search=" + (f.search() != null) + " row=" + row + " editText=" + editText);
            if (editText || row >= ROW_MIN_ITEMS) dump("a bottom panel with an input field or a row of buttons:", f.panel);
        }
    }

    /** What is inside one panel: the search field, the bottom row, and from them the parts that get the glass. */
    private static final class Finder {
        final ViewGroup panel;
        final float density;
        private final int[] loc = new int[2];
        private final int[] loc2 = new int[2];
        private int budget;

        Finder(ViewGroup panel) {
            this.panel = panel;
            this.density = panel.getResources().getDisplayMetrics().density;
        }

        /** A bottom panel with a search field, or with a row of four buttons or more. */
        boolean isShareSheet() {
            return search() != null || row().size() >= ROW_SURE_ITEMS;
        }

        void findParts(List<View> out) {
            TextView search = search();
            if (search != null) {
                View pill = pillOf(search);
                if (pill != panel) out.add(pill);
                View button = buttonBeside(pill);
                if (button != null && !out.contains(button)) out.add(button);
            }
            List<View> row = row();
            if (row.size() >= ROW_MIN_ITEMS) {
                for (int i = 0; i < row.size(); i++) {
                    View v = row.get(i);
                    if (!out.contains(v) && hasCircle(v)) out.add(v);
                }
            }
        }

        /** What was found, for the log. */
        String summary() {
            TextView search = search();
            View pill = search != null ? pillOf(search) : null;
            View button = pill != null ? buttonBeside(pill) : null;
            List<View> row = row();
            int circles = 0;
            for (int i = 0; i < row.size(); i++) if (hasCircle(row.get(i))) circles++;
            return "search=" + (search != null ? describe(search) : "none")
                    + "; bar=" + (pill != null ? describe(pill) : "none")
                    + "; button=" + (button != null ? describe(button) : "none")
                    + "; bottom row=" + row.size() + " views, " + circles + " with a circle";
        }

        // ---------------------------------------------------------------------------------------- the search field

        /** The search field in the upper part of the panel: an EditText, or a text that says "search". Null if none. */
        TextView search() {
            budget = 700;
            return searchWalk(panel, 0);
        }

        private TextView searchWalk(View v, int depth) {
            if (budget-- <= 0 || depth > 14 || v.getVisibility() != View.VISIBLE) return null;
            if (v instanceof TextView && isSearchField((TextView) v)) return (TextView) v;
            if (!(v instanceof ViewGroup)) return null;
            ViewGroup g = (ViewGroup) v;
            if (v != panel && isList(g)) return null;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView found = searchWalk(g.getChildAt(i), depth + 1);
                if (found != null) return found;
            }
            return null;
        }

        private boolean isSearchField(TextView t) {
            if (t.getWidth() < panel.getWidth() * SEARCH_MIN_W || t.getHeight() > PILL_MAX_DP * density) return false;
            if (!(t instanceof EditText) && !mentionsSearch(t)) return false;
            t.getLocationInWindow(loc);
            panel.getLocationInWindow(loc2);
            float centre = loc[1] + t.getHeight() / 2f - loc2[1];
            return centre <= panel.getHeight() * SEARCH_ZONE;
        }

        private static boolean mentionsSearch(TextView t) {
            return has(t.getHint()) || has(t.getText()) || has(t.getContentDescription());
        }

        private static boolean has(CharSequence s) {
            return s != null && s.toString().toLowerCase(Locale.ROOT).contains("search");
        }

        /**
         * The search bar: the highest parent of the field that is still a thin pill. It stops below a parent that is as
         * wide as the panel (that is the row) or that also holds another round button.
         */
        private View pillOf(View field) {
            View best = field;
            View v = field;
            while (true) {
                ViewParent p = v.getParent();
                if (!(p instanceof ViewGroup) || p == panel) break;
                ViewGroup parent = (ViewGroup) p;
                if (parent.getHeight() > PILL_MAX_DP * density || parent.getWidth() > panel.getWidth() * PILL_MAX_W) break;
                if (holdsOtherButton(parent, v)) break;
                best = parent;
                v = parent;
            }
            return best;
        }

        private boolean holdsOtherButton(ViewGroup parent, View except) {
            for (int i = 0; i < parent.getChildCount(); i++) {
                View c = parent.getChildAt(i);
                if (c != except && c.getVisibility() == View.VISIBLE && isCircleSized(c) && tappable(c)) return true;
            }
            return false;
        }

        /** The round button next to the search bar: in the same row, in the pill's parent or a little higher. */
        private View buttonBeside(View pill) {
            View branch = pill;
            ViewParent p = pill.getParent();
            for (int up = 0; up < 3 && p instanceof ViewGroup && p != panel; up++) {
                ViewGroup g = (ViewGroup) p;
                for (int i = 0; i < g.getChildCount(); i++) {
                    View c = g.getChildAt(i);
                    if (c == branch || c.getVisibility() != View.VISIBLE) continue;
                    if (isCircleSized(c) && hasCircle(c) && sameRow(c, pill)) return c;
                }
                branch = g;
                p = g.getParent();
            }
            return null;
        }

        private boolean sameRow(View a, View b) {
            a.getLocationInWindow(loc);
            b.getLocationInWindow(loc2);
            int top = Math.max(loc[1], loc2[1]);
            int bottom = Math.min(loc[1] + a.getHeight(), loc2[1] + b.getHeight());
            return bottom - top >= 0.5f * Math.min(a.getHeight(), b.getHeight());
        }

        // ---------------------------------------------------------------------------------------- the bottom row

        private final class Item {
            final View view;
            final int centreY;

            Item(View view, int centreY) {
                this.view = view;
                this.centreY = centreY;
            }
        }

        /**
         * The row of round-ish views in the lower part of the panel: the lowest group of three or more about-square
         * views (28 to 72 dp, no text inside them) whose centres are at the same height. Empty if there is none.
         */
        List<View> row() {
            panel.getLocationInWindow(loc2);
            int regionTop = Math.round(loc2[1] + panel.getHeight() * ROW_ZONE);
            List<Item> items = new ArrayList<>();
            budget = 500;
            rowWalk(panel, 0, regionTop, items);
            List<View> best = new ArrayList<>();
            if (items.size() < ROW_MIN_ITEMS) return best;
            Collections.sort(items, new Comparator<Item>() {
                @Override
                public int compare(Item a, Item b) {
                    return Integer.compare(a.centreY, b.centreY);
                }
            });
            int tolerance = Math.round(ROW_TOLERANCE_DP * density);
            int start = 0;
            for (int i = 1; i <= items.size(); i++) {
                if (i == items.size() || items.get(i).centreY - items.get(start).centreY > tolerance) {
                    if (i - start >= ROW_MIN_ITEMS) {
                        best.clear(); // the groups come from the top down: the last good one is the lowest
                        for (int k = start; k < i; k++) best.add(items.get(k).view);
                    }
                    start = i;
                }
            }
            return best;
        }

        private void rowWalk(View v, int depth, int regionTop, List<Item> out) {
            if (budget-- <= 0 || depth > 9 || v.getVisibility() != View.VISIBLE) return;
            v.getLocationInWindow(loc);
            int top = loc[1];
            int height = v.getHeight();
            if (top + height < regionTop) return; // all of it is above the row
            if (v != panel && isCircleSized(v) && top + height / 2 >= regionTop && !containsText(v, 0)) {
                out.add(new Item(v, top + height / 2));
                return;
            }
            if (!(v instanceof ViewGroup)) return;
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) rowWalk(g.getChildAt(i), depth + 1, regionTop, out);
        }

        private boolean isCircleSized(View v) {
            int w = v.getWidth();
            int h = v.getHeight();
            if (w <= 0 || h <= 0) return false;
            float wDp = w / density;
            float hDp = h / density;
            if (wDp < CIRCLE_MIN_DP || wDp > CIRCLE_MAX_DP || hDp < CIRCLE_MIN_DP || hDp > CIRCLE_MAX_DP) return false;
            return Math.abs(w - h) <= 0.2f * Math.max(w, h);
        }
    }

    // ------------------------------------------------------------------------------------------------ view helpers

    /** A group that is a list (its items are not part of the sheet's frame): a list view, a recycler, a pager, a long group. */
    private static boolean isList(ViewGroup g) {
        if (g instanceof AbsListView || g.getChildCount() > LIST_CHILDREN) return true;
        String name = g.getClass().getName();
        return name.contains("RecyclerView") || name.contains("Pager");
    }

    private static boolean containsText(View v, int depth) {
        if (v.getVisibility() != View.VISIBLE) return false;
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            return t != null && t.length() > 0;
        }
        if (v instanceof ViewGroup && depth < 4) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (containsText(g.getChildAt(i), depth + 1)) return true;
        }
        return false;
    }

    private static boolean hasEditText(View v, int depth, int[] budget) {
        if (budget[0]-- <= 0 || depth > 14 || v.getVisibility() != View.VISIBLE) return false;
        if (v instanceof EditText) return true;
        if (!(v instanceof ViewGroup)) return false;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) if (hasEditText(g.getChildAt(i), depth + 1, budget)) return true;
        return false;
    }

    private static boolean tappable(View v) {
        if (v.isClickable()) return true;
        if (!(v instanceof ViewGroup)) return false;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.getVisibility() == View.VISIBLE && (c.isClickable() || tappable(c))) return true;
        }
        return false;
    }

    /** The view has a background of its own, or a layer about as big as it has one: that is the circle. */
    private static boolean hasCircle(View button) {
        if (button.getBackground() != null) return true;
        if (!(button instanceof ViewGroup)) return false;
        return layerWithFill(button, (ViewGroup) button, 0);
    }

    private static boolean layerWithFill(View button, ViewGroup group, int depth) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View c = group.getChildAt(i);
            boolean big = c.getWidth() >= button.getWidth() * LAYER_SHARE
                    && c.getHeight() >= button.getHeight() * LAYER_SHARE;
            if (big && isFill(c, c.getBackground())) return true;
            if (c instanceof ViewGroup && depth < 3 && layerWithFill(button, (ViewGroup) c, depth + 1)) return true;
        }
        return false;
    }

    /** A fill: any background of a plain view, a background that is not a ripple or a state list on a group. */
    private static boolean isFill(View layer, Drawable bg) {
        if (bg == null) return false;
        return !(layer instanceof ViewGroup) || !isInteractionBg(bg);
    }

    /** A ripple or a state list is how a tappable view reacts to a touch, not a fill that covers something. */
    private static boolean isInteractionBg(Drawable bg) {
        return bg instanceof RippleDrawable || bg instanceof StateListDrawable;
    }

    /** The colour of a plain fill (a colour or a shape with one colour), or null if it cannot be read. */
    private static Integer fillColor(Drawable d) {
        try {
            if (d instanceof ColorDrawable) return ((ColorDrawable) d).getColor();
            if (d instanceof GradientDrawable) {
                ColorStateList c = ((GradientDrawable) d).getColor();
                if (c != null) return c.getDefaultColor();
            }
        } catch (Throwable ignored) {
            // not readable: the colour stays unknown
        }
        return null;
    }

    private static boolean near(int a, int b) {
        return Math.abs(Color.red(a) - Color.red(b)) <= COLOR_NEAR
                && Math.abs(Color.green(a) - Color.green(b)) <= COLOR_NEAR
                && Math.abs(Color.blue(a) - Color.blue(b)) <= COLOR_NEAR;
    }

    /** The radius the original background had, or -1 (a pill, which on a square view is a circle). */
    private static float radiusFor(Drawable original) {
        if (original instanceof GradientDrawable) {
            float r = ((GradientDrawable) original).getCornerRadius();
            if (r > 0f) return r;
        }
        return -1f;
    }

    /** The radius of the top corners of the sheet's own background, kept between 12 and 40 dp; 24 dp if it has none. */
    private static float topRadius(Drawable original, float density) {
        float r = 0f;
        if (original instanceof GradientDrawable) {
            GradientDrawable gd = (GradientDrawable) original;
            float[] radii = gd.getCornerRadii();
            r = radii != null && radii.length > 0 ? radii[0] : gd.getCornerRadius();
        }
        float min = RADIUS_MIN_DP * density;
        float max = RADIUS_MAX_DP * density;
        if (r <= 0f) return RADIUS_DEFAULT_DP * density;
        return Math.max(min, Math.min(max, r));
    }

    // ------------------------------------------------------------------------------------------------ diagnostics

    /** A line for Downloads/Kimo/liquid_glass_debug.txt, a few dozen per run. */
    private static void note(String line) {
        if (notes >= MAX_NOTES) return;
        notes++;
        KimoUtils.logger("LiquidGlass: " + line);
        KimoUtils.kimoWriteFile(DEBUG_FILE, line + "\n", true);
    }

    /** The views of a panel, a few times per run, to see what this version of Instagram makes its sheet of. */
    private static void dump(String why, View top) {
        if (dumps >= MAX_DUMPS || !DUMPED.add(top)) return;
        dumps++;
        try {
            StringBuilder sb = new StringBuilder(why).append('\n');
            dumpView(top, 0, sb, new int[]{0});
            note(sb.toString().trim());
        } catch (Throwable t) {
            KimoUtils.logger(t);
        }
    }

    private static void dumpView(View v, int depth, StringBuilder sb, int[] lines) {
        if (lines[0] >= 140 || depth > 12) return;
        lines[0]++;
        for (int i = 0; i < depth; i++) sb.append("  ");
        sb.append(describe(v));
        if (v.getVisibility() != View.VISIBLE) sb.append(" NOT-VISIBLE");
        sb.append('\n');
        if (!(v instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) v;
        // a list can have hundreds of items that look the same: its first few say enough
        int n = isList(g) ? Math.min(g.getChildCount(), 3) : g.getChildCount();
        for (int i = 0; i < n; i++) dumpView(g.getChildAt(i), depth + 1, sb, lines);
    }

    private static String describe(View v) {
        Resources res = v.getResources();
        String name = null;
        int id = v.getId();
        if (id != View.NO_ID && (id >>> 24) != 0) {
            try {
                name = res.getResourceEntryName(id);
            } catch (Resources.NotFoundException ignored) {
            }
        }
        int[] at = new int[2];
        v.getLocationInWindow(at);
        StringBuilder sb = new StringBuilder(v.getClass().getName());
        if (name != null) sb.append(" #").append(name);
        sb.append(' ').append(v.getWidth()).append('x').append(v.getHeight()).append(" @").append(at[0]).append(',').append(at[1]);
        if (v.isClickable()) sb.append(" clickable");
        if (v instanceof EditText) sb.append(" EditText");
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            CharSequence h = ((TextView) v).getHint();
            if (t != null && t.length() > 0) sb.append(" text=\"").append(shorten(t)).append('"');
            else if (h != null && h.length() > 0) sb.append(" hint=\"").append(shorten(h)).append('"');
        }
        if (v instanceof ImageView) sb.append(((ImageView) v).getDrawable() != null ? " img" : " img=none");
        Drawable bg = v.getBackground();
        if (bg != null) {
            sb.append(" bg=").append(bg.getClass().getSimpleName());
            Integer color = fillColor(bg);
            if (color != null) sb.append(String.format(Locale.ROOT, "(#%08X)", color));
        }
        return sb.toString();
    }

    private static String shorten(CharSequence s) {
        String t = s.toString().replace('\n', ' ');
        return t.length() > 30 ? t.substring(0, 30) + "..." : t;
    }
}
