package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import app.noam.extension.chesscom.Utils;

/** "Rate den Zug": the moments of your game that mattered, one guess each, then what you played and what was best. */
final class GuessScreen extends CoachUi {
    private static final int GOOD = 0xFF81B64C, BAD = 0xFFFA6A5E;

    private final CoachGame game;
    private final boolean white;
    private final List<CoachPly> moments;
    private Runnable closed;
    private BoardView board;
    private TextView task, verdict, words, more, speak, ask, next;
    private Narrator narrator;
    private BoardStage stage;
    /** Your guess, when it was not the best move. */
    private String tried;
    private boolean hit;
    private int index, right;
    private boolean guessed;
    private MoveCheck check;

    private GuessScreen(Activity activity, CoachGame game, boolean white, List<CoachPly> moments, Runnable closed) {
        super(activity);
        this.game = game;
        this.white = white;
        this.moments = moments;
        this.closed = closed;
    }

    static void show(Activity activity, CoachGame game, Runnable closed) {
        Boolean white = PatternMiner.sideOf(game, CoachSettings.username());
        List<CoachPly> moments = white == null ? null : Recap.questions(game, white);
        if (moments == null || moments.isEmpty()) {
            Utils.toast("In dieser Partie gibt es keine Stelle zum Raten.");
            return;
        }
        GuessScreen screen = new GuessScreen(activity, game, white, moments, closed);
        LinearLayout root = screen.page("");
        screen.build();
        screen.showFullScreen(root);
    }

    private void build() {
        check = new MoveCheck(activity);
        task = line(17, TEXT, false);
        board = addBoard();
        stage = new BoardStage(board, this::arrows);
        narrator = new Narrator(getContext(), stage);
        verdict = line(18, TEXT, true);
        words = line(16, TEXT, false);
        more = more();
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(16), 0, dp(16), dp(8));
        column.addView(more, params);
        LinearLayout tools = tools();
        speak = tool(tools, "Vorlesen", () -> {
            stage.of(moments.get(index));
            narrator.read(moments.get(index), tried, ExplainScreen.spoken(game, moments.get(index)));
        });
        tool(tools, "Drehen", board::flip);
        ask = tool(tools, "Warum nicht …?", () -> {
            narrator.stop();
            AskScreen.show(activity, moments.get(index).fenBefore, white);
        });
        next = button("", true, this::next);
        addButton(next);
        load();
    }

    private void load() {
        CoachPly ply = moments.get(index);
        guessed = false;
        BoardStage.know(game, ply.fenBefore);
        title("Rate den Zug " + (index + 1) + " von " + moments.size());
        task.setText("Zug " + (ply.index / 2 + 1) + ", du bist " + (white ? "Weiß" : "Schwarz")
            + ". Was spielst du? Manchmal reicht ein ruhiger Zug. Du hast einen Versuch.");
        verdict.setText("");
        words.setText("");
        more.setVisibility(View.GONE);
        speak.setVisibility(View.GONE);
        ask.setVisibility(View.GONE);
        next.setText("Weiß ich nicht");
        board.show(ply.fenBefore, white, uci -> promote(board, uci, this::guess));
        if (ply.index > 0) board.lastMove(game.plies.get(ply.index - 1).uci);
    }

    private void guess(String uci) {
        if (guessed) return;
        CoachPly ply = moments.get(index);
        guessed = true;
        String text = Texts.upper(Texts.move(ply.fenBefore, uci));
        if (Recap.right(ply, uci)) {
            found(uci, "Richtig! " + text + (uci.equals(ply.bestMove) ? " ist der beste Zug." : " ist genauso gut wie der beste Zug."));
            return;
        }
        String best = Texts.move(ply.fenBefore, ply.bestMove);
        if (ply.isMistake() && uci.equals(ply.uci)) {
            board.play(uci, () -> reveal(uci, false, text + " hast du auch in der Partie gespielt. Besser war " + best + "."));
            return;
        }
        // Not the move in the notes is not yet a bad one: Stockfish looks at it.
        int asked = index;
        verdict.setTextColor(TEXT);
        verdict.setText("Der Coach prüft deinen Zug …");
        next.setEnabled(false);
        board.play(uci, null);
        board.position(board.fen());
        board.lastMove(uci);
        check.ask(ply.fenBefore, uci, seen -> {
            if (!isShowing() || asked != index) return;
            if (seen == null ? !ply.isMistake() && Think.safe(ply.fenBefore, uci) : !seen.isMistake()) {
                found(uci, "Gut! " + text + " geht auch." + (seen != null && seen.loss() < 0.3f ? "" : " Am genauesten war " + best + "."));
                return;
            }
            String answer = seen == null || MoveCheck.answer(seen).isEmpty() ? "" : " " + MoveCheck.answer(seen);
            reveal(uci, false, text + " ist nicht gut." + answer + " Besser war " + best + ".");
        });
    }

    private void found(String uci, String text) {
        right++;
        CoachSettings.addGuessed();
        if (board.fen().equals(moments.get(index).fenBefore)) board.play(uci, () -> reveal(uci, true, text));
        else reveal(uci, true, text);
    }

    /** The position again: the best move in green, your guess or the game's move in red. */
    private void reveal(String uci, boolean hit, String text) {
        if (!isShowing()) return;
        CoachPly ply = moments.get(index);
        guessed = true;
        next.setEnabled(true);
        verdict.setTextColor(hit ? GOOD : BAD);
        verdict.setText(text);
        String played = "In der Partie: " + Texts.move(ply.fenBefore, ply.uci) + ". ";
        String why = Explainer.comment(ply, true);
        words.setText(played + Explainer.brief(why));
        more.setVisibility(Explainer.brief(why).length() < why.trim().length() ? View.VISIBLE : View.GONE);
        more.setOnClickListener(v -> {
            words.setText(played + why.trim());
            more.setVisibility(View.GONE);
        });
        speak.setVisibility(View.VISIBLE);
        ask.setVisibility(View.VISIBLE);
        next.setText(index + 1 < moments.size() ? "Weiter" : "Fertig");
        tried = uci;
        this.hit = hit;
        arrows();
        // Your guess and the better move, then what you played and what came of it.
        stage.of(ply);
        narrator.explain(ply, uci, CoachSpeech.spoken(text + (hit ? "" : " " + played + Explainer.brief(why))), CoachSettings.voice());
    }

    private void arrows() {
        CoachPly ply = moments.get(index);
        board.position(ply.fenBefore);
        if (!hit) board.arrow(tried == null ? ply.uci : tried, BoardView.RED);
        board.arrow(hit && tried != null ? tried : ply.bestMove, BoardView.GREEN);
    }

    private void next() {
        CoachPly ply = moments.get(index);
        narrator.stop();
        if (!guessed) {
            boolean played = ply.uci.equals(ply.bestMove);
            reveal(played ? ply.bestMove : null, played, played ? "In der Partie hast du ihn gefunden: "
                + Texts.move(ply.fenBefore, ply.uci) + "." : "Der beste Zug war " + Texts.move(ply.fenBefore, ply.bestMove) + ".");
            return;
        }
        if (++index < moments.size()) {
            load();
            return;
        }
        Practice.wentThrough(game);
        Utils.toast(right + " von " + moments.size() + " gefunden");
        dismiss();
    }

    @Override
    protected void onDismissed() {
        check.close();
        narrator.stop();
        Runnable run = closed;
        closed = null;
        if (run != null) run.run();
    }
}
