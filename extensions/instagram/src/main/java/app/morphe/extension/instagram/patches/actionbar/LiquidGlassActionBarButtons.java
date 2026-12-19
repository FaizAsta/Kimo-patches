/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.actionbar;

import android.content.res.Resources;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.crimera.KimoUtils;
import app.morphe.extension.instagram.constants.UI;
import app.morphe.extension.instagram.patches.navigation.glass.LiquidGlassDrawable;
import app.morphe.extension.instagram.utils.Pref;

/**
 * Liquid glass for the round buttons of the home header (the "+" and the heart).
 *
 * <p>Started from {@link ActionBarPatch#mainFeedActionBarButton}, which already hands over the header's button
 * container, so no new bytecode hook is needed. From that container this walks up to the header (the highest parent that
 * is still a thin bar), finds the round buttons in it and gives each one a {@link LiquidGlassDrawable}: the same glass the
 * bottom bar and the settings button use.
 *
 * <p>What counts as one of the header's round buttons: visible, about square, between {@value #MIN_DP} and
 * {@value #MAX_DP} dp wide, tappable (or holding something tappable) and with a background of its own, which is the circle.
 * The icons Kimo adds to this header have no background, so they are left alone. If Instagram puts the circle on a layer
 * inside the button instead (a view about as big as the button), that layer's fill is taken off so it does not cover the
 * glass, and put back when the glass goes.
 *
 * <p>The glass follows the same switch as the bottom bar. With the switch off, or when the header goes away, every
 * background is put back. If no button is found after a few tries, the header's views are written to
 * Downloads/Kimo/liquid_glass_debug.txt once, to see what this version of Instagram uses.
 */
final class LiquidGlassActionBarButtons {
    private static final int MIN_DP = 28;
    private static final int MAX_DP = 64;
    private static final int HEADER_MAX_DP = 150;
    private static final int MAX_DEPTH = 8;
    private static final int GIVE_UP_AFTER = 12;
    private static final float LAYER_SHARE = 0.7f;   // a layer this big (of the button) is part of the button
    private static final String DEBUG_FILE = "liquid_glass_debug.txt";

    private static final Map<ViewGroup, Monitor> MONITORS = new WeakHashMap<>();

    private LiquidGlassActionBarButtons() {
    }

    /** Starts (once per container) watching the header the container is in. */
    static void observe(ViewGroup container) {
        if (container == null) return;
        container.post(() -> {
            try {
                Monitor monitor;
                synchronized (MONITORS) {
                    monitor = MONITORS.get(container);
                    if (monitor == null) {
                        monitor = new Monitor(container);
                        MONITORS.put(container, monitor);
                    }
                }
                monitor.start();
            } catch (Throwable t) {
                KimoUtils.logger(t);
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ monitor

    /** A button that has the glass: what to put back, and the glass itself. */
    private static final class Applied {
        final LiquidGlassDrawable glass;
        final Drawable original;
        final boolean dark;
        final List<View> layers = new ArrayList<>();
        final List<Drawable> layerBackgrounds = new ArrayList<>();

        Applied(LiquidGlassDrawable glass, Drawable original, boolean dark) {
            this.glass = glass;
            this.original = original;
            this.dark = dark;
        }
    }

    private static final class Monitor
            implements ViewTreeObserver.OnGlobalLayoutListener, View.OnAttachStateChangeListener {
        private final WeakReference<ViewGroup> container;
        private final Map<View, Applied> applied = new WeakHashMap<>();
        private ViewTreeObserver observer;
        private boolean registered;
        private boolean evaluating;
        private int emptyTries;
        private boolean dumped;

        Monitor(ViewGroup container) {
            this.container = new WeakReference<>(container);
        }

        void start() {
            ViewGroup c = container.get();
            if (c == null) return;
            if (!registered) {
                c.addOnAttachStateChangeListener(this);
                registered = true;
            }
            if (c.isAttachedToWindow()) attach(c);
        }

        private void attach(ViewGroup c) {
            if (observer == null || !observer.isAlive()) {
                observer = c.getViewTreeObserver();
                if (observer.isAlive()) observer.addOnGlobalLayoutListener(this);
            }
            evaluate();
        }

        private void detach() {
            if (observer != null && observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
            observer = null;
            restoreAll();
        }

        @Override
        public void onGlobalLayout() {
            evaluate();
        }

        @Override
        public void onViewAttachedToWindow(View v) {
            if (v instanceof ViewGroup) attach((ViewGroup) v);
        }

        @Override
        public void onViewDetachedFromWindow(View v) {
            detach();
        }

        private void evaluate() {
            if (evaluating) return;
            evaluating = true;
            try {
                ViewGroup c = container.get();
                if (c == null || !c.isAttachedToWindow()) return;
                if (!Pref.liquidGlassNavBar()) {
                    restoreAll();
                    return;
                }
                View header = headerOf(c);
                float density = c.getResources().getDisplayMetrics().density;
                List<View> buttons = new ArrayList<>();
                collect(header, density, buttons, 0);

                boolean dark = UI.isDarkMode();
                for (int i = 0; i < buttons.size(); i++) apply(buttons.get(i), dark, density);

                if (buttons.isEmpty() && applied.isEmpty()) {
                    emptyTries++;
                    if (emptyTries == GIVE_UP_AFTER) dump(header);
                } else {
                    emptyTries = 0;
                }
            } catch (Throwable t) {
                KimoUtils.logger(t);
            } finally {
                evaluating = false;
            }
        }

        // -------------------------------------------------------------------------------------------- giving the glass

        private void apply(View button, boolean dark, float density) {
            Applied current = applied.get(button);
            if (current != null && current.dark != dark) {
                restore(button, current);
                applied.remove(button);
                current = null;
            }
            if (current == null) {
                Drawable original = button.getBackground();
                // a radius below zero is a pill, which on a square view is a circle
                LiquidGlassDrawable glass = new LiquidGlassDrawable(button, dark, -1f, false);
                current = new Applied(glass, original, dark);
                applied.put(button, current);
                button.setBackground(glass);
                KimoUtils.logger("LiquidGlass: header button " + describe(button));
            } else if (!current.glass.isBroken() && button.getBackground() != current.glass) {
                button.setBackground(current.glass);
            }
            clearLayers(button, current);
        }

        /** A fill on a layer about as big as the button would sit over the glass: take it off (and keep it). */
        private void clearLayers(View button, Applied a) {
            for (int i = 0; i < a.layers.size(); i++) {
                Drawable bg = a.layers.get(i).getBackground();
                if (bg != null) {
                    a.layerBackgrounds.set(i, bg);
                    a.layers.get(i).setBackground(null);
                }
            }
            if (button instanceof ViewGroup) collectLayers(button, (ViewGroup) button, a, 0);
        }

        private void collectLayers(View button, ViewGroup group, Applied a, int depth) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                boolean big = child.getWidth() >= button.getWidth() * LAYER_SHARE
                        && child.getHeight() >= button.getHeight() * LAYER_SHARE;
                Drawable bg = child.getBackground();
                if (big && isFill(child, bg) && !a.layers.contains(child)) {
                    a.layers.add(child);
                    a.layerBackgrounds.add(bg);
                    child.setBackground(null);
                } else if (child instanceof ViewGroup && depth < 3) {
                    collectLayers(button, (ViewGroup) child, a, depth + 1);
                }
            }
        }

        private void restore(View button, Applied a) {
            a.glass.release();
            if (button.getBackground() == a.glass) button.setBackground(a.original);
            for (int i = 0; i < a.layers.size(); i++) a.layers.get(i).setBackground(a.layerBackgrounds.get(i));
            a.layers.clear();
            a.layerBackgrounds.clear();
        }

        private void restoreAll() {
            List<View> keys = new ArrayList<>(applied.keySet());
            for (int i = 0; i < keys.size(); i++) {
                View button = keys.get(i);
                Applied a = applied.get(button);
                if (a != null && button != null) restore(button, a);
            }
            applied.clear();
        }

        // -------------------------------------------------------------------------------------------- finding them

        /** The highest parent that is still a thin bar: the header the buttons are in. */
        private static View headerOf(View start) {
            float density = start.getResources().getDisplayMetrics().density;
            float limit = HEADER_MAX_DP * density;
            View best = start;
            View v = start;
            while (true) {
                ViewParent p = v.getParent();
                if (!(p instanceof View)) break;
                View parent = (View) p;
                if (parent.getHeight() <= 0 || parent.getHeight() > limit) break;
                best = parent;
                v = parent;
            }
            return best;
        }

        private void collect(View view, float density, List<View> out, int depth) {
            if (!(view instanceof ViewGroup) || depth > MAX_DEPTH) return;
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0f) continue;
                if (isRoundButton(child, density)) {
                    out.add(child);
                } else {
                    collect(child, density, out, depth + 1);
                }
            }
        }

        private boolean isRoundButton(View v, float density) {
            int w = v.getWidth();
            int h = v.getHeight();
            if (w <= 0 || h <= 0) return false;
            float wDp = w / density;
            float hDp = h / density;
            if (wDp < MIN_DP || wDp > MAX_DP || hDp < MIN_DP || hDp > MAX_DP) return false;
            if (Math.abs(w - h) > 0.2f * Math.max(w, h)) return false;
            // one that already has our glass is a button too
            if (applied.containsKey(v)) return true;
            if (!tappable(v)) return false;
            return hasCircle(v);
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

        /** The button has a background of its own, or a layer about as big as the button has one: that is the circle. */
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

        /** A plain fill or shape (a ripple or a state list is left alone, unless the layer is not a group). */
        private static boolean isFill(View layer, Drawable bg) {
            if (bg == null) return false;
            return !(layer instanceof ViewGroup)
                    || bg instanceof ColorDrawable || bg instanceof GradientDrawable || bg instanceof ShapeDrawable;
        }

        // -------------------------------------------------------------------------------------------- diagnostics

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
            Drawable bg = v.getBackground();
            return v.getClass().getName() + (name != null ? " #" + name : "") + " " + v.getWidth() + "x" + v.getHeight()
                    + (v.isClickable() ? " clickable" : "") + (bg != null ? " bg=" + bg.getClass().getSimpleName() : "");
        }

        /** Once: what the header is made of, so the finder can be adjusted to this version of Instagram. */
        private void dump(View header) {
            if (dumped) return;
            dumped = true;
            try {
                StringBuilder sb = new StringBuilder("Liquid glass header buttons: none found. Header views:\n");
                dumpView(header, 0, sb, new int[]{0});
                KimoUtils.logger(sb.toString());
                KimoUtils.kimoWriteFile(DEBUG_FILE, sb.toString(), true);
            } catch (Throwable t) {
                KimoUtils.logger(t);
            }
        }

        private static void dumpView(View v, int depth, StringBuilder sb, int[] lines) {
            if (lines[0] >= 120 || depth > 9) return;
            lines[0]++;
            for (int i = 0; i < depth; i++) sb.append("  ");
            sb.append(describe(v));
            if (v.getVisibility() != View.VISIBLE) sb.append(" NOT-VISIBLE");
            sb.append('\n');
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) dumpView(g.getChildAt(i), depth + 1, sb, lines);
            }
        }
    }
}
