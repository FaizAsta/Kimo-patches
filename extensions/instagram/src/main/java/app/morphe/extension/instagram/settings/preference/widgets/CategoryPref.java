/*
 * Copyright (C) 2026 kimo
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.morphe.extension.instagram.settings.preference.widgets;

import android.content.Context;
import android.os.Build;
import android.preference.PreferenceCategory;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

public class CategoryPref extends PreferenceCategory {
    private boolean firstCategory;

    public CategoryPref(Context context) {
        super(context);
    }

    public CategoryPref(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public CategoryPref(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setFirstCategory(boolean firstCategory) {
        this.firstCategory = firstCategory;
    }

    @Override
    protected View onCreateView(ViewGroup parent) {
        TextView title = new TextView(getContext());
        // A small label above its rows: quiet, capitalised and spaced out, never bold.
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        title.setTypeface(InstagramPreferenceStyle.medium(title.getTypeface()));
        title.setAllCaps(true);
        title.setLetterSpacing(0.08f);
        title.setIncludeFontPadding(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            title.setAccessibilityHeading(true);
        }
        applyCategoryStyle(title);
        title.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        return title;
    }

    @Override
    protected void onBindView(View view) {
        TextView title = (TextView) view;
        title.setText(getTitle());
        title.setTextColor(InstagramPreferenceStyle.secondaryTextColor());
        applyCategoryStyle(title);
        title.setEnabled(isEnabled());
    }

    private void applyCategoryStyle(TextView title) {
        int topPadding = firstCategory ? 20 : 32;
        int gutter = InstagramPreferenceStyle.dp(getContext(), InstagramPreferenceStyle.LABEL_INDENT_DP);
        title.setPadding(
                gutter,
                InstagramPreferenceStyle.dp(getContext(), topPadding),
                gutter,
                InstagramPreferenceStyle.dp(getContext(), 8)
        );
        title.setBackgroundColor(InstagramPreferenceStyle.backgroundColor());
    }
}
