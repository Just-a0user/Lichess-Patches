package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.noam.extension.chesscom.OverlayDialog;
import app.noam.extension.chesscom.gamereview.BoardUtil;

/** The coach's full-screen pages, built like chess.com's own: a centred title, white headings, dark cards, 3D buttons. */
abstract class CoachUi extends OverlayDialog {
    /** The words' colours: white and grey, or their dark counterparts while the app is light. Set with each page. */
    static int TEXT = 0xFFFFFFFF, SOFT = 0xFFC3C2C1;
    /** Wider than this a page only gets margins, on a tablet or an unfolded phone. */
    private static final int WIDEST = 640;

    final Activity activity;
    final CoachStyle.Look look;
    final int background, card, accent;
    LinearLayout column;
    private TextView titleView;
    private FrameLayout corner;

    CoachUi(Activity activity) {
        super(activity, android.R.style.Theme_Material_NoActionBar);
        this.activity = activity;
        look = CoachStyle.look(activity);
        background = look.background;
        card = look.card;
        accent = look.accent;
        TEXT = look.text;
        SOFT = look.soft;
    }

    /** The page's frame; {@link #column} takes the content. */
    LinearLayout page(String title) {
        Context context = getContext();
        setTitle(title);
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(background);

        LinearLayout bar = new LinearLayout(context);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        ImageView back = new ImageView(context);
        back.setImageDrawable(CoachIcon.of("back", TEXT));
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setContentDescription("Zurück");
        back.setBackground(ripple(0, 28));
        back.setAccessibilityDelegate(CoachDialog.as(android.widget.Button.class));
        back.setOnClickListener(v -> onBackPressed());
        bar.addView(back, new LinearLayout.LayoutParams(dp(56), dp(56)));
        titleView = text(title, 20, TEXT);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setGravity(Gravity.CENTER);
        CoachStyle.fitLine(titleView, 14, 20);
        CoachStyle.heading(titleView);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // As wide as the back button, so the title sits in the middle; also the place for a button.
        corner = new FrameLayout(context);
        bar.addView(corner, new LinearLayout.LayoutParams(dp(56), dp(56)));
        root.addView(bar);
        View edge = new View(context);
        edge.setBackgroundColor(look.line);
        edge.setVisibility(View.INVISIBLE);
        root.addView(edge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));

        ScrollView scroll = new ScrollView(context);
        // The line under the title only shows once something is scrolled under it.
        scroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> edge.setVisibility(y > 0 ? View.VISIBLE : View.INVISIBLE));
        column = new LinearLayout(context) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int width = Math.min(MeasureSpec.getSize(widthSpec), dp(WIDEST));
                super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightSpec);
            }
        };
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, dp(4), 0, dp(24));
        scroll.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        CoachStyle.fit(root);
        CoachStyle.edgeToEdge(getWindow(), look);
        return root;
    }

    void title(String title) {
        titleView.setText(title);
        setTitle(title);
    }

    /** A small button in the top right corner. */
    void action(String icon, String label, Runnable click) {
        ImageView view = new ImageView(getContext());
        view.setImageDrawable(CoachIcon.of(icon, TEXT));
        view.setPadding(dp(16), dp(16), dp(16), dp(16));
        view.setContentDescription(label);
        view.setBackground(ripple(0, 28));
        view.setAccessibilityDelegate(CoachDialog.as(android.widget.Button.class));
        view.setOnClickListener(v -> click.run());
        corner.removeAllViews();
        corner.addView(view);
    }

    int dp(float value) {
        return Math.round(value * getContext().getResources().getDisplayMetrics().density);
    }

    TextView text(String value, float size, int color) {
        // The marks' colours are chosen for a dark page; a light one needs darker ones.
        TextView view = new TextView(getContext()) {
            @Override
            public void setTextColor(int color) {
                super.setTextColor(CoachStyle.ink(color));
            }
        };
        CoachStyle.hyphens(view);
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
        CoachStyle.heading(view);
        row.addView(view, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, count >= 0 ? 0f : 1f));
        if (count >= 0) {
            TextView badge = text(String.valueOf(count), 13, SOFT);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(dp(8), dp(2), dp(8), dp(2));
            badge.setBackground(CoachStyle.fill(look.raised, dp(6)));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMarginStart(dp(8));
            row.addView(badge, params);
        }
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(16), dp(20), dp(16), dp(10));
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
        line.setBackgroundColor(look.line);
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
        return row(into, null, title, detail, click);
    }

    /** The same with one of {@link CoachIcon}'s icons in front. */
    LinearLayout row(LinearLayout into, String icon, String title, String detail, Runnable click) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(12), dp(12));
        row.setMinimumHeight(dp(56));
        if (icon != null) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(24), dp(24));
            params.setMarginEnd(dp(14));
            row.addView(CoachIcon.view(getContext(), icon, click == null ? look.faint : look.accentText), params);
        }
        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(title, 16, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        words.addView(name);
        if (detail != null && !detail.isEmpty()) {
            TextView small = text(detail, 13.5f, SOFT);
            small.setPadding(0, dp(1), 0, 0);
            words.addView(small);
        }
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (click != null) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(20), dp(20));
            params.setMargins(dp(10), 0, dp(2), 0);
            row.addView(CoachIcon.view(getContext(), "open", look.faint), params);
            row.setBackground(ripple(0, 0));
            row.setAccessibilityDelegate(CoachDialog.as(android.widget.Button.class));
            row.setOnClickListener(v -> click.run());
        }
        into.addView(row);
        return row;
    }

    /** Green and raised for the main thing to do, dark and raised for the rest. */
    TextView button(String label, boolean main, Runnable click) {
        TextView view = CoachDialog.button(getContext(), look, label, main);
        view.setTextSize(main ? 18 : 16);
        view.setPadding(dp(12), dp(13), dp(12), dp(17));
        view.setOnClickListener(v -> click.run());
        return view;
    }

    /** One of several buttons side by side. */
    TextView tool(LinearLayout into, String label, Runnable click) {
        TextView view = button(label, false, click);
        view.setPadding(dp(4), dp(11), dp(4), dp(15));
        CoachStyle.fitLine(view, 9, 14);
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

    /** Nothing to show yet: an icon, what is missing, and what to do about it. */
    void empty(String icon, String title, String detail) {
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView picture = CoachIcon.view(getContext(), icon, look.accentText);
        picture.setPadding(dp(20), dp(20), dp(20), dp(20));
        picture.setBackground(CoachStyle.fill(card, dp(44)));
        box.addView(picture, new LinearLayout.LayoutParams(dp(88), dp(88)));
        TextView name = text(title, 20, TEXT);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(18), 0, dp(6));
        box.addView(name, wide());
        TextView words = text(detail, 16, SOFT);
        words.setGravity(Gravity.CENTER);
        words.setLineSpacing(0, 1.12f);
        box.addView(words, wide());
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(28), dp(40), dp(28), dp(24));
        column.addView(box, params);
    }

    /** Tabs under each other's content: the open one raised, the others plain. */
    void tabs(String[] names, int open, java.util.function.IntConsumer pick) {
        LinearLayout row = new LinearLayout(getContext());
        row.setBackground(CoachStyle.fill(card, dp(10)));
        row.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < names.length; i++) {
            int at = i;
            boolean chosen = i == open;
            TextView tab = text(names[i], 15, chosen ? TEXT : SOFT);
            tab.setTypeface(Typeface.DEFAULT_BOLD);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(4), 0, dp(4), 0);
            CoachStyle.fitLine(tab, 10, 15);
            tab.setSelected(chosen);
            tab.setBackground(CoachStyle.choice(look, chosen, dp(8), dp(2)));
            tab.setOnClickListener(v -> pick.accept(at));
            row.addView(tab, new LinearLayout.LayoutParams(0, dp(48), 1f));
        }
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(12), dp(10), dp(12), dp(12));
        column.addView(row, params);
    }

    /** The word to tap for the rest of an explanation; {@link #shorten} fills and hides it. */
    TextView more() {
        TextView view = text("Mehr dazu", 15, TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPaintFlags(view.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setMinHeight(dp(48));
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
        CoachDialog dialog = Character.toLowerCase(piece) != 'p' || row != 0 && row != 7 ? null
            : CoachDialog.of(activity, "Umwandeln in");
        if (dialog == null) {
            then.accept(uci);
            return;
        }
        String[] names = {"Dame", "Turm", "Läufer", "Springer"};
        LinearLayout pieces = new LinearLayout(getContext());
        for (int i = 0; i < names.length; i++) {
            char kind = "qrbn".charAt(i);
            View button = new Piece(getContext(), piece == 'P' ? Character.toUpperCase(kind) : kind);
            button.setContentDescription(names[i]);
            button.setBackground(CoachStyle.button(look.raised, dp(10), dp(4)));
            button.setOnClickListener(v -> {
                if (!dialog.isShowing()) return;
                dialog.dismiss();
                then.accept(uci + kind);
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(72), 1f);
            params.setMargins(dp(4), 0, dp(4), 0);
            pieces.addView(button, params);
        }
        dialog.view(pieces).onCancel(board::takeBack).open();
    }

    /** One piece as a picture. */
    private static final class Piece extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final char piece;

        Piece(Context context, char piece) {
            super(context);
            this.piece = piece;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float side = Math.min(getWidth(), getHeight()) * 0.78f;
            BoardView.drawPiece(canvas, paint, piece, (getWidth() - side) / 2, (getHeight() - side) / 2 * 0.7f, side);
        }
    }

    /** A board in the column, small enough on a wide screen to leave room for the buttons. */
    BoardView addBoard() {
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        BoardView board = new BoardView(getContext());
        int width = Math.min(getContext().getResources().getDisplayMetrics().widthPixels, dp(WIDEST));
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
        return look.onAccent;
    }

    /** chess.com's colours for the marks of a review. */
    static int judgmentColor(String judgment) {
        return "blunder".equals(judgment) ? 0xFFFA6A5E : "mistake".equals(judgment) ? 0xFFFFA459 : 0xFFF7C631;
    }

    static LinearLayout.LayoutParams wide() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    RippleDrawable ripple(int fill, float radius) {
        return new RippleDrawable(ColorStateList.valueOf(CoachStyle.rippleOn(fill == 0 ? background : fill)),
            CoachStyle.fill(fill, dp(radius)), CoachStyle.fill(0xFFFFFFFF, dp(radius)));
    }
}
