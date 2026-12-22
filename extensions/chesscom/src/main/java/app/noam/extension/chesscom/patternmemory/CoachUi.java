package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.noam.extension.chesscom.OverlayDialog;
import app.noam.extension.chesscom.theme.Accent;
import app.noam.extension.chesscom.theme.Amoled;

/** The coach's full-screen pages: a title bar, a scrolling column of cards, in the settings' colours. */
abstract class CoachUi extends OverlayDialog {
    static final int TEXT = 0xFFFFFFFF, SOFT = 0xFFB8B6B3;

    final Activity activity;
    final int background = Amoled.enabled() ? 0xFF000000 : 0xFF262421;
    final int card = Amoled.enabled() ? 0xFF161616 : 0xFF312E2B;
    final int accent = Accent.current();
    LinearLayout column;
    private TextView titleView;

    CoachUi(Activity activity) {
        super(activity, android.R.style.Theme_Material_NoActionBar);
        this.activity = activity;
    }

    /** The page's frame; {@link #column} takes the content. */
    LinearLayout page(String title) {
        Context context = getContext();
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(background);

        LinearLayout bar = new LinearLayout(context);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text("←", 24, TEXT);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("Zurück");
        back.setBackground(ripple(0));
        back.setOnClickListener(v -> onBackPressed());
        bar.addView(back, new LinearLayout.LayoutParams(dp(56), dp(56)));
        titleView = text(title, 20, TEXT);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setSingleLine(true);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar);

        ScrollView scroll = new ScrollView(context);
        column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, 0, 0, dp(24));
        scroll.addView(column);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int top, bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            root.setPadding(0, top, 0, bottom);
            return insets;
        });
        return root;
    }

    void title(String title) {
        titleView.setText(title);
    }

    int dp(float value) {
        return Math.round(value * getContext().getResources().getDisplayMetrics().density);
    }

    TextView text(String value, float size, int color) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    void header(String value) {
        TextView view = text(value, 14, SOFT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(16), dp(20), dp(16), dp(8));
        column.addView(view, params);
    }

    /** A card in the column; add rows to it. */
    LinearLayout card() {
        LinearLayout view = new LinearLayout(getContext());
        view.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(card);
        shape.setCornerRadius(dp(12));
        view.setBackground(shape);
        view.setClipToOutline(true);
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(16), 0, dp(16), dp(8));
        column.addView(view, params);
        return view;
    }

    /** A title with a line under it; tappable when there is something to open. */
    void row(LinearLayout into, String title, String detail, Runnable click) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(12), dp(12));
        row.setMinimumHeight(dp(56));
        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(text(title, 16, TEXT));
        if (detail != null && !detail.isEmpty()) words.addView(text(detail, 13.5f, SOFT));
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (click != null) {
            row.addView(text("›", 24, SOFT));
            row.setBackground(ripple(0));
            row.setOnClickListener(v -> click.run());
        }
        into.addView(row);
    }

    TextView button(String label, boolean main, Runnable click) {
        TextView view = text(label, 16, TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(14), dp(12), dp(14));
        view.setBackground(ripple(main ? accent : card));
        if (main && luminance(accent) > 0.6) view.setTextColor(0xFF1B1B1B);
        view.setOnClickListener(v -> click.run());
        return view;
    }

    void addButton(TextView button) {
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(16), dp(4), dp(16), dp(8));
        column.addView(button, params);
    }

    static LinearLayout.LayoutParams wide() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static double luminance(int color) {
        return (0.299 * (color >> 16 & 255) + 0.587 * (color >> 8 & 255) + 0.114 * (color & 255)) / 255;
    }

    private RippleDrawable ripple(int fill) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(12));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dp(12));
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), shape, mask);
    }
}
