/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.settings.preference.widgets;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.widget.CompoundButton;

/**
 * The toggle used in the Kimo settings screens.
 *
 * <p>Off is an outlined track with a small muted dot. On is a track filled with the text colour and a
 * background-coloured dot. It uses no accent colour, so it follows the light and dark theme on its own.
 * Row taps are handled by the preference row, so the switch itself is never clickable.
 */
public final class MonoSwitch extends CompoundButton {
    private static final float WIDTH_DP = 40f;
    private static final float HEIGHT_DP = 24f;
    private static final float STROKE_DP = 1.5f;
    private static final float THUMB_OFF_DP = 12f;
    private static final float THUMB_ON_DP = 16f;
    private static final float THUMB_EDGE_DP = 12f;
    private static final float DISABLED_ALPHA = 0.4f;
    private static final long DURATION_MS = 140L;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();
    private final float density;
    private float progress;
    private ValueAnimator animator;

    public MonoSwitch(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setBackground(null);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    public void setChecked(boolean checked) {
        super.setChecked(checked);
        cancelAnimation();
        progress = checked ? 1f : 0f;
        invalidate();
    }

    /** Moves the dot to its new side instead of jumping there. */
    public void setCheckedAnimated(boolean checked) {
        if (isChecked() == checked) return;
        super.setChecked(checked);
        cancelAnimation();
        animator = ValueAnimator.ofFloat(progress, checked ? 1f : 0f);
        animator.setDuration(DURATION_MS);
        animator.addUpdateListener(animation -> {
            progress = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    private void cancelAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelAnimation();
        progress = isChecked() ? 1f : 0f;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(
                resolveSize(Math.round(WIDTH_DP * density), widthMeasureSpec),
                resolveSize(Math.round(HEIGHT_DP * density), heightMeasureSpec)
        );
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float height = getHeight();
        if (width <= 0f || height <= 0f) return;

        float stroke = STROKE_DP * density;
        int ink = InstagramPreferenceStyle.primaryTextColor();
        int muted = InstagramPreferenceStyle.secondaryTextColor();
        int surface = InstagramPreferenceStyle.backgroundColor();
        float alpha = isEnabled() ? 1f : DISABLED_ALPHA;

        track.set(stroke / 2f, stroke / 2f, width - stroke / 2f, height - stroke / 2f);
        float radius = track.height() / 2f;

        // The fill grows in from transparent, so the off state is only an outline.
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(withAlpha(ink, progress * alpha));
        canvas.drawRoundRect(track, radius, radius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(withAlpha(blend(muted, ink, progress), alpha));
        canvas.drawRoundRect(track, radius, radius, paint);

        float diameter = (THUMB_OFF_DP + (THUMB_ON_DP - THUMB_OFF_DP) * progress) * density;
        float edge = THUMB_EDGE_DP * density;
        float centerX = edge + (width - 2f * edge) * progress;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(withAlpha(blend(muted, surface, progress), alpha));
        canvas.drawCircle(centerX, height / 2f, diameter / 2f, paint);
    }

    /** Linear blend of two colours, channel by channel. */
    static int blend(int from, int to, float amount) {
        float t = Math.max(0f, Math.min(1f, amount));
        return Color.argb(
                Math.round(Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * t),
                Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * t),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * t),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t)
        );
    }

    private static int withAlpha(int color, float factor) {
        float clamped = Math.max(0f, Math.min(1f, factor));
        return Color.argb(
                Math.round(Color.alpha(color) * clamped),
                Color.red(color),
                Color.green(color),
                Color.blue(color)
        );
    }

    @Override
    public boolean performClick() {
        return false;
    }
}
