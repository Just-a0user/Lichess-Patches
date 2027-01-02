package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import app.noam.extension.chesscom.Utils;

/** The positions you marked, each with a note; a tap opens it in its game. */
final class KeptScreen extends CoachUi {
    private static final int LONGEST_NOTE = 300;

    private static final int PAGE = 15;

    private final Map<String, CoachGame> games = new HashMap<>();
    private Runnable closed;
    private int shown = PAGE;

    private KeptScreen(Activity activity, List<CoachGame> games, Runnable closed) {
        super(activity);
        for (CoachGame game : games) this.games.put(CoachGame.key(game), game);
        this.closed = closed;
    }

    static void show(Activity activity, List<CoachGame> games, Runnable closed) {
        KeptScreen screen = new KeptScreen(activity, games, closed);
        LinearLayout root = screen.page("Gemerkte Stellungen");
        screen.fill();
        screen.showFullScreen(root);
    }

    static boolean kept(String key) {
        return CoachSettings.kept().get(key) != null;
    }

    /** Marks a position, or takes the mark away; the button then says which. */
    static void toggle(TextView button, String key, String fen, String title) {
        Kept.Position old = CoachSettings.kept().get(key);
        Runnable change = () -> {
            Kept kept = CoachSettings.kept();
            boolean gone = kept.remove(key);
            if (!gone) kept.put(new Kept.Position(key, fen, title, ""));
            CoachSettings.setKept(kept);
            label(button, !gone);
            Utils.toast(gone ? "Nicht mehr gemerkt" : "Gemerkt. Du findest die Stellung im Tagesplan.");
        };
        if (old == null || old.note.isEmpty()) change.run();
        else forget(Utils.topActivity(), old, change);
    }

    /** What you wrote is not thrown away by one tap. */
    private static void forget(Activity activity, Kept.Position position, Runnable then) {
        CoachDialog dialog = CoachDialog.of(activity, "Stellung und Notiz löschen?");
        if (dialog == null) return;
        dialog.message("Deine Notiz: " + position.note).main("Löschen", then).other("Behalten", null).open();
    }

    static void label(TextView button, boolean kept) {
        button.setText(kept ? "Gemerkt ✓" : "Merken");
    }

    private void fill() {
        column.removeAllViews();
        List<Kept.Position> positions = CoachSettings.kept().positions;
        if (positions.isEmpty()) {
            row(card(), "Noch nichts gemerkt", "Tippe bei einem Puzzle oder einem erklärten Fehler auf Merken.", null);
            return;
        }
        List<Puzzle> puzzles = new ArrayList<>();
        for (Kept.Position position : positions) {
            Puzzle puzzle = puzzle(position);
            if (puzzle != null) puzzles.add(puzzle);
        }
        if (!puzzles.isEmpty()) {
            addButton(button("Üben (" + puzzles.size() + ")", true, () -> PuzzleScreen.show(activity, puzzles, this::fill)));
        }
        for (Kept.Position position : positions.subList(0, Math.min(shown, positions.size()))) add(position);
        if (positions.size() > shown) {
            addButton(button("Mehr anzeigen", false, () -> {
                shown += PAGE;
                fill();
            }));
        }
    }

    private void add(Kept.Position position) {
        CoachGame game = games.get(position.game());
        LinearLayout card = card();
        LinearLayout top = new LinearLayout(getContext());
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), dp(12), dp(12), dp(4));
        BoardView board = new BoardView(getContext());
        board.small();
        Boolean side = game == null ? null : Explained.side(game);
        board.show(position.fen, side == null ? position.fen.contains(" w ") : side, null);
        top.addView(board, new LinearLayout.LayoutParams(dp(112), dp(112)));
        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(14), 0, 0, 0);
        TextView title = text(position.title, 16, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        words.addView(title);
        words.addView(text(position.note.isEmpty() ? "Noch keine Notiz" : position.note, 14, position.note.isEmpty() ? SOFT : TEXT));
        top.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(top);
        LinearLayout tools = new LinearLayout(getContext());
        tools.setPadding(dp(8), dp(4), dp(8), dp(8));
        if (game != null) {
            top.setOnClickListener(v -> ExplainScreen.showMove(activity, game, position.ply()));
            tool(tools, "Ansehen", () -> ExplainScreen.showMove(activity, game, position.ply()));
        }
        tool(tools, "Notiz", () -> note(this, "Notiz zur Stellung", position.note, text -> {
            Kept kept = CoachSettings.kept();
            kept.put(new Kept.Position(position.key, position.fen, position.title, text));
            CoachSettings.setKept(kept);
            fill();
        }));
        tool(tools, "Entfernen", () -> {
            Runnable remove = () -> {
                Kept kept = CoachSettings.kept();
                kept.remove(position.key);
                CoachSettings.setKept(kept);
                fill();
            };
            if (position.note.isEmpty()) remove.run();
            else forget(activity, position, remove);
        });
        card.addView(tools);
    }

    /** The position as a puzzle when it was a mistake of yours. */
    private Puzzle puzzle(Kept.Position position) {
        CoachGame game = games.get(position.game());
        if (game == null || position.ply() >= game.plies.size()) return null;
        CoachPly ply = game.plies.get(position.ply());
        return ply.isMistake() && ply.bestMove != null && !ply.bestMove.equals(ply.uci) && Explained.side(game) != null
            && Explained.side(game) == ply.white ? PatternMiner.puzzle(game, ply, Motifs.classify(ply)) : null;
    }

    /** Asks for a line of text; an empty one takes the note away. */
    static void note(CoachUi page, String title, String now, Consumer<String> save) {
        CoachDialog dialog = CoachDialog.of(page.activity, title);
        if (dialog == null) return;
        dialog.field(now, "Was willst du dir merken?", false, "Speichern", text -> {
            save.accept(text.substring(0, Math.min(LONGEST_NOTE, text.length())));
            return null;
        }).other("Abbrechen", null).open();
    }

    @Override
    protected void onDismissed() {
        Runnable run = closed;
        closed = null;
        if (run != null) run.run();
    }
}
