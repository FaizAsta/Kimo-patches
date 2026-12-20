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
import android.view.MotionEvent;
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
 * shown it remembers where each of its buttons is. When the header is gone from view, a round floating copy of every
 * button fades in at the very same place, like the floating Kimo settings button on the profile. When the header comes
 * back, the copies fade out, so the real buttons take over without a jump.
 *
 * <p>"Gone from view" is judged without knowing how Instagram hides the header: slid or pushed out of the screen,
 * made invisible or collapsed, faded out, or taken out of the layout. In every case the home screen has to be on
 * screen, so nothing floats over another tab. That is asked of the feed's own list (found while the header is at
 * rest), not of the header or the views above it: Instagram may hide one of those to hide the header.
 *
 * <p>With the liquid glass switch on, the copies are also kept on screen while the header is at rest (and while it
 * slides), and the real buttons underneath are made fully transparent (not hidden, so a tap on them still works). The
 * glass is see-through, so real buttons left visible under it would show through and the header would look unchanged.
 * Whenever the copies go away, the real buttons are given back their own alpha.
 *
 * <p>A copy is only a stand-in: it shows the same icon (and a red dot when the real button has a badge), and a tap on
 * it taps the real button, so whatever Instagram does for that button happens as usual. The copies are liquid glass
 * circles when the liquid glass switch is on, and the plain themed circle of the settings button when it is off.
 *
 * <p>Which views are "buttons": visible, tappable (or holding something tappable), between {@value #MIN_DP} and
 * {@value #MAX_DP} dp, about square, and not in the middle of the header (that is the title / feed switcher). If
 * anything unexpected is found (more than {@value #MAX_BUTTONS} candidates, no icon, no place to put the copies)
 * nothing is floated, the header just behaves as before.
 *
 * <p>What it sees and decides is written to Downloads/Kimo/{@value #DEBUG_FILE} (a few dozen lines at most per
 * start of the app), so a version of Instagram that hides its header in some other way can be looked at.
 */
final class FloatingHomeActionButtons {
    private static final String DEBUG_FILE = "floating_header_debug.txt";
    private static final int DEBUG_MAX_LINES = 90;

    private static final int SIZE_DP = 44;
    private static final int ICON_PADDING_DP = 10;
    private static final int ELEVATION_DP = 6;
    // Glass is see-through, so its shadow is soft and sits around it, not behind it.
    private static final int GLASS_ELEVATION_DP = 8;
    private static final float GLASS_SHADOW_ALPHA = 0.3f;

    private static final int MIN_DP = 20;
    private static final int MAX_DP = 80;
    private static final int MAX_BUTTONS = 6;
    private static final int HEADER_MAX_DP = 150;
    private static final int MAX_DEPTH = 8;
    // The middle of the header holds the title or the feed switcher, never a button to float.
    private static final float TITLE_BAND_START = 0.32f;
    private static final float TITLE_BAND_END = 0.68f;

    private static final long FADE_MS = 140L;
    // After three failures in a row the feature rests this long and then tries again, instead of staying off until the
    // app is restarted.
    private static final long RETRY_AFTER_MS = 5000L;
    private static final int ENTRY_FAILURE_LOG_MAX = 4;
    // A button counts as moved when its centre is this much (of its height) above or below its place at rest.
    private static final float MOVED_SHARE = 0.35f;
    // A button counts as cut off when less than this share of its height is on screen.
    private static final int CUT_OFF_PERCENT = 70;
    private static final long REFRESH_GAP_MS = 250L;
    private static final long RESCAN_GAP_MS = 400L;
    private static final long LIST_RESCAN_MS = 2000L;
    private static final int LIST_MAX_NODES = 2500;
    private static final int LIST_MAX_DEPTH = 16;
    private static final int OFF_SCREEN_LOG_MAX = 4;
    private static final int BADGE_RED = 0xFFFF3040;
    private static final int BADGE_MAX_DP = 28;

    // What the header is doing, for the log.
    private static final int S_OFF = 0;
    private static final int S_REST = 1;
    private static final int S_FLOATING = 2;
    private static final int S_PARTIAL = 3;
    private static final int S_NO_FEED = 4;
    private static final int S_NO_BUTTONS = 5;
    private static final int S_OFF_SCREEN = 6;
    private static final int S_REST_GLASS = 7;
    private static final String[] STATE_NAMES = {
            "OFF", "REST", "FLOATING", "PARTIAL", "NO-FEED", "NO-BUTTONS", "OFF-SCREEN", "REST+GLASS"
    };

    // An oval outline with a low alpha: the shadow is clipped out under the glass and only shows around it.
    private static final ViewOutlineProvider GLASS_OUTLINE = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            outline.setOval(0, 0, view.getWidth(), view.getHeight());
            outline.setAlpha(GLASS_SHADOW_ALPHA);
        }
    };

    private static final Controller CONTROLLER = new Controller();
    private static int debugLines;

    private FloatingHomeActionButtons() {
    }

    /** Hands over the header's button container. Called every time Instagram builds the header. */
    static void observe(ViewGroup container) {
        if (container == null) return;
        container.post(() -> {
            try {
                CONTROLLER.bind(container);
            } catch (Throwable t) {
                debug("bind failed: " + trace(t));
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ controller

    /** A header button, where it sits when the header is shown, and its floating copy. */
    private static final class Entry {
        final WeakReference<View> source;
        Mirror mirror;
        int cx;
        int cy;
        // The real button is made transparent while its copy covers it, and given its alpha back after.
        private float realAlpha = 1f;
        private boolean realHidden;

        Entry(View source) {
            this.source = new WeakReference<>(source);
        }

        /** Makes the real button see-through (it still gets taps), so it does not show through the glass. */
        void hideReal() {
            if (realHidden) return;
            View real = source.get();
            if (real == null) return;
            realAlpha = real.getAlpha();
            real.setAlpha(0f);
            realHidden = true;
        }

        void showReal() {
            if (!realHidden) return;
            realHidden = false;
            View real = source.get();
            if (real != null) real.setAlpha(realAlpha);
        }

        void discard() {
            showReal();
            if (mirror == null) return;
            mirror.dispose();
            mirror = null;
        }
    }

    /**
     * One for the whole app. The header can be rebuilt or taken out of the layout by Instagram at any time, so what has
     * been learned about it (where the buttons are, which screen it belongs to) lives here, not with the header.
     */
    private static final class Controller implements ViewTreeObserver.OnPreDrawListener {
        private final List<Entry> entries = new ArrayList<>();
        private final Rect rect = new Rect();
        private final Rect feedRect = new Rect();
        private final Rect buttonRect = new Rect();
        private final int[] buttonPosition = new int[2];
        private final int[] hostPosition = new int[2];
        private final StringBuilder scratch = new StringBuilder();
        private WeakReference<ViewGroup> container = new WeakReference<>(null);
        // The screen the header belongs to.
        private WeakReference<View> scope = new WeakReference<>(null);
        // The feed's own list: it is not part of the header, so it tells whether the home screen is on screen even
        // when Instagram hides the header by hiding a view that the header and the feed screen both sit under.
        private WeakReference<View> list = new WeakReference<>(null);
        private WeakReference<ViewGroup> host = new WeakReference<>(null);
        private ViewTreeObserver observer;
        private int failures;
        private long failedAt;
        private int entryFailureLogs;
        private int hostLogs;
        private int state = -1;
        private int emptyScans;
        private long lastScan;
        private long lastListScan;
        private int offScreenLogs;
        private long lastRefresh;
        private long lastStateLog;

        void bind(ViewGroup c) {
            container = new WeakReference<>(c);
            ViewTreeObserver vto = c.getViewTreeObserver();
            if (vto != observer || observer == null || !observer.isAlive()) {
                if (observer != null && observer.isAlive()) observer.removeOnPreDrawListener(this);
                // A new window: the old copies belong to one that is gone.
                clearEntries();
                scope = new WeakReference<>(null);
                list = new WeakReference<>(null);
                host = new WeakReference<>(null);
                observer = null;
                if (vto.isAlive()) {
                    vto.addOnPreDrawListener(this);
                    observer = vto;
                }
                debug("---- bound to header container " + describe(c) + " attached=" + c.isAttachedToWindow()
                        + " feature=" + Pref.floatingHomeButtons());
            }
        }

        @Override
        public boolean onPreDraw() {
            if (failures >= 3) {
                if (SystemClock.uptimeMillis() - failedAt < RETRY_AFTER_MS) return true;
                failures = 0; // it rested: try again
            }
            try {
                tick();
            } catch (Throwable t) {
                failures++;
                failedAt = SystemClock.uptimeMillis();
                debug("tick failed (" + failures + "): " + trace(t));
                Logger.printException(() -> "Floating home buttons failed: ", t);
                clearEntries();
            }
            return true;
        }

        // -------------------------------------------------------------------------------------------- per frame

        private void tick() {
            if (!Pref.floatingHomeButtons()) {
                hide();
                setState(S_OFF, "");
                return;
            }

            long now = SystemClock.uptimeMillis();
            ViewGroup c = container.get();
            View header = (c != null && c.isAttachedToWindow()) ? headerOf(c) : null;

            int height = 0;
            int visibleHeight = 0;
            int visibleWidth = 0;
            float alpha = 0f;
            boolean shown = false;
            if (header != null) {
                height = header.getHeight();
                boolean visible = header.getGlobalVisibleRect(rect);
                visibleHeight = visible ? rect.height() : 0;
                visibleWidth = visible ? rect.width() : 0;
                alpha = header.getAlpha();
                shown = header.isShown();
            }
            // The header's own numbers are only a guess at what Instagram did to it. The buttons themselves say it for
            // certain: however the header is got rid of (slid up under the status bar, a parent made see-through,
            // the buttons hidden and the bar left), one of its buttons is no longer where it sits at rest.
            boolean hidden = header != null && anyButtonAway(false);
            boolean away = hidden || (header != null && anyButtonAway(true));
            String numbers = "header=" + (header == null ? "none" : describe(header))
                    + " visible=" + visibleWidth + "x" + visibleHeight + " alpha=" + alpha + " shown=" + shown
                    + " buttonHidden=" + hidden + " buttonAway=" + away;

            // Where the buttons are is not asked here: a header that sits on screen, whole, in a place other than the
            // one that was learned (the screen turned, the header got another layout) is the new rest, and scan() learns
            // the place again. Only a button that is hidden, faded out or cut off keeps the header from being at rest.
            boolean atRest = header != null && height > 0 && shown && alpha > 0.95f
                    && visibleHeight * 100 >= height * 95
                    && visibleWidth * 100 >= header.getWidth() * 95
                    && !hidden;
            if (atRest) {
                // The header is where it belongs: this is the moment to learn where its buttons are.
                if (entries.isEmpty() || now - lastScan > RESCAN_GAP_MS) {
                    lastScan = now;
                    scan(header);
                }
                View feed = scopeOf(header);
                if (feed != null) scope = new WeakReference<>(feed);
                View known = list.get();
                if (known == null || !known.isAttachedToWindow() || now - lastListScan > LIST_RESCAN_MS) {
                    lastListScan = now;
                    View found = findFeedList(header);
                    if (found != null && found != known) {
                        list = new WeakReference<>(found);
                        debug("feed list: " + describe(found));
                    }
                }
                // With liquid glass on, the glass circles stay on the header at rest too, over the real buttons.
                View home = scope.get();
                scratch.setLength(0);
                if (Pref.liquidGlassNavBar() && home != null && !entries.isEmpty()
                        && homeOnScreen(home, scratch)) {
                    show(home, now);
                    setState(S_REST_GLASS, numbers);
                    return;
                }
                hide();
                setState(S_REST, numbers);
                return;
            }

            View feed = scope.get();
            if (feed == null || !feed.isAttachedToWindow()) {
                // The screen is gone (or was never seen with its header): nothing to float over.
                if (feed != null) clearEntries();
                hide();
                setState(S_NO_FEED, numbers);
                return;
            }
            if (entries.isEmpty()) {
                hide();
                setState(S_NO_BUTTONS, numbers);
                return;
            }
            // Is the home screen itself on screen? The header is hidden now, so it (and, depending on how Instagram
            // hides it, the views it sits under) can not be asked. The feed's list can.
            StringBuilder why = new StringBuilder();
            if (!homeOnScreen(feed, why)) {
                hide();
                if (state != S_OFF_SCREEN && offScreenLogs < OFF_SCREEN_LOG_MAX) {
                    offScreenLogs++;
                    debug("off-screen because: " + why);
                    debug(chain(header != null ? header : feed));
                }
                setState(S_OFF_SCREEN, numbers);
                return;
            }

            // Whatever way Instagram uses to hide the header: out of the screen, invisible, collapsed, faded or removed.
            boolean gone = header == null || !shown || height <= 0
                    || visibleHeight * 2 < height || alpha < 0.5f || away;
            if (!gone) {
                // Sliding up or down (still full width): the glass stays put, so there is no swap to the plain
                // buttons and back. Sliding sideways (a swipe to another page) lets the real header go with the page.
                if (Pref.liquidGlassNavBar() && header.getWidth() > 0
                        && visibleWidth * 100 >= header.getWidth() * 95) {
                    show(feed, now);
                    setState(S_PARTIAL, numbers);
                    return;
                }
                hide();
                setState(S_PARTIAL, numbers);
                return;
            }

            setState(S_FLOATING, numbers);
            show(feed, now);
        }

        /** Puts the floating copies on screen, at the place their buttons have when the header is at rest. */
        private void show(View feed, long now) {
            boolean refresh = now - lastRefresh > REFRESH_GAP_MS;
            if (refresh) lastRefresh = now;
            update(hostStart(feed), refresh);
        }

        private void setState(int next, String numbers) {
            if (state == next) return;
            long now = SystemClock.uptimeMillis();
            // A scroll can flip between states quickly; the log is for the first minutes, so it is thinned out.
            if (now - lastStateLog > 300L || next == S_FLOATING || next == S_REST
                    || next == S_REST_GLASS) {
                lastStateLog = now;
                debug("state " + (state < 0 ? "-" : STATE_NAMES[state]) + " -> " + STATE_NAMES[next]
                        + " entries=" + entries.size() + " " + numbers);
            }
            state = next;
        }

        private void hide() {
            for (Entry entry : entries) {
                if (entry.mirror != null) entry.mirror.setWanted(false);
                entry.showReal();
            }
        }

        private void clearEntries() {
            for (Entry entry : entries) entry.discard();
            entries.clear();
        }

        // -------------------------------------------------------------------------------------------- is a button away?

        /**
         * Whether a real button, that is on a header that is still in the view tree, is no longer where it sits at rest:
         * hidden (itself or a parent), faded out by a parent, mostly cut off at the top or the bottom and, when
         * checkPlace is set, moved up or down from its place. A move sideways does not count: a swipe to another page
         * takes the header along with the page. A button that is not attached at all is not asked (it is a recycled
         * header, which the header checks already treat as gone, or a button Instagram took away for good).
         */
        private boolean anyButtonAway(boolean checkPlace) {
            for (Entry entry : entries) {
                View source = entry.source.get();
                if (source == null || !source.isAttachedToWindow()) continue;
                if (buttonAway(source, entry, checkPlace)) return true;
            }
            return false;
        }

        private boolean buttonAway(View source, Entry entry, boolean checkPlace) {
            if (!source.isShown()) return true;
            // The button's own alpha is not asked: the copy makes it see-through on purpose.
            float parents = 1f;
            for (ViewParent p = source.getParent(); p instanceof View; p = p.getParent()) {
                parents *= ((View) p).getAlpha();
            }
            if (parents < 0.5f) return true;
            int w = source.getWidth();
            int h = source.getHeight();
            if (w <= 0 || h <= 0) return true;
            if (checkPlace) {
                source.getLocationOnScreen(buttonPosition);
                if (Math.abs(buttonPosition[1] + h / 2f - entry.cy) > h * MOVED_SHARE) return true;
            }
            if (!source.getGlobalVisibleRect(buttonRect)) return true;
            return buttonRect.height() * 100 < h * CUT_OFF_PERCENT;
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
            if (found.size() > MAX_BUTTONS) {
                debug("scan: " + found.size() + " candidates, too many, ignoring them");
                found.clear();
            }

            boolean changed = false;
            for (Iterator<Entry> it = entries.iterator(); it.hasNext(); ) {
                Entry entry = it.next();
                View source = entry.source.get();
                // A button that is only not found (Instagram fades the bar before it hides it) is kept: the
                // header would otherwise be hidden with nothing left to float.
                boolean gone = source == null || !source.isAttachedToWindow()
                        || source.getVisibility() != View.VISIBLE;
                if (gone || (!found.isEmpty() && !found.contains(source))) {
                    entry.discard();
                    it.remove();
                    changed = true;
                }
            }
            for (View view : found) {
                Entry entry = entryFor(view);
                if (entry == null) {
                    entry = new Entry(view);
                    entries.add(entry);
                    changed = true;
                }
                view.getLocationOnScreen(position);
                entry.cx = position[0] + view.getWidth() / 2;
                entry.cy = position[1] + view.getHeight() / 2;
            }

            if (changed) {
                StringBuilder sb = new StringBuilder("scan: " + entries.size() + " button(s) in the header:");
                for (Entry entry : entries) {
                    View v = entry.source.get();
                    sb.append("\n    ").append(v == null ? "(gone)" : describe(v))
                            .append(" at ").append(entry.cx).append(',').append(entry.cy);
                }
                debug(sb.toString());
            }
            if (found.isEmpty() && entries.isEmpty()) {
                emptyScans++;
                if (emptyScans == 3) {
                    StringBuilder sb = new StringBuilder("scan: no buttons found. Header views:\n");
                    dumpView(header, 0, sb, new int[]{0});
                    debug(sb.toString());
                }
            } else {
                emptyScans = 0;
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
                if (child.getVisibility() != View.VISIBLE) continue;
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
            return tappable(view, 0);
        }

        /** Tappable itself, or holding something tappable: Instagram often puts the listener on an inner view. */
        private static boolean tappable(View view, int depth) {
            if (view.isClickable()) return true;
            if (!(view instanceof ViewGroup) || depth > 4) return false;
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child.getVisibility() == View.VISIBLE && tappable(child, depth + 1)) return true;
            }
            return false;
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
         * attached while the header is gone, and it is what tells a hidden header from a feed that
         * is not on screen at all (another tab).
         */
        private static View scopeOf(View header) {
            View root = header.getRootView();
            int rootWidth = root.getWidth();
            int rootHeight = root.getHeight();
            ViewParent parent = header.getParent();
            while (parent instanceof View) {
                View view = (View) parent;
                boolean coversScreen = rootWidth > 0
                        && view.getWidth() * 10 >= rootWidth * 9
                        && view.getHeight() * 10 >= rootHeight * 4;
                if (coversScreen) return view;
                parent = parent.getParent();
            }
            return null;
        }

        // Tab pages stay attached and VISIBLE while swiped out of view, so isShown() alone can't tell.
        private boolean onScreen(View view) {
            return view.isAttachedToWindow() && view.isShown()
                    && view.getGlobalVisibleRect(feedRect)
                    && feedRect.width() * 2 > view.getWidth();
        }

        /**
         * Whether the home screen is on screen while its header is hidden. The feed's list decides when it is
         * known: it is not part of the header, so it is shown whatever view Instagram hides to get rid of the
         * header. Without a list, the screen view is asked, as before.
         */
        private boolean homeOnScreen(View feed, StringBuilder why) {
            View known = list.get();
            if (known != null && known.isAttachedToWindow()) {
                if (onScreen(known)) return true;
                why.append("feed list not on screen: ").append(describe(known))
                        .append(" shown=").append(known.isShown());
                return false;
            }
            if (onScreen(feed)) return true;
            why.append("no feed list known and the screen view is not on screen: ").append(describe(feed))
                    .append(" shown=").append(feed.isShown());
            return false;
        }

        /**
         * The biggest list that is on screen and not inside the header: the home feed, found while the header is
         * at rest (so the home tab is the one being shown).
         */
        private View findFeedList(View header) {
            View root = header.getRootView();
            int rootWidth = root.getWidth();
            int rootHeight = root.getHeight();
            if (rootWidth <= 0 || rootHeight <= 0) return null;
            View[] best = new View[1];
            long[] bestArea = new long[1];
            int[] nodes = new int[1];
            findList(root, header, rootWidth, rootHeight, best, bestArea, nodes, 0);
            return best[0];
        }

        private void findList(View view, View header, int rootWidth, int rootHeight, View[] best, long[] bestArea,
                              int[] nodes, int depth) {
            if (view == header || depth > LIST_MAX_DEPTH || nodes[0]++ > LIST_MAX_NODES) return;
            if (view.getVisibility() != View.VISIBLE) return;
            if (isList(view) && view.getWidth() * 10 >= rootWidth * 9 && view.getHeight() * 10 >= rootHeight * 4
                    && view.getGlobalVisibleRect(rect)) {
                long area = (long) rect.width() * rect.height();
                if (rect.width() * 10 >= rootWidth * 9 && rect.height() * 10 >= rootHeight * 4 && area > bestArea[0]) {
                    best[0] = view;
                    bestArea[0] = area;
                }
            }
            if (!(view instanceof ViewGroup)) return;
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                findList(group.getChildAt(i), header, rootWidth, rootHeight, best, bestArea, nodes, depth + 1);
            }
        }

        /**
         * A scrolling list: by class name (RecyclerView, ListView), or any big view that can scroll up or down, so a
         * renamed class is still found.
         */
        private static boolean isList(View view) {
            for (Class<?> c = view.getClass(); c != null && c != View.class; c = c.getSuperclass()) {
                String name = c.getName();
                if (name.endsWith("RecyclerView") || name.equals("android.widget.AbsListView")) return true;
            }
            return view instanceof ViewGroup && (view.canScrollVertically(1) || view.canScrollVertically(-1));
        }

        /** Where to start looking for a view to hold the copies: the screen view's parent, or a shown ancestor. */
        private static View hostStart(View feed) {
            if (feed.isAttachedToWindow() && feed.isShown()) {
                ViewParent parent = feed.getParent();
                return parent instanceof View ? (View) parent : feed;
            }
            // The screen view is hidden along with the header: start from the nearest ancestor that is still shown.
            ViewParent parent = feed.getParent();
            while (parent instanceof View) {
                View view = (View) parent;
                if (view.isAttachedToWindow() && view.isShown()) return view;
                parent = parent.getParent();
            }
            return feed;
        }

        // -------------------------------------------------------------------------------------------- showing the copies

        private void update(View from, boolean refresh) {
            for (Entry entry : entries) {
                // One button that fails (an icon that can not be copied, say) must not take the others down with it.
                try {
                    updateEntry(entry, from, refresh);
                } catch (Throwable t) {
                    if (entryFailureLogs < ENTRY_FAILURE_LOG_MAX) {
                        entryFailureLogs++;
                        debug("floating copy failed: " + trace(t));
                    }
                }
            }
        }

        private void updateEntry(Entry entry, View from, boolean refresh) {
            View source = entry.source.get();
            if (source == null) {
                entry.discard();
                return;
            }

            boolean fresh = false;
            if (entry.mirror == null) {
                Mirror created = new Mirror(from.getContext(), entry.source);
                if (!addToHost(created, from, entry.cx, entry.cy)) {
                    debug("no place to put the floating copy of " + describe(source));
                    return;
                }
                entry.mirror = created;
                fresh = true;
            }
            Mirror mirror = entry.mirror;
            // The host can let go of the copy (a screen rebuilt its layout), be hidden along with the header, or move
            // so that it no longer covers the place of the button (a host that clips its children shows nothing
            // outside itself): the copy goes to a host that works.
            ViewParent current = mirror.getParent();
            boolean placed = current instanceof ViewGroup && hostFits((ViewGroup) current, entry.cx, entry.cy);
            if (!placed) {
                if (!addToHost(mirror, from, entry.cx, entry.cy)) {
                    entry.discard();
                    return;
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
            // Only once the copy is fully faded in, so there is never a moment with neither on screen.
            if (mirror.fullyShown()) entry.hideReal();
        }

        private boolean addToHost(Mirror mirror, View from, int cx, int cy) {
            ViewGroup cached = host.get();
            if (cached != null && hostFits(cached, cx, cy) && tryAdd(cached, mirror)) {
                return true;
            }

            View view = from;
            while (view != null) {
                ViewParent up = view.getParent();
                if (canHostOverlay(view) && hostFits((ViewGroup) view, cx, cy) && tryAdd((ViewGroup) view, mirror)) {
                    host = new WeakReference<>((ViewGroup) view);
                    logHost((ViewGroup) view, cx, cy);
                    return true;
                }
                view = up instanceof View ? (View) up : null;
            }
            View content = from.getRootView().findViewById(android.R.id.content);
            if (content instanceof FrameLayout && tryAdd((ViewGroup) content, mirror)) {
                host = new WeakReference<>((ViewGroup) content);
                logHost((ViewGroup) content, cx, cy);
                return true;
            }
            return false;
        }

        private void logHost(ViewGroup chosen, int cx, int cy) {
            if (hostLogs >= 4) return;
            hostLogs++;
            chosen.getLocationOnScreen(hostPosition);
            debug("copy hosted in " + describe(chosen) + " at " + hostPosition[0] + "," + hostPosition[1]
                    + " clipChildren=" + chosen.getClipChildren() + " for a button centred at " + cx + "," + cy);
        }

        /**
         * A view the copy can sit in: on screen, and (when it clips its children, which is the default) covering the
         * place where the button's circle goes. The nearest frame layout is not always that: one that starts under the
         * header, for one, would cut the copy off.
         */
        private boolean hostFits(ViewGroup candidate, int cx, int cy) {
            if (!candidate.isAttachedToWindow() || !candidate.isShown()) return false;
            if (!candidate.getClipChildren()) return true;
            candidate.getLocationOnScreen(hostPosition);
            int half = dp(candidate.getContext(), SIZE_DP) / 2;
            return hostPosition[0] <= cx - half && hostPosition[1] <= cy - half
                    && hostPosition[0] + candidate.getWidth() >= cx + half
                    && hostPosition[1] + candidate.getHeight() >= cy + half;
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

    // ------------------------------------------------------------------------------------------------ log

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

    private static String trace(Throwable t) {
        StringBuilder sb = new StringBuilder(String.valueOf(t));
        StackTraceElement[] frames = t.getStackTrace();
        for (int i = 0; i < Math.min(frames.length, 8); i++) sb.append("\n    at ").append(frames[i]);
        return sb.toString();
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
                + " " + v.getWidth() + "x" + v.getHeight() + (v.isClickable() ? " clickable" : "");
    }

    /** The views from this one up to the window, with what hides them: shows which one Instagram hides. */
    private static String chain(View start) {
        StringBuilder sb = new StringBuilder("chain up from the header:");
        View v = start;
        int steps = 0;
        while (v != null && steps++ < 14) {
            sb.append("\n    ").append(describe(v))
                    .append(" vis=").append(v.getVisibility() == View.VISIBLE ? "V"
                            : v.getVisibility() == View.INVISIBLE ? "INVISIBLE" : "GONE")
                    .append(" alpha=").append(v.getAlpha())
                    .append(" ty=").append(v.getTranslationY())
                    .append(" attached=").append(v.isAttachedToWindow());
            ViewParent up = v.getParent();
            v = up instanceof View ? (View) up : null;
        }
        return sb.toString();
    }

    private static void dumpView(View v, int depth, StringBuilder sb, int[] lines) {
        if (lines[0] >= 80 || depth > 9) return;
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
                if (real != null) tap(real);
            });
        }

        /** Taps the real button: the view that holds the listener, or a touch on it if it listens for touches. */
        private static void tap(View real) {
            View target = clickTarget(real, 0);
            if (target == null) target = real;
            if (target.hasOnClickListeners()) {
                target.performClick();
                return;
            }
            float x = Math.max(1, target.getWidth()) / 2f;
            float y = Math.max(1, target.getHeight()) / 2f;
            long now = SystemClock.uptimeMillis();
            MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
            MotionEvent up = MotionEvent.obtain(now, now + 40L, MotionEvent.ACTION_UP, x, y, 0);
            try {
                target.dispatchTouchEvent(down);
                target.dispatchTouchEvent(up);
            } finally {
                down.recycle();
                up.recycle();
            }
        }

        private static View clickTarget(View view, int depth) {
            if (view.isClickable()) return view;
            if (!(view instanceof ViewGroup) || depth > 4) return null;
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE) continue;
                View found = clickTarget(child, depth + 1);
                if (found != null) return found;
            }
            return null;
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

        /**
         * Puts the circle's centre on a point of the screen, wherever the host is. It sits at the host's top left and is
         * moved with its translation, not its margins: that needs no layout pass, so it is right in the same frame even
         * when the host itself is moving (a container that slides up with the header).
         */
        void place(int centreX, int centreY) {
            ViewParent parent = getParent();
            if (!(parent instanceof View)) return;
            View host = (View) parent;
            host.getLocationOnScreen(hostPosition);
            setTranslationX(centreX - size / 2f - hostPosition[0] - host.getPaddingLeft());
            setTranslationY(centreY - size / 2f - hostPosition[1] - host.getPaddingTop());
        }

        boolean fullyShown() {
            return wanted && getParent() != null && getVisibility() == View.VISIBLE && getAlpha() >= 0.99f;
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
