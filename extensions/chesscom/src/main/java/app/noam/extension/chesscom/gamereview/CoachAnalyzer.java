package app.noam.extension.chesscom.gamereview;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.os.BatteryManager;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.lichesspuzzle.San;
import app.noam.extension.chesscom.patternmemory.Accuracies;
import app.noam.extension.chesscom.patternmemory.CoachGame;
import app.noam.extension.chesscom.patternmemory.CoachPly;
import app.noam.extension.chesscom.patternmemory.CoachSettings;
import app.noam.extension.chesscom.patternmemory.CoachStore;
import app.noam.extension.chesscom.patternmemory.FenReplay;
import app.noam.extension.chesscom.patternmemory.GameFetcher;
import app.noam.extension.chesscom.stockfish.BridgeSettings;
import app.noam.extension.chesscom.stockfish.Engine;
import app.noam.extension.chesscom.stockfish.NetEngine;

/**
 * Analyses finished games the Pattern Memory Coach has not seen, with Stockfish on the phone or on
 * the computer, and keeps the result. Finished games only: it refuses to start while a game against
 * a person is on screen, and it is started from the coach's own screen, never by a game.
 */
public final class CoachAnalyzer {
    /** How much of the engine's line after a move is kept. */
    private static final int LINE_MOVES = 8;

    private CoachAnalyzer() {}

    public interface Listener {
        /** Position {@code ply} of {@code plies} in game {@code game} of {@code games}, all counted from 1. */
        void progress(int game, int games, int ply, int plies);

        boolean cancelled();

        /**
         * Called before every search, with nothing running. It may wait or change the engine's threads;
         * false stops the analysis, and then {@link #cancelled()} must be true.
         */
        default boolean ready(Engine engine) {
            return true;
        }
    }

    /** How to analyse: the coach's settings, or the overnight ones. */
    public static final class Plan {
        public int depth = CoachSettings.depth();
        public int engine = CoachSettings.engine();
        /** 0 sizes them for the phone. */
        public int threads = CoachSettings.threads();
    }

    /** Lines looked at to find moves as good as the engine's own, where a mistake was made. */
    private static final int ALTERNATIVE_LINES = 3;

    public static final class Outcome {
        public int analysed;
        /** Why it stopped before the end, or null. */
        public String problem;
    }

    /** Whether any Stockfish is set up that the coach could use. */
    public static boolean engineAvailable() {
        return Features.stockfishPatched() || computerReady();
    }

    private static boolean computerReady() {
        return GameReview.computerReview() && BridgeSettings.configured();
    }

    /**
     * Why the automatic analysis should wait right now (metered network, not charging, as the
     * settings ask), or null when it can go ahead.
     */
    public static String waitReason(Context context) {
        if (CoachSettings.wifiOnly()) {
            ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null || manager.isActiveNetworkMetered()) return "Du bist nicht im WLAN.";
        }
        if (CoachSettings.chargingOnly()) {
            Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int status = battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            if (status != BatteryManager.BATTERY_STATUS_CHARGING && status != BatteryManager.BATTERY_STATUS_FULL) {
                return "Das Handy lädt nicht.";
            }
        }
        return null;
    }

    /** Analyses the games one after the other and keeps each as soon as it is done. */
    public static Outcome analyse(Context context, List<GameFetcher.Raw> raws, Listener listener) {
        return analyse(context, raws, new Plan(), listener);
    }

    public static Outcome analyse(Context context, List<GameFetcher.Raw> raws, Plan plan, Listener listener) {
        Outcome outcome = new Outcome();
        if (raws.isEmpty()) return outcome;
        Engine engine = start(context, plan);
        if (engine == null) {
            outcome.problem = "Stockfish ließ sich nicht starten. Prüf in den Coach-Einstellungen, welche Engine gewählt ist.";
            return outcome;
        }
        try {
            double scale = CoachSettings.sensitivity();
            for (int g = 0; g < raws.size(); g++) {
                if (listener.cancelled()) break;
                // Fair-play gate: nothing is analysed while a game against a person is on screen.
                if (GameReview.isLiveMatch(Utils.topActivity())) {
                    outcome.problem = "Eine Live-Partie läuft. Die Analyse wartet, bis sie vorbei ist.";
                    break;
                }
                CoachGame game = analyseGame(engine, raws.get(g), plan.depth, scale, g + 1, raws.size(), listener);
                if (game == null) {
                    if (listener.cancelled()) break;
                    outcome.problem = "Stockfish hat aufgehört zu antworten.";
                    break;
                }
                List<CoachGame> one = new ArrayList<>();
                one.add(game);
                CoachStore.add(context, one);
                Accuracies.record(game);
                outcome.analysed++;
            }
        } finally {
            engine.quit();
        }
        return outcome;
    }

    /** The computer or the phone, as the settings ask; the other one when the first does not answer. */
    private static Engine start(Context context, Plan plan) {
        int source = plan.engine;
        if (source != CoachSettings.ENGINE_PHONE && computerReady()) {
            Engine computer = new NetEngine();
            if (computer.start(context)) return computer;
            computer.quit();
            if (source == CoachSettings.ENGINE_COMPUTER) return null;
        }
        if (source != CoachSettings.ENGINE_COMPUTER && Features.stockfishPatched()) {
            Engine phone = new Engine(plan.threads, CoachSettings.hashMb());
            if (phone.start(context)) return phone;
            phone.quit();
        }
        return null;
    }

    /** One search per position, so the evaluation after a move is the one before the next. Null when the engine failed. */
    private static CoachGame analyseGame(Engine engine, GameFetcher.Raw raw, int depth, double scale, int number,
                                         int total, Listener listener) {
        List<String> moves = raw.uci;
        int n = moves.size();
        // A null move makes the replay add the position after the last move and stop.
        List<String> padded = new ArrayList<>(moves);
        padded.add(null);
        List<String> fens = FenReplay.fens(null, padded);
        if (fens.size() != n + 1) return null;

        float[] score = new float[n + 1];
        int[] mate = new int[n + 1];
        String[] best = new String[n + 1];
        @SuppressWarnings("unchecked")
        List<String>[] line = new List[n + 1];
        engine.newGame();
        for (int i = 0; i <= n; i++) {
            if (listener.cancelled() || !listener.ready(engine)) return null;
            listener.progress(number, total, i + 1, n + 1);
            String fen = fens.get(i);
            Engine.Result result = engine.analyseGame(FenReplay.START, moves.subList(0, i), fen, depth, 0, 1);
            if (!result.valid()) return null;
            if (result.moves.isEmpty()) {
                // No legal move: mated (the side to move lost) or stalemate.
                boolean whiteToMove = fen.contains(" w ");
                score[i] = San.checkmate(fen) ? (whiteToMove ? -Engine.MATE_SCORE : Engine.MATE_SCORE) : 0f;
                line[i] = new ArrayList<>();
                continue;
            }
            score[i] = result.score;
            mate[i] = result.mate;
            best[i] = result.moves.get(0);
            line[i] = result.pv;
        }

        CoachGame game = new CoachGame();
        game.white = raw.white;
        game.black = raw.black;
        game.date = raw.date;
        game.result = raw.result;
        game.end = raw.end;
        game.opening = raw.opening;
        game.link = raw.link;
        game.startFen = FenReplay.START;
        game.depth = depth;
        game.baseSeconds = raw.baseSeconds;
        game.incrementSeconds = raw.incrementSeconds;
        game.chesscomWhite = raw.chesscomWhite;
        game.chesscomBlack = raw.chesscomBlack;
        boolean clocks = raw.clocks.size() == n;
        // Only your own mistakes become puzzles; without a name it could be either side.
        String user = CoachSettings.username();
        boolean userWhite = user.equalsIgnoreCase(raw.white), userBlack = user.equalsIgnoreCase(raw.black);
        for (int i = 0; i < n; i++) {
            boolean white = i % 2 == 0;
            CoachPly ply = new CoachPly();
            ply.index = i;
            ply.uci = moves.get(i);
            ply.white = white;
            ply.fenBefore = fens.get(i);
            ply.scoreBefore = score[i];
            ply.scoreAfter = score[i + 1];
            ply.bestMove = best[i];
            // The engine's own choice is never a mistake, whatever two separate searches say.
            if (!ply.uci.equals(best[i])) {
                ply.judgment = LichessMath.judgment(score[i], mate[i], score[i + 1], mate[i + 1], white, scale);
            }
            if (clocks) ply.clock = raw.clocks.get(i);
            if (ply.isMistake() && best[i] != null && (white ? !userBlack || userWhite : !userWhite || userBlack)) {
                if (listener.cancelled() || !listener.ready(engine)) return null;
                Engine.Result lines = engine.analyseGame(FenReplay.START, moves.subList(0, i), fens.get(i), depth, 0,
                    ALTERNATIVE_LINES);
                if (!lines.valid()) return null;
                ply.alternatives.addAll(alternatives(lines, ply));
            }
            List<String> after = line[i + 1];
            for (int k = 0; after != null && k < after.size() && k < LINE_MOVES; k++) ply.lineAfter.add(after.get(k));
            game.plies.add(ply);
        }
        game.id = CoachStore.key(game);
        return game;
    }

    /** The other moves of a search with several lines that are as good as its best one. */
    private static List<String> alternatives(Engine.Result lines, CoachPly ply) {
        List<String> good = new ArrayList<>();
        // The moves only match the scores while the best move leads the best line.
        if (lines.moves.isEmpty() || lines.pv.isEmpty() || !lines.pv.get(0).equals(lines.moves.get(0))) return good;
        for (int k = 0; k < lines.moves.size() && k < lines.lineScores.length; k++) {
            String move = lines.moves.get(k);
            if (move.equals(ply.bestMove) || move.equals(ply.uci)) continue;
            if (LichessMath.asGood(lines.lineScores[0], lines.lineScores[k], ply.white)) good.add(move);
        }
        return good;
    }
}
