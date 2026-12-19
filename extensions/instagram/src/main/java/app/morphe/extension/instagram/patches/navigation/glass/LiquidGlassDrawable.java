/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.patches.navigation.glass;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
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
import java.util.Set;
import java.util.WeakHashMap;

import app.morphe.extension.crimera.KimoUtils;

/**
 * A background that is liquid glass: it shows what is behind its view, blurred and bent at the rim.
 *
 * How it gets "what is behind": a RenderNode the size of the glass records everything that is painted under it
 * (the window background, and at every level of the tree the siblings that come before the branch the view is in). The view
 * itself and everything above it is left out, so the icons of the bar are never part of their own backdrop. A RenderEffect
 * blurs that recording and, on Android 13+, an AGSL shader (LiquidGlassShader, the glass engine of Aula control) bends it.
 *
 * Floating: when the view is as wide as the screen (Instagram's classic bar, with the home indicator under it), the glass
 * is not the whole view. It is a pill around the tabs, with a margin at the sides and the bar's own space for the home
 * indicator left clear, so the bar floats. When Instagram's own floating bar is on, the view is already the pill and the
 * glass fills it.
 *
 * Staying fresh without a render loop: the recording is redone in a pre-draw listener, which only runs when the window is
 * going to draw a frame anyway (a scroll, a video frame, an animation). Nothing is invalidated from here, so a screen that
 * does not move costs nothing.
 *
 * Fallbacks, so the bar never disappears: Android 12 (blur only, plus tint and a lit rim), anything older or a software
 * canvas (a plain translucent rounded box). If anything throws while drawing, the glass switches itself off for good and
 * the plain box is drawn.
 */
public final class LiquidGlassDrawable extends Drawable {
    private static final int TINT_DARK = 0xFF0E121A;   // rgb(14 18 26), Aula's dark glass tint
    private static final float TINT_DARK_ALPHA = 0.34f;
    private static final int TINT_LIGHT = 0xFFFFFFFF;
    private static final float TINT_LIGHT_ALPHA = 0.30f;
    private static final float SATURATION = 1.25f;

    // floating pill geometry, in dp
    private static final float SIDE_MARGIN_DP = 16f;   // the same as the space around the selected tab, so the pill looks even
    private static final float TAB_PADDING_DP = 8f;
    private static final float MIN_TAB_PADDING_DP = 3f;
    private static final float EDGE_DP = 4f;
    private static final float MIN_PILL_DP = 40f;
    private static final float HANDLE_HALF_DP = 2f;    // the home indicator is drawn in the middle of the bottom inset
    private static final float HANDLE_GAP_DP = 6f;     // clear space between the pill and the home indicator

    // video behind the glass is copied from its surface (a SurfaceView is not painted into the recording)
    private static final long COPY_GAP_MS = 33;
    private static final int COPY_MAX_PX = 360;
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
    private boolean geometryDirty = true;
    private int geometryW = -1;
    private int geometryH = -1;

    private static final class Tap {
        Bitmap front;
        Bitmap back;
        boolean pending;
        long requested;
    }

    private final WeakHashMap<SurfaceView, Tap> taps = new WeakHashMap<>();
    private final ArrayList<SurfaceView> seen = new ArrayList<>();   // surfaces under the glass in the last recording
    private final ArrayList<SurfaceView> local = new ArrayList<>();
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

    public LiquidGlassDrawable(View host, boolean dark, float radiusPx, boolean floatInside) {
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
                drawGlass(canvas, b, gw, gh, r);
                return;
            } catch (Throwable t) {
                broken = true;
                KimoUtils.logger(t);
            }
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
        if (!useShader) drawRim(canvas, gw, gh, r);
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
            }
        }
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
        shader.setFloatUniform("uDark", dark ? 0.3f : 0.22f);
        shader.setFloatUniform("uHi", 1f);
        shader.setFloatUniform("uSat", SATURATION);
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
     * background, then the siblings that come before the branch the view is in. Anything that is not on screen under
     * the glass is skipped.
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
            int index = group.indexOfChild(branch);
            for (int k = 0; k < index; k++) {
                View sibling = group.getChildAt(k);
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
                // a SurfaceView leaves a hole in the recording: put its latest copy there
                for (int m = 0; m < local.size(); m++) drawTap(c, local.get(m), w, h);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ video

    private void collectMedia(View v, int depth, ArrayList<SurfaceView> out) {
        if (depth > 14 || v.getVisibility() != View.VISIBLE || v.getAlpha() <= 0f) return;
        if (v instanceof SurfaceView) {
            out.add((SurfaceView) v);
            report(v, "SurfaceView");
        } else if (v instanceof TextureView) {
            report(v, "TextureView");
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectMedia(g.getChildAt(i), depth + 1, out);
        }
    }

    /** Leaves a line in Downloads/Kimo/liquid_glass_debug.txt the first time each kind of video view is under the glass. */
    private void report(View v, String kind) {
        if (REPORTED_MEDIA.size() >= 12) return;
        String key = kind + " " + v.getClass().getName();
        if (!REPORTED_MEDIA.add(key)) return;
        KimoUtils.logger("LiquidGlass: " + key + " under the glass");
        KimoUtils.kimoWriteFile("liquid_glass_debug.txt", "under the glass: " + key + "\n", true);
    }

    private void drawTap(Canvas c, SurfaceView sv, int w, int h) {
        sv.getLocationInWindow(otherLoc);
        int dx = otherLoc[0] - hostLoc[0];
        int dy = otherLoc[1] - hostLoc[1];
        if (dx >= w || dy >= h || dx + sv.getWidth() <= 0 || dy + sv.getHeight() <= 0) return;
        if (!seen.contains(sv)) seen.add(sv);
        Tap t = taps.get(sv);
        if (t == null || t.front == null) return;
        int save = c.save();
        c.translate(dx, dy);
        dst.set(0, 0, sv.getWidth(), sv.getHeight());
        c.drawBitmap(t.front, null, dst, bitmapPaint);
        c.restoreToCount(save);
    }

    private void scheduleRetry(long delayMs) {
        if (retryPosted) return;
        retryPosted = true;
        handler.postDelayed(retry, Math.max(1, delayMs));
    }

    /** Asks for a fresh copy of every video surface that was under the glass, at most about 30 times a second. */
    private void requestCopies() {
        if (seen.isEmpty()) return;
        long now = android.os.SystemClock.uptimeMillis();
        for (int i = 0; i < seen.size(); i++) {
            SurfaceView sv = seen.get(i);
            try {
                Tap t = taps.get(sv);
                if (t == null) {
                    t = new Tap();
                    taps.put(sv, t);
                }
                if (t.pending) continue;
                long since = now - t.requested;
                if (since < COPY_GAP_MS) {
                    scheduleRetry(COPY_GAP_MS - since); // a video can change without the window drawing
                    continue;
                }
                if (sv.getWidth() <= 0 || sv.getHeight() <= 0 || !sv.getHolder().getSurface().isValid()) continue;
                int bw = Math.max(16, Math.min(COPY_MAX_PX, sv.getWidth() / 4));
                int bh = Math.max(16, Math.round(sv.getHeight() * (bw / (float) sv.getWidth())));
                if (t.back == null || t.back.getWidth() != bw || t.back.getHeight() != bh) {
                    t.back = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
                }
                t.pending = true;
                t.requested = now;
                final Tap tap = t;
                PixelCopy.request(sv, t.back, result -> {
                    tap.pending = false;
                    if (broken) return;
                    if (result != PixelCopy.SUCCESS) {
                        scheduleRetry(250);
                        return;
                    }
                    Bitmap done = tap.back;
                    tap.back = tap.front;
                    tap.front = done;
                    // the video moved on without the window drawing: draw it now
                    host.postInvalidateOnAnimation();
                }, handler);
            } catch (Throwable ignored) {
                // no surface to copy right now
            }
        }
        seen.clear();
    }
}
