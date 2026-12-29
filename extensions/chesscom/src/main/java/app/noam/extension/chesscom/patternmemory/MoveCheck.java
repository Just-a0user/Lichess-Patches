package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachBridge;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.lichesspuzzle.San;
import app.noam.extension.chesscom.stockfish.Engine;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * What Stockfish thinks of a move you try on one of the coach's boards, told like a move of a finished game. The
 * engine starts with the first question and ends with the page.
 */
final class MoveCheck {
    private static final int DEPTH = 14;

    private final Activity activity;
    private final Handler handler = new Handler(Looper.getMainLooper());
    /** The engine is only touched on this thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile Engine engine;
    private volatile boolean closed;
    /** The last position and its search: several moves are tried in the same one. */
    private String lastFen;
    private Engine.Result last;

    MoveCheck(Activity activity) {
        this.activity = activity;
    }

    /** {@code then} gets the move with its verdict on the main thread, or null when Stockfish has no answer. */
    void ask(String fen, String uci, Consumer<CoachPly> then) {
        if (closed || !Features.stockfishPatched() || GameReview.isLiveMatch(activity)) {
            handler.post(() -> then.accept(null));
            return;
        }
        worker.execute(() -> {
            CoachPly ply = null;
            try {
                ply = check(fen, uci);
            } catch (RuntimeException e) {
                Utils.logError("Stockfish could not judge the move", e);
            }
            CoachPly found = ply;
            handler.post(() -> {
                if (!closed) then.accept(found);
            });
        });
    }

    private CoachPly check(String fen, String uci) {
        String after = Repertoire.after(fen, uci);
        if (after == null || closed) return null;
        if (engine == null || !engine.ready()) {
            engine = new Engine(1, 32);
            if (!engine.start(activity.getApplicationContext())) engine = null;
        }
        if (engine == null) return null;
        engine.setStrength(0);
        if (!fen.equals(lastFen)) {
            last = engine.analyse(fen, DEPTH, 1, null);
            lastFen = fen;
        }
        if (last == null || !last.valid() || last.moves.isEmpty() || closed) {
            lastFen = null;
            return null;
        }
        boolean white = fen.contains(" w ");
        CoachPly ply = new CoachPly();
        ply.fenBefore = fen;
        ply.uci = uci;
        ply.white = white;
        ply.index = index(fen, white);
        ply.scoreBefore = last.score;
        ply.bestMove = last.moves.get(0);
        int mate = 0;
        if (San.legal(after).isEmpty()) {
            ply.scoreAfter = !San.checkmate(after) ? 0 : white ? Engine.MATE_SCORE : -Engine.MATE_SCORE;
        } else {
            Engine.Result answer = engine.analyse(after, DEPTH, 1, null);
            if (!answer.valid() || answer.moves.isEmpty()) return null;
            ply.scoreAfter = answer.score;
            mate = answer.mate;
            ply.lineAfter.addAll(answer.pv);
        }
        // Two searches never agree to the last centipawn: the engine's own move is right whatever they say.
        if (!uci.equals(ply.bestMove)) ply.judgment = CoachBridge.judgment(ply.scoreBefore, last.mate, ply.scoreAfter, mate, white);
        // Its line is what the explanation shows for the better move.
        ply.before = new CoachPly();
        ply.before.fenBefore = fen;
        ply.before.uci = "";
        ply.before.lineAfter.addAll(last.pv);
        return ply;
    }

    /** The half-move's number from the position itself. */
    private static int index(String fen, boolean white) {
        String[] fields = fen.split(" ");
        try {
            return Math.max(0, (Integer.parseInt(fields[5]) - 1) * 2 + (white ? 0 : 1));
        } catch (RuntimeException e) {
            return white ? 0 : 1;
        }
    }

    /** What the opponent does about a bad move: "Dein Gegner antwortet mit Dame h4 und gewinnt einen Turm." */
    static String answer(CoachPly ply) {
        String after = Repertoire.after(ply.fenBefore, ply.uci);
        if (after == null || ply.lineAfter.isEmpty()) return "";
        String reply = ply.lineAfter.get(0), idea = Strategy.idea(after, reply);
        // A quiet answer explains nothing.
        return !Strategy.forcing(idea) ? "" : "Dein Gegner antwortet mit " + Texts.dative(Texts.move(after, reply)) + ". Der Zug " + idea + ".";
    }

    void close() {
        if (closed) return;
        closed = true;
        handler.removeCallbacksAndMessages(null);
        Engine running = engine;
        if (running != null) running.stopSearch();
        worker.execute(() -> {
            if (engine != null) engine.quit();
        });
        worker.shutdown();
    }
}
