/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches;

import static app.morphe.extension.instagram.utils.IgStr.str;

import android.app.Activity;
import android.app.Application;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.SparseIntArray;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.instagram.settings.ActivityHook;
import app.morphe.extension.instagram.utils.Pref;
import app.morphe.extension.shared.Logger;
import app.morphe.extension.shared.Utils;

/**
 * Hides the follow button in the Reels author row.
 *
 * <p>The Reels screen is built from obfuscated classes that change with every Instagram build, so this does
 * not hook any of them. It watches the layout of each activity window and hides the view that looks like the
 * follow button. Reels views are named after "clips" and stories after "reel_viewer", so only views inside a
 * "clips" view are touched and the story follow button keeps its own setting.
 *
 * <p>Instagram rebinds the row as the user scrolls and can show the button again, so the window is checked again and
 * again rather than once. A layout pass is not enough: when the user scrolls to the next reel, the list adds the new
 * page itself, without a layout pass of the window, so the button of the new reel would stay until the next tap made
 * one. The window is therefore also checked before every frame that is drawn without a layout pass (and a view that
 * is hidden is not drawn, so the button never shows).
 */
@SuppressWarnings("unused")
public final class ReelsFollowButton {
    private static final int FLAG_NONE = 0;
    private static final int FLAG_CLIPS = 1;
    private static final int FLAG_FOLLOW = 2;
    private static final int NOT_CACHED = -1;
    private static final String FOLLOW = "follow";

    // A follow button is a small control. Anything bigger is a row that only has the button inside it.
    private static final int MAX_WIDTH_DIVISOR = 2;
    private static final int MAX_HEIGHT_DIVISOR = 8;
    // The pill around a label is only a little bigger than the label itself.
    private static final int MAX_PILL_EXTRA_WIDTH_DP = 48;
    private static final int MAX_PILL_EXTRA_HEIGHT_DP = 24;

    private static final int MAX_DUMP_LINES = 1200;
    private static final int MAX_DUMP_CHARS = 90_000;

    private static final SparseIntArray ID_FLAGS = new SparseIntArray();
    private static final Map<View, Integer> HIDDEN = new WeakHashMap<>();
    private static final Map<Activity, Watcher> WATCHERS = new WeakHashMap<>();

    private static WeakReference<Activity> lastAppActivity = new WeakReference<>(null);
    private static boolean initialized;

    private ReelsFollowButton() {
    }

    /** Called once from the application init hook. */
    public static synchronized void init(Application app) {
        if (initialized) return;
        try {
            app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override public void onActivityResumed(Activity activity) { watch(activity); }
                @Override public void onActivityPaused(Activity activity) { unwatch(activity); }
                @Override public void onActivityCreated(Activity activity, Bundle state) { }
                @Override public void onActivityStarted(Activity activity) { }
                @Override public void onActivityStopped(Activity activity) { }
                @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
                @Override public void onActivityDestroyed(Activity activity) { }
            });
            initialized = true;
        } catch (Throwable t) {
            Logger.printException(() -> "ReelsFollowButton init failed", t);
        }
    }

    private static void watch(Activity activity) {
        try {
            if (!ActivityHook.isKimo(activity)) {
                lastAppActivity = new WeakReference<>(activity);
            }
            Watcher watcher = WATCHERS.get(activity);
            if (watcher == null) {
                watcher = new Watcher(activity);
                WATCHERS.put(activity, watcher);
            }
            watcher.start();
        } catch (Throwable t) {
            Logger.printException(() -> "ReelsFollowButton watch failed", t);
        }
    }

    private static void unwatch(Activity activity) {
        try {
            Watcher watcher = WATCHERS.get(activity);
            if (watcher != null) watcher.stop();
        } catch (Throwable t) {
            Logger.printException(() -> "ReelsFollowButton unwatch failed", t);
        }
    }

    /** Checks one window. The setting is read on every pass, so turning it off brings the button back. */
    private static void scan(View root) {
        try {
            boolean hide = !Pref.showReelsFollowButton(true);
            if (!hide) {
                restoreHidden();
                return;
            }
            int width = root.getWidth();
            int height = root.getHeight();
            if (width <= 0 || height <= 0) return;
            visit(root, false, root.getResources(), width, height);
        } catch (Throwable t) {
            Logger.printException(() -> "ReelsFollowButton scan failed", t);
        }
    }

    private static void visit(View view, boolean insideClips, Resources resources, int rootWidth, int rootHeight) {
        // Hidden views are skipped: that covers the button once it is hidden and every branch Instagram hides.
        if (view.getVisibility() == View.GONE) return;

        int flags = flagsFor(view, resources);
        boolean clips = insideClips || (flags & FLAG_CLIPS) != 0;
        // The size is a few integers, the label is text: the cheap check goes first, as this runs for every frame.
        if (clips && isButtonSized(view, rootWidth, rootHeight) && isFollowButton(view, flags)) {
            hide(buttonChrome(view, resources.getDisplayMetrics().density));
            return;
        }

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child != null) visit(child, clips, resources, rootWidth, rootHeight);
            }
        }
    }

    /**
     * The view to hide for a match. A label usually sits in a pill that draws the border and background,
     * and hiding only the label would leave an empty pill behind.
     */
    private static View buttonChrome(View label, float density) {
        View target = label;
        ViewParent parent = label.getParent();
        while (parent instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) parent;
            boolean snug = group.getChildCount() <= 2
                    && group.getWidth() - target.getWidth() <= MAX_PILL_EXTRA_WIDTH_DP * density
                    && group.getHeight() - target.getHeight() <= MAX_PILL_EXTRA_HEIGHT_DP * density;
            if (!group.isClickable() || !snug) break;
            target = group;
            parent = group.getParent();
        }
        return target;
    }

    private static boolean isFollowButton(View view, int flags) {
        if ((flags & FLAG_FOLLOW) != 0) return true;
        // Some buttons have no useful id, so a plain "Follow" label or description counts too.
        if (view instanceof TextView && isFollowLabel(((TextView) view).getText())) return true;
        return isFollowLabel(view.getContentDescription());
    }

    private static boolean isButtonSized(View view, int rootWidth, int rootHeight) {
        int width = view.getWidth();
        int height = view.getHeight();
        return width > 0 && height > 0
                && width <= rootWidth / MAX_WIDTH_DIVISOR
                && height <= rootHeight / MAX_HEIGHT_DIVISOR;
    }

    private static int flagsFor(View view, Resources resources) {
        int id = view.getId();
        if (id == View.NO_ID) return FLAG_NONE;

        int cached = ID_FLAGS.get(id, NOT_CACHED);
        if (cached != NOT_CACHED) return cached;

        int flags = FLAG_NONE;
        try {
            String name = resources.getResourceEntryName(id);
            if (isClipsIdName(name)) flags |= FLAG_CLIPS;
            if (isFollowIdName(name)) flags |= FLAG_FOLLOW;
        } catch (Resources.NotFoundException ignored) {
            // Ids made at run time have no name.
        }
        ID_FLAGS.put(id, flags);
        return flags;
    }

    private static void hide(View view) {
        HIDDEN.put(view, view.getVisibility());
        view.setVisibility(View.GONE);
        Logger.printDebug(() -> "Hid Reels follow button: " + view.getClass().getName() + " id=" + view.getId());
    }

    private static void restoreHidden() {
        if (HIDDEN.isEmpty()) return;
        for (Map.Entry<View, Integer> entry : HIDDEN.entrySet()) {
            View view = entry.getKey();
            if (view != null) view.setVisibility(entry.getValue());
        }
        HIDDEN.clear();
    }

    /** Whether a view id name belongs to a Reels view. Stories use "reel_viewer" and are left alone. */
    static boolean isClipsIdName(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).contains("clips");
    }

    /** Whether a view id name looks like a follow button. Following, followers and unfollow are other things. */
    static boolean isFollowIdName(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.contains("follow")
                && !lower.contains("following")
                && !lower.contains("follower")
                && !lower.contains("followed")
                && !lower.contains("unfollow");
    }

    /**
     * Whether a label is the English word "Follow", ignoring a bullet or other punctuation around it. It makes no
     * copies of the text, because it runs for every text view in Reels on every frame.
     */
    static boolean isFollowLabel(CharSequence text) {
        if (text == null) return false;
        int start = 0;
        int end = text.length();
        while (start < end && !Character.isLetterOrDigit(text.charAt(start))) start++;
        while (end > start && !Character.isLetterOrDigit(text.charAt(end - 1))) end--;
        if (end - start != FOLLOW.length()) return false;
        for (int i = 0; i < FOLLOW.length(); i++) {
            if (Character.toLowerCase(text.charAt(start + i)) != FOLLOW.charAt(i)) return false;
        }
        return true;
    }

    /**
     * Copies the layout of the last Instagram screen to the clipboard, for finding out which view is the
     * button when the rules above miss it. Open Reels, then come back to Kimo settings and call this.
     */
    public static void copyLayoutToClipboard(Context context) {
        try {
            Activity activity = lastAppActivity.get();
            if (activity == null || activity.getWindow() == null) {
                Utils.showToastShort(str("kimo_copy_reels_layout_none"));
                return;
            }
            String text = dumpLayout(activity.getWindow().getDecorView());
            ClipboardManager clipboard =
                    (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null) {
                Utils.showToastShort(str("kimo_copy_reels_layout_none"));
                return;
            }
            clipboard.setPrimaryClip(ClipData.newPlainText("Kimo layout", text));
            Utils.showToastShort(str("kimo_copy_reels_layout_done"));
        } catch (Throwable t) {
            Logger.printException(() -> "ReelsFollowButton layout copy failed", t);
            Utils.showToastShort(String.valueOf(t));
        }
    }

    private static String dumpLayout(View root) {
        Resources resources = root.getResources();
        float density = resources.getDisplayMetrics().density;
        StringBuilder out = new StringBuilder(32 * 1024);
        out.append("Kimo layout\n");
        out.append("hide setting: ").append(Pref.showReelsFollowButton(true) ? "off" : "on").append('\n');
        out.append("screen: ").append(Math.round(root.getWidth() / density)).append('x')
                .append(Math.round(root.getHeight() / density)).append("dp\n");
        out.append("hidden by the patch: ").append(HIDDEN.size()).append('\n');
        for (View view : HIDDEN.keySet()) {
            if (view != null) out.append("  ").append(describe(view, resources, density)).append('\n');
        }
        out.append('\n');
        dumpView(root, 0, false, resources, density, root.getWidth(), root.getHeight(), out, new int[]{0});
        return out.toString();
    }

    private static void dumpView(
            View view,
            int depth,
            boolean insideClips,
            Resources resources,
            float density,
            int rootWidth,
            int rootHeight,
            StringBuilder out,
            int[] lines
    ) {
        if (view.getVisibility() == View.GONE) return;
        // Views that are off screen or clipped away are left out, which keeps the dump to what is showing.
        if (depth > 0 && !view.getGlobalVisibleRect(new Rect())) return;
        if (lines[0] > MAX_DUMP_LINES || out.length() > MAX_DUMP_CHARS) return;
        if (lines[0] == MAX_DUMP_LINES) {
            out.append("... cut off\n");
            lines[0]++;
            return;
        }

        int flags = flagsFor(view, resources);
        boolean clips = insideClips || (flags & FLAG_CLIPS) != 0;
        for (int i = 0; i < depth; i++) out.append("  ");
        out.append(describe(view, resources, density));
        if (clips && isFollowButton(view, flags)) {
            out.append(isButtonSized(view, rootWidth, rootHeight)
                    ? "   <<< would hide"
                    : "   <<< matches but too large");
        }
        out.append('\n');
        lines[0]++;

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child != null) {
                    dumpView(child, depth + 1, clips, resources, density, rootWidth, rootHeight, out, lines);
                }
            }
        }
    }

    private static String describe(View view, Resources resources, float density) {
        StringBuilder sb = new StringBuilder();
        sb.append(view.getClass().getName());
        int id = view.getId();
        if (id != View.NO_ID) {
            try {
                sb.append(" #").append(resources.getResourceEntryName(id));
            } catch (Resources.NotFoundException e) {
                sb.append(" #0x").append(Integer.toHexString(id));
            }
        }
        sb.append(' ').append(Math.round(view.getWidth() / density)).append('x')
                .append(Math.round(view.getHeight() / density));
        if (view.getVisibility() == View.INVISIBLE) sb.append(" invisible");
        if (view.getAlpha() < 1f) sb.append(" alpha=").append(view.getAlpha());
        if (view.isClickable()) sb.append(" clickable");
        if (view instanceof TextView) {
            CharSequence text = ((TextView) view).getText();
            if (text != null && text.length() > 0) sb.append(" text=\"").append(clip(text)).append('"');
        }
        CharSequence description = view.getContentDescription();
        if (description != null && description.length() > 0) {
            sb.append(" desc=\"").append(clip(description)).append('"');
        }
        return sb.toString();
    }

    private static String clip(CharSequence text) {
        String flat = text.toString().replace('\n', ' ');
        return flat.length() > 48 ? flat.substring(0, 48) + "…" : flat;
    }

    /**
     * Watches one activity window: after every layout pass, and before every frame that is drawn without one (the list
     * of Reels adds the next reel while it scrolls, and that is not a layout pass of the window).
     */
    private static final class Watcher
            implements ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnPreDrawListener {
        private final WeakReference<Activity> activity;
        private ViewTreeObserver observer;
        // the layout pass of this frame has already been checked, so its pre-draw does not need to check again
        private boolean checkedInLayout;

        Watcher(Activity activity) {
            this.activity = new WeakReference<>(activity);
        }

        void start() {
            View root = root();
            if (root == null) return;
            stop();
            observer = root.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.addOnGlobalLayoutListener(this);
                observer.addOnPreDrawListener(this);
            }
            scan(root);
        }

        void stop() {
            ViewTreeObserver old = observer;
            observer = null;
            if (old != null && old.isAlive()) {
                old.removeOnGlobalLayoutListener(this);
                old.removeOnPreDrawListener(this);
            }
            checkedInLayout = false;
        }

        private View root() {
            Activity current = activity.get();
            if (current == null || current.getWindow() == null) return null;
            return current.getWindow().getDecorView();
        }

        @Override
        public void onGlobalLayout() {
            View root = root();
            if (root == null) return;
            scan(root);
            checkedInLayout = true;
        }

        @Override
        public boolean onPreDraw() {
            if (checkedInLayout) {
                checkedInLayout = false;
                return true;
            }
            View root = root();
            if (root != null) scan(root);
            return true; // never cancels the frame: a view that was just hidden is not drawn in it anyway
        }
    }
}
