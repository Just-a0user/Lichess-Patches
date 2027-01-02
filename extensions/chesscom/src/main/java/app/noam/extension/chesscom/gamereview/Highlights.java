package app.noam.extension.chesscom.gamereview;

import android.content.Context;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.lichesspuzzle.San;
import app.noam.extension.chesscom.patternmemory.CoachGame;
import app.noam.extension.chesscom.patternmemory.CoachPly;
import app.noam.extension.chesscom.patternmemory.CoachSettings;
import app.noam.extension.chesscom.patternmemory.CoachStore;
import app.noam.extension.chesscom.patternmemory.FenReplay;
import app.noam.extension.chesscom.patternmemory.HeatGuard;
import app.noam.extension.chesscom.patternmemory.Marks;
import app.noam.extension.chesscom.stockfish.Engine;
import app.noam.extension.chesscom.stockfish.EngineTest;
import app.noam.extension.chesscom.stockfish.NetEngine;

/**
 * Finds Brilliant, Great and Tricky moves in games that are analysed already, by the rules of Game Review. The
 * analysis is used as it is: only the few moves that could be one get a short second look. Also turns the coach's
 * analysis into what Game Review needs, so the same game is not analysed twice.
 */
public final class Highlights {
    /** The quick look that rules most moves out, and the one that counts. */
    private static final int QUICK = 8, DEPTH = 13;
    /** In expected points: a second-best move this close at the quick look stays close. */
    private static final double CLOSE = 0.07;
    private static final int MOST_ENGINES = 3, SAVE_EVERY = 20;
    private static final int WAIT_MS = 200;
    /** Shallower analyses of the coach are not good enough for Game Review. */
    private static final int REVIEW_DEPTH = 12;
    /** A review asked for at more than Standard is searched anew. */
    private static final long REVIEW_NODES = 300_000;

    private static final AtomicBoolean RUNNING = new AtomicBoolean();

    private Highlights() {}

    public interface Control {
        /** How many of the games are through; called on the thread that started it. */
        void progress(int done, int games);

        boolean cancelled();

        default HeatGuard.Mode mode() {
            return HeatGuard.Mode.FULL;
        }
    }

    /** The games that were not looked through yet. */
    public static List<CoachGame> waiting(Context context, List<CoachGame> games) {
        List<CoachGame> open = new ArrayList<>();
        for (CoachGame game : games) if (!Marks.has(context, CoachStore.key(game))) open.add(game);
        return open;
    }

    /** Looks through the games that were not yet, one engine per game. False when it could not or runs already. */
    public static boolean find(Context context, List<CoachGame> games, boolean background, Control control) {
        List<CoachGame> open = waiting(context, games);
        if (open.isEmpty()) return true;
        if (!CoachAnalyzer.engineAvailable() || !RUNNING.compareAndSet(false, true)) return false;
        try {
            ConcurrentLinkedQueue<CoachGame> queue = new ConcurrentLinkedQueue<>(open);
            AtomicInteger done = new AtomicInteger(), started = new AtomicInteger();
            // 0 goes on, 1 waits, 2 ends.
            AtomicInteger state = new AtomicInteger(state(control));
            boolean phone = Features.stockfishPatched();
            int engines = !phone ? 1 : Math.max(1, Math.min(Math.min(MOST_ENGINES, open.size()), EngineTest.autoEngines(background)));
            List<Thread> workers = new ArrayList<>();
            for (int i = 0; i < engines && state.get() < 2; i++) {
                Thread worker = new Thread(() -> {
                    Engine engine = phone ? new Engine(1, 16, background) : new NetEngine();
                    try {
                        if (!engine.start(context)) return;
                        started.incrementAndGet();
                        while (state.get() < 2) {
                            if (state.get() == 1) {
                                Thread.sleep(WAIT_MS);
                                continue;
                            }
                            CoachGame game = queue.poll();
                            if (game == null) return;
                            String[] marks;
                            try {
                                marks = marks(context, game, engine, state);
                            } catch (RuntimeException e) {
                                // An odd game has none, and is not tried every time.
                                Utils.logError("A game's special moves were not found", e);
                                marks = new String[0];
                            }
                            if (state.get() == 2 || !engine.ready()) return;
                            Marks.put(context, CoachStore.key(game), marks);
                            if (done.incrementAndGet() % SAVE_EVERY == 0) Marks.save(context);
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        engine.quit();
                    }
                }, "coach-marks");
                worker.start();
                workers.add(worker);
            }
            int told = 0;
            boolean alive = true;
            while (alive) {
                alive = false;
                for (Thread worker : workers) {
                    worker.join(WAIT_MS);
                    alive |= worker.isAlive();
                }
                if (state.get() < 2) state.set(state(control));
                if (done.get() != told) control.progress(told = done.get(), open.size());
            }
            if (told > 0) Marks.save(context);
            return started.get() > 0;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            RUNNING.set(false);
        }
    }

    private static int state(Control control) {
        if (control.cancelled()) return 2;
        // Nothing is worked out while a game against a person is on screen.
        if (GameReview.isLiveMatch(Utils.topActivity())) return 1;
        HeatGuard.Mode mode = control.mode();
        return control.cancelled() ? 2 : mode == HeatGuard.Mode.PAUSE ? 1 : 0;
    }

    /** The mark of every move of a game; the special ones are what counts. */
    static String[] marks(Context context, CoachGame game, Engine engine, AtomicInteger state) {
        int total = game.plies.size();
        String[] fens = fens(game), lans = new String[total];
        if (fens == null) return new String[0];
        for (int i = 0; i < total; i++) lans[i] = game.plies.get(i).uci;
        char[][] boards = new char[total + 1][];
        for (int i = 0; i <= total; i++) boards[i] = BoardUtil.parseBoard(fens[i]);
        int book = 0;
        try {
            OpeningBook.Match opening = OpeningBook.lookup(FenReplay.START, Arrays.asList(lans).subList(0, Math.min(total, 40)));
            if (opening != null) book = opening.bookPlies;
        } catch (Throwable t) {
            Utils.logError("The opening book did not answer", t);
        }
        Engine.Result[] results = results(game, fens);
        seconds(engine, results, fens, lans, boards, book, state);
        if (state != null && state.get() == 2) return new String[0];
        ReviewData data = LocalAnalysisFlow.scored(results, fens, lans, boards, false);
        try (LocalAnalysisFlow.Offers offers = new LocalAnalysisFlow.Offers(context, engine)) {
            return LocalAnalysisFlow.marks(data, fens, boards, lans, book, false, true, offers);
        }
    }

    /** The positions before every move and after the last one; null when the game cannot be replayed. */
    private static String[] fens(CoachGame game) {
        int total = game.plies.size();
        if (total == 0) return null;
        String[] fens = new String[total + 1];
        for (int i = 0; i < total; i++) fens[i] = game.plies.get(i).fenBefore;
        CoachPly last = game.plies.get(total - 1);
        fens[total] = MoveMarks.after(last.fenBefore, last.uci);
        return fens[total] == null ? null : fens;
    }

    /** The coach's analysis as the engine gave it, one result per position. */
    static Engine.Result[] results(CoachGame game, String[] fens) {
        int total = game.plies.size();
        Engine.Result[] results = new Engine.Result[total + 1];
        for (int i = 0; i <= total; i++) {
            CoachPly ply = i < total ? game.plies.get(i) : null, before = i > 0 ? game.plies.get(i - 1) : null;
            float score = ply != null ? ply.scoreBefore : before.scoreAfter;
            boolean over = ply == null && San.legal(fens[i]).isEmpty();
            int mate = over || Math.abs(score) < LichessMath.MATE_THRESHOLD ? 0
                : Math.round(score > 0 ? Engine.MATE_SCORE - score : -Engine.MATE_SCORE - score);
            List<String> line = before == null ? new ArrayList<>() : new ArrayList<>(before.lineAfter);
            String best = ply != null ? ply.bestMove : line.isEmpty() ? null : line.get(0);
            if (best != null && (line.isEmpty() || !best.equals(line.get(0)))) line = new ArrayList<>(Collections.singletonList(best));
            results[i] = new Engine.Result(best == null || over ? new ArrayList<>() : new ArrayList<>(Collections.singletonList(best)),
                score, mate, game.depth, over, line, new ArrayList<>(), new float[]{score}, 0);
        }
        return results;
    }

    /** Adds the second-best move where a Great, Brilliant or Tricky mark hangs on it. */
    static void seconds(Engine engine, Engine.Result[] results, String[] fens, String[] lans, char[][] boards, int book,
                        AtomicInteger state) {
        for (int i = book; i < results.length; i++) {
            if (state != null && state.get() == 2) return;
            Engine.Result known = results[i];
            if (known.over || known.moves.isEmpty()) continue;
            boolean white = !fens[i].contains(" b ");
            String best = known.moves.get(0);
            boolean offer = i < lans.length && BoardUtil.isSacrifice(boards[i], white, lans[i]);
            // Great: you found the best move. Tricky: the move before was not the best, and this is the reply.
            boolean great = i < lans.length && best.equals(lans[i]);
            boolean tricky = i > book && !results[i - 1].moves.isEmpty() && !results[i - 1].moves.get(0).equals(lans[i - 1]);
            if (!offer && !great && !tricky || San.legal(fens[i]).size() < 2) continue;
            double mover = expected(known.score, white);
            if (!offer && (mover > 0.97 || mover < 0.05)) continue;
            if (!offer) {
                Engine.Result quick = engine.analyse(fens[i], QUICK, 2, null);
                if (quick.lineScores.length < 2 || expected(quick.lineScores[0], white) - expected(quick.lineScores[1], white) < CLOSE) continue;
            }
            Engine.Result two = engine.analyse(fens[i], DEPTH, 2, null);
            int other = -1;
            for (int k = 0; k < two.moves.size() && k < two.lineScores.length && other < 0; k++) {
                if (!two.moves.get(k).equals(best)) other = k;
            }
            if (other < 0) continue;
            String second = two.moves.get(other);
            List<String> line = other == 1 && !two.secondPv.isEmpty() ? two.secondPv : other == 0 && !two.pv.isEmpty() ? two.pv
                : new ArrayList<>(Collections.singletonList(second));
            results[i] = new Engine.Result(new ArrayList<>(Arrays.asList(best, second)), known.score, known.mate, known.depth, false,
                known.pv, line, new float[]{known.score, two.lineScores[other]}, known.nodes);
        }
    }

    private static double expected(float score, boolean white) {
        double chance = Math.abs(score) >= LichessMath.MATE_THRESHOLD ? score > 0 ? 1 : 0 : LichessMath.winPercent(score, 0) / 100.0;
        return white ? chance : 1 - chance;
    }

    /**
     * What Game Review needs for a game the coach has analysed or imported already, or null when it does not know
     * it well enough. {@code moves} are in UCI, from the normal starting position.
     */
    static Engine.Result[] known(Context context, List<String> moves, String[] fens, String[] lans, char[][] boards, int book,
                                 long nodes, boolean remote) {
        if (nodes > REVIEW_NODES || !Features.patternMemoryPatched() || moves.isEmpty() || fens[0] == null
            || !BoardUtil.placement(fens[0]).equals(BoardUtil.placement(FenReplay.START)) || !fens[0].contains(" w ")) return null;
        CoachGame game = null;
        for (CoachGame one : CoachStore.load(context)) {
            if (one.depth >= Math.max(REVIEW_DEPTH, game == null ? 0 : game.depth + 1) && same(one, moves)) game = one;
        }
        if (game == null) return null;
        String[] own = fens(game);
        if (own == null) return null;
        Engine.Result[] results = results(game, own);
        if (!GameReview.greatMoves()) return results;
        Engine engine = remote ? new NetEngine() : new Engine(0, 0);
        try {
            if (engine.start(context)) seconds(engine, results, own, lans, boards, book, null);
        } finally {
            engine.quit();
        }
        Utils.log("The review uses the coach's analysis of this game, depth " + game.depth);
        return results;
    }

    private static boolean same(CoachGame game, List<String> moves) {
        if (game.plies.size() != moves.size()) return false;
        for (int i = moves.size() - 1; i >= 0; i--) if (!moves.get(i).equals(game.plies.get(i).uci)) return false;
        return true;
    }
}
