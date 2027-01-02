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
 * as good as the engine's. The first answer counts: a wrong one comes back later, see {@link Repetition}.
 */
final class PuzzleScreen extends CoachUi {
    private static final int GOOD = 0xFF81B64C, BAD = 0xFFFA6A5E;

    private final List<Puzzle> puzzles;
    /** Asks what is going on before every move, and does not say what there is to find. */
    private boolean think;
    private Think.Kind picked;
    private LinearLayout kinds;
    private MoveCheck check;
    private Runnable closed;
    /** The puzzles whose first answer in this session has been counted. */
    private final Set<String> answered = new HashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BoardView board;
    private Narrator narrator;
    private BoardStage stage;
    private TextView task, verdict, explanation, more, hint, solution, next, speak, why, keep;
    private LinearLayout after;
    private int index, right, tried, inRow;
    /** The tips shown for this puzzle; the first one gives no more than the idea and still counts as solved. */
    private int hints;
    private boolean solved;
    /** Counts up whenever the position starts anew: an answer of Stockfish for an older one is dropped. */
    private int turn;
    /** Wrong at the first try, to go over once more at the end. */
    private final List<Puzzle> wrong = new ArrayList<>();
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

    /** Today's mix: nothing says which kind of puzzle comes next. */
    static void today(Activity activity, List<Puzzle> puzzles, Runnable closed) {
        if (activity == null || puzzles.isEmpty()) return;
        PuzzleScreen screen = new PuzzleScreen(activity, puzzles, closed);
        screen.think = true;
        screen.build();
    }

    private void build() {
        LinearLayout root = page("");
        check = new MoveCheck(activity);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        task = text("", 17, TEXT);
        LinearLayout.LayoutParams taskParams = wide();
        taskParams.setMargins(dp(16), 0, dp(16), dp(12));
        column.addView(task, taskParams);
        board = new BoardView(getContext());
        stage = new BoardStage(board, this::still);
        narrator = new Narrator(getContext(), stage);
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

        kinds = new LinearLayout(getContext());
        kinds.setOrientation(LinearLayout.VERTICAL);
        for (Think.Kind kind : Think.Kind.values()) {
            LinearLayout.LayoutParams kindParams = wide();
            kindParams.setMargins(0, dp(3), 0, dp(3));
            kinds.addView(button(kind.label, false, () -> pick(kind)), kindParams);
        }
        LinearLayout.LayoutParams kindsParams = wide();
        kindsParams.setMargins(dp(12), 0, dp(12), dp(4));
        column.addView(kinds, kindsParams);

        LinearLayout tools = new LinearLayout(getContext());
        hint = tool(tools, "Tipp", this::giveHint);
        solution = tool(tools, "Lösung zeigen", this::giveUp);
        speak = tool(tools, "Vorlesen", () -> {
            CoachPly told = told(current());
            narrator.read(told, null, CoachSpeech.afterPuzzle(current(), solved));
        });
        tool(tools, "Drehen", board::flip);
        why = tool(tools, "Warum nicht …?", () -> {
            narrator.stop();
            AskScreen.show(activity, current().fen, current().yourWhite());
        });
        LinearLayout.LayoutParams toolParams = wide();
        toolParams.setMargins(dp(12), 0, dp(12), dp(4));
        column.addView(tools, toolParams);
        after = new LinearLayout(getContext());
        tool(after, "Noch mal", this::again);
        keep = tool(after, "Merken", () -> KeptScreen.toggle(keep, Practice.position(current()), current().fen, title(current())));
        tool(after, "Teilen", () -> Sharing.show(activity, title(current()), current().fen, null));
        column.addView(after, new LinearLayout.LayoutParams(toolParams));
        next = button("Weiter", true, this::next);
        addButton(next);
        load();
        showFullScreen(root);
    }

    private Puzzle current() {
        return puzzles.get(index);
    }

    private static String title(Puzzle puzzle) {
        if (puzzle.extra) return "Puzzle von Lichess";
        return (puzzle.opponent == null ? "Zug " : "Gegen " + puzzle.opponent + ", Zug ") + (puzzle.ply / 2 + 1);
    }

    /** The puzzle from the start, for practice: its answer has been counted. */
    private void again() {
        narrator.stop();
        load();
    }

    /** A threat is the opponent's move and a mate in two needs its number, so those two say what they are. */
    private boolean thinks() {
        return think && !current().threat && current().mate != 2;
    }

    private void pick(Think.Kind kind) {
        picked = kind;
        kinds.setVisibility(View.GONE);
        tools(false);
        verdict.setText(kind.label + ". Und jetzt dein Zug.");
        ask();
    }

    private void load() {
        turn++;
        Puzzle puzzle = puzzles.get(index);
        BoardStage.know(puzzle.game, puzzle.fen);
        solved = false;
        hints = 0;
        second = defence = null;
        picked = null;
        more.setVisibility(View.GONE);
        title("Puzzle " + (index + 1) + " von " + puzzles.size());
        String side = puzzle.yourWhite() ? "Weiß" : "Schwarz";
        task.setText(puzzle.threat ? "Du bist " + side + " und hast " + puzzle.playedText
            + " gespielt. Was macht jetzt dein Gegner? Spiel seinen besten Zug."
            : thinks() ? "Du bist " + side + " und am Zug. Was ist hier los?"
            : puzzle.mate > 0 ? "Du bist " + side + ". Setz " + (puzzle.mate == 1 ? "in einem Zug" : "in zwei Zügen") + " matt."
            : "Du bist " + side + ". Finde den besten Zug.");
        verdict.setText("");
        explanation.setText(thinks() && CoachSettings.think() ? Think.ROUTINE : puzzle.extra ? "Ein leichtes Puzzle von Lichess." : puzzle.opponent == null ? "" : "Aus deiner Partie gegen " + puzzle.opponent
            + (puzzle.gameDate == null ? "" : " (" + Texts.date(puzzle.gameDate) + ")")
            + (puzzle.times > 1 ? ". Hier hast du schon in " + puzzle.times + " Partien falsch gespielt." : ""));
        finished(false);
        boolean first = thinks() && CoachSettings.think() && !answered.contains(puzzle.key);
        kinds.setVisibility(first ? View.VISIBLE : View.GONE);
        if (first) tools(true);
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
            showHints();
            return;
        }
        boolean waits = kinds.getVisibility() == View.VISIBLE;
        board.show(puzzle.fen, puzzle.yourWhite(), waits ? null : this::moved);
        if (puzzle.setupUci != null) board.lastMove(puzzle.setupUci);
        showHints();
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
        String san = Texts.upper(Texts.move(puzzle.fen, uci));
        if (puzzle.solvedBy(uci)) {
            solve(puzzle, uci, uci.equals(puzzle.solutionUci) || puzzle.calm ? "" : " Genauso gut wie " + puzzle.solutionText + ".");
            return;
        }
        if (uci.equals(puzzle.playedUci)) {
            count(puzzle, false);
            wrong(puzzle, uci, san + " war dein Zug in der Partie. Such einen besseren.");
            return;
        }
        // A move the notes do not know is not wrong yet: Stockfish looks at it.
        verdict.setTextColor(TEXT);
        verdict.setText("Der Coach prüft deinen Zug …");
        // A tip for a move that is being judged would only get lost.
        tools(true);
        int mine = ++turn;
        board.play(uci, null);
        board.position(board.fen());
        board.lastMove(uci);
        check.ask(puzzle.fen, uci, seen -> {
            if (!isShowing() || mine != turn) return;
            tools(false);
            if (seen == null ? puzzle.calm && Think.safe(puzzle.fen, uci) : !seen.isMistake() && (puzzle.calm || seen.loss() < 0.4f)) {
                solve(puzzle, uci, puzzle.calm ? " Ein sicherer Zug." : " Das geht genauso gut wie " + puzzle.solutionText + ".");
                return;
            }
            count(puzzle, false);
            String answer = seen == null || puzzle.threat || MoveCheck.answer(seen).isEmpty() ? "" : " " + MoveCheck.answer(seen);
            wrong(puzzle, uci, san + (puzzle.calm ? " ist nicht sicher." : " ist nicht der beste Zug.") + answer + " Versuch es noch mal.");
        });
    }

    private void solve(Puzzle puzzle, String uci, String more) {
        count(puzzle, hints == 0);
        solved = true;
        Runnable told = () -> verdict(puzzle, true, praise() + more);
        if (board.fen().equals(puzzle.fen)) board.play(uci, told);
        else told.run();
    }

    /** The first move of a mate in two is right when every answer runs into mate; the last one has to be mate. */
    private void mate(Puzzle puzzle, String uci) {
        String from = second != null ? second : puzzle.fen;
        if (Mates.inOne(from).contains(uci)) {
            count(puzzle, hints == 0);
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

    private String praise() {
        return inRow >= 3 ? "Richtig! " + inRow + " in Folge." : "Richtig!";
    }

    private void wrong(Puzzle puzzle, String uci, String text) {
        Haptics.answer(board, false);
        Runnable told = () -> {
            verdict.setTextColor(BAD);
            verdict.setText(text);
            handler.postDelayed(() -> {
                if (!solved && isShowing() && puzzles.get(index) == puzzle) ask();
            }, 700);
        };
        if (board.fen().equals(second != null ? second : puzzle.fen)) board.play(uci, told);
        else told.run();
    }

    /** First the idea, then the piece, then where it goes. */
    private void giveHint() {
        hints = Math.min(Hints.STEPS, hints + 1);
        verdict.setTextColor(TEXT);
        verdict.setText(current().calm && hints == 1 ? "Hier gibt es nichts zu gewinnen. Such einen sicheren Zug." : Hints.of(second != null ? second : current().fen, toFind(), hints, current().threat));
        showHints();
        hint.setText(hints == 1 ? "Welche Figur?" : "Wohin?");
        hint.setVisibility(hints < Hints.STEPS ? View.VISIBLE : View.GONE);
    }

    private String toFind() {
        return second != null ? Mates.inOne(second).get(0) : current().solutionUci;
    }

    /** The tips stay on the board after a wrong try. */
    private void showHints() {
        if (hints >= 2) board.hint(toFind());
        if (hints == Hints.STEPS) board.arrow(toFind(), BoardView.GREEN);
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
        else wrong.add(puzzle);
        inRow = correct ? inRow + 1 : 0;
        CoachSettings.answered(puzzle, correct);
    }

    private void verdict(Puzzle puzzle, boolean correct, String text) {
        if (correct) Haptics.answer(board, true);
        verdict.setTextColor(correct ? GOOD : BAD);
        verdict.setText(picked == null ? text : text + " " + Think.reply(Think.of(puzzle), picked));
        StringBuilder full = new StringBuilder();
        if (puzzle.explanation != null) full.append(puzzle.explanation);
        int days = CoachSettings.repetition().daysLeft(puzzle.key, CoachSettings.today());
        if (days > 0) full.append("\n\nKommt ").append(days == 1 ? "morgen" : "in " + days + " Tagen").append(" wieder.");
        shorten(explanation, more, full.toString());
        finished(true);
        boolean aloud = CoachSettings.voice() && CoachSettings.voiceExplains(puzzle.judgment);
        // A mate stays on the board.
        if (puzzle.mate > 0 && correct) {
            if (aloud) CoachVoice.say(getContext(), CoachSpeech.brief(puzzle, true));
            return;
        }
        still();
        narrator.explain(told(puzzle), null, CoachSpeech.brief(puzzle, correct), aloud);
    }

    /** The move the explanation tells about, for the board to play along. */
    private CoachPly told(Puzzle puzzle) {
        CoachPly ply = puzzle.source;
        if (ply == null) {
            String after = Repertoire.after(puzzle.fen, puzzle.solutionUci), reply = puzzle.mate == 2 && after != null ? Mates.defence(after) : null;
            ply = BoardStage.solution(puzzle.fen, puzzle.solutionUci,
                reply == null ? java.util.Collections.emptyList() : java.util.Collections.singletonList(reply));
        }
        stage.of(ply);
        return ply;
    }

    /** The position again, with your move in red and the best one in green. */
    private void still() {
        Puzzle puzzle = current();
        board.position(puzzle.fen);
        String played = puzzle.playedUci;
        if (played != null) board.arrow(played, BoardView.RED);
        board.arrow(puzzle.solutionUci, BoardView.GREEN);
    }

    /** While you say what is going on, only skipping makes sense. */
    private void tools(boolean asking) {
        hint.setVisibility(asking || hints >= Hints.STEPS ? View.GONE : View.VISIBLE);
        solution.setVisibility(asking ? View.GONE : View.VISIBLE);
    }

    private void finished(boolean done) {
        if (done) kinds.setVisibility(View.GONE);
        keep.setVisibility(current().extra ? View.GONE : View.VISIBLE);
        hint.setVisibility(done ? View.GONE : View.VISIBLE);
        if (!done) hint.setText("Tipp");
        after.setVisibility(done ? View.VISIBLE : View.GONE);
        KeptScreen.label(keep, KeptScreen.kept(Practice.position(current())));
        solution.setVisibility(done ? View.GONE : View.VISIBLE);
        speak.setVisibility(done ? View.VISIBLE : View.GONE);
        why.setVisibility(done ? View.VISIBLE : View.GONE);
        next.setText(!done ? "Überspringen" : index + 1 < puzzles.size() ? "Weiter" : "Fertig");
    }

    private void next() {
        handler.removeCallbacksAndMessages(null);
        narrator.stop();
        if (index + 1 < puzzles.size()) {
            index++;
            load();
            return;
        }
        if (!wrong.isEmpty()) {
            summary();
            return;
        }
        if (tried > 0) Utils.toast(right + " von " + tried + " auf Anhieb gelöst");
        dismiss();
    }

    /** The end of a session with mistakes: they can be gone over right away, which does not count again. */
    private void summary() {
        column.removeAllViews();
        title("Geschafft");
        LinearLayout card = card();
        boolean back = false;
        for (Puzzle puzzle : wrong) back |= !puzzle.calm && !puzzle.extra;
        row(card, right + " von " + tried + " auf Anhieb gelöst", back ? "Die falschen aus deinen Partien kommen morgen wieder." : "", null);
        for (Puzzle puzzle : wrong) {
            divider(card);
            row(card, title(puzzle), "Richtig war " + puzzle.solutionText, null);
        }
        addButton(button("Falsche noch mal (" + wrong.size() + ")", true, () -> {
            PuzzleScreen again = new PuzzleScreen(activity, wrong, closed);
            for (Puzzle puzzle : wrong) again.answered.add(puzzle.key);
            closed = null;
            again.build();
            dismiss();
        }));
        addButton(button("Fertig", false, this::dismiss));
    }

    @Override
    protected void onDismissed() {
        handler.removeCallbacksAndMessages(null);
        narrator.stop();
        check.close();
        Runnable run = closed;
        closed = null;
        if (run != null) run.run();
    }
}
