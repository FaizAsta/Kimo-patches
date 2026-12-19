/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.settings.preference.widgets;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.preference.Preference;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.morphe.extension.instagram.constants.UI;
import app.morphe.extension.instagram.patches.customise.font.CustomFontContext;
import app.morphe.extension.instagram.settings.ActivityHook;
import app.morphe.extension.shared.ResourceUtils;

public final class InstagramPreferenceStyle {
    static final long NAVIGATION_DRAG_DURATION_MS = 120L;
    private static final String TAG_TITLE = "kimo_instagram_pref_title";
    private static final String TAG_SUMMARY = "kimo_instagram_pref_summary";
    private static final String TAG_TEXT_COLUMN = "kimo_instagram_pref_text_column";
    private static final String TAG_RESULT_CATEGORY = "kimo_instagram_search_result_category";
    private static final String TAG_RESULT_CATEGORY_ROW = "kimo_instagram_search_result_category_row";
    private static final String TAG_RESULT_CATEGORY_ICON = "kimo_instagram_search_result_category_icon";
    private static final String TAG_SWITCH = "kimo_instagram_pref_switch";
    private static final String TAG_TRAILING = "kimo_instagram_pref_trailing";

    public static final int TRAILING_NONE = 0;
    public static final int TRAILING_SWITCH = 1;
    public static final int TRAILING_CHEVRON = 2;
    private static final int TRAILING_CHECK = 3;

    // Layout grid, in dp. Text, icons and rules all start on the same gutter.
    public static final int GUTTER_DP = 20;
    // Where the back arrow sits so that its glyph lines up with the gutter.
    public static final int TOOLBAR_EDGE_DP = 18;
    public static final int SEARCH_HEIGHT_DP = 44;
    // Pill layout: every row is a rounded pill that floats PILL_INSET_DP in from the screen edge.
    public static final int PILL_INSET_DP = 14;
    // Category labels line up with the curve of the pill below them.
    public static final int LABEL_INDENT_DP = PILL_INSET_DP + 16;
    // Half of the space between two pills.
    private static final int PILL_GAP_DP = 3;
    // Space between the pill edge and its text, wide enough to clear the rounded ends.
    private static final int PILL_INNER_DP = 22;
    private static final int PILL_MAX_RADIUS_DP = 28;
    private static final int ROW_VERTICAL_DP = 14;
    private static final int ROW_MIN_DP = 56;
    private static final int ROW_MIN_WITH_SUMMARY_DP = 64;
    private static final int ICON_DP = 20;
    private static final int ICON_GAP_DP = 16;
    private static final int SWITCH_WIDTH_DP = 40;
    private static final int SWITCH_HEIGHT_DP = 24;
    private static final int SWITCH_GAP_DP = 16;
    private static final float TITLE_SP = 16f;
    private static final float SUMMARY_SP = 13f;
    private static final float SUMMARY_LINE_SPACING = 1.2f;

    private InstagramPreferenceStyle() {
    }

    private static String chevronDrawableName(int layoutDirection) {
        return layoutDirection == View.LAYOUT_DIRECTION_RTL
                ? UI.DRAWABLE_CHEVRON_RIGHT_RTL
                : UI.DRAWABLE_CHEVRON_RIGHT;
    }

    public static int dp(Context context, float value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                context.getResources().getDisplayMetrics()
        );
    }

    public static void applyToolbarLayout(
            Context context,
            LinearLayout toolbar,
            ImageView back,
            TextView title,
            boolean isRootSettings
    ) {
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(context, 15), dp(context, 10),
                dp(context, 15), dp(context, 8));
        toolbar.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 70)));

        back.setScaleType(ImageView.ScaleType.CENTER);
        back.setPaddingRelative(0, 0, dp(context, 16), 0);
        LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(
                dp(context, 44), dp(context, 44));
        backParams.gravity = Gravity.CENTER_VERTICAL;
        back.setLayoutParams(backParams);

        styleToolbarTitle(title, isRootSettings);
        if (!isRootSettings) {
            title.setAutoSizeTextTypeUniformWithConfiguration(
                    18, 20, 1, TypedValue.COMPLEX_UNIT_SP);
        }
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.gravity = Gravity.CENTER_VERTICAL;
        titleParams.leftMargin = dp(context, 7);
        title.setLayoutParams(titleParams);
    }

    /** One weight and one size per level, so every Kimo screen header reads the same. */
    public static void styleToolbarTitle(TextView title, boolean isRootSettings) {
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, isRootSettings ? 24 : 20);
        title.setTypeface(medium(title.getTypeface()));
        title.setLetterSpacing(-0.01f);
        title.setIncludeFontPadding(false);
        title.setMaxLines(1);
    }

    /** Medium weight of the current family, so a custom font is kept where the platform allows it. */
    static Typeface medium(Typeface base) {
        Typeface family = base != null ? base : Typeface.DEFAULT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return Typeface.create(family, 500, false);
        }
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    /** Matches platform preference dialogs to Instagram's resolved theme. */
    public static Context dialogContext(Context context) {
        int themeRes = UI.isDarkMode()
                ? android.R.style.Theme_DeviceDefault
                : android.R.style.Theme_DeviceDefault_Light;
        return new CustomFontContext(context, themeRes);
    }

    public static int backgroundColor() {
        return UI.getBackgroundColor();
    }

    public static int pressedBackgroundColor() {
        int fallback = UI.getThemedColour("igds_color_secondary_background");
        return ResourceUtils.getColor("igds_elevated_highlight_background", fallback);
    }

    /** The fill of a settings pill. It is the same soft grey as the search bar, so the two match. */
    public static int pillColor() {
        return searchBackgroundColor();
    }

    /** A pill a touch lighter or darker while it is held down. */
    public static int pillPressedColor() {
        return MonoSwitch.blend(pillColor(), primaryTextColor(), 0.08f);
    }

    /** Side padding of a pill row: the gap to the screen edge plus the space inside the pill. */
    public static int rowPaddingH(Context context) {
        return dp(context, PILL_INSET_DP + PILL_INNER_DP);
    }

    /** Top and bottom padding of a pill row: the space inside the pill plus the gap to the next one. */
    public static int rowPaddingV(Context context) {
        return dp(context, ROW_VERTICAL_DP + PILL_GAP_DP);
    }

    private static int rowMinHeight(Context context, boolean hasSummary) {
        return dp(context, (hasSummary ? ROW_MIN_WITH_SUMMARY_DP : ROW_MIN_DP) + 2 * PILL_GAP_DP);
    }

    public static int searchBackgroundColor() {
        int themedBackground = backgroundColor();
        int luminance = 299 * Color.red(themedBackground)
                + 587 * Color.green(themedBackground)
                + 114 * Color.blue(themedBackground);
        if (luminance < 128000) {
            return Color.rgb(28, 28, 28);
        }
        return Color.rgb(242, 242, 242);
    }

    public static int primaryTextColor() {
        return UI.getThemedColour("igds_color_primary_text");
    }

    public static int secondaryTextColor() {
        return UI.getThemedColour("igds_color_secondary_text");
    }

    public static int disabledTextColor() {
        return UI.getThemedColour("igds_color_separator");
    }

    /** The rule colour: Instagram's separator, a little softer so rules stay quiet next to text. */
    public static int hairlineColor() {
        int separator = UI.getThemedColour("igds_color_separator");
        return Color.argb(
                Math.round(Color.alpha(separator) * 0.75f),
                Color.red(separator),
                Color.green(separator),
                Color.blue(separator)
        );
    }

    /** A rule is one device pixel, two on dense screens, whatever the dp scale. */
    public static int hairlinePx(Context context) {
        return Math.max(1, Math.round(context.getResources().getDisplayMetrics().density / 2f));
    }

    /** A plain row container that draws the same bottom rule as the standard rows. */
    public static LinearLayout createRowContainer(Context context) {
        return new RuleRow(context, true);
    }

    private static void alignTextToLocaleStart(TextView textView) {
        textView.setTextDirection(View.TEXT_DIRECTION_LOCALE);
        textView.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
    }

    public static int selectionColor() {
        return ResourceUtils.getColor("igds_primary_button", 0xff0095f6);
    }

    public static void applySystemBarStyle(Activity activity) {
        activity.getWindow().setStatusBarColor(backgroundColor());
        activity.getWindow().setNavigationBarColor(backgroundColor());

        int flags = activity.getWindow().getDecorView().getSystemUiVisibility();
        if (UI.isDarkMode()) {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        activity.getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    public static View createPreferenceView(Context context, int trailingType) {
        return createPreferenceView(context,trailingType,null);
    }

    public static View createPreferenceView(Context context, int trailingType, String iconResName) {
        PreferenceRow row = new PreferenceRow(context, trailingType);
        row.setOrientation(trailingType == TRAILING_SWITCH ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(rowPaddingH(context), rowPaddingV(context),
                rowPaddingH(context), rowPaddingV(context));
        row.setMinimumHeight(rowMinHeight(context, false));
        row.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        if (iconResName != null) {
            row.setIcon(iconResName);
        }

        if (trailingType == TRAILING_SWITCH) {
            // The whole row is the tap target, so the press highlight covers all of it.
            row.setPressedHighlightEnabled(true);

            LinearLayout titleRow = new LinearLayout(context);
            titleRow.setOrientation(LinearLayout.HORIZONTAL);
            titleRow.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(titleRow, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            ));

            TextView title = createTitle(context);
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
            );
            titleParams.setMarginEnd(dp(context, SWITCH_GAP_DP));
            titleRow.addView(title, titleParams);

            MonoSwitch switchView = new MonoSwitch(context);
            switchView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            switchView.setTag(TAG_SWITCH);
            titleRow.addView(switchView, new LinearLayout.LayoutParams(
                    dp(context, SWITCH_WIDTH_DP), dp(context, SWITCH_HEIGHT_DP)));

            // The description stops short of the switch, so its lines never run underneath it.
            TextView summary = createSummary(context);
            LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            summaryParams.setMarginEnd(dp(context, SWITCH_WIDTH_DP + SWITCH_GAP_DP));
            row.addView(summary, summaryParams);

            return row;
        }

        LinearLayout textColumn = new LinearLayout(context);
        textColumn.setTag(TAG_TEXT_COLUMN);
        textColumn.setOrientation(LinearLayout.VERTICAL);
        textColumn.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
        );
        textParams.setMarginEnd(dp(context, SWITCH_GAP_DP));
        row.addView(textColumn, textParams);

        textColumn.addView(createTitle(context), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        textColumn.addView(createSummary(context), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        if (trailingType == TRAILING_CHEVRON) {
            ImageView trailing = new ImageView(context);
            trailing.setTag(TAG_TRAILING);
            UI.setThemedIcon(
                    trailing,
                    chevronDrawableName(
                            context.getResources().getConfiguration().getLayoutDirection()
                    ),
                    "igds_color_secondary_icon"
            );
            trailing.setScaleType(ImageView.ScaleType.CENTER);
            trailing.setAlpha(0.7f);
            row.addView(trailing, new LinearLayout.LayoutParams(dp(context, 16), dp(context, 34)));
        }

        return row;
    }

    private static TextView createTitle(Context context) {
        TextView title = new TextView(context);
        title.setTag(TAG_TITLE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, TITLE_SP);
        title.setTextColor(primaryTextColor());
        title.setIncludeFontPadding(false);
        title.setSingleLine(false);
        alignTextToLocaleStart(title);
        return title;
    }

    private static TextView createSummary(Context context) {
        TextView summary = new TextView(context);
        summary.setTag(TAG_SUMMARY);
        summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, SUMMARY_SP);
        summary.setTextColor(secondaryTextColor());
        summary.setLineSpacing(0f, SUMMARY_LINE_SPACING);
        summary.setIncludeFontPadding(false);
        alignTextToLocaleStart(summary);
        summary.setPadding(0, dp(context, 4), 0, 0);
        return summary;
    }

    public static View createSearchResultView(Context context) {
        View view = createPreferenceView(context, TRAILING_CHEVRON);

        TextView description = view.findViewWithTag(TAG_SUMMARY);
        if (description != null) {
            description.setMaxLines(2);
            description.setEllipsize(TextUtils.TruncateAt.END);
        }

        LinearLayout textColumn = view.findViewWithTag(TAG_TEXT_COLUMN);
        if (textColumn != null) {
            LinearLayout categoryRow = new LinearLayout(context);
            categoryRow.setTag(TAG_RESULT_CATEGORY_ROW);
            categoryRow.setOrientation(LinearLayout.HORIZONTAL);
            categoryRow.setGravity(Gravity.CENTER_VERTICAL);
            categoryRow.setVisibility(View.GONE);
            textColumn.addView(categoryRow, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            ));

            ImageView categoryIcon = new ImageView(context);
            categoryIcon.setTag(TAG_RESULT_CATEGORY_ICON);
            categoryIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            categoryIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                    dp(context, 14),
                    dp(context, 14)
            );
            iconParams.setMarginEnd(dp(context, 6));
            categoryRow.addView(categoryIcon, iconParams);

            TextView category = new TextView(context);
            category.setTag(TAG_RESULT_CATEGORY);
            category.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            category.setTextColor(secondaryTextColor());
            category.setIncludeFontPadding(false);
            alignTextToLocaleStart(category);
            category.setMaxLines(1);
            category.setEllipsize(TextUtils.TruncateAt.END);
            categoryRow.addView(category, new LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
            ));
        }

        return view;
    }

    public static void bindText(Preference preference, View view) {
        Context context = view.getContext();
        boolean enabled = preference.isEnabled();
        boolean chevron = view instanceof PreferenceRow
                && ((PreferenceRow) view).trailingType == TRAILING_CHEVRON;
        boolean useNormalColors = enabled || chevron;

        TextView title = view.findViewWithTag(TAG_TITLE);
        TextView summary = view.findViewWithTag(TAG_SUMMARY);
        View trailing = view.findViewWithTag(TAG_TRAILING);

        int titleColor = useNormalColors ? primaryTextColor() : disabledTextColor();
        int summaryColor = useNormalColors ? secondaryTextColor() : disabledTextColor();

        if (title != null) {
            title.setText(preference.getTitle());
            title.setTextColor(titleColor);
            title.setEnabled(enabled);
        }

        if (summary != null) {
            CharSequence summaryText = preference.getSummary();
            boolean hasSummary = !TextUtils.isEmpty(summaryText);
            summary.setText(hasSummary ? summaryText : "");
            summary.setVisibility(hasSummary ? View.VISIBLE : View.GONE);
            summary.setTextColor(summaryColor);
            summary.setEnabled(enabled);
            if (view instanceof PreferenceRow) {
                ((PreferenceRow) view).setHasSummary(hasSummary);
            }
        }

        if (trailing != null) {
            trailing.setEnabled(enabled);
            if (trailing instanceof ImageView) {
                int trailingColor = useNormalColors
                        ? UI.getThemedColour("igds_color_secondary_icon")
                        : disabledTextColor();
                ((ImageView) trailing).setColorFilter(new PorterDuffColorFilter(
                        trailingColor,
                        PorterDuff.Mode.SRC_ATOP
                ));
            }
            trailing.invalidate();
        }

        if (chevron) {
            view.setAlpha(enabled ? 1.0f : 0.5f);
        }
        view.setEnabled(enabled);
    }

    public static void bindSearchResult(
            Preference preference,
            View view,
            CharSequence categoryText,
            String categoryIconResourceName
    ) {
        bindText(preference, view);

        Context context = view.getContext();
        TextView description = view.findViewWithTag(TAG_SUMMARY);
        View categoryRow = view.findViewWithTag(TAG_RESULT_CATEGORY_ROW);
        ImageView categoryIcon = view.findViewWithTag(TAG_RESULT_CATEGORY_ICON);
        TextView category = view.findViewWithTag(TAG_RESULT_CATEGORY);
        boolean hasDescription = description != null
                && description.getVisibility() == View.VISIBLE;
        boolean hasCategory = !TextUtils.isEmpty(categoryText);
        boolean hasCategoryIcon = hasCategory
                && !TextUtils.isEmpty(categoryIconResourceName);

        if (categoryRow != null) {
            categoryRow.setVisibility(hasCategory ? View.VISIBLE : View.GONE);
            categoryRow.setPaddingRelative(
                    0,
                    dp(context, hasDescription ? 6 : 4),
                    0,
                    0
            );
        }

        if (categoryIcon != null) {
            categoryIcon.setVisibility(hasCategoryIcon ? View.VISIBLE : View.GONE);
            if (hasCategoryIcon) {
                UI.setThemedIcon(categoryIcon, categoryIconResourceName);
            }
        }

        if (category != null) {
            category.setText(hasCategory ? categoryText : "");
            category.setTextColor(preference.isEnabled()
                    ? secondaryTextColor()
                    : disabledTextColor());
            category.setEnabled(preference.isEnabled());
        }

        if (view instanceof PreferenceRow) {
            PreferenceRow row = (PreferenceRow) view;
            row.setHasSummary(hasDescription || hasCategory);
            int verticalPadding = rowPaddingV(context);
            row.setPadding(row.getPaddingLeft(), verticalPadding,
                    row.getPaddingRight(), verticalPadding);
        }
    }

    public static void setTrailingVisible(View view, boolean visible) {
        View trailing = view.findViewWithTag(TAG_TRAILING);
        if (trailing != null) {
            trailing.setVisibility(visible ? View.VISIBLE : View.GONE);
            trailing.invalidate();
        }
    }

    public static void bindIcon(View view, String iconResName) {
        if (view instanceof PreferenceRow) {
            ((PreferenceRow) view).setIcon(iconResName);
        }
    }

    public static void setPressedHighlightEnabled(View view, boolean enabled) {
        if (view instanceof PreferenceRow) {
            ((PreferenceRow) view).setPressedHighlightEnabled(enabled);
        }
    }

    public static CompoundButton findSwitch(View view) {
        return view.findViewWithTag(TAG_SWITCH);
    }

    public static View createNavigationCheckRow(
            Context context,
            CharSequence title,
            String iconName,
            boolean checked
    ) {
        PreferenceRow row = new PreferenceRow(context, TRAILING_CHECK);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(context, 56));
        row.setPadding(dp(context, 12), dp(context, 4), dp(context, 8), dp(context, 4));
        row.setRuleVisible(false);

        CheckBox checkBox = new CheckBox(context);
        checkBox.setButtonTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, new int[0]},
                new int[]{primaryTextColor(), secondaryTextColor()}
        ));
        checkBox.setClickable(false);
        checkBox.setFocusable(false);
        checkBox.setGravity(Gravity.CENTER);
        checkBox.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        checkBox.setChecked(checked);
        row.addView(checkBox, new LinearLayout.LayoutParams(dp(context, 32), dp(context, 48)));

        ImageView iconView = new ImageView(context);
        UI.setThemedIcon(iconView, iconName);
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                dp(context, 24),
                dp(context, 24)
        );
        iconParams.setMarginStart(dp(context, 8));
        iconParams.setMarginEnd(dp(context, 12));
        row.addView(iconView, iconParams);

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, TITLE_SP);
        titleView.setTextColor(primaryTextColor());
        titleView.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.MATCH_PARENT,
                1f
        );
        titleParams.setMarginEnd(dp(context, 8));
        row.addView(titleView, titleParams);
        row.setHighlightView(titleView);

        FrameLayout dragTarget = new FrameLayout(context);
        dragTarget.setTag(TAG_TRAILING);
        dragTarget.setContentDescription(title);
        DragHandleView dragIcon = new DragHandleView(context);
        dragIcon.setAlpha(0.72f);
        FrameLayout.LayoutParams dragIconParams = new FrameLayout.LayoutParams(
                dp(context, 24),
                dp(context, 24),
                Gravity.CENTER
        );
        dragTarget.addView(dragIcon, dragIconParams);
        row.addView(dragTarget, new LinearLayout.LayoutParams(
                dp(context, 48),
                dp(context, 48)
        ));

        row.setSwitchAccessibilityChecked(checked);
        row.setContentDescription(title);

        return row;
    }

    public static boolean isNavigationDragHandleHit(View row, float rawX, float rawY) {
        View dragTarget = row.findViewWithTag(TAG_TRAILING);
        if (dragTarget == null || dragTarget.getVisibility() != View.VISIBLE) {
            return false;
        }
        int[] location = new int[2];
        dragTarget.getLocationOnScreen(location);
        return rawX >= location[0]
                && rawX < location[0] + dragTarget.getWidth()
                && rawY >= location[1]
                && rawY < location[1] + dragTarget.getHeight();
    }

    public static void setNavigationRowDragging(
            View view,
            boolean dragging,
            boolean animate
    ) {
        if (view instanceof PreferenceRow
                && ((PreferenceRow) view).trailingType == TRAILING_CHECK) {
            ((PreferenceRow) view).setDragState(dragging, animate);
        }
    }

    public static void setNativeSwitchChecked(
            CompoundButton switchView,
            boolean checked,
            boolean animate
    ) {
        if (animate && switchView instanceof MonoSwitch) {
            ((MonoSwitch) switchView).setCheckedAnimated(checked);
            return;
        }
        switchView.setChecked(checked);
    }

    public static boolean useMaterialSwitchStyle(View view, boolean original) {
        Context context = view.getContext();
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity && ActivityHook.isKimo((Activity) context)) {
                return true;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        if (context instanceof Activity && ActivityHook.isKimo((Activity) context)) {
            return true;
        }
        return original;
    }

    public static void bindSwitchAccessibility(View view, boolean checked) {
        if (view instanceof PreferenceRow) {
            ((PreferenceRow) view).setSwitchAccessibilityChecked(checked);
        }
    }

    public static boolean consumeSwitchClickAllowed(View view) {
        // The whole row toggles the switch, wherever the tap lands.
        return true;
    }

    /**
     * A settings row. A pill row draws a rounded pill inset from the edges of the row, with its own
     * padding and gap around it. A plain row closes with a one pixel rule, running from gutter to gutter.
     */
    private static class RuleRow extends LinearLayout {
        private final Paint rulePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF pillRect = new RectF();
        final boolean pill;
        private boolean ruleVisible = true;
        private final int ruleColor;
        private final int pillFill;

        RuleRow(Context context, boolean pill) {
            super(context);
            this.pill = pill;
            ruleColor = hairlineColor();
            pillFill = pillColor();
            setWillNotDraw(false);
        }

        void setRuleVisible(boolean visible) {
            if (ruleVisible == visible) {
                return;
            }
            ruleVisible = visible;
            invalidate();
        }

        /** The colour the pill is filled with right now. */
        int currentPillFill() {
            return pillFill;
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (pill) {
                int inset = dp(getContext(), PILL_INSET_DP);
                int gap = dp(getContext(), PILL_GAP_DP);
                pillRect.set(inset, gap, getWidth() - inset, getHeight() - gap);
                // A single line is a full pill; a taller row keeps the same deep curve at its ends.
                float radius = Math.min(pillRect.height() / 2f, dp(getContext(), PILL_MAX_RADIUS_DP));
                rulePaint.setStyle(Paint.Style.FILL);
                rulePaint.setColor(currentPillFill());
                canvas.drawRoundRect(pillRect, radius, radius, rulePaint);
            }
            super.dispatchDraw(canvas);
            if (pill || !ruleVisible) {
                return;
            }
            int inset = dp(getContext(), GUTTER_DP);
            int thickness = hairlinePx(getContext());
            rulePaint.setStyle(Paint.Style.FILL);
            rulePaint.setColor(ruleColor);
            canvas.drawRect(inset, getHeight() - thickness, getWidth() - inset, getHeight(), rulePaint);
        }
    }

    private static class PreferenceRow extends RuleRow {
        private final Paint pressedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int trailingType;
        private View highlightView;
        private boolean pressedHighlightEnabled;
        private boolean pressedHighlightAllowed;
        private boolean drawPressedHighlight;
        private boolean drawDragHighlight;
        private int dragOverlayColor;
        private boolean switchAccessibilityChecked;
        private ImageView iconView;

        PreferenceRow(Context context, int trailingType) {
            super(context, trailingType != TRAILING_CHECK);
            this.trailingType = trailingType;
            setOrientation(LinearLayout.HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            if (trailingType == TRAILING_CHECK) {
                setOutlineProvider(ViewOutlineProvider.BOUNDS);
                setClipToOutline(false);
            }
        }

        private void initIconView(Context context) {
            iconView = new ImageView(context);

            int iconSize = dp(context, ICON_DP);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(iconSize, iconSize);
            params.setMarginEnd(dp(context, ICON_GAP_DP));
            iconView.setLayoutParams(params);

            iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iconView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(iconView, 0);
        }

        void setIcon(String iconResName) {
            int horizontalPadding = pill ? rowPaddingH(getContext()) : dp(getContext(), GUTTER_DP);
            setPadding(horizontalPadding, getPaddingTop(), horizontalPadding, getPaddingBottom());
            if (iconResName == null) {
                if (iconView != null) {
                    iconView.setImageDrawable(null);
                    iconView.setVisibility(View.GONE);
                }
                return;
            }
            if (iconView == null) {
                initIconView(getContext());
            }
            // Icons are secondary to the label, so they take the muted colour.
            UI.setThemedIcon(iconView, iconResName, "igds_color_secondary_icon");
            iconView.setVisibility(View.VISIBLE);
        }

        void setHighlightView(View highlightView) {
            this.highlightView = highlightView;
            pressedHighlightEnabled = true;
        }

        void setPressedHighlightEnabled(boolean enabled) {
            pressedHighlightEnabled = enabled;
            if (!enabled) {
                pressedHighlightAllowed = false;
                setDrawPressedHighlight(false);
            }
        }

        void setSwitchAccessibilityChecked(boolean checked) {
            switchAccessibilityChecked = checked;
        }

        void setDragState(boolean dragging, boolean animateState) {
            drawDragHighlight = dragging;
            dragOverlayColor = UI.isDarkMode() ? 0xff3f3f3f : 0x0d000000;
            if (dragging && !UI.isDarkMode()) {
                TypedArray colors = getContext().obtainStyledAttributes(
                        new int[]{android.R.attr.colorBackgroundFloating}
                );
                setBackgroundColor(colors.getColor(0, backgroundColor()) | 0xff000000);
                colors.recycle();
            } else {
                setBackground(null);
            }
            invalidate();

            animate().cancel();
            float translationZ = dragging
                    ? dp(getContext(), 5f) : 0f;
            if (animateState) {
                animate()
                        .translationZ(translationZ)
                        .setDuration(NAVIGATION_DRAG_DURATION_MS)
                        .start();
            } else {
                setTranslationZ(translationZ);
            }
        }

        void setHasSummary(boolean hasSummary) {
            if (pill) {
                int vertical = rowPaddingV(getContext());
                setMinimumHeight(rowMinHeight(getContext(), hasSummary));
                setPadding(getPaddingLeft(), vertical, getPaddingRight(), vertical);
                return;
            }
            int vertical = dp(getContext(), ROW_VERTICAL_DP);
            setMinimumHeight(dp(getContext(), hasSummary ? ROW_MIN_WITH_SUMMARY_DP : ROW_MIN_DP));
            setPadding(getPaddingLeft(), vertical, getPaddingRight(), vertical);
        }

        @Override
        public void onInitializeAccessibilityEvent(AccessibilityEvent event) {
            super.onInitializeAccessibilityEvent(event);
            if (trailingType == TRAILING_SWITCH || trailingType == TRAILING_CHECK) {
                event.setClassName(trailingType == TRAILING_SWITCH
                        ? "android.widget.Switch"
                        : "android.widget.CheckBox");
                event.setChecked(switchAccessibilityChecked);
            }
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (trailingType == TRAILING_SWITCH || trailingType == TRAILING_CHECK) {
                info.setClassName(trailingType == TRAILING_SWITCH
                        ? "android.widget.Switch"
                        : "android.widget.CheckBox");
                info.setCheckable(true);
                info.setChecked(switchAccessibilityChecked);
            }
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                pressedHighlightAllowed = pressedHighlightEnabled && isEnabled();
            } else if (action == MotionEvent.ACTION_CANCEL) {
                pressedHighlightAllowed = false;
                setDrawPressedHighlight(false);
            }
            return super.dispatchTouchEvent(event);
        }

        @Override
        public void setPressed(boolean pressed) {
            super.setPressed(pressed);
            setDrawPressedHighlight(pressed && pressedHighlightAllowed);
            if (!pressed) {
                pressedHighlightAllowed = false;
            }
        }

        @Override
        int currentPillFill() {
            return drawPressedHighlight ? pillPressedColor() : super.currentPillFill();
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            // A pill shows a press by changing its own fill; the full width band is for plain rows.
            if (!pill && (drawPressedHighlight || drawDragHighlight)) {
                pressedPaint.setStyle(Paint.Style.FILL);
                pressedPaint.setColor(
                        drawDragHighlight ? dragOverlayColor : pressedBackgroundColor()
                );
                int top = highlightTop();
                int bottom = highlightBottom();
                canvas.drawRect(0, top, getWidth(), bottom, pressedPaint);
            }
            super.dispatchDraw(canvas);
        }

        private int highlightTop() {
            if (highlightView == null) {
                return 0;
            }
            return Math.max(0, highlightView.getTop() - dp(getContext(), 10));
        }

        private int highlightBottom() {
            if (highlightView == null) {
                return getHeight();
            }
            return Math.min(getHeight(), highlightView.getBottom() + dp(getContext(), 10));
        }

        private void setDrawPressedHighlight(boolean drawPressedHighlight) {
            if (this.drawPressedHighlight == drawPressedHighlight) {
                return;
            }
            this.drawPressedHighlight = drawPressedHighlight;
            invalidate();
        }
    }

    private static final class DragHandleView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DragHandleView(Context context) {
            super(context);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float lineWidth = dp(getContext(), 16f);
            float stroke = dp(getContext(), 2f);
            float left = (getWidth() - lineWidth) / 2.0f;
            float right = left + lineWidth;
            float radius = stroke / 2.0f;

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(secondaryTextColor());
            for (int line = 0; line < 3; line++) {
                float centerY = dp(
                        getContext(),
                        8f + 4f * line
                );
                canvas.drawRoundRect(
                        left,
                        centerY - radius,
                        right,
                        centerY + radius,
                        radius,
                        radius,
                        paint
                );
            }
        }
    }
}
