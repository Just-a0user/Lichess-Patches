package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.GameReview;

/** "Why not this move?": play any move in a position of a finished game, and see and hear what comes of it. */
final class AskScreen extends CoachUi {
    private static final int GOOD = 0xFF81B64C, BAD = 0xFFFA6A5E;

    private final String fen;
    private final boolean white;
    private MoveCheck check;
    private BoardView board;
    private BoardStage stage;
    private Narrator narrator;
    private TextView task, verdict, words, more, speak, again;
    private CoachPly asked;

    private AskScreen(Activity activity, String fen, boolean white) {
        super(activity);
        this.fen = fen;
        this.white = white;
    }

    /** {@code white}: which side is at the bottom. */
    static void show(Activity activity, String fen, boolean white) {
        if (!Features.stockfishPatched()) {
            Utils.toast("Dafür brauchst du den Patch \"Stockfish analysis\".");
            return;
        }
        if (GameReview.isLiveMatch(activity)) {
            Utils.toast("Erst nach deiner Partie.");
            return;
        }
        new AskScreen(activity, fen, white).build();
    }

    private void build() {
        LinearLayout root = page("Warum nicht …?");
        check = new MoveCheck(activity);
        task = line(17, TEXT, false);
        board = addBoard();
        stage = new BoardStage(board, this::still);
        narrator = new Narrator(getContext(), stage);
        verdict = line(18, TEXT, true);
        words = line(16, TEXT, false);
        more = more();
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(16), 0, dp(16), dp(8));
        column.addView(more, params);
        LinearLayout tools = tools();
        speak = tool(tools, "Vorlesen", () -> {
            if (asked != null) narrator.read(asked, null, CoachSpeech.spoken(told()));
        });
        tool(tools, "Drehen", board::flip);
        again = button("Anderen Zug fragen", true, this::load);
        addButton(again);
        load();
        showFullScreen(root);
    }

    private void load() {
        narrator.stop();
        asked = null;
        task.setText((fen.contains(" w ") ? "Weiß" : "Schwarz") + " ist am Zug. Spiel den Zug, nach dem du fragen willst.");
        verdict.setText("");
        words.setText("");
        more.setVisibility(View.GONE);
        speak.setVisibility(View.GONE);
        again.setVisibility(View.GONE);
        board.show(fen, white, uci -> promote(board, uci, this::ask));
    }

    private void ask(String uci) {
        task.setText("Überleg schon mal selbst: Was macht der andere darauf?");
        verdict.setTextColor(TEXT);
        verdict.setText("Der Coach rechnet …");
        board.play(uci, null);
        // One question at a time.
        board.position(board.fen());
        board.lastMove(uci);
        check.ask(fen, uci, this::answer);
    }

    private void answer(CoachPly ply) {
        if (!isShowing()) return;
        again.setVisibility(View.VISIBLE);
        if (ply == null) {
            verdict.setTextColor(BAD);
            verdict.setText("Stockfish antwortet nicht. Versuch es noch mal.");
            return;
        }
        asked = ply;
        boolean mine = ply.white == white;
        task.setText(mine ? "Das passiert nach deinem Zug:" : "Das passiert nach dem Zug deines Gegners:");
        verdict.setTextColor(ply.isMistake() ? judgmentColor(ply.judgment) : GOOD);
        verdict.setText(heading(ply));
        shorten(words, more, told());
        speak.setVisibility(View.VISIBLE);
        stage.of(ply);
        still();
        narrator.explain(ply, null, CoachSpeech.spoken(heading(ply) + " " + Explainer.brief(told())), CoachSettings.voice());
    }

    private static String heading(CoachPly ply) {
        String move = Texts.upper(Texts.move(ply.fenBefore, ply.uci));
        return move + (ply.isMistake() ? " wäre " + CoachSpeech.kind(ply.judgment) + "."
            : ply.uci.equals(ply.bestMove) ? " ist der beste Zug!" : " geht gut.");
    }

    private String told() {
        if (asked.isMistake()) return Explainer.comment(asked, asked.white == white);
        String idea = Strategy.idea(asked.fenBefore, asked.uci);
        String text = idea.isEmpty() ? "Damit verlierst du nichts." : "Der Zug " + idea + ".";
        if (asked.uci.equals(asked.bestMove) || asked.loss() < 0.3f) return text;
        return text + " Etwas genauer ist " + Texts.move(asked.fenBefore, asked.bestMove) + ".";
    }

    private void still() {
        board.position(fen);
        board.arrow(asked.uci, asked.isMistake() ? BoardView.RED : BoardView.GREEN);
        if (asked.isMistake() && asked.bestMove != null) board.arrow(asked.bestMove, BoardView.GREEN);
    }

    @Override
    protected void onDismissed() {
        narrator.stop();
        check.close();
    }
}
