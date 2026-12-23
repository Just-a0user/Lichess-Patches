package app.noam.extension.chesscom.patternmemory;

import android.graphics.Typeface;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Rows of choices that scroll sideways, the chosen ones filled. */
final class Chips {
    private Chips() {}

    /** A new row in the page's column; add choices to it. */
    static LinearLayout row(CoachUi page) {
        HorizontalScrollView scroll = new HorizontalScrollView(page.getContext());
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(page.getContext());
        row.setPadding(page.dp(12), page.dp(4), page.dp(12), page.dp(4));
        scroll.addView(row);
        page.column.addView(scroll, CoachUi.wide());
        return row;
    }

    static void add(CoachUi page, LinearLayout row, String label, boolean chosen, Runnable click) {
        TextView view = page.text(label, 14, chosen ? page.onAccent() : CoachUi.TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(page.dp(14), page.dp(9), page.dp(14), page.dp(9));
        view.setBackground(page.ripple(chosen ? page.accent : page.card, 18));
        view.setSelected(chosen);
        view.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(page.dp(4), 0, page.dp(4), 0);
        row.addView(view, params);
    }
}
