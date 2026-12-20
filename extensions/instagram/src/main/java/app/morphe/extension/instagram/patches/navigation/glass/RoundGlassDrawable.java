/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.navigation.glass;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;

import androidx.annotation.RequiresApi;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import app.morphe.extension.crimera.KimoUtils;

/**
 * A background that is liquid glass: it shows what is behind its view, blurred and bent at the rim.
 *
 * This is the glass of Kimo's round floating buttons (the ghost mode, settings and home header buttons). The bottom bar,
 * the headers, the sheets and the rest of the app use the engine in the liquidglass package instead.
 *
 * How it gets "what is behind": a RenderNode the size of the glass records everything that is painted under it
 * (the window background, and at every level of the tree the siblings that come before the branch the view is in). The view
 * itself and everything above it is left out, so the icons of the bar are never part of their own backdrop. A RenderEffect
 * blurs that recording and, on Android 13+, an AGSL shader (LiquidGlassShader, the glass engine of Aula control) bends it.
 *
 * Floating: when the view is as wide as the screen (Instagram's classic bar, with the home indicator under it), the glass
 * is not the whole view. It is a pill around the tabs, with a margin at the sides and the bar's own space for the home
 * indicator left clear, so the bar floats. When the view is already the pill, the glass fills it.
 *
 * Video: a SurfaceView is never painted into the recording (it is a hole), so a video has to be copied on its own:
 * TextureView.getBitmap for a TextureView, PixelCopy for a SurfaceView, both at a small size, and the copy is painted
 * into the recording over the view's visible part. A TextureView copy is reliable. A PixelCopy of Instagram's own player
 * often comes back empty, which is why the Liquid glass patch makes Instagram play its videos in a TextureView (see
 * GlassNavigationBar.useSurfaceView): with that on, the glass over a video is a real blurred picture of it. A video that
 * moves is copied up to about 30 times a second; a paused one (the same picture 8 times in a row) is only looked at 5
 * times a second and is not redrawn until it moves. If copies keep failing or come back black the glass stays see-through
 * over that video, the copies slow down to one every 1.5 s, and the reason is in liquid_glass_debug.txt.
 *
 * Staying fresh without a render loop: the recording is redone in a pre-draw listener, which only runs when the window is
 * going to draw a frame anyway (a scroll, a video frame, an animation). Nothing is invalidated from here, so a screen that
 * does not move costs nothing.
 *
 * Fallbacks, so the bar never disappears: Android 12 (blur only, plus tint and a lit rim), anything older or a software
 * canvas (a plain translucent rounded box). If anything throws while drawing, the glass switches itself off for good and
 * the plain box is drawn.
 */
public final class RoundGlassDrawable extends Drawable {
    private static final int TINT_DARK = 0xFF0E121A;   // rgb(14 18 26), Aula's dark glass tint
    private static final float TINT_DARK_ALPHA = 0.22f;
    private static final int TINT_LIGHT = 0xFFFFFFFF;
    private static final float TINT_LIGHT_ALPHA = 0.26f;
    private static final float SATURATION = 1.45f;

    // floating pill geometry, in dp
    private static final float SIDE_MARGIN_DP = 16f;   // the same as the space around the selected tab, so the pill looks even
    private static final float TAB_PADDING_DP = 8f;
    private static final float MIN_TAB_PADDING_DP = 3f;
    private static final float EDGE_DP = 4f;
    private static final float MIN_PILL_DP = 40f;
    private static final float HANDLE_HALF_DP = 2f;    // the home indicator is drawn in the middle of the bottom inset
    private static final float HANDLE_GAP_DP = 6f;     // clear space between the pill and the home indicator

    // video behind the glass is copied from its surface (a SurfaceView is not painted into the recording)
    private static final long COPY_GAP_MS = 33;        // PixelCopy of a SurfaceView
    private static final long TEXTURE_GAP_MS = 50;     // TextureView.getBitmap is a synchronous read back: not as often
    private static final int COPY_MAX_PX = 360;
    private static final int TEXTURE_MAX_PX = 240;
    private static final int GIVE_UP_AFTER = 12;       // failed or black copies in a row before the copies slow down
    private static final long SLOW_GAP_MS = 1500;
    private static final int BLACK_PEAK = 1;           // no point of a copy brighter than this: it is black, not a picture
    private static final int IDLE_AFTER = 8;           // identical copies in a row: the video is paused, stop redrawing
    private static final long IDLE_GAP_MS = 200;       // how often a paused video is looked at to see if it moved
    private static final Set<String> REPORTED_MEDIA = new HashSet<>();

    private final View host;
    private final float density;
    private final boolean dark;
    private final float radiusPx;      // <= 0: a pill (half the height)
    private final boolean floatInside; // the glass is a pill inside the view, not the whole view

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final RectF rect = new RectF();
    private final Rect glass = new Rect();     // the glass, in the view's own pixels
    private final Rect tabs = new Rect();
    private final Rect scratch = new Rect();
    private final int[] hostLoc = new int[2];
    private final int[] otherLoc = new int[2];

    private RenderNode node;
    private int builtW = -1;
    private int builtH = -1;
    private int builtX = Integer.MIN_VALUE;
    private int builtY = Integer.MIN_VALUE;
    private boolean useShader;
    private boolean broken;
    private boolean recorded;
    private boolean recording;
    private boolean drawing;   // inside draw(): a TextureView is not read back in the middle of a draw
    private boolean geometryDirty = true;
    private int geometryW = -1;
    private int geometryH = -1;

    private static final class Tap {
        Bitmap front;
        Bitmap back;
        boolean pending;
        long requested;
        int failures;   // copies in a row that failed or came back black
        int lastHash;   // of the sampled points of the last good copy
        int same;       // good copies in a row that were the same picture
        // the glasses that have this video under them, and when each last asked: a new copy redraws all of them
        final WeakHashMap<RoundGlassDrawable, Long> users = new WeakHashMap<>();
    }

    /**
     * One copy per video view, shared by every glass (the bottom bar and the round buttons can all be over the same
     * video): each one asking for its own copy would read the video back several times a frame. Main thread only.
     */
    private static final WeakHashMap<View, Tap> TAPS = new WeakHashMap<>();
    private static final long USER_TTL_MS = 1500;   // a glass that has not had the video under it for this long is dropped
    private final ArrayList<View> seen = new ArrayList<>();   // video views under the glass in the last recording
    private final ArrayList<View> local = new ArrayList<>();
    private final ArrayList<View> before = new ArrayList<>(); // the children painted before the branch, in painting order
    private final Matrix tvMatrix = new Matrix();
    private final Rect visible = new Rect();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dst = new Rect();
    private boolean retryPosted;
    private final Runnable retry = () -> {
        retryPosted = false;
        invalidateHostForRetry();
    };

    // A method, not inline in the lambda above: a lambda in a field initializer may not read the blank final `host`
    // directly, because javac checks it before the constructor has assigned it.
    private void invalidateHostForRetry() {
        if (!broken && host.isShown()) host.postInvalidateOnAnimation();
    }

    private ViewTreeObserver observer;
    private final ViewTreeObserver.OnPreDrawListener preDraw = () -> {
        refresh();
        return true;
    };
    private final View.OnAttachStateChangeListener attachListener = new View.OnAttachStateChangeListener() {
        @Override
        public void onViewAttachedToWindow(View v) {
            listen();
        }

        @Override
        public void onViewDetachedFromWindow(View v) {
            unlisten();
        }
    };
    private final View.OnLayoutChangeListener layoutListener =
            (v, l, t, r, b, ol, ot, or, ob) -> geometryDirty = true;

    public RoundGlassDrawable(View host, boolean dark, float radiusPx, boolean floatInside) {
        this.host = host;
        this.density = host.getResources().getDisplayMetrics().density;
        this.dark = dark;
        this.radiusPx = radiusPx;
        this.floatInside = floatInside;
        rimPaint.setStyle(Paint.Style.STROKE);
        host.addOnAttachStateChangeListener(attachListener);
        host.addOnLayoutChangeListener(layoutListener);
        if (host.isAttachedToWindow()) listen();
    }

    /** Stops listening. Call when the drawable is taken off the view. */
    public void release() {
        host.removeOnAttachStateChangeListener(attachListener);
        host.removeOnLayoutChangeListener(layoutListener);
        unlisten();
        handler.removeCallbacks(retry);
        retryPosted = false;
        if (node != null && Build.VERSION.SDK_INT >= 29) node.discardDisplayList();
        node = null;
    }

    public boolean isBroken() {
        return broken;
    }

    // ------------------------------------------------------------------------------------------------ Drawable

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int w = b.width();
        int h = b.height();
        if (w <= 0 || h <= 0) return;
        updateGeometry(w, h);
        int gw = glass.width();
        int gh = glass.height();
        if (gw <= 0 || gh <= 0) return;
        float r = effectiveRadius(gw, gh);

        if (!broken && Build.VERSION.SDK_INT >= 31 && canvas.isHardwareAccelerated()) {
            try {
                drawing = true;
                drawGlass(canvas, b, gw, gh, r);
                return;
            } catch (Throwable t) {
                broken = true;
                KimoUtils.logger(t);
                debug("glass drawing failed, plain box from now on (Android " + Build.VERSION.SDK_INT + "): " + t);
            } finally {
                drawing = false;
            }
        } else if (!broken && !plainLogged) {
            plainLogged = true;
            debug("plain box: Android " + Build.VERSION.SDK_INT + ", hardware canvas " + canvas.isHardwareAccelerated());
        }
        drawPlain(canvas, b, r);
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    // ------------------------------------------------------------------------------------------------ geometry

    /** Where the glass is inside the view: all of it, or (floating) a pill around the tabs. */
    private void updateGeometry(int w, int h) {
        if (!geometryDirty && w == geometryW && h == geometryH) return;
        geometryDirty = false;
        geometryW = w;
        geometryH = h;
        if (!floatInside) {
            glass.set(0, 0, w, h);
            return;
        }
        int margin = Math.round(SIDE_MARGIN_DP * density);
        int edge = Math.round(EDGE_DP * density);
        int inset = bottomInset();
        // the lowest the pill may reach: clear of the home indicator, which sits in the middle of the inset
        int maxBottom = h - edge;
        if (inset > 0) {
            maxBottom = Math.min(maxBottom, h - inset / 2 - Math.round(HANDLE_HALF_DP * density)
                    - Math.round(HANDLE_GAP_DP * density));
        }
        int top;
        int bottom;
        if (tabsBounds()) {
            // the same space above and below the tabs, as much as fits above the home indicator
            int pad = Math.round(TAB_PADDING_DP * density);
            int minPad = Math.round(MIN_TAB_PADDING_DP * density);
            bottom = Math.min(h - edge, Math.max(tabs.bottom + minPad, Math.min(maxBottom, tabs.bottom + pad)));
            top = Math.max(edge, tabs.top - (bottom - tabs.bottom));
        } else {
            // no tabs found: the top part of the bar, above the home indicator
            top = edge;
            bottom = Math.max(top + Math.round(56 * density), maxBottom);
            bottom = Math.min(bottom, h - edge);
        }
        if (bottom - top < MIN_PILL_DP * density || w - 2 * margin < MIN_PILL_DP * density) {
            glass.set(0, 0, w, h); // too small to float: the whole view
            return;
        }
        glass.set(margin, top, w - margin, bottom);
    }

    private int bottomInset() {
        try {
            android.view.WindowInsets insets = host.getRootWindowInsets();
            if (insets != null) return Math.max(0, insets.getSystemWindowInsetBottom());
        } catch (Throwable ignored) {
        }
        return 0;
    }

    /** The union of everything tappable in the view (the tabs), in the view's pixels. False if there is none. */
    private boolean tabsBounds() {
        if (!(host instanceof ViewGroup)) return false;
        tabs.setEmpty();
        boolean[] any = {false};
        collectTabs((ViewGroup) host, (ViewGroup) host, any);
        return any[0];
    }

    private void collectTabs(ViewGroup root, ViewGroup group, boolean[] any) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View c = group.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE || c.getWidth() <= 0 || c.getHeight() <= 0) continue;
            boolean tappable = c.isClickable() || c.getContentDescription() != null;
            if (tappable && (c.getHeight() < root.getHeight() * 0.9f || c.getWidth() < root.getWidth() * 0.9f)) {
                scratch.set(0, 0, c.getWidth(), c.getHeight());
                root.offsetDescendantRectToMyCoords(c, scratch);
                if (any[0]) tabs.union(scratch);
                else tabs.set(scratch);
                any[0] = true;
            } else if (c instanceof ViewGroup) {
                collectTabs(root, (ViewGroup) c, any);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ glass

    @RequiresApi(31)
    private void drawGlass(Canvas canvas, Rect b, int gw, int gh, float r) {
        if (node == null) node = new RenderNode("kimoLiquidGlass");
        if (gw != builtW || gh != builtH) build(gw, gh, r);
        if (!recorded || glass.left != builtX || glass.top != builtY) record(gw, gh);

        int save = canvas.save();
        canvas.translate(b.left + glass.left, b.top + glass.top);
        if (!useShader) {
            // blur only: the shader is what cuts the rounded shape, so without it the box is clipped here
            rect.set(0, 0, gw, gh);
            clipPath.rewind();
            clipPath.addRoundRect(rect, r, r, Path.Direction.CW);
            canvas.clipPath(clipPath);
        }
        canvas.drawRenderNode(node);
        if (!useShader) {
            canvas.drawRect(0, 0, gw, gh, fillPaint); // the tint (clipped to the rounded box above)
            drawRim(canvas, gw, gh, r);
        }
        canvas.restoreToCount(save);
    }

    @RequiresApi(31)
    private void build(int w, int h, float r) {
        builtW = w;
        builtH = h;
        node.setPosition(0, 0, w, h);
        float blurPx = GlassMath.diffuse(GlassMath.DEFAULT_BLUR_DP) * density;
        RenderEffect blur = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP);
        RenderEffect effect = blur;
        useShader = false;
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                effect = RenderEffect.createChainEffect(createShaderEffect(w, h, r), blur);
                useShader = true;
            } catch (Throwable t) {
                // the shader did not compile on this phone: keep the blur
                KimoUtils.logger(t);
                debug("shader did not compile, blur only: " + t);
            }
        }
        debug(useShader ? "glass path: shader + blur (Android " + Build.VERSION.SDK_INT + ")"
                : "glass path: blur only (Android " + Build.VERSION.SDK_INT + ")");
        if (!useShader) {
            int tint = dark ? TINT_DARK : TINT_LIGHT;
            float a = dark ? TINT_DARK_ALPHA : TINT_LIGHT_ALPHA;
            fillPaint.setColor(tint);
            fillPaint.setAlpha(Math.round(a * 255f));
        }
        node.setRenderEffect(effect);
        recorded = false;
    }

    @RequiresApi(33)
    private RenderEffect createShaderEffect(int w, int h, float r) {
        float wDp = w / density;
        float hDp = h / density;
        RuntimeShader shader = new RuntimeShader(LiquidGlassShader.AGSL);
        shader.setFloatUniform("uSize", (float) w, (float) h);
        shader.setFloatUniform("uRadius", r);
        shader.setFloatUniform("uBezel", GlassMath.bezelDp(wDp, hDp) * density);
        shader.setFloatUniform("uAmount", GlassMath.amountDp(wDp, hDp) * density);
        shader.setFloatUniform("uRimW", GlassMath.rimWidthDp(wDp, hDp) * GlassMath.RIM_K);
        shader.setFloatUniform("uRimK", GlassMath.RIM_K);
        shader.setFloatUniform("uDpr", density);
        shader.setFloatUniform("uDark", dark ? 0.12f : 0.14f);   // a light shade at the edge: a dark ring reads as plastic
        shader.setFloatUniform("uHi", GlassMath.HIGHLIGHT);
        shader.setFloatUniform("uSat", SATURATION);
        shader.setFloatUniform("uSheen", GlassMath.SHEEN);
        shader.setFloatUniform("uHole", GlassMath.HOLE_ALPHA);
        shader.setFloatUniform("uFrost", GlassMath.HOLE_FROST);
        int tint = dark ? TINT_DARK : TINT_LIGHT;
        float a = dark ? TINT_DARK_ALPHA : TINT_LIGHT_ALPHA;
        shader.setFloatUniform("uTint",
                ((tint >> 16) & 0xFF) / 255f, ((tint >> 8) & 0xFF) / 255f, (tint & 0xFF) / 255f, a);
        return RenderEffect.createRuntimeShaderEffect(shader, LiquidGlassShader.CONTENT);
    }

    @RequiresApi(31)
    private void drawRim(Canvas canvas, int w, int h, float r) {
        float stroke = Math.max(1f, density);
        rimPaint.setStrokeWidth(stroke);
        rimPaint.setColor(whiteRim(0x59));
        float inset = stroke / 2f;
        rect.set(inset, inset, w - inset, h - inset);
        canvas.drawRoundRect(rect, r - inset, r - inset, rimPaint);
    }

    private void drawPlain(Canvas canvas, Rect b, float r) {
        int tint = dark ? TINT_DARK : TINT_LIGHT;
        fillPaint.setColor(tint);
        fillPaint.setAlpha(Math.round((dark ? 0.62f : 0.55f) * 255f));
        rect.set(b.left + glass.left, b.top + glass.top, b.left + glass.right, b.top + glass.bottom);
        canvas.drawRoundRect(rect, r, r, fillPaint);
        rimPaint.setStrokeWidth(Math.max(1f, density));
        rimPaint.setColor(whiteRim(0x40));
        float inset = rimPaint.getStrokeWidth() / 2f;
        rect.inset(inset, inset);
        canvas.drawRoundRect(rect, r - inset, r - inset, rimPaint);
    }

    /** White with the given alpha, scaled by the Rim setting (the blur-only and plain fallbacks have no shader). */
    private static int whiteRim(int alpha) {
        int a = Math.round(alpha * Math.min(1f, GlassMath.RIM_K));
        return (a << 24) | 0x00FFFFFF;
    }

    private float effectiveRadius(int w, int h) {
        float half = Math.min(w, h) / 2f;
        return radiusPx > 0f ? Math.min(radiusPx, half) : half;
    }

    // ------------------------------------------------------------------------------------------------ backdrop

    private void listen() {
        unlisten();
        ViewTreeObserver vto = host.getViewTreeObserver();
        if (vto != null && vto.isAlive()) {
            vto.addOnPreDrawListener(preDraw);
            observer = vto;
        }
    }

    private void unlisten() {
        if (observer != null && observer.isAlive()) observer.removeOnPreDrawListener(preDraw);
        observer = null;
    }

    /** Re-records the backdrop. Runs in the pre-draw of every frame the window draws. */
    private void refresh() {
        // Instagram sets its own background again now and then (a tab change, a theme change): that is the bar going solid
        if (!broken && host.getBackground() != this && host.isAttachedToWindow()) host.setBackground(this);
        if (broken || node == null || builtW <= 0 || !host.isShown()) return;
        try {
            record(builtW, builtH);
        } catch (Throwable t) {
            broken = true;
            KimoUtils.logger(t);
            host.invalidate();
        }
    }

    @RequiresApi(29)
    private void record(int w, int h) {
        if (recording) return;
        recording = true;
        builtX = glass.left;
        builtY = glass.top;
        Canvas c = node.beginRecording(w, h);
        try {
            paintBackdrop(c, w, h);
        } finally {
            node.endRecording();
            recording = false;
        }
        recorded = true;
        requestCopies();
    }

    /**
     * Paints what lies under the glass into c, in the glass's own pixels: for every ancestor from the window down, its
     * background, then the siblings that are painted before the branch the view is in (by Z, then by position, the way
     * Android paints them). Anything that is not on screen under the glass is skipped.
     */
    private void paintBackdrop(Canvas c, int w, int h) {
        host.getLocationInWindow(hostLoc);
        hostLoc[0] += glass.left;
        hostLoc[1] += glass.top;
        ArrayList<View> chain = new ArrayList<>();
        View v = host;
        while (v != null) {
            chain.add(0, v);
            ViewParent p = v.getParent();
            v = p instanceof View ? (View) p : null;
        }
        // a wrapper about as tall as the bar is part of the bar (its solid fill is not what is behind the glass)
        int wrapperHeight = host.getHeight() + Math.round(80 * density);
        for (int i = 0; i < chain.size() - 1; i++) {
            View ancestor = chain.get(i);
            View branch = chain.get(i + 1);
            Drawable bg = ancestor.getBackground();
            if (bg != null && ancestor.getHeight() > wrapperHeight) {
                ancestor.getLocationInWindow(otherLoc);
                int save = c.save();
                c.translate(otherLoc[0] - hostLoc[0], otherLoc[1] - hostLoc[1]);
                bg.draw(c);
                c.restoreToCount(save);
            }
            if (!(ancestor instanceof ViewGroup)) continue;
            ViewGroup group = (ViewGroup) ancestor;
            paintedBefore(group, branch, before);
            for (int k = 0; k < before.size(); k++) {
                View sibling = before.get(k);
                if (sibling.getVisibility() != View.VISIBLE || sibling.getAlpha() <= 0f) continue;
                sibling.getLocationInWindow(otherLoc);
                int dx = otherLoc[0] - hostLoc[0];
                int dy = otherLoc[1] - hostLoc[1];
                // not under the glass at all
                if (dx >= w || dy >= h || dx + sibling.getWidth() <= 0 || dy + sibling.getHeight() <= 0) continue;
                local.clear();
                collectMedia(sibling, 0, local);
                int save = c.save();
                c.translate(dx, dy);
                sibling.draw(c);
                c.restoreToCount(save);
                // a video view leaves a hole (or nothing at all) in the recording: put its latest copy there
                for (int m = 0; m < local.size(); m++) drawTap(c, local.get(m), w, h);
            }
        }
    }

    /**
     * The children of the group that are painted before the branch, in the order they are painted. Android sorts the
     * children by Z and keeps the order of the ones with the same Z, so a sibling with a higher index can still be under
     * the branch (and a sibling with a lower index can be over it).
     */
    private static void paintedBefore(ViewGroup group, View branch, ArrayList<View> out) {
        out.clear();
        int index = group.indexOfChild(branch);
        float branchZ = branch.getZ();
        int n = group.getChildCount();
        for (int k = 0; k < n; k++) {
            View child = group.getChildAt(k);
            if (child == branch) continue;
            float z = child.getZ();
            if (!DrawOrder.before(z, k, branchZ, index)) continue;
            int at = out.size();
            while (at > 0 && out.get(at - 1).getZ() > z) at--;   // a stable insertion by Z, as Android sorts them
            out.add(at, child);
        }
    }

    // ------------------------------------------------------------------------------------------------ video

    /** Every SurfaceView and TextureView in the branch (a video is one of the two), in out. */
    private void collectMedia(View v, int depth, ArrayList<View> out) {
        // Feed posts are nested deep (a list, a post, several wrappers, the player): a shallow limit missed the video
        if (depth > 120 || v.getVisibility() != View.VISIBLE || v.getAlpha() <= 0f) return;
        if (v instanceof SurfaceView) {
            out.add(v);
            report(v, "SurfaceView", depth);
        } else if (v instanceof TextureView) {
            out.add(v);
            report(v, "TextureView", depth);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectMedia(g.getChildAt(i), depth + 1, out);
        }
    }

    private static final String DEBUG_FILE = "liquid_glass_debug.txt";
    private static int debugLines;
    private static int copyLogs;
    private static int tapLogs;
    private static boolean barDumped;
    private static boolean plainLogged;

    /** Appends a line to Downloads/Kimo/liquid_glass_debug.txt (at most 80 writes per run, so it can never grow big). */
    private static void debug(String line) {
        if (debugLines >= 80) return;
        debugLines++;
        KimoUtils.logger("LiquidGlass: " + line);
        KimoUtils.kimoWriteFile(DEBUG_FILE, line + "\n", true);
    }

    /** Leaves a line in Downloads/Kimo/liquid_glass_debug.txt the first time each kind of video view is under the glass. */
    private void report(View v, String kind, int depth) {
        if (REPORTED_MEDIA.size() >= 12) return;
        String key = kind + " " + v.getClass().getName();
        if (!REPORTED_MEDIA.add(key)) return;
        debug("under the glass: " + key + " depth=" + depth + " size=" + v.getWidth() + "x" + v.getHeight()
                + " alpha=" + v.getAlpha());
        dumpBar();
    }

    /** Once per run, with the first video under the glass: what the bar is made of, and what is drawn after it. */
    private void dumpBar() {
        if (barDumped) return;
        barDumped = true;
        try {
            StringBuilder sb = new StringBuilder("bar tree (HOST is the view that has the glass):\n");
            int[] lines = {0};
            dumpView(host, 0, sb, lines, "HOST ");
            ViewParent p = host.getParent();
            if (p instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) p;
                int index = g.indexOfChild(host);
                sb.append("parent ").append(g.getClass().getName()).append(" children=").append(g.getChildCount())
                        .append(" hostIndex=").append(index).append('\n');
                for (int i = index + 1; i < g.getChildCount(); i++) dumpView(g.getChildAt(i), 1, sb, lines, "AFTER ");
            }
            debug(sb.toString().trim());
        } catch (Throwable t) {
            KimoUtils.logger(t);
        }
    }

    private static void dumpView(View v, int depth, StringBuilder sb, int[] lines, String tag) {
        if (lines[0] >= 90 || depth > 5) return;
        lines[0]++;
        for (int i = 0; i < depth; i++) sb.append("  ");
        sb.append(tag).append(v.getClass().getName());
        int id = v.getId();
        if (id != View.NO_ID && (id >>> 24) != 0) {
            try {
                sb.append(" #").append(v.getResources().getResourceEntryName(id));
            } catch (Throwable ignored) {
            }
        }
        sb.append(' ').append(v.getWidth()).append('x').append(v.getHeight()).append(" a=").append(v.getAlpha());
        if (v.getVisibility() != View.VISIBLE) sb.append(" NOT-VISIBLE");
        Drawable bg = v.getBackground();
        if (bg != null) sb.append(" bg=").append(describe(bg));
        if (Build.VERSION.SDK_INT >= 23 && v.getForeground() != null) sb.append(" fg=").append(describe(v.getForeground()));
        sb.append('\n');
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dumpView(g.getChildAt(i), depth + 1, sb, lines, "");
        }
    }

    private static String describe(Drawable d) {
        String name = d.getClass().getSimpleName();
        try {
            if (d instanceof ColorDrawable) {
                return name + String.format("(#%08X)", ((ColorDrawable) d).getColor());
            }
            if (d instanceof GradientDrawable && Build.VERSION.SDK_INT >= 24) {
                ColorStateList c = ((GradientDrawable) d).getColor();
                if (c != null) return name + String.format("(#%08X)", c.getDefaultColor());
            }
        } catch (Throwable ignored) {
        }
        return name;
    }

    private int samplePeak;   // from sample(): the brightest of the points, 0 to 255 (-1 if the bitmap could not be read)
    private int sampleHash;   // from sample(): all the points together, to tell if the picture moved

    /**
     * Looks at a 5 by 5 grid of points in the bitmap. The brightest point is what says a copy is black: the average does
     * not, because a night video is dark all over and is still a picture. The points together say if the picture changed.
     */
    private void sample(Bitmap b) {
        samplePeak = -1;
        sampleHash = 0;
        try {
            int peak = 0;
            int hash = 17;
            for (int yi = 0; yi < 5; yi++) {
                for (int xi = 0; xi < 5; xi++) {
                    int px = b.getPixel((b.getWidth() - 1) * xi / 4, (b.getHeight() - 1) * yi / 4);
                    int lum = (((px >> 16) & 0xFF) * 299 + ((px >> 8) & 0xFF) * 587 + (px & 0xFF) * 114) / 1000;
                    if (lum > peak) peak = lum;
                    hash = hash * 31 + px;
                }
            }
            samplePeak = peak;
            sampleHash = hash;
        } catch (Throwable ignored) {
            // cannot be read: samplePeak stays -1
        }
    }

    private void drawTap(Canvas c, View v, int w, int h) {
        v.getLocationInWindow(otherLoc);
        int dx = otherLoc[0] - hostLoc[0];
        int dy = otherLoc[1] - hostLoc[1];
        if (dx >= w || dy >= h || dx + v.getWidth() <= 0 || dy + v.getHeight() <= 0) return;
        if (!seen.contains(v)) seen.add(v);
        Tap t = TAPS.get(v);
        if (t == null || t.front == null) {
            if (tapLogs < 4) {
                tapLogs++;
                debug("no copy of the video yet (it is a hole in the backdrop): " + kind(v) + " " + v.getWidth() + "x"
                        + v.getHeight());
            }
            return;
        }
        if (tapLogs < 4) {
            tapLogs++;
            debug("copy of the video drawn into the backdrop: " + kind(v) + " copy " + t.front.getWidth() + "x"
                    + t.front.getHeight() + " into " + v.getWidth() + "x" + v.getHeight());
        }
        // Only where the video can be seen: one that is scrolled half out of its list, or cropped by a parent, must
        // not paint over what is next to it.
        if (!v.getGlobalVisibleRect(visible)) return;
        visible.offset(-hostLoc[0], -hostLoc[1]);
        int save = c.save();
        c.clipRect(visible);
        c.translate(dx, dy);
        if (v instanceof TextureView) {
            // setTransform (a crop or a scale of the picture) is part of how a TextureView looks, but getBitmap ignores it
            ((TextureView) v).getTransform(tvMatrix);
            c.concat(tvMatrix);
        }
        dst.set(0, 0, v.getWidth(), v.getHeight());
        c.drawBitmap(t.front, null, dst, bitmapPaint);
        c.restoreToCount(save);
    }

    private static String kind(View v) {
        return (v instanceof TextureView ? "TextureView " : "SurfaceView ") + v.getClass().getName();
    }

    private void scheduleRetry(long delayMs) {
        if (retryPosted) return;
        retryPosted = true;
        handler.postDelayed(retry, Math.max(1, delayMs));
    }

    /** A copy that failed or came back black: try again soon, and after many in a row only now and then. */
    private void failed(View v, Tap t, String why) {
        t.failures++;
        if (t.failures == GIVE_UP_AFTER) {
            debug("no usable copy of " + kind(v) + " after " + GIVE_UP_AFTER + " tries (" + why
                    + "): it stays a hole, trying again every " + SLOW_GAP_MS + " ms");
        }
        scheduleRetry(t.failures >= GIVE_UP_AFTER ? SLOW_GAP_MS : 250);
    }

    /** A good copy: it becomes the one that is painted, and the window draws once more so the glass shows it. */
    private void accept(Tap t, int hash) {
        t.failures = 0;
        if (hash == t.lastHash) {
            t.same++;
        } else {
            t.same = 0;
            t.lastHash = hash;
        }
        Bitmap done = t.back;
        t.back = t.front;
        t.front = done;
        if (t.same >= IDLE_AFTER) {
            scheduleRetry(IDLE_GAP_MS); // a paused video: look again now and then, and do not redraw until it moves
        } else {
            invalidateUsers(t); // the video moved on without the window drawing: draw it now
        }
    }

    /** Draws every glass that has the video under it (not only the one that asked for the copy), and forgets stale ones. */
    private static void invalidateUsers(Tap t) {
        long now = android.os.SystemClock.uptimeMillis();
        Iterator<Map.Entry<RoundGlassDrawable, Long>> it = t.users.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<RoundGlassDrawable, Long> e = it.next();
            RoundGlassDrawable d = e.getKey();
            if (d == null || now - e.getValue() > USER_TTL_MS) {
                it.remove();
            } else if (!d.broken && d.host.isShown()) {
                d.host.postInvalidateOnAnimation();
            }
        }
    }

    /** Asks for a fresh copy of every video view that was under the glass, at most about 30 times a second. */
    private void requestCopies() {
        if (seen.isEmpty()) return;
        long now = android.os.SystemClock.uptimeMillis();
        for (int i = 0; i < seen.size(); i++) {
            View v = seen.get(i);
            Tap t = null;
            try {
                t = TAPS.get(v);
                if (t == null) {
                    t = new Tap();
                    TAPS.put(v, t);
                }
                t.users.put(this, now);
                if (t.pending) continue;
                long gap = t.failures >= GIVE_UP_AFTER ? SLOW_GAP_MS
                        : t.same >= IDLE_AFTER ? IDLE_GAP_MS
                        : v instanceof TextureView ? TEXTURE_GAP_MS : COPY_GAP_MS;
                long since = now - t.requested;
                if (since < gap) {
                    scheduleRetry(gap - since); // a video can change without the window drawing
                    continue;
                }
                if (v instanceof TextureView) {
                    if (drawing) {
                        scheduleRetry(1); // the pre-draw of the next frame does it
                        continue;
                    }
                    copyTexture((TextureView) v, t, now);
                } else if (v instanceof SurfaceView) {
                    copySurface((SurfaceView) v, t, now);
                }
            } catch (Throwable e) {
                // a request that threw is not a request in flight: without this the view would never be copied again
                if (t != null) {
                    t.pending = false;
                    failed(v, t, "threw " + e);
                }
            }
        }
        seen.clear();
    }

    private void copySurface(SurfaceView sv, Tap t, long now) {
        if (sv.getWidth() <= 0 || sv.getHeight() <= 0 || !sv.getHolder().getSurface().isValid()) {
            scheduleRetry(250); // no surface right now (it is not made yet, or it was thrown away)
            return;
        }
        int bw = Math.max(16, Math.min(COPY_MAX_PX, sv.getWidth() / 4));
        int bh = Math.max(16, Math.round(sv.getHeight() * (bw / (float) sv.getWidth())));
        if (t.back == null || t.back.getWidth() != bw || t.back.getHeight() != bh) {
            t.back = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        }
        t.pending = true;
        t.requested = now;
        final Tap tap = t;
        PixelCopy.request(sv, t.back, result -> onSurfaceCopied(sv, tap, result), handler);
    }

    private void onSurfaceCopied(SurfaceView sv, Tap tap, int result) {
        tap.pending = false;
        if (broken) return;
        int lum = -1;
        if (result == PixelCopy.SUCCESS) {
            sample(tap.back);
            lum = samplePeak;
        }
        if (copyLogs < 8 && (result != PixelCopy.SUCCESS || copyLogs < 4)) {
            copyLogs++;
            debug("PixelCopy of " + sv.getClass().getName() + " result=" + result + " (0 is success) peak brightness="
                    + lum + " of 255, copy " + tap.back.getWidth() + "x" + tap.back.getHeight());
        }
        if (result != PixelCopy.SUCCESS) {
            failed(sv, tap, "PixelCopy result " + result);
            return;
        }
        if (lum >= 0 && lum <= BLACK_PEAK) {
            // an all black copy is no picture: leave it out, so the glass lets the real video show through
            failed(sv, tap, "black copy");
            return;
        }
        accept(tap, sampleHash);
    }

    /**
     * TextureView.getBitmap reads the picture back on the spot, so it is done small and not as often as a SurfaceView.
     * The recording is not trusted to have the TextureView in it (it can come out blank under a blur): this copy is
     * painted over it.
     */
    private void copyTexture(TextureView tv, Tap t, long now) {
        if (!tv.isAvailable() || tv.getWidth() <= 0 || tv.getHeight() <= 0) {
            scheduleRetry(250); // its surface texture is not there yet
            return;
        }
        int bw = Math.max(16, Math.min(TEXTURE_MAX_PX, tv.getWidth() / 4));
        int bh = Math.max(16, Math.round(tv.getHeight() * (bw / (float) tv.getWidth())));
        if (t.back == null || t.back.getWidth() != bw || t.back.getHeight() != bh) {
            t.back = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        }
        t.requested = now;
        Bitmap got = tv.getBitmap(t.back);
        int lum = -1;
        if (got != null) {
            sample(t.back);
            lum = samplePeak;
        }
        if (copyLogs < 8 && (lum < 0 || lum <= BLACK_PEAK || copyLogs < 4)) {
            copyLogs++;
            debug("getBitmap of " + tv.getClass().getName() + " peak brightness=" + lum + " of 255, copy "
                    + t.back.getWidth() + "x" + t.back.getHeight());
        }
        if (lum < 0 || lum <= BLACK_PEAK) {
            failed(tv, t, "black or empty copy");
            return;
        }
        accept(t, sampleHash);
    }
}
