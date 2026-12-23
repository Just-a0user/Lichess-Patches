package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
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
import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.theme.Accent;
import app.noam.extension.chesscom.theme.Amoled;

/** The coach's full-screen pages, built like chess.com's own: a centred title, white headings, dark cards, 3D buttons. */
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
        TextView back = text("‹", 34, TEXT);
        back.setGravity(Gravity.CENTER);
        back.setContentDescription("Zurück");
        back.setBackground(ripple(0, 28));
        back.setOnClickListener(v -> onBackPressed());
        bar.addView(back, new LinearLayout.LayoutParams(dp(56), dp(56)));
        titleView = text(title, 20, TEXT);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setSingleLine(true);
        titleView.setGravity(Gravity.CENTER);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // As wide as the back button, so the title sits in the middle.
        bar.addView(new View(context), new LinearLayout.LayoutParams(dp(56), dp(56)));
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
        header(value, -1);
    }

    /** A heading, with a count in a badge beside it as in the app's own lists. */
    void header(String value, int count) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView view = text(value, 19, TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(view);
        if (count >= 0) {
            TextView badge = text(String.valueOf(count), 13, SOFT);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(dp(8), dp(2), dp(8), dp(2));
            badge.setBackground(CoachStyle.fill(card, dp(6)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMarginStart(dp(8));
            row.addView(badge, params);
        }
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(16), dp(22), dp(16), dp(10));
        column.addView(row, params);
    }

    /** A card in the column; add rows to it. */
    LinearLayout card() {
        LinearLayout view = new LinearLayout(getContext());
        view.setOrientation(LinearLayout.VERTICAL);
        view.setBackground(CoachStyle.card(card, dp(10), dp(1)));
        view.setClipToOutline(true);
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(12), 0, dp(12), dp(8));
        column.addView(view, params);
        return view;
    }

    /** A line between two rows of a card. */
    void divider(LinearLayout into) {
        View line = new View(getContext());
        line.setBackgroundColor(0x14FFFFFF);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        params.setMarginStart(dp(16));
        into.addView(line, params);
    }

    /** Small print under a card. */
    void note(String value) {
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(20), dp(4), dp(20), dp(8));
        column.addView(text(value, 13, SOFT), params);
    }

    /** A title with a line under it; tappable when there is something to open. */
    LinearLayout row(LinearLayout into, String title, String detail, Runnable click) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(12), dp(12));
        row.setMinimumHeight(dp(56));
        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(title, 16, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        words.addView(name);
        if (detail != null && !detail.isEmpty()) words.addView(text(detail, 13.5f, SOFT));
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (click != null) {
            TextView chevron = text("›", 24, SOFT);
            chevron.setPadding(dp(10), 0, dp(4), 0);
            row.addView(chevron);
            row.setBackground(ripple(0, 0));
            row.setOnClickListener(v -> click.run());
        }
        into.addView(row);
        return row;
    }

    /** Green and raised for the main thing to do, dark and raised for the rest. */
    TextView button(String label, boolean main, Runnable click) {
        TextView view = text(label, main ? 18 : 16, main ? onAccent() : TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setGravity(Gravity.CENTER);
        view.setBackground(CoachStyle.button(main ? accent : CoachStyle.lighter(card), dp(10), dp(4)));
        view.setPadding(dp(12), dp(13), dp(12), dp(17));
        view.setOnClickListener(v -> click.run());
        return view;
    }

    /** One of several buttons side by side. */
    TextView tool(LinearLayout into, String label, Runnable click) {
        TextView view = button(label, false, click);
        view.setTextSize(14);
        view.setSingleLine(true);
        view.setPadding(dp(2), dp(11), dp(2), dp(15));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dp(4), 0, dp(4), 0);
        into.addView(view, params);
        return view;
    }

    void addButton(TextView button) {
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(12), dp(4), dp(12), dp(8));
        column.addView(button, params);
    }

    /** Tabs under each other's content: the open one filled, the others plain. */
    void tabs(String[] names, int open, java.util.function.IntConsumer pick) {
        LinearLayout row = new LinearLayout(getContext());
        row.setBackground(CoachStyle.fill(card, dp(10)));
        row.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < names.length; i++) {
            int at = i;
            TextView tab = text(names[i], 15, i == open ? onAccent() : SOFT);
            tab.setTypeface(Typeface.DEFAULT_BOLD);
            tab.setGravity(Gravity.CENTER);
            tab.setSingleLine(true);
            tab.setMinHeight(dp(44));
            tab.setSelected(i == open);
            tab.setBackground(ripple(i == open ? accent : 0, 8));
            tab.setOnClickListener(v -> pick.accept(at));
            row.addView(tab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(12), dp(14), dp(12), dp(12));
        column.addView(row, params);
    }

    /** The word to tap for the rest of an explanation; {@link #shorten} fills and hides it. */
    TextView more() {
        TextView view = text("Mehr dazu", 15, TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPaintFlags(view.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(44));
        view.setVisibility(View.GONE);
        return view;
    }

    /** Shows the point of a text, and all of it after a tap on {@code more}. */
    void shorten(TextView words, TextView more, String full) {
        String brief = Explainer.brief(full);
        words.setText(brief);
        more.setVisibility(brief.length() < full.trim().length() ? View.VISIBLE : View.GONE);
        more.setOnClickListener(v -> {
            words.setText(full.trim());
            more.setVisibility(View.GONE);
        });
    }

    /** Passes a move made on the board on, after asking for the piece when a pawn reaches the last row. */
    void promote(BoardView board, String uci, java.util.function.Consumer<String> then) {
        char piece = BoardUtil.parseBoard(board.fen())[BoardUtil.square(uci, 0)];
        int row = BoardUtil.square(uci, 2) / 8;
        if (Character.toLowerCase(piece) != 'p' || row != 0 && row != 7) {
            then.accept(uci);
            return;
        }
        String[] names = {"Dame", "Turm", "Läufer", "Springer"};
        new android.app.AlertDialog.Builder(getContext(), android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Umwandeln in").setItems(names, (d, which) -> then.accept(uci + "qrbn".charAt(which)))
            .setOnCancelListener(d -> board.takeBack()).show();
    }

    /** A board in the column, small enough on a wide screen to leave room for the buttons. */
    BoardView addBoard() {
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        BoardView board = new BoardView(getContext());
        int width = getContext().getResources().getDisplayMetrics().widthPixels;
        int height = getContext().getResources().getDisplayMetrics().heightPixels;
        column.addView(board, new LinearLayout.LayoutParams(Math.min(width, height * 6 / 10),
            ViewGroup.LayoutParams.WRAP_CONTENT));
        return board;
    }

    /** A line of text of its own in the column. */
    TextView line(float size, int color, boolean bold) {
        TextView view = text("", size, color);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setLineSpacing(0, 1.15f);
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(16), dp(8), dp(16), dp(10));
        column.addView(view, params);
        return view;
    }

    /** A row for {@link #tool} buttons. */
    LinearLayout tools() {
        LinearLayout row = new LinearLayout(getContext());
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(12), dp(10), dp(12), dp(4));
        column.addView(row, params);
        return row;
    }

    int onAccent() {
        return CoachStyle.contrast(accent);
    }

    /** chess.com's colours for the marks of a review. */
    static int judgmentColor(String judgment) {
        return "blunder".equals(judgment) ? 0xFFFA6A5E : "mistake".equals(judgment) ? 0xFFFFA459 : 0xFFF7C631;
    }

    static LinearLayout.LayoutParams wide() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    RippleDrawable ripple(int fill, float radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), CoachStyle.fill(fill, dp(radius)),
            CoachStyle.fill(0xFFFFFFFF, dp(radius)));
    }
}
