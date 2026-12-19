/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches;

import android.app.Activity;
import android.app.Application;
import android.content.res.Resources;
import android.os.Bundle;
import android.util.SparseIntArray;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import app.morphe.extension.instagram.utils.Pref;
import app.morphe.extension.shared.Logger;

/**
 * Hides the follow button in the Reels author row.
 *
 * <p>The Reels screen is built from obfuscated classes that change with every Instagram build, so this does
 * not hook any of them. It watches the layout of each activity window and hides the view that looks like the
 * follow button. Reels views are named after "clips" and stories after "reel_viewer", so only views inside a
 * "clips" view are touched and the story follow button keeps its own setting.
 *
 * <p>Instagram rebinds the row as the user scrolls and can show the button again, so the window is checked after
 * every layout pass rather than once.
 */
@SuppressWarnings("unused")
public final class ReelsFollowButton {
    private static final int FLAG_NONE = 0;
    private static final int FLAG_CLIPS = 1;
    private static final int FLAG_FOLLOW = 2;
    private static final int NOT_CACHED = -1;

    // A follow button is a small control. Anything bigger is a row that only has the button inside it.
    private static final int MAX_WIDTH_DIVISOR = 2;
    private static final int MAX_HEIGHT_DIVISOR = 8;

    private static final SparseIntArray ID_FLAGS = new SparseIntArray();
    private static final Map<View, Integer> HIDDEN = new WeakHashMap<>();
    private static final Map<Activity, Watcher> WATCHERS = new WeakHashMap<>();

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
        if (clips && isFollowButton(view, flags) && isButtonSized(view, rootWidth, rootHeight)) {
            hide(view);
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

    private static boolean isFollowButton(View view, int flags) {
        if ((flags & FLAG_FOLLOW) != 0) return true;
        // Some buttons have no useful id, so a plain "Follow" label counts too.
        return view instanceof TextView && isFollowLabel(((TextView) view).getText());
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

    /** Whether a button label is exactly the English word "Follow". */
    static boolean isFollowLabel(CharSequence text) {
        return text != null && "follow".equalsIgnoreCase(text.toString().trim());
    }

    /** Watches the layout of one activity window. */
    private static final class Watcher implements ViewTreeObserver.OnGlobalLayoutListener {
        private final WeakReference<Activity> activity;
        private ViewTreeObserver observer;

        Watcher(Activity activity) {
            this.activity = new WeakReference<>(activity);
        }

        void start() {
            View root = root();
            if (root == null) return;
            stop();
            observer = root.getViewTreeObserver();
            if (observer.isAlive()) observer.addOnGlobalLayoutListener(this);
            scan(root);
        }

        void stop() {
            ViewTreeObserver old = observer;
            observer = null;
            if (old != null && old.isAlive()) old.removeOnGlobalLayoutListener(this);
        }

        private View root() {
            Activity current = activity.get();
            if (current == null || current.getWindow() == null) return null;
            return current.getWindow().getDecorView();
        }

        @Override
        public void onGlobalLayout() {
            View root = root();
            if (root != null) scan(root);
        }
    }
}
