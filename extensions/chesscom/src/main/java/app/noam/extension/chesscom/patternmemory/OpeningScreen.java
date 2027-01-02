package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Plays through your own openings: the opponent answers as in your games, and you find your move. */
final class OpeningScreen extends CoachUi {
    private static final int GOOD = 0xFF81B64C, BAD = 0xFFFA6A5E;

    private final Repertoire repertoire;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BoardView board;
    private TextView task, verdict, explanation, solution, again;
    private String fen, last;
    private int tries, right, asked;

    private OpeningScreen(Activity activity, Repertoire repertoire) {
        super(activity);
        this.repertoire = repertoire;
    }

    static void show(Activity activity, Repertoire repertoire) {
        if (repertoire.empty()) {
            app.noam.extension.chesscom.Utils.toast("Dafür fehlen noch analysierte Partien.");
            return;
        }
        new OpeningScreen(activity, repertoire).build();
    }

    private void build() {
        LinearLayout root = page("Eröffnungs-Trainer");
        task = line(17, TEXT, false);
        board = addBoard();
        verdict = line(18, TEXT, true);
        explanation = line(16, TEXT, false);
        LinearLayout tools = tools();
        solution = tool(tools, "Lösung zeigen", this::giveUp);
        tool(tools, "Drehen", board::flip);
        again = button("Noch eine Variante", true, this::start);
        addButton(again);
        start();
        showFullScreen(root);
    }

    private void start() {
        handler.removeCallbacksAndMessages(null);
        fen = FenReplay.START;
        last = null;
        right = asked = 0;
        verdict.setText("");
        explanation.setText("");
        task.setText("Du bist " + (repertoire.white ? "Weiß" : "Schwarz") + ". Spiel deine Eröffnung. Dein Gegner antwortet "
            + "wie in deinen " + repertoire.games + " Partien.");
        again.setVisibility(View.GONE);
        turn();
    }

    private boolean yours() {
        return fen.contains(" w ") == repertoire.white;
    }

    private void turn() {
        Repertoire.Node node = repertoire.at(fen);
        if (yours()) {
            if (node == null || node.answer() == null) {
                end();
                return;
            }
            node.visits++;
            tries = 0;
            asked++;
            solution.setVisibility(View.VISIBLE);
            ask();
            return;
        }
        String reply = repertoire.reply(fen);
        if (reply == null) {
            end();
            return;
        }
        board.show(fen, board(), null);
        if (last != null) board.lastMove(last);
        handler.postDelayed(() -> play(reply), 500);
    }

    /** Your side stays at the bottom. */
    private boolean board() {
        return repertoire.white;
    }

    private void ask() {
        board.show(fen, board(), uci -> promote(board, uci, this::answer));
        if (last != null) board.lastMove(last);
    }

    private void play(String uci) {
        String next = Repertoire.after(fen, uci);
        if (next == null) {
            end();
            return;
        }
        board.play(uci, () -> {
            fen = next;
            last = uci;
            turn();
        });
    }

    private void answer(String uci) {
        Repertoire.Node node = repertoire.at(fen);
        String said = Texts.upper(Texts.move(fen, uci));
        if (node.fine(uci)) {
            if (tries == 0) right++;
            verdict.setTextColor(GOOD);
            verdict.setText(said + (uci.equals(node.best) ? " ist der beste Zug." : " ist gut."));
            explanation.setText("");
            solution.setVisibility(View.GONE);
            play(uci);
            return;
        }
        tries++;
        verdict.setTextColor(BAD);
        CoachPly mistake = node.mistakes.get(uci);
        verdict.setText(mistake != null ? said + " war hier schon mal dein Fehler." : said + " kommt in deinen guten Partien nicht vor.");
        explanation.setText(mistake != null ? Explainer.brief(Explainer.explain(mistake)) : tries > 1 ? "Üblich ist " + Texts.move(fen, node.answer()) + "."
            : "Versuch es noch mal.");
        ask();
        if (tries > 1) board.arrow(node.answer(), BoardView.GREEN);
    }

    private void giveUp() {
        Repertoire.Node node = repertoire.at(fen);
        if (!yours() || node == null || node.answer() == null) return;
        tries = Math.max(2, tries + 1);
        verdict.setTextColor(TEXT);
        verdict.setText("Spiel " + Texts.move(fen, node.answer()) + ".");
        ask();
        board.arrow(node.answer(), BoardView.GREEN);
    }

    private void end() {
        board.show(fen, board(), null);
        if (last != null) board.lastMove(last);
        solution.setVisibility(View.GONE);
        task.setText("Weiter gehen deine Partien hier nicht.");
        verdict.setTextColor(TEXT);
        verdict.setText(right + " von " + asked + " Zügen auf Anhieb");
        explanation.setText(right == asked ? "Diese Variante sitzt." : "Spiel sie noch mal, bis alle Züge sitzen.");
        again.setVisibility(View.VISIBLE);
        Practice.practised(LearnPlan.Stage.OPENING_PLAY, DayPlan.GOALS[DayPlan.THEME]);
    }

    @Override
    protected void onDismissed() {
        handler.removeCallbacksAndMessages(null);
    }
}
