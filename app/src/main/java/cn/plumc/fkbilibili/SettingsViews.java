package cn.plumc.fkbilibili;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.ColorRes;
import androidx.core.view.ViewCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.divider.MaterialDivider;
import com.google.android.material.textview.MaterialTextView;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Shared Material components for the module settings screens. */
final class SettingsViews {
    final Context context;

    SettingsViews(Context context) { this.context = context; }

    int dp(int value) { return Math.round(context.getResources().getDisplayMetrics().density * value); }
    int color(@ColorRes int resource) { return context.getColor(resource); }
    LinearLayout.LayoutParams fill() { return new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT); }
    LinearLayout.LayoutParams flex() { return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f); }
    LinearLayout.LayoutParams square(int size) { return new LinearLayout.LayoutParams(dp(size), dp(size)); }

    LinearLayout stack() {
        LinearLayout result = new LinearLayout(context);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }

    LinearLayout row() {
        LinearLayout result = new LinearLayout(context);
        result.setGravity(Gravity.CENTER_VERTICAL);
        return result;
    }

    LinearLayout column(LinearLayout row, int start, int end) {
        LinearLayout column = stack();
        column.setPaddingRelative(dp(start), 0, dp(end), 0);
        row.addView(column, flex());
        return column;
    }

    TextView text(LinearLayout parent, CharSequence value, int size, @ColorRes int tint, boolean medium) {
        MaterialTextView view = new MaterialTextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color(tint));
        view.setIncludeFontPadding(false);
        view.setLineSpacing(dp(3), 1f);
        if (medium) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        parent.addView(view, fill());
        return view;
    }

    TextView caption(LinearLayout parent, String value) {
        TextView view = text(parent, value, 14, R.color.muted, false);
        view.setPadding(0, dp(5), 0, 0);
        return view;
    }

    void section(LinearLayout parent, String title) {
        TextView label = text(parent, title, 15, R.color.accent, true);
        label.setPadding(dp(6), dp(24), dp(6), dp(10));
        ViewCompat.setAccessibilityHeading(label, true);
    }

    LinearLayout card(LinearLayout parent, int tint, int gap, int padding, Runnable click) {
        MaterialCardView card = new MaterialCardView(context);
        card.setRadius(dp(22));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        card.setCardBackgroundColor(color(tint));
        if (click != null) {
            card.setFocusable(true);
            card.setOnClickListener(v -> click.run());
        }
        LinearLayout.LayoutParams params = fill();
        params.topMargin = dp(gap);
        parent.addView(card, params);
        LinearLayout inside = stack();
        inside.setPadding(dp(padding), dp(padding), dp(padding), dp(padding));
        card.addView(inside, new android.widget.FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        return inside;
    }

    void divider(LinearLayout parent) {
        MaterialDivider divider = new MaterialDivider(context);
        divider.setDividerColor(color(R.color.line));
        parent.addView(divider, fill());
    }

    GradientDrawable rounded(int tint, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color(tint));
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    ImageView icon(LinearLayout parent, int drawable, int tint, int size) {
        ImageView icon = new ImageView(context);
        icon.setImageResource(drawable);
        icon.setImageTintList(ColorStateList.valueOf(color(tint)));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        parent.addView(icon, square(size));
        return icon;
    }

    void badge(LinearLayout parent, int drawable, int tint, int bg) {
        ImageView icon = icon(parent, drawable, tint, 48);
        icon.setBackground(rounded(bg, 17));
        icon.setPadding(dp(11), dp(11), dp(11), dp(11));
    }

    MaterialButton button(String label, int icon, int style, Runnable action) {
        MaterialButton button = new MaterialButton(context, null, style);
        button.setText(label);
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setIconResource(icon);
        button.setIconSize(dp(19));
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setOnClickListener(v -> action.run());
        return button;
    }
}
