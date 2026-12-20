/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.userprofile;

import static app.morphe.extension.instagram.utils.IgStr.str;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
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

import java.lang.ref.WeakReference;

import app.morphe.extension.instagram.constants.UI;
import app.morphe.extension.instagram.patches.navigation.glass.RoundGlassDrawable;
import app.morphe.extension.instagram.settings.preference.fragments.FragmentHook;
import app.morphe.extension.instagram.utils.Pref;
import app.morphe.extension.shared.Logger;
import app.morphe.extension.shared.ResourceType;
import app.morphe.extension.shared.ResourceUtils;

/**
 * Floating Kimo settings button shown at the bottom right of the user's own profile.
 *
 * <p>The button lives in a layout that belongs to the profile screen, not in the profile header.
 * The header is a list row that gets recycled when it scrolls away, and a button tied to it would
 * disappear with it. Showing and hiding follows the profile screen instead, so the button stays
 * while the profile scrolls and goes away when the person switches tab.
 *
 * <p>With the liquid glass switch on, the button is a round piece of liquid glass ({@link RoundGlassDrawable},
 * the round-button counterpart of the bottom bar's glass): it blurs and bends the profile behind it and has
 * a lit rim. With the switch off it is the plain themed circle it always was.
 */
public final class KimoSettingsFab {
    private static final int SIZE_DP = 52;
    private static final int ICON_PADDING_DP = 14;
    private static final int ELEVATION_DP = 6;
    // Glass is see-through, so its shadow is soft and sits around it, not behind it.
    private static final int GLASS_ELEVATION_DP = 8;
    private static final float GLASS_SHADOW_ALPHA = 0.3f;
    private static final int EDGE_DP = 16;
    // Used when Instagram's bottom tab bar can't be found, to stay clear of a floating tab bar.
    private static final int UNKNOWN_TAB_BAR_DP = 96;
    // Tried in order. A single tab button is enough, its parent is taken as the bar.
    private static final String[] TAB_BAR_IDS = {"tab_bar", "profile_tab", "feed_tab"};

    // An oval outline with a low alpha: the shadow is clipped out under the glass and only shows around it.
    private static final ViewOutlineProvider GLASS_OUTLINE = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            outline.setOval(0, 0, view.getWidth(), view.getHeight());
            outline.setAlpha(GLASS_SHADOW_ALPHA);
        }
    };

    private KimoSettingsFab() {
    }

    /**
     * Puts the floating button on the profile screen that {@code anchor} (the profile header)
     * belongs to. Safe to call again for the same screen, the existing button is reused.
     */
    public static void attach(ViewGroup anchor) {
        if (anchor == null) return;
        try {
            anchor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View view) {
                    place(view);
                }

                @Override
                public void onViewDetachedFromWindow(View view) {
                    // Nothing to do. The button follows the screen, not the header row.
                }
            });
            if (anchor.isAttachedToWindow()) place(anchor);
        } catch (Exception e) {
            Logger.printException(() -> "Failed to attach kimo settings button: ", e);
        }
    }

    private static void place(View anchor) {
        try {
            View scope = findScope(anchor);
            Fab fab = null;
            boolean created = false;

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
                created = true;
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
                        created = true;
                    }
                }
            }
            if (fab == null) return;

            fab.setScope(scope);
            applyStyle(fab);

            if (created && Pref.firstTimeKimo()) {
                fab.startPulse();
                Pref.setFirstTimeKimo(false);
            }
        } catch (Exception e) {
            Logger.printException(() -> "Failed to place kimo settings button: ", e);
        }
    }

    /**
     * The view whose visibility decides whether the button is shown: the nearest ancestor of the
     * header that covers most of the screen, which is the profile's list. It stays attached while
     * the header row is recycled. Falls back to the header itself.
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

        String label = str("kimo_title_settings");
        fab.setContentDescription(label);
        fab.setTooltipText(label);
        fab.setOnClickListener(view -> {
            try {
                fab.stopPulse();
                FragmentHook.startSettings();
            } catch (Exception e) {
                Logger.printException(() -> "Kimo settings button click failed: ", e);
            }
        });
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
        // The icon sits in the middle of the circle: the padding is the same on every side.
        UI.setThemedIcon(fab, UI.DRAWABLE_GEAR_ICON);
    }

    /** Round liquid glass. The drawable is kept on the button, so it is not rebuilt on every call. */
    private static void applyGlass(Fab fab) {
        boolean dark = UI.isDarkMode();
        if (fab.glass == null || fab.glassDark != dark) {
            fab.releaseGlass();
            // A radius below zero makes it a pill, which on a square view is a circle.
            fab.glass = new RoundGlassDrawable(fab, dark, -1f, false);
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
        boolean show = scope != null && scope.isAttachedToWindow() && onScreen(scope);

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
     * Walks up from a tab button, or from the bar itself, and returns the outermost ancestor that
     * still looks like the bottom bar: wide, short and low on the screen. A taller ancestor is the
     * screen layout the bar sits in. Taking that as the bar made the clearance zero, which left
     * the button under a floating tab bar.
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
        private ObjectAnimator pulse;
        // The liquid glass background, kept so it is made once and let go of when the switch goes off.
        private RoundGlassDrawable glass;
        private boolean glassDark;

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

        void startPulse() {
            stopPulse();
            pulse = ObjectAnimator.ofFloat(this, "alpha", 0.6f, 1.0f);
            pulse.setDuration(1000L);
            pulse.setRepeatCount(ValueAnimator.INFINITE);
            pulse.setRepeatMode(ValueAnimator.REVERSE);
            pulse.start();
        }

        void stopPulse() {
            if (pulse == null) return;
            pulse.cancel();
            pulse = null;
            setAlpha(1f);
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
            stopPulse();
            super.onDetachedFromWindow();
        }

        @Override
        public boolean onPreDraw() {
            try {
                sync(this);
            } catch (Throwable t) {
                Logger.printException(() -> "Kimo settings button sync failed: ", t);
            }
            return true;
        }
    }
}
