/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.actionbar;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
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
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.crimera.KimoUtils;
import app.morphe.extension.instagram.constants.UI;
import app.morphe.extension.instagram.patches.navigation.glass.LiquidGlassDrawable;
import app.morphe.extension.instagram.utils.Pref;
import app.morphe.extension.shared.Logger;

/**
 * Keeps the buttons of the home header on screen when the header slides away while scrolling.
 *
 * <p>Instagram hides the home header when the feed is scrolled down, and the "+", the heart and the icons Kimo adds
 * go with it. This watches that header (it is started from {@link ActionBarPatch#mainFeedActionBarButton}, which
 * already hands over the header's button container, so no new bytecode hook is needed). While the header is fully
 * shown it remembers where each of its buttons is. When the header has slid mostly out of view, a round floating
 * copy of every button fades in at the very same place, like the floating Kimo settings button on the profile. When
 * the header comes back, the copies fade out, so the real buttons take over without a jump.
 *
 * <p>A copy is only a stand-in: it shows the same icon (and a red dot when the real button has a badge), and a tap on
 * it taps the real button, so whatever Instagram does for that button happens as usual. The copies are plain
 * liquid glass circles when the liquid glass switch is on, and the plain themed circle of the settings button when it
 * is off.
 *
 * <p>Which views are "buttons": visible, tappable, between {@value #MIN_DP} and {@value #MAX_DP} dp, about square, and
 * not in the middle of the header (that is the title / feed switcher). If anything unexpected is found (more than
 * {@value #MAX_BUTTONS} candidates, no icon, no place to put the copies) nothing is floated, the header just behaves as
 * before.
 */
final class FloatingHomeActionButtons {
    private static final int SIZE_DP = 44;
    private static final int ICON_PADDING_DP = 10;
    private static final int ELEVATION_DP = 6;
    // Glass is see-through, so its shadow is soft and sits around it, not behind it.
    private static final int GLASS_ELEVATION_DP = 8;
    private static final float GLASS_SHADOW_ALPHA = 0.3f;

    private static final int MIN_DP = 24;
    private static final int MAX_DP = 72;
    private static final int MAX_BUTTONS = 6;
    private static final int HEADER_MAX_DP = 150;
    private static final int MAX_DEPTH = 8;
    // The middle of the header holds the title or the feed switcher, never a button to float.
    private static final float TITLE_BAND_START = 0.32f;
    private static final float TITLE_BAND_END = 0.68f;

    private static final long FADE_MS = 140L;
    private static final long REFRESH_GAP_MS = 250L;
    private static final long RESCAN_GAP_MS = 400L;
    private static final int BADGE_RED = 0xFFFF3040;
    private static final int BADGE_MAX_DP = 28;

    // An oval outline with a low alpha: the shadow is clipped out under the glass and only shows around it.
    private static final ViewOutlineProvider GLASS_OUTLINE = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            outline.setOval(0, 0, view.getWidth(), view.getHeight());
            outline.setAlpha(GLASS_SHADOW_ALPHA);
        }
    };

    private static final Map<ViewGroup, Monitor> MONITORS = new WeakHashMap<>();

    private FloatingHomeActionButtons() {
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

    /** A header button, where it sits when the header is shown, and its floating copy. */
    private static final class Entry {
        final WeakReference<View> source;
        Mirror mirror;
        int cx;
        int cy;

        Entry(View source) {
            this.source = new WeakReference<>(source);
        }

        void discard() {
            if (mirror == null) return;
            mirror.dispose();
            mirror = null;
        }
    }

    private static final class Monitor
            implements ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        private final WeakReference<ViewGroup> container;
        private final List<Entry> entries = new ArrayList<>();
        private final Rect rect = new Rect();
        private WeakReference<View> scope = new WeakReference<>(null);
        private WeakReference<ViewGroup> host = new WeakReference<>(null);
        private ViewTreeObserver observer;
        private boolean registered;
        private boolean failed;
        private final Rect feedRect = new Rect();
        private long lastScan;
        private long lastRefresh;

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
            if (observer != null && observer.isAlive()) observer.removeOnPreDrawListener(this);
            observer = c.getViewTreeObserver();
            if (observer.isAlive()) observer.addOnPreDrawListener(this);
        }

        private void detach() {
            if (observer != null && observer.isAlive()) observer.removeOnPreDrawListener(this);
            observer = null;
            for (Entry entry : entries) entry.discard();
            entries.clear();
            scope = new WeakReference<>(null);
            host = new WeakReference<>(null);
        }

        @Override
        public void onViewAttachedToWindow(View v) {
            if (v instanceof ViewGroup) attach((ViewGroup) v);
        }

        @Override
        public void onViewDetachedFromWindow(View v) {
            detach();
        }

        @Override
        public boolean onPreDraw() {
            if (failed) return true;
            try {
                tick();
            } catch (Throwable t) {
                // Once is enough: switch off for good, so a fault is not repeated on every frame.
                failed = true;
                KimoUtils.logger(t);
                Logger.printException(() -> "Floating home buttons failed: ", t);
                for (Entry entry : entries) entry.discard();
                entries.clear();
            }
            return true;
        }

        // -------------------------------------------------------------------------------------------- per frame

        private void tick() {
            ViewGroup c = container.get();
            if (c == null || !c.isAttachedToWindow()) {
                hide();
                return;
            }
            if (!Pref.floatingHomeButtons()) {
                hide();
                return;
            }

            View header = headerOf(c);
            int height = header.getHeight();
            boolean visible = header.getGlobalVisibleRect(rect);
            int visibleHeight = visible ? rect.height() : 0;
            int visibleWidth = visible ? rect.width() : 0;

            boolean atRest = height > 0 && header.isShown() && header.getAlpha() > 0.95f
                    && visibleHeight >= height - 2 && visibleWidth >= header.getWidth() - 2;
            long now = SystemClock.uptimeMillis();
            if (atRest) {
                // The header is where it belongs: this is the moment to learn where its buttons are.
                if (entries.isEmpty() || now - lastScan > RESCAN_GAP_MS) {
                    lastScan = now;
                    scan(header);
                }
                hide();
                return;
            }

            View feed = scopeOf(header);
            boolean slidAway = !entries.isEmpty()
                    && header.isShown()
                    && feed != null && onScreen(feed)
                    && (height <= 0 || visibleHeight * 2 < height || header.getAlpha() < 0.5f);
            if (!slidAway) {
                hide();
                return;
            }

            boolean refresh = now - lastRefresh > REFRESH_GAP_MS;
            if (refresh) lastRefresh = now;
            update(header, feed, refresh);
        }

        private void hide() {
            for (Entry entry : entries) {
                if (entry.mirror != null) entry.mirror.setWanted(false);
            }
        }

        // -------------------------------------------------------------------------------------------- finding the buttons

        private void scan(View header) {
            float density = header.getResources().getDisplayMetrics().density;
            int[] position = new int[2];
            header.getLocationOnScreen(position);
            float bandStart = position[0] + header.getWidth() * TITLE_BAND_START;
            float bandEnd = position[0] + header.getWidth() * TITLE_BAND_END;

            List<View> found = new ArrayList<>();
            collect(header, density, bandStart, bandEnd, found, 0);
            if (found.size() > MAX_BUTTONS) found.clear();

            for (Iterator<Entry> it = entries.iterator(); it.hasNext(); ) {
                Entry entry = it.next();
                View source = entry.source.get();
                if (source == null || !found.contains(source)) {
                    entry.discard();
                    it.remove();
                }
            }
            for (View view : found) {
                Entry entry = entryFor(view);
                if (entry == null) {
                    entry = new Entry(view);
                    entries.add(entry);
                }
                view.getLocationOnScreen(position);
                entry.cx = position[0] + view.getWidth() / 2;
                entry.cy = position[1] + view.getHeight() / 2;
            }
        }

        private Entry entryFor(View view) {
            for (Entry entry : entries) {
                if (entry.source.get() == view) return entry;
            }
            return null;
        }

        private void collect(View view, float density, float bandStart, float bandEnd, List<View> out, int depth) {
            if (!(view instanceof ViewGroup) || depth > MAX_DEPTH) return;
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0f) continue;
                if (isButton(child, density)) {
                    int[] position = new int[2];
                    child.getLocationOnScreen(position);
                    float centre = position[0] + child.getWidth() / 2f;
                    if (centre < bandStart || centre > bandEnd) out.add(child);
                } else {
                    collect(child, density, bandStart, bandEnd, out, depth + 1);
                }
            }
        }

        private static boolean isButton(View view, float density) {
            int w = view.getWidth();
            int h = view.getHeight();
            if (w <= 0 || h <= 0) return false;
            float wDp = w / density;
            float hDp = h / density;
            if (wDp < MIN_DP || wDp > MAX_DP || hDp < MIN_DP || hDp > MAX_DP) return false;
            float ratio = (float) w / h;
            if (ratio < 0.6f || ratio > 1.7f) return false;
            return view.isClickable();
        }

        /** The highest parent that is still a thin bar: the header the buttons are in. */
        private static View headerOf(View start) {
            float density = start.getResources().getDisplayMetrics().density;
            float limit = HEADER_MAX_DP * density;
            View best = start;
            View view = start;
            while (true) {
                ViewParent parent = view.getParent();
                if (!(parent instanceof View)) break;
                View candidate = (View) parent;
                if (candidate.getHeight() <= 0 || candidate.getHeight() > limit) break;
                best = candidate;
                view = candidate;
            }
            return best;
        }

        /**
         * The nearest ancestor of the header that covers most of the screen: the home feed. It stays
         * attached while the header is slid away, and it is what tells a hidden header from a feed that
         * is not on screen at all (another tab).
         */
        private View scopeOf(View header) {
            View cached = scope.get();
            if (cached != null && cached.isAttachedToWindow()) return cached;

            View root = header.getRootView();
            int rootWidth = root.getWidth();
            int rootHeight = root.getHeight();
            ViewParent parent = header.getParent();
            while (parent instanceof View) {
                View view = (View) parent;
                boolean coversScreen = rootWidth > 0
                        && view.getWidth() * 10 >= rootWidth * 9
                        && view.getHeight() * 10 >= rootHeight * 4;
                if (coversScreen) {
                    scope = new WeakReference<>(view);
                    return view;
                }
                parent = parent.getParent();
            }
            return null;
        }

        // Tab pages stay attached and VISIBLE while swiped out of view, so isShown() alone can't tell.
        private boolean onScreen(View view) {
            return view.isShown()
                    && view.getGlobalVisibleRect(feedRect)
                    && feedRect.width() * 2 > view.getWidth();
        }

        // -------------------------------------------------------------------------------------------- showing the copies

        private void update(View header, View feed, boolean refresh) {
            for (Entry entry : entries) {
                View source = entry.source.get();
                if (source == null) continue;

                boolean fresh = false;
                if (entry.mirror == null) {
                    Mirror created = new Mirror(header.getContext(), entry.source);
                    if (!addToHost(created, feed, header)) continue;
                    entry.mirror = created;
                    fresh = true;
                }
                Mirror mirror = entry.mirror;
                if (mirror.getParent() == null) {
                    // The host let go of it (a screen rebuilt its layout): put it back, or drop it.
                    if (!addToHost(mirror, feed, header)) {
                        entry.discard();
                        continue;
                    }
                    fresh = true;
                }
                if (fresh || refresh) {
                    mirror.syncIcon(source);
                    mirror.syncBadge(source);
                    mirror.style();
                }
                mirror.place(entry.cx, entry.cy);
                mirror.setWanted(true);
            }
        }

        private boolean addToHost(Mirror mirror, View feed, View anchor) {
            ViewGroup cached = host.get();
            if (cached != null && cached.isAttachedToWindow() && tryAdd(cached, mirror)) return true;

            ViewParent candidate = feed.getParent();
            while (candidate instanceof View) {
                View view = (View) candidate;
                candidate = candidate.getParent();
                if (!canHostOverlay(view)) continue;
                if (tryAdd((ViewGroup) view, mirror)) {
                    host = new WeakReference<>((ViewGroup) view);
                    return true;
                }
            }
            View content = anchor.getRootView().findViewById(android.R.id.content);
            if (content instanceof FrameLayout && tryAdd((ViewGroup) content, mirror)) {
                host = new WeakReference<>((ViewGroup) content);
                return true;
            }
            return false;
        }

        private static boolean tryAdd(ViewGroup host, Mirror mirror) {
            try {
                if (mirror.getParent() == host) return true;
                if (mirror.getParent() instanceof ViewGroup) ((ViewGroup) mirror.getParent()).removeView(mirror);
                host.addView(mirror);
                return true;
            } catch (RuntimeException e) {
                // Some layouts refuse extra children, so the next one up is tried.
                return false;
            }
        }

        private static boolean canHostOverlay(View view) {
            if (!(view instanceof FrameLayout)) return false;
            // Scroll views take a single child and throw on a second.
            if (view instanceof ScrollView || view instanceof HorizontalScrollView) return false;
            return !view.getClass().getName().contains("ScrollView");
        }
    }

    // ------------------------------------------------------------------------------------------------ the copy

    /** The floating stand-in for one header button. */
    private static final class Mirror extends ImageView {
        private final WeakReference<View> source;
        private final int size;
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] hostPosition = new int[2];

        private boolean wanted;
        private boolean badge;
        private boolean snapshot;
        private Drawable copiedFrom;
        private ColorFilter copiedFilter;
        private ColorStateList copiedTint;
        private LiquidGlassDrawable glass;
        private boolean glassDark;
        private int flatFill;
        private int flatStroke;
        private boolean flatApplied;

        Mirror(Context context, WeakReference<View> source) {
            super(context);
            this.source = source;
            this.size = dp(context, SIZE_DP);
            dotPaint.setColor(BADGE_RED);

            FrameLayout.LayoutParams params =
                    new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.LEFT);
            setLayoutParams(params);
            int padding = dp(context, ICON_PADDING_DP);
            setPadding(padding, padding, padding, padding);
            setScaleType(ScaleType.CENTER_INSIDE);
            setElevation(dp(context, ELEVATION_DP));
            setClickable(true);
            setFocusable(true);
            // Hidden until the header has slid away.
            setVisibility(View.GONE);
            setAlpha(0f);
            setOnClickListener(view -> {
                View real = this.source.get();
                if (real != null) real.performClick();
            });
        }

        // -------------------------------------------------------------------------------------------- following the real button

        /** Copies the real button's icon (and how it is tinted), so a state change of the icon is followed. */
        void syncIcon(View real) {
            ImageView icon = findIcon(real);
            if (icon == null) return;
            Drawable drawable = icon.getDrawable();
            if (drawable == null) return;

            CharSequence label = real.getContentDescription();
            if (label == null) label = icon.getContentDescription();
            if (label != null) setContentDescription(label);

            ColorFilter filter = icon.getColorFilter();
            ColorStateList tint = icon.getImageTintList();
            Drawable.ConstantState state = drawable.getConstantState();
            if (state != null) {
                // The same drawable object can be changed in place, so it is copied again on every refresh.
                Drawable copy = state.newDrawable(icon.getResources(), icon.getContext().getTheme()).mutate();
                if (snapshot) {
                    snapshot = false;
                    int padding = dp(getContext(), ICON_PADDING_DP);
                    setPadding(padding, padding, padding, padding);
                }
                setImageDrawable(copy);
                setColorFilter(filter);
                setImageTintList(tint);
            } else if (drawable != copiedFrom || filter != copiedFilter || tint != copiedTint) {
                // No way to copy it, so what the button shows is drawn once into a picture.
                int w = Math.max(1, icon.getWidth());
                int h = Math.max(1, icon.getHeight());
                Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                icon.draw(new Canvas(bitmap));
                snapshot = true;
                setPadding(0, 0, 0, 0);
                setImageBitmap(bitmap);
                setColorFilter(null);
                setImageTintList(null);
            }
            copiedFrom = drawable;
            copiedFilter = filter;
            copiedTint = tint;
        }

        /** A red dot when the real button shows a badge (the heart with something new). */
        void syncBadge(View real) {
            boolean now = false;
            if (real instanceof ViewGroup) {
                float density = real.getResources().getDisplayMetrics().density;
                now = hasBadge((ViewGroup) real, findIcon(real), density, 0);
            }
            if (now != badge) {
                badge = now;
                invalidate();
            }
        }

        private static boolean hasBadge(ViewGroup group, ImageView icon, float density, int depth) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child == icon) continue;
                if (child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0f) continue;
                float wDp = child.getWidth() / density;
                float hDp = child.getHeight() / density;
                boolean small = wDp > 0 && hDp > 0 && wDp <= BADGE_MAX_DP && hDp <= BADGE_MAX_DP;
                if (small && (child.getBackground() != null
                        || (child instanceof TextView && ((TextView) child).length() > 0)
                        || (child instanceof ImageView && ((ImageView) child).getDrawable() != null))) {
                    return true;
                }
                if (child instanceof ViewGroup && depth < 3
                        && hasBadge((ViewGroup) child, icon, density, depth + 1)) {
                    return true;
                }
            }
            return false;
        }

        /** The icon of a button: the picture itself, or the biggest picture inside it. */
        private static ImageView findIcon(View real) {
            if (real instanceof ImageView && ((ImageView) real).getDrawable() != null) return (ImageView) real;
            if (!(real instanceof ViewGroup)) return null;
            ImageView best = null;
            int bestArea = 0;
            List<ViewGroup> pending = new ArrayList<>();
            pending.add((ViewGroup) real);
            for (int depth = 0; !pending.isEmpty() && depth < 5; depth++) {
                List<ViewGroup> next = new ArrayList<>();
                for (ViewGroup group : pending) {
                    for (int i = 0; i < group.getChildCount(); i++) {
                        View child = group.getChildAt(i);
                        if (child.getVisibility() != View.VISIBLE) continue;
                        if (child instanceof ImageView && ((ImageView) child).getDrawable() != null) {
                            int area = child.getWidth() * child.getHeight();
                            if (area > bestArea) {
                                bestArea = area;
                                best = (ImageView) child;
                            }
                        } else if (child instanceof ViewGroup) {
                            next.add((ViewGroup) child);
                        }
                    }
                }
                pending = next;
            }
            return best;
        }

        // -------------------------------------------------------------------------------------------- looks

        /** Read each time, so a light/dark switch and the liquid glass switch are picked up. */
        void style() {
            if (Pref.liquidGlassNavBar()) {
                applyGlass();
            } else {
                releaseGlass();
                applyFlat();
            }
        }

        /** Round liquid glass. The drawable is kept on the button, so it is not rebuilt on every call. */
        private void applyGlass() {
            boolean dark = UI.isDarkMode();
            if (glass == null || glassDark != dark) {
                releaseGlass();
                // A radius below zero makes it a pill, which on a square view is a circle.
                glass = new LiquidGlassDrawable(this, dark, -1f, false);
                glassDark = dark;
            }
            flatApplied = false;
            if (getBackground() != glass) setBackground(glass);
            if (getOutlineProvider() != GLASS_OUTLINE) setOutlineProvider(GLASS_OUTLINE);
            setElevation(dp(getContext(), GLASS_ELEVATION_DP));
        }

        /** The plain themed circle, used when liquid glass is off. */
        private void applyFlat() {
            int fill = UI.getThemedColour("igds_color_secondary_background");
            int stroke = UI.getThemedColour("igds_color_separator");
            if (flatApplied && fill == flatFill && stroke == flatStroke) return;

            GradientDrawable background = new GradientDrawable();
            background.setShape(GradientDrawable.OVAL);
            background.setColor(fill);
            background.setStroke(Math.max(1, dp(getContext(), 1)), stroke);
            setBackground(background);
            setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            setElevation(dp(getContext(), ELEVATION_DP));
            flatFill = fill;
            flatStroke = stroke;
            flatApplied = true;
        }

        private void releaseGlass() {
            if (glass == null) return;
            glass.release();
            glass = null;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (!badge) return;
            float radius = dp(getContext(), 4);
            float x = getWidth() / 2f + dp(getContext(), 7);
            float y = getHeight() / 2f - dp(getContext(), 7);
            canvas.drawCircle(x, y, radius, dotPaint);
        }

        // -------------------------------------------------------------------------------------------- place and fade

        /** Puts the circle's centre on a point of the screen, wherever the host is. */
        void place(int centreX, int centreY) {
            ViewParent parent = getParent();
            if (!(parent instanceof View)) return;
            ((View) parent).getLocationOnScreen(hostPosition);
            ViewGroup.LayoutParams raw = getLayoutParams();
            if (!(raw instanceof FrameLayout.LayoutParams)) return;
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) raw;

            int left = centreX - size / 2 - hostPosition[0];
            int top = centreY - size / 2 - hostPosition[1];
            if (params.leftMargin != left || params.topMargin != top) {
                params.leftMargin = left;
                params.topMargin = top;
                setLayoutParams(params);
            }
        }

        void setWanted(boolean on) {
            if (wanted == on) return;
            wanted = on;
            animate().cancel();
            if (on) {
                if (getVisibility() != View.VISIBLE) {
                    setAlpha(0f);
                    setVisibility(View.VISIBLE);
                }
                animate().alpha(1f).setDuration(FADE_MS).start();
            } else {
                animate().alpha(0f).setDuration(FADE_MS).withEndAction(() -> {
                    if (!wanted) setVisibility(View.GONE);
                }).start();
            }
        }

        /** Takes the copy off the screen for good. */
        void dispose() {
            animate().cancel();
            releaseGlass();
            ViewParent parent = getParent();
            if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(this);
        }

        @Override
        protected void onDetachedFromWindow() {
            animate().cancel();
            super.onDetachedFromWindow();
        }
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }
}
