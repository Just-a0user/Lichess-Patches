package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.noam.extension.chesscom.Utils;

/**
 * Your mistakes as puzzles on a real board. Unlike chess.com's puzzle screen it takes every move that is
 * as good as the engine's. The first answer counts: a wrong one comes back after 1, 3 and 7 days.
 */
final class PuzzleScreen extends CoachUi {
    private static final int GOOD = 0xFF81B64C, BAD = 0xFFFA6A5E;

    private final List<Puzzle> puzzles;
    private Runnable closed;
    /** The puzzles whose first answer in this session has been counted. */
    private final Set<String> answered = new HashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BoardView board;
    private TextView task, verdict, explanation, more, hint, solution, next, speak;
    private int index, right, tried;
    private boolean solved, hinted;
    /** The position after the first move of a mate in two and its answer, with that answer; else null. */
    private String second, defence;

    private PuzzleScreen(Activity activity, List<Puzzle> puzzles, Runnable closed) {
        super(activity);
        this.puzzles = new ArrayList<>(puzzles);
        this.closed = closed;
    }

    static void show(Activity activity, List<Puzzle> puzzles, Runnable closed) {
        if (activity == null || puzzles.isEmpty()) return;
        new PuzzleScreen(activity, puzzles, closed).build();
    }

    private void build() {
        LinearLayout root = page("");
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        task = text("", 17, TEXT);
        LinearLayout.LayoutParams taskParams = wide();
        taskParams.setMargins(dp(16), 0, dp(16), dp(12));
        column.addView(task, taskParams);
        board = new BoardView(getContext());
        // On a wide screen the board must still leave room for the buttons.
        int width = getContext().getResources().getDisplayMetrics().widthPixels;
        int height = getContext().getResources().getDisplayMetrics().heightPixels;
        column.addView(board, new LinearLayout.LayoutParams(Math.min(width, height * 6 / 10),
            ViewGroup.LayoutParams.WRAP_CONTENT));

        verdict = text("", 18, TEXT);
        verdict.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams verdictParams = wide();
        verdictParams.setMargins(dp(16), dp(12), dp(16), dp(4));
        column.addView(verdict, verdictParams);
        explanation = text("", 16, TEXT);
        explanation.setLineSpacing(0, 1.15f);
        LinearLayout.LayoutParams textParams = wide();
        textParams.setMargins(dp(16), 0, dp(16), dp(10));
        column.addView(explanation, textParams);
        more = more();
        LinearLayout.LayoutParams moreParams = wide();
        moreParams.setMargins(dp(16), 0, dp(16), dp(8));
        column.addView(more, moreParams);

        LinearLayout tools = new LinearLayout(getContext());
        hint = tool(tools, "Tipp", this::giveHint);
        solution = tool(tools, "Lösung", this::giveUp);
        speak = tool(tools, "Vorlesen", () -> CoachVoice.read(getContext(),
            CoachSpeech.afterPuzzle(puzzles.get(index), solved)));
        tool(tools, "Drehen", board::flip);
        LinearLayout.LayoutParams toolParams = wide();
        toolParams.setMargins(dp(12), 0, dp(12), dp(4));
        column.addView(tools, toolParams);
        next = button("Weiter", true, this::next);
        addButton(next);
        load();
        showFullScreen(root);
    }

    private void load() {
        Puzzle puzzle = puzzles.get(index);
        solved = hinted = false;
        second = defence = null;
        more.setVisibility(View.GONE);
        title("Puzzle " + (index + 1) + " von " + puzzles.size());
        String side = puzzle.yourWhite() ? "Weiß" : "Schwarz";
        task.setText(puzzle.threat ? "Du bist " + side + " und hast " + puzzle.playedText
            + " gespielt. Was macht jetzt dein Gegner? Spiel seinen besten Zug."
            : puzzle.mate > 0 ? "Du bist " + side + ". Setz " + (puzzle.mate == 1 ? "in einem Zug" : "in zwei Zügen") + " matt."
            : "Du bist " + side + ". Finde den besten Zug.");
        verdict.setText("");
        explanation.setText(puzzle.opponent == null ? "" : "Aus deiner Partie gegen " + puzzle.opponent
            + (puzzle.gameDate == null ? "" : " (" + puzzle.gameDate + ")"));
        finished(false);
        if (puzzle.setupFen != null && puzzle.setupUci != null) {
            // The opponent's move first, so it is clear what changed.
            board.show(puzzle.setupFen, puzzle.yourWhite(), null);
            handler.removeCallbacksAndMessages(null);
            handler.postDelayed(() -> board.play(puzzle.setupUci, this::ask), 400);
        } else {
            ask();
        }
    }

    /** Your move: from the position itself, with the opponent's last move marked. */
    private void ask() {
        Puzzle puzzle = puzzles.get(index);
        if (second != null) {
            board.show(second, puzzle.yourWhite(), this::moved);
            board.lastMove(defence);
            return;
        }
        board.show(puzzle.fen, puzzle.yourWhite(), this::moved);
        if (puzzle.setupUci != null) board.lastMove(puzzle.setupUci);
    }

    private void moved(String uci) {
        promote(board, uci, this::answer);
    }

    private void answer(String uci) {
        Puzzle puzzle = puzzles.get(index);
        if (puzzle.mate > 0) {
            mate(puzzle, uci);
            return;
        }
        boolean correct = puzzle.solvedBy(uci);
        count(puzzle, correct && !hinted);
        if (correct) {
            solved = true;
            boolean same = uci.equals(puzzle.solutionUci);
            board.play(uci, () -> verdict(puzzle, true, same ? "Richtig!" : "Richtig! Genauso gut wie "
                + puzzle.solutionText + "."));
            return;
        }
        String san = Texts.upper(Texts.move(puzzle.fen, uci));
        wrong(puzzle, uci, uci.equals(puzzle.playedUci) ? san + " war dein Zug in der Partie. Such einen besseren."
            : san + " ist nicht der beste Zug. Versuch es noch mal.");
    }

    /** The first move of a mate in two is right when every answer runs into mate; the last one has to be mate. */
    private void mate(Puzzle puzzle, String uci) {
        String from = second != null ? second : puzzle.fen;
        if (Mates.inOne(from).contains(uci)) {
            count(puzzle, !hinted);
            solved = true;
            board.play(uci, () -> verdict(puzzle, true, "Matt! Richtig gelöst."));
        } else if (second == null && puzzle.mate == 2 && (puzzle.solvedBy(uci) || Mates.inTwo(from, uci))) {
            String after = Repertoire.after(from, uci), reply = Mates.defence(after);
            board.play(uci, () -> {
                verdict.setTextColor(GOOD);
                verdict.setText("Gut! Und jetzt das Matt.");
                handler.postDelayed(() -> board.play(reply, () -> {
                    second = Repertoire.after(after, reply);
                    defence = reply;
                    ask();
                }), 400);
            });
        } else {
            count(puzzle, false);
            wrong(puzzle, uci, Texts.upper(Texts.move(from, uci)) + (second == null && puzzle.mate == 2 ? " reicht nicht für ein Matt in zwei Zügen."
                : " ist kein Matt.") + " Versuch es noch mal.");
        }
    }

    private void wrong(Puzzle puzzle, String uci, String text) {
        board.play(uci, () -> {
            verdict.setTextColor(BAD);
            verdict.setText(text);
            handler.postDelayed(() -> {
                if (!solved && isShowing() && puzzles.get(index) == puzzle) ask();
            }, 700);
        });
    }

    private void giveHint() {
        hinted = true;
        board.hint(second != null ? Mates.inOne(second).get(0) : puzzles.get(index).solutionUci);
    }

    private void giveUp() {
        Puzzle puzzle = puzzles.get(index);
        handler.removeCallbacksAndMessages(null);
        count(puzzle, false);
        second = null;
        ask();
        verdict(puzzle, false, "Lösung: " + puzzle.solutionText);
    }

    /** Only the first answer counts, as on chess.com's screen. */
    private void count(Puzzle puzzle, boolean correct) {
        if (!answered.add(puzzle.key)) return;
        tried++;
        if (correct) right++;
        Practice.answered(puzzle);
        CoachSettings.answered(puzzle.key, correct);
    }

    private void verdict(Puzzle puzzle, boolean correct, String text) {
        verdict.setTextColor(correct ? GOOD : BAD);
        verdict.setText(text);
        StringBuilder full = new StringBuilder(puzzle.explanation == null ? "" : puzzle.explanation);
        int days = CoachSettings.repetition().daysLeft(puzzle.key, CoachSettings.today());
        if (days > 0) full.append("\n\nKommt ").append(days == 1 ? "morgen" : "in " + days + " Tagen").append(" wieder.");
        shorten(explanation, more, full.toString());
        finished(true);
        if (CoachSettings.voice() && CoachSettings.voiceExplains(puzzle.judgment)) {
            CoachVoice.say(getContext(), CoachSpeech.brief(puzzle, correct));
        }
        // A mate stays on the board.
        if (puzzle.mate > 0 && correct) return;
        // The position again, with your move in red and the best one in green.
        board.show(puzzle.fen, puzzle.yourWhite(), null);
        String played = puzzle.playedUci;
        if (played != null) board.arrow(played, BoardView.RED);
        board.arrow(puzzle.solutionUci, BoardView.GREEN);
    }

    private void finished(boolean done) {
        hint.setVisibility(done ? View.GONE : View.VISIBLE);
        solution.setVisibility(done ? View.GONE : View.VISIBLE);
        speak.setVisibility(done ? View.VISIBLE : View.GONE);
        next.setText(!done ? "Überspringen" : index + 1 < puzzles.size() ? "Weiter" : "Fertig");
    }

    private void next() {
        handler.removeCallbacksAndMessages(null);
        CoachVoice.stop();
        if (index + 1 < puzzles.size()) {
            index++;
            load();
            return;
        }
        if (tried > 0) {
            Utils.toast(right + " von " + tried + " auf Anhieb gelöst");
        }
        dismiss();
    }

    @Override
    protected void onDismissed() {
        handler.removeCallbacksAndMessages(null);
        CoachVoice.stop();
        Runnable run = closed;
        closed = null;
        if (run != null) run.run();
    }
}
