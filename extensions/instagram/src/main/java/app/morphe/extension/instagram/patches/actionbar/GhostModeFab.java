/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.actionbar;

import static app.morphe.extension.instagram.utils.IgStr.str;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.crimera.KimoUtils;
import app.morphe.extension.instagram.constants.UI;
import app.morphe.extension.instagram.patches.navigation.glass.LiquidGlassDrawable;
import app.morphe.extension.instagram.utils.Pref;
import app.morphe.extension.shared.Logger;
import app.morphe.extension.shared.ResourceType;
import app.morphe.extension.shared.ResourceUtils;

/**
 * Floating ghost mode (eye) button shown at the bottom right of the direct messages inbox.
 *
 * <p>It is the same kind of button as the floating Kimo settings button on the profile (see
 * {@code KimoSettingsFab}): a round piece of liquid glass that lives in a layout of the inbox screen,
 * not in the inbox header, and that follows the screen: it shows while the inbox is on screen and goes
 * away when the person switches tab. With the liquid glass switch off it is the plain themed circle.
 * It stays clear of Instagram's bottom tab bar, floating or not.
 *
 * <p>It is only shown while the inbox itself is the screen being looked at: not when the inbox is swiped away or
 * another tab is shown, and not when another screen (a chat, a profile, a search) has been opened on top of the
 * inbox. The button lives in a layout above the screens, so a screen that is pushed over the inbox would otherwise
 * leave it floating on top of that screen. Why it is shown or hidden is written to
 * Downloads/Kimo/{@value #DEBUG_FILE} (a few lines at most per start of the app).
 *
 * <p>A tap switches ghost mode on or off, exactly like the eye icon it replaces in the inbox header,
 * and the icon follows the switch wherever it is changed.
 */
final class GhostModeFab {
    private static final int SIZE_DP = 52;
    private static final int ICON_PADDING_DP = 14;
    private static final int ELEVATION_DP = 6;
    // Glass is see-through, so its shadow is soft and sits around it, not behind it.
    private static final int GLASS_ELEVATION_DP = 8;
    private static final float GLASS_SHADOW_ALPHA = 0.3f;
    private static final int EDGE_DP = 16;
    private static final String DEBUG_FILE = "ghost_fab_debug.txt";
    private static final int DEBUG_MAX_LINES = 60;
    // A screen on top of the inbox has to cover this share of the inbox (width, height) to count as covering it.
    private static final int COVER_WIDTH_PERCENT = 90;
    private static final int COVER_HEIGHT_PERCENT = 50;
    private static final int DRAW_CHECK_MAX_NODES = 300;
    private static final int DRAW_CHECK_MAX_DEPTH = 8;
    // Used when Instagram's bottom tab bar can't be found, to stay clear of a floating tab bar.
    private static final int UNKNOWN_TAB_BAR_DP = 96;
    // Tried in order. A single tab button is enough, its parent is taken as the bar.
    private static final String[] TAB_BAR_IDS = {"tab_bar", "profile_tab", "feed_tab"};

    // The inbox headers that already have their listener, so a header handed over again adds no second one.
    private static final Map<View, Boolean> ATTACHED = Collections.synchronizedMap(new WeakHashMap<>());

    // An oval outline with a low alpha: the shadow is clipped out under the glass and only shows around it.
    private static final ViewOutlineProvider GLASS_OUTLINE = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            outline.setOval(0, 0, view.getWidth(), view.getHeight());
            outline.setAlpha(GLASS_SHADOW_ALPHA);
        }
    };

    // Main thread only (the button is synced from onPreDraw), so these are reused instead of made on every frame.
    private static final Rect SCOPE_RECT = new Rect();
    private static final Rect OTHER_RECT = new Rect();
    private static int debugLines;

    private GhostModeFab() {
    }

    /**
     * Puts the floating button on the inbox screen that {@code anchor} (the inbox header) belongs to.
     * Safe to call again for the same screen, the existing button is reused.
     */
    static void attach(ViewGroup anchor) {
        if (anchor == null) return;
        try {
            if (ATTACHED.put(anchor, Boolean.TRUE) == null) {
                anchor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                    @Override
                    public void onViewAttachedToWindow(View view) {
                        place(view);
                    }

                    @Override
                    public void onViewDetachedFromWindow(View view) {
                        // Nothing to do. The button follows the screen, not the header.
                    }
                });
            }
            if (anchor.isAttachedToWindow()) place(anchor);
        } catch (Exception e) {
            Logger.printException(() -> "Failed to attach ghost mode button: ", e);
        }
    }

    private static void place(View anchor) {
        try {
            View scope = findScope(anchor);
            Fab fab = null;

            ViewParent candidate = scope.getParent();
            while (candidate instanceof View) {
                View view = (View) candidate;
                candidate = candidate.getParent();
                if (!canHostOverlay(view)) continue;

                ViewGroup host = (ViewGroup) view;
                fab = findFab(host);
                if (fab != null) break;

                Fab fresh = createFab(host.getContext());
                try {
                    host.addView(fresh);
                } catch (RuntimeException e) {
                    // Some layouts refuse extra children, so try the next one up.
                    continue;
                }
                fab = fresh;
                break;
            }

            if (fab == null) {
                View content = anchor.getRootView().findViewById(android.R.id.content);
                if (content instanceof FrameLayout) {
                    ViewGroup contentHost = (ViewGroup) content;
                    fab = findFab(contentHost);
                    if (fab == null) {
                        fab = createFab(contentHost.getContext());
                        contentHost.addView(fab);
                    }
                }
            }
            if (fab == null) return;

            fab.setScope(scope);
            applyStyle(fab);
        } catch (Exception e) {
            Logger.printException(() -> "Failed to place ghost mode button: ", e);
        }
    }

    /**
     * The view whose visibility decides whether the button is shown: the nearest ancestor of the
     * header that covers most of the screen, which is the inbox itself. Falls back to the header.
     */
    private static View findScope(View anchor) {
        View root = anchor.getRootView();
        int rootWidth = root.getWidth();
        int rootHeight = root.getHeight();

        ViewParent parent = anchor.getParent();
        View firstAncestor = null;
        while (parent instanceof View) {
            View view = (View) parent;
            if (firstAncestor == null) firstAncestor = view;
            boolean coversScreen = rootWidth > 0
                    && view.getWidth() * 10 >= rootWidth * 9
                    && view.getHeight() * 10 >= rootHeight * 4;
            if (coversScreen) return view;
            parent = parent.getParent();
        }
        return firstAncestor != null ? firstAncestor : anchor;
    }

    private static boolean canHostOverlay(View view) {
        if (!(view instanceof FrameLayout)) return false;
        // Scroll views take a single child and throw on a second.
        if (view instanceof ScrollView || view instanceof HorizontalScrollView) return false;
        return !view.getClass().getName().contains("ScrollView");
    }

    private static Fab findFab(ViewGroup host) {
        for (int i = 0; i < host.getChildCount(); i++) {
            View child = host.getChildAt(i);
            if (child instanceof Fab) return (Fab) child;
        }
        return null;
    }

    private static Fab createFab(Context context) {
        Fab fab = new Fab(context);

        int size = dp(context, SIZE_DP);
        int edge = dp(context, EDGE_DP);
        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(size, size, Gravity.BOTTOM | Gravity.END);
        params.setMarginEnd(edge);
        params.bottomMargin = edge;
        fab.setLayoutParams(params);

        int padding = dp(context, ICON_PADDING_DP);
        fab.setPadding(padding, padding, padding, padding);
        fab.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        fab.setElevation(dp(context, ELEVATION_DP));
        fab.setClickable(true);
        fab.setFocusable(true);
        // Hidden until the screen is known to be on show, see sync().
        fab.setVisibility(View.GONE);

        String label = str("kimo_turn_on_all_ghost_modes");
        fab.setContentDescription(label);
        fab.setTooltipText(label);
        // Same switch, same icon swap and same accessibility role as the eye icon in the action bars.
        ActionBarPatch.trackGhostModeIcon(fab);
        fab.setOnClickListener(view -> ActionBarPatch.toggleGhostMode());
        return fab;
    }

    // Read each time, so a light/dark switch and the liquid glass switch are picked up.
    private static void applyStyle(Fab fab) {
        if (Pref.liquidGlassNavBar()) {
            applyGlass(fab);
        } else {
            fab.releaseGlass();
            applyFlat(fab);
        }
        // The eye is crossed out while ghost mode is on, as in the action bars.
        UI.setThemedIcon(fab, Pref.getTurnOnAllGhostModes()
                ? UI.DRAWABLE_EYE_STROKE_ICON
                : UI.DRAWABLE_EYE_ICON);
    }

    /** Round liquid glass. The drawable is kept on the button, so it is not rebuilt on every call. */
    private static void applyGlass(Fab fab) {
        boolean dark = UI.isDarkMode();
        if (fab.glass == null || fab.glassDark != dark) {
            fab.releaseGlass();
            // A radius below zero makes it a pill, which on a square view is a circle.
            fab.glass = new LiquidGlassDrawable(fab, dark, -1f, false);
            fab.glassDark = dark;
        }
        if (fab.getBackground() != fab.glass) fab.setBackground(fab.glass);
        if (fab.getOutlineProvider() != GLASS_OUTLINE) fab.setOutlineProvider(GLASS_OUTLINE);
        fab.setElevation(dp(fab.getContext(), GLASS_ELEVATION_DP));
    }

    /** The plain themed circle, used when liquid glass is off. */
    private static void applyFlat(Fab fab) {
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(UI.getThemedColour("igds_color_secondary_background"));
        background.setStroke(Math.max(1, dp(fab.getContext(), 1)),
                UI.getThemedColour("igds_color_separator"));
        fab.setBackground(background);
        fab.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        fab.setElevation(dp(fab.getContext(), ELEVATION_DP));
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }

    // Tab pages stay attached and VISIBLE while swiped out of view, so isShown() alone can't tell.
    private static boolean onScreen(View view) {
        Rect visible = new Rect();
        return view.isShown()
                && view.getGlobalVisibleRect(visible)
                && visible.width() * 2 > view.getWidth();
    }

    private static void sync(Fab fab) {
        View scope = fab.scope.get();
        boolean show = false;
        String reason;
        if (scope == null || !scope.isAttachedToWindow()) {
            reason = "the inbox screen is gone";
        } else if (!onScreen(scope)) {
            reason = "the inbox is not on screen: " + describe(scope) + " shown=" + scope.isShown();
        } else {
            View over = coveredBy(fab, scope);
            if (over != null) {
                reason = "another screen is on top of the inbox: " + describe(over);
            } else {
                show = true;
                reason = "the inbox is on screen: " + describe(scope);
            }
        }
        if (fab.lastShow == null || fab.lastShow != show) {
            fab.lastShow = show;
            debug((show ? "shown, " : "hidden, ") + reason);
        }

        int visibility = show ? View.VISIBLE : View.GONE;
        if (fab.getVisibility() != visibility) fab.setVisibility(visibility);
        if (!show) return;

        ViewGroup.LayoutParams raw = fab.getLayoutParams();
        if (!(raw instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) raw;

        int bottom = dp(fab.getContext(), EDGE_DP) + tabBarClearance(fab);
        if (params.bottomMargin != bottom) {
            params.bottomMargin = bottom;
            fab.setLayoutParams(params);
        }
    }

    /**
     * A view drawn above the inbox that covers most of it and draws something, or null. Only the views that come after
     * the inbox's branch in each layout between the inbox and the layout holding the button can be above the inbox
     * (past that layout they are above the button as well, which then needs no check).
     */
    private static View coveredBy(Fab fab, View scope) {
        if (!scope.getGlobalVisibleRect(SCOPE_RECT) || SCOPE_RECT.width() <= 0 || SCOPE_RECT.height() <= 0) {
            return null;
        }
        ViewParent fabHost = fab.getParent();
        View branch = scope;
        ViewParent up = scope.getParent();
        int levels = 0;
        while (up instanceof ViewGroup && levels++ < 24) {
            ViewGroup parent = (ViewGroup) up;
            for (int i = parent.indexOfChild(branch) + 1; i < parent.getChildCount(); i++) {
                View other = parent.getChildAt(i);
                if (other == fab) continue;
                if (covers(other, SCOPE_RECT)) return other;
            }
            if (parent == fabHost) break;
            branch = parent;
            up = parent.getParent();
        }
        return null;
    }

    private static boolean covers(View other, Rect inbox) {
        if (other.getVisibility() != View.VISIBLE || other.getAlpha() < 0.05f) return false;
        if (!other.getGlobalVisibleRect(OTHER_RECT)) return false;
        if (OTHER_RECT.width() * 100 < inbox.width() * COVER_WIDTH_PERCENT
                || OTHER_RECT.height() * 100 < inbox.height() * COVER_HEIGHT_PERCENT) {
            return false;
        }
        // An empty layer (a container for dialogs, say) can be as big as the screen and still show nothing.
        return drawsSomething(other, 0, new int[]{DRAW_CHECK_MAX_NODES});
    }

    private static boolean drawsSomething(View view, int depth, int[] budget) {
        if (budget[0]-- <= 0) return false;
        if (view.getVisibility() != View.VISIBLE || view.getAlpha() < 0.05f
                || view.getWidth() <= 0 || view.getHeight() <= 0) {
            return false;
        }
        if (paints(view.getBackground())) return true;
        if (view instanceof ViewGroup) {
            if (depth >= DRAW_CHECK_MAX_DEPTH) return false;
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (drawsSomething(group.getChildAt(i), depth + 1, budget)) return true;
            }
            return false;
        }
        if (view instanceof ImageView) return ((ImageView) view).getDrawable() != null;
        if (view instanceof TextView) return ((TextView) view).length() > 0;
        // A plain View with no background draws nothing; a surface or a custom view does.
        return view.getClass() != View.class;
    }

    /** A background that shows something at rest: not nothing, a transparent colour or a press ripple alone. */
    private static boolean paints(Drawable background) {
        if (background == null || background instanceof RippleDrawable) return false;
        return !(background instanceof ColorDrawable) || Color.alpha(((ColorDrawable) background).getColor()) > 0;
    }

    private static void debug(String message) {
        KimoUtils.logger(message);
        if (debugLines >= DEBUG_MAX_LINES) return;
        try {
            if (debugLines == 0) message = "==== " + System.currentTimeMillis() + " ====\n" + message;
            debugLines++;
            KimoUtils.kimoWriteFile(DEBUG_FILE, message + "\n", true);
        } catch (Throwable ignored) {
            // The log must never be the reason for a failure.
        }
    }

    private static String describe(View v) {
        String name = null;
        int id = v.getId();
        if (id != View.NO_ID && (id >>> 24) != 0) {
            try {
                name = v.getResources().getResourceEntryName(id);
            } catch (Resources.NotFoundException ignored) {
                // an id without a name
            }
        }
        return v.getClass().getSimpleName() + (name != null ? " #" + name : "")
                + " " + v.getWidth() + "x" + v.getHeight();
    }

    /**
     * Walks up from a tab button, or from the bar itself, and returns the outermost ancestor that
     * still looks like the bottom bar: wide, short and low on the screen. A taller ancestor is the
     * screen layout the bar sits in, and taking that as the bar would leave the button under a
     * floating tab bar.
     */
    private static View barAround(View start, View root) {
        int rootWidth = root.getWidth();
        int rootHeight = root.getHeight();
        if (rootWidth <= 0 || rootHeight <= 0) return null;

        View best = null;
        View view = start;
        while (view != null && view != root) {
            if (looksLikeBar(view, rootWidth, rootHeight)) {
                best = view;
            } else if (best != null) {
                break;
            }
            ViewParent parent = view.getParent();
            view = parent instanceof View ? (View) parent : null;
        }
        return best;
    }

    private static boolean looksLikeBar(View view, int rootWidth, int rootHeight) {
        int width = view.getWidth();
        int height = view.getHeight();
        if (height <= 0 || width * 10 < rootWidth * 6 || height * 100 > rootHeight * 25) {
            return false;
        }
        int[] position = new int[2];
        view.getLocationOnScreen(position);
        return position[1] > rootHeight / 2;
    }

    /**
     * How far the bottom tab bar reaches up into the area the button is laid out in. Zero when the
     * tab bar sits below that area, which is the case for a classic, non floating tab bar.
     */
    private static int tabBarClearance(Fab fab) {
        ViewParent parent = fab.getParent();
        if (!(parent instanceof View)) return 0;
        View host = (View) parent;

        View bar = fab.findTabBar();
        if (bar == null) return dp(fab.getContext(), UNKNOWN_TAB_BAR_DP);
        if (!bar.isShown()) return 0;

        int[] hostPosition = new int[2];
        int[] barPosition = new int[2];
        host.getLocationOnScreen(hostPosition);
        bar.getLocationOnScreen(barPosition);

        int hostTop = hostPosition[1];
        int hostBottom = hostTop + host.getHeight();
        int barTop = barPosition[1];

        // A bar that isn't down in the lower half of the host isn't the bottom tab bar.
        if (barTop <= hostTop + host.getHeight() / 2) return 0;
        return Math.max(0, hostBottom - barTop);
    }

    private static final class Fab extends ImageView implements ViewTreeObserver.OnPreDrawListener {
        private WeakReference<View> scope = new WeakReference<>(null);
        private WeakReference<View> tabBar = new WeakReference<>(null);
        // The liquid glass background, kept so it is made once and let go of when the switch goes off.
        private LiquidGlassDrawable glass;
        private boolean glassDark;
        // What the last decision was, so the log gets a line when it changes, not on every frame.
        private Boolean lastShow;

        Fab(Context context) {
            super(context);
        }

        void releaseGlass() {
            if (glass == null) return;
            glass.release();
            glass = null;
        }

        void setScope(View view) {
            scope = new WeakReference<>(view);
        }

        // Looked up once and kept, a hierarchy search on every frame would be wasteful.
        View findTabBar() {
            View cached = tabBar.get();
            if (cached != null && cached.isAttachedToWindow()) return cached;

            View root = getRootView();
            for (String name : TAB_BAR_IDS) {
                int id = ResourceUtils.getIdentifier(ResourceType.ID, name);
                if (id == 0) continue;
                View found = root.findViewById(id);
                if (found == null) continue;

                View bar = barAround(found, root);
                if (bar == null) continue;
                tabBar = new WeakReference<>(bar);
                return bar;
            }
            return null;
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            ViewTreeObserver observer = getViewTreeObserver();
            observer.removeOnPreDrawListener(this);
            observer.addOnPreDrawListener(this);
        }

        @Override
        protected void onDetachedFromWindow() {
            getViewTreeObserver().removeOnPreDrawListener(this);
            super.onDetachedFromWindow();
        }

        @Override
        public boolean onPreDraw() {
            try {
                sync(this);
            } catch (Throwable t) {
                Logger.printException(() -> "Ghost mode button sync failed: ", t);
            }
            return true;
        }
    }
}
