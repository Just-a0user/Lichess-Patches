package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.app.AlertDialog;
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
import app.noam.extension.chesscom.gamereview.BoardUtil;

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
    private TextView task, verdict, explanation, hint, solution, next, speak;
    private int index, right, tried;
    private boolean solved, hinted;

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
        explanation = text("", 15, SOFT);
        LinearLayout.LayoutParams textParams = wide();
        textParams.setMargins(dp(16), 0, dp(16), dp(12));
        column.addView(explanation, textParams);

        LinearLayout tools = new LinearLayout(getContext());
        hint = tool(tools, "Tipp", this::giveHint);
        solution = tool(tools, "Lösung", this::giveUp);
        speak = tool(tools, "Vorlesen", () -> CoachVoice.say(getContext(),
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

    private TextView tool(LinearLayout into, String label, Runnable click) {
        TextView view = button(label, false, click);
        view.setTextSize(14);
        view.setSingleLine(true);
        view.setPadding(dp(2), dp(12), dp(2), dp(12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dp(4), 0, dp(4), 0);
        into.addView(view, params);
        return view;
    }

    private void load() {
        Puzzle puzzle = puzzles.get(index);
        solved = hinted = false;
        title("Puzzle " + (index + 1) + " von " + puzzles.size());
        String side = puzzle.whiteToMove ? "Weiß" : "Schwarz";
        task.setText("Du bist " + side + ". Finde den besten Zug.");
        verdict.setText("");
        explanation.setText(puzzle.opponent == null ? "" : "Aus deiner Partie gegen " + puzzle.opponent
            + (puzzle.gameDate == null ? "" : " (" + puzzle.gameDate + ")"));
        finished(false);
        if (puzzle.setupFen != null && puzzle.setupUci != null) {
            // The opponent's move first, so it is clear what changed.
            board.show(puzzle.setupFen, puzzle.whiteToMove, null);
            handler.removeCallbacksAndMessages(null);
            handler.postDelayed(() -> board.play(puzzle.setupUci, this::ask), 400);
        } else {
            ask();
        }
    }

    /** Your move: from the position itself, with the opponent's last move marked. */
    private void ask() {
        Puzzle puzzle = puzzles.get(index);
        board.show(puzzle.fen, puzzle.whiteToMove, this::moved);
        if (puzzle.setupUci != null) board.lastMove(puzzle.setupUci);
    }

    private void moved(String uci) {
        char piece = BoardUtil.parseBoard(board.fen())[BoardUtil.square(uci, 0)];
        int row = BoardUtil.square(uci, 2) / 8;
        if (Character.toLowerCase(piece) != 'p' || row != 0 && row != 7) {
            answer(uci);
            return;
        }
        String[] names = {"Dame", "Turm", "Läufer", "Springer"};
        new AlertDialog.Builder(getContext(), android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Umwandeln in").setItems(names, (d, which) -> answer(uci + "qrbn".charAt(which)))
            .setOnCancelListener(d -> board.takeBack()).show();
    }

    private void answer(String uci) {
        Puzzle puzzle = puzzles.get(index);
        boolean correct = puzzle.solvedBy(uci);
        count(puzzle, correct && !hinted);
        if (correct) {
            solved = true;
            boolean same = uci.equals(puzzle.solutionUci);
            board.play(uci, () -> verdict(puzzle, true, same ? "Richtig!" : "Richtig! Genauso gut wie "
                + puzzle.solutionSan + "."));
            return;
        }
        String san = PatternMiner.san(puzzle.fen, uci);
        String text = uci.equals(puzzle.playedUci) ? san + " war dein Zug in der Partie. Such einen besseren."
            : san + " ist nicht der beste Zug. Versuch es noch mal.";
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
        board.hint(puzzles.get(index).solutionUci);
    }

    private void giveUp() {
        Puzzle puzzle = puzzles.get(index);
        handler.removeCallbacksAndMessages(null);
        count(puzzle, false);
        ask();
        verdict(puzzle, false, "Lösung: " + puzzle.solutionSan);
    }

    /** Only the first answer counts, as on chess.com's screen. */
    private void count(Puzzle puzzle, boolean correct) {
        if (!answered.add(puzzle.key)) return;
        tried++;
        if (correct) right++;
        CoachSettings.answered(puzzle.key, correct);
    }

    private void verdict(Puzzle puzzle, boolean correct, String text) {
        verdict.setTextColor(correct ? GOOD : BAD);
        verdict.setText(text);
        StringBuilder more = new StringBuilder(puzzle.explanation == null ? "" : puzzle.explanation);
        int days = CoachSettings.repetition().daysLeft(puzzle.key, CoachSettings.today());
        if (days > 0) more.append("\n\nKommt ").append(days == 1 ? "morgen" : "in " + days + " Tagen").append(" wieder.");
        explanation.setText(more.toString().trim());
        // The position again, with your move in red and the best one in green.
        board.show(puzzle.fen, puzzle.whiteToMove, null);
        String played = puzzle.playedUci;
        if (played != null) board.arrow(played, BoardView.RED);
        board.arrow(puzzle.solutionUci, BoardView.GREEN);
        finished(true);
        if (CoachSettings.voice() && CoachSettings.voiceExplains(puzzle.judgment)) {
            CoachVoice.say(getContext(), CoachSpeech.afterPuzzle(puzzle, correct));
        }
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
