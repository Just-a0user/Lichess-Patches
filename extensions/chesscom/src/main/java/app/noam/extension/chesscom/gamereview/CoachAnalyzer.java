package app.noam.extension.chesscom.gamereview;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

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
import app.noam.extension.chesscom.patternmemory.HeatGuard;
import app.noam.extension.chesscom.stockfish.BridgeSettings;
import app.noam.extension.chesscom.stockfish.Cores;
import app.noam.extension.chesscom.stockfish.Engine;
import app.noam.extension.chesscom.stockfish.EnginePool;
import app.noam.extension.chesscom.stockfish.EngineSetup;
import app.noam.extension.chesscom.stockfish.EngineTest;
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

    /** Every method is called on the thread that started the analysis. */
    public interface Listener {
        /** Position {@code ply} of {@code plies} in game {@code game} of {@code games}, all counted from 1. */
        void progress(int game, int games, int ply, int plies);

        boolean cancelled();

        /**
         * How hard to work, asked about ten times a second, also in a pause: SLOW is half of the engines, and
         * PAUSE ends the running searches until it is over (they are done again then).
         */
        default HeatGuard.Mode mode() {
            return HeatGuard.Mode.FULL;
        }
    }

    /** How to analyse: the coach's settings, or the overnight ones. */
    public static final class Plan {
        public int depth = CoachSettings.depth();
        public int engine = CoachSettings.engine();
        /** The cores to use, with one engine on each; 0 sizes them for the phone. */
        public int threads = CoachSettings.threads();
        /** Nobody waits for it: it takes every fast core, but rests while an analysis somebody waits for runs. */
        public boolean background;
    }

    /** Lines looked at to find moves as good as the engine's own, where a mistake was made. */
    private static final int ALTERNATIVE_LINES = 3;

    /** The first positions of a game that are kept, because the same openings come up again and again. */
    private static final int OPENING_PLIES = 16, OPENING_SIZE = 1_000;
    private static final Map<String, Found> OPENINGS = Collections.synchronizedMap(
        new LinkedHashMap<String, Found>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Found> eldest) {
                return size() > OPENING_SIZE;
            }
        });
    /** A search that got less deep than this was cut off, for instance while Android had the app frozen. */
    private static final int SHALLOW = 10;
    /** On the computer: hash in MB for each engine, and the most of them. */
    private static final int COMPUTER_HASH_MB = 32, COMPUTER_ENGINES = 8;
    /** How many analyses run right now, and how many of them somebody is waiting for. */
    private static final AtomicInteger RUNNING = new AtomicInteger(), WATCHED = new AtomicInteger();

    public static final class Outcome {
        public int analysed;
        /** How many of the games, from the first on, are dealt with: analysed, or impossible to analyse. */
        public int done;
        /** Why it stopped before the end, or null. */
        public String problem;
    }

    /** Whether games are being analysed right now, by the coach's screens, after a game or overnight. */
    public static boolean busy() {
        return RUNNING.get() > 0;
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
        boolean computer = plan.engine != CoachSettings.ENGINE_PHONE && computerReady();
        boolean phone = plan.engine != CoachSettings.ENGINE_COMPUTER && Features.stockfishPatched();
        RUNNING.incrementAndGet();
        if (!plan.background) WATCHED.incrementAndGet();
        try {
            EnginePool.End end = EnginePool.End.NO_START;
            if (computer) end = new Run(context, raws, plan, listener, outcome, true).go();
            // The other one when the computer does not answer, or not any more.
            boolean lost = end == EnginePool.End.NO_START || end == EnginePool.End.FAILED;
            if (phone && lost) end = new Run(context, raws, plan, listener, outcome, false).go();
            if (end == EnginePool.End.NO_START) {
                outcome.problem = "Stockfish ließ sich nicht starten. Prüf in den Coach-Einstellungen, welche Engine gewählt ist.";
            } else if (end == EnginePool.End.FAILED) {
                outcome.problem = "Stockfish hat aufgehört zu antworten.";
            }
        } finally {
            RUNNING.decrementAndGet();
            if (!plan.background) WATCHED.decrementAndGet();
        }
        return outcome;
    }

    /** One analysis on the phone or on the computer, from the first game that is not dealt with yet. */
    private static final class Run implements EnginePool.Control<Engine.Result> {
        private final Context context;
        private final List<GameFetcher.Raw> raws;
        private final Plan plan;
        private final Listener listener;
        private final Outcome outcome;
        private final boolean remote;
        private final double scale = CoachSettings.sensitivity();
        private final PowerManager power;
        private int engines, next, skipped;
        private int shownGame, shownPly;
        private int thermal;
        private long thermalAt;

        Run(Context context, List<GameFetcher.Raw> raws, Plan plan, Listener listener, Outcome outcome, boolean remote) {
            this.context = context;
            this.raws = raws;
            this.plan = plan;
            this.listener = listener;
            this.outcome = outcome;
            this.remote = remote;
            power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            next = outcome.done;
        }

        EnginePool.End go() {
            // Not even an engine is started during a live game or after a quick cancel.
            if (allowed() < 0) return EnginePool.End.STOPPED;
            int searches = 0;
            for (int i = next; i < raws.size(); i++) searches += raws.get(i).uci.size() + 1;
            List<Searcher> searchers = remote ? onComputer(searches) : onPhone(searches);
            if (searchers.isEmpty()) return EnginePool.End.NO_START;
            engines = searchers.size();
            EnginePool<Engine.Result> pool = new EnginePool<>(searchers);
            EnginePool.End end = pool.run(this);
            if (pool.problem() != null) Utils.logError("The coach's analysis failed", pool.problem());
            if (end == EnginePool.End.FINISHED) outcome.done += skipped;
            return end;
        }

        private List<Searcher> onPhone(int searches) {
            Cores cores = Cores.phone();
            int wanted = plan.threads > 0 ? Math.min(plan.threads, cores.fast + cores.slow) : EngineTest.autoEngines(plan.background);
            EngineSetup setup = Engine.sideBySide(context, EngineSetup.worth(wanted, plan.depth, searches),
                CoachSettings.hashMb(), plan.depth);
            Utils.log("Coach analysis: " + (raws.size() - next) + " games at depth " + plan.depth + ", " + setup.engines
                + " engines with " + setup.hashMb + " MB each (" + cores + " cores)");
            List<Searcher> searchers = new ArrayList<>();
            while (searchers.size() < setup.engines) {
                searchers.add(new Searcher(context, plan.depth, null) {
                    @Override
                    Engine create() {
                        return new Engine(1, setup.hashMb, plan.background);
                    }
                });
            }
            return searchers;
        }

        /** Several connections with one thread each, for the same reason as on the phone. */
        private List<Searcher> onComputer(int searches) {
            List<Searcher> searchers = new ArrayList<>();
            int hash = BridgeSettings.hashMb() > 0 ? Math.max(16, BridgeSettings.hashMb() / COMPUTER_ENGINES) : COMPUTER_HASH_MB;
            NetEngine first = new NetEngine(1, hash, true);
            if (!first.start(context)) {
                first.quit();
                return searchers;
            }
            int wanted = BridgeSettings.threads() > 0 ? BridgeSettings.threads() : first.cores() / 2;
            wanted = Math.max(1, Math.min(COMPUTER_ENGINES, wanted));
            wanted = EngineSetup.worth(wanted, plan.depth, searches);
            Utils.log("Coach analysis on the computer: " + wanted + " engines");
            while (searchers.size() < wanted) {
                searchers.add(new Searcher(context, plan.depth, searchers.isEmpty() ? first : null) {
                    @Override
                    Engine create() {
                        return new NetEngine(1, hash, false);
                    }
                });
            }
            return searchers;
        }

        @Override
        public EnginePool.Task<Engine.Result> next() {
            if (next >= raws.size()) return null;
            GameFetcher.Raw raw = raws.get(next++);
            return Game.of(raw, next, plan.depth, scale);
        }

        @Override
        public int allowed() {
            if (listener.cancelled()) return -1;
            HeatGuard.Mode mode = listener.mode();
            if (listener.cancelled()) return -1;
            if (mode == HeatGuard.Mode.PAUSE) return 0;
            // Fair-play gate: nothing is analysed while a game against a person is on screen.
            if (GameReview.isLiveMatch(Utils.topActivity())) {
                outcome.problem = "Eine Live-Partie läuft. Die Analyse wartet, bis sie vorbei ist.";
                return -1;
            }
            if (plan.background && WATCHED.get() > 0) return 0;
            int half = (engines + 1) / 2;
            if (remote) return mode == HeatGuard.Mode.SLOW ? half : engines;
            int status = thermal();
            if (status >= PowerManager.THERMAL_STATUS_SEVERE) return 1;
            return mode == HeatGuard.Mode.SLOW || status >= PowerManager.THERMAL_STATUS_MODERATE ? half : engines;
        }

        /** Android's own word on the heat, so that the analysis gives way before the phone is slowed down. */
        private int thermal() {
            long now = SystemClock.elapsedRealtime();
            if (Build.VERSION.SDK_INT < 29 || power == null || thermalAt > 0 && now - thermalAt < 3_000) return thermal;
            thermalAt = now;
            return thermal = power.getCurrentThermalStatus();
        }

        @Override
        public void progress(EnginePool.Task<Engine.Result> task, int found) {
            Game game = (Game) task;
            int plies = game.moves.size() + 1, ply = Math.min(found + 1, plies);
            if (game.number == shownGame && ply == shownPly) return;
            shownGame = game.number;
            shownPly = ply;
            listener.progress(game.number, raws.size(), ply, plies);
        }

        @Override
        public void done(EnginePool.Task<Engine.Result> task) {
            Game game = (Game) task;
            if (game.failed() || game.fens.isEmpty()) {
                // Counted only once an engine gets a later game done: until then it may be the engine's fault.
                Utils.log("A game could not be analysed: " + game.raw.link);
                skipped++;
                return;
            }
            CoachGame analysed = game.build();
            CoachStore.add(context, Collections.singletonList(analysed));
            Accuracies.record(analysed);
            outcome.analysed++;
            outcome.done += 1 + skipped;
            skipped = 0;
        }
    }

    /** One of the engines side by side. */
    private abstract static class Searcher implements EnginePool.Worker<Engine.Result> {
        private final Context context;
        private final int depth;
        private volatile Engine engine;

        Searcher(Context context, int depth, Engine started) {
            this.context = context;
            this.depth = depth;
            engine = started;
        }

        abstract Engine create();

        @Override
        public boolean start() {
            Engine current = engine;
            if (current != null && current.ready()) return true;
            engine = current = create();
            return current.start(context);
        }

        @Override
        public void newGame() {
            engine.newGame();
        }

        @Override
        public Engine.Result search(EnginePool.Task<Engine.Result> task, int position, boolean second) {
            Game game = (Game) task;
            Engine.Result result = engine.analyseGame(FenReplay.START, game.moves.subList(0, position),
                game.fens.get(position), depth, EngineSetup.nodeLimit(depth), second ? ALTERNATIVE_LINES : 1);
            // Only positions with a legal move are searched, so an engine without one is not to be trusted.
            if (!result.valid() || result.moves.isEmpty()) return null;
            boolean cutOff = result.depth < Math.min(SHALLOW, depth) && result.mate == 0 && result.nodes < EngineSetup.nodeLimit(depth);
            return cutOff ? null : result;
        }

        @Override
        public void stop() {
            Engine current = engine;
            if (current != null) current.stopSearch();
        }

        @Override
        public void quit() {
            Engine current = engine;
            if (current != null) current.quit();
        }
    }

    /** What the coach keeps of a position's search. */
    private static final class Found {
        final float score;
        final int mate;
        /** Null when the game is over there. */
        final String best;
        final List<String> line;

        Found(float score, int mate, String best, List<String> line) {
            this.score = score;
            this.mate = mate;
            this.best = best;
            this.line = line;
        }
    }

    /** One game: a search per position, so the evaluation after a move is the one before the next. */
    private static final class Game extends EnginePool.Task<Engine.Result> {
        final GameFetcher.Raw raw;
        final int number;
        final List<String> moves;
        /** Before every move and after the last one; empty when the moves cannot be replayed. */
        final List<String> fens;
        private final int depth;
        private final double scale;
        private final boolean userWhite, userBlack;
        private final Found[] found;
        private final String[] judgments;
        private final Map<Integer, Engine.Result> lines = new HashMap<>();

        static Game of(GameFetcher.Raw raw, int number, int depth, double scale) {
            int n = raw.uci.size();
            // A null move makes the replay add the position after the last move and stop.
            List<String> padded = new ArrayList<>(raw.uci);
            padded.add(null);
            List<String> fens = FenReplay.fens(null, padded);
            Found[] found = new Found[n + 1];
            if (fens.size() != n + 1) return new Game(raw, number, depth, scale, new ArrayList<>(), found, 0, 0);
            int to = n + 1, from = 0;
            String last = fens.get(n);
            if (San.legal(last).isEmpty()) {
                // No legal move: mated (the side to move lost) or stalemate.
                to = n;
                float score = !San.checkmate(last) ? 0f : last.contains(" w ") ? -Engine.MATE_SCORE : Engine.MATE_SCORE;
                found[n] = new Found(score, 0, null, new ArrayList<>());
            }
            while (from < to && from < OPENING_PLIES && (found[from] = OPENINGS.get(depth + " " + fens.get(from))) != null) from++;
            return new Game(raw, number, depth, scale, fens, found, from, to);
        }

        private Game(GameFetcher.Raw raw, int number, int depth, double scale, List<String> fens, Found[] found,
                     int from, int to) {
            super(from, to);
            this.raw = raw;
            this.number = number;
            this.depth = depth;
            this.scale = scale;
            this.fens = fens;
            this.found = found;
            moves = raw.uci;
            judgments = new String[moves.size()];
            // Only your own mistakes become puzzles; without a name it could be either side.
            String user = CoachSettings.username();
            userWhite = user.equalsIgnoreCase(raw.white);
            userBlack = user.equalsIgnoreCase(raw.black);
            for (int i = 0; i < moves.size() && !fens.isEmpty(); i++) judge(i);
        }

        @Override
        protected void found(int position, boolean second, Engine.Result result) {
            if (second) {
                lines.put(position, result);
                return;
            }
            List<String> line = new ArrayList<>(result.pv.subList(0, Math.min(LINE_MOVES, result.pv.size())));
            Found one = found[position] = new Found(result.score, result.mate, result.moves.get(0), line);
            if (position < OPENING_PLIES && result.depth >= depth) OPENINGS.put(depth + " " + fens.get(position), one);
            if (position > 0) judge(position - 1);
            if (position < moves.size()) judge(position);
        }

        /** Judges a move as soon as the positions before and after it are searched. */
        private void judge(int i) {
            Found before = found[i], after = found[i + 1];
            // The engine's own choice is never a mistake, whatever two separate searches say.
            if (before == null || after == null || moves.get(i).equals(before.best)) return;
            boolean white = i % 2 == 0;
            judgments[i] = LichessMath.judgment(before.score, before.mate, after.score, after.mate, white, scale);
            if (judgments[i] != null && before.best != null && (white ? !userBlack || userWhite : !userWhite || userBlack)) again(i);
        }

        CoachGame build() {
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
            boolean clocks = raw.clocks.size() == moves.size();
            for (int i = 0; i < moves.size(); i++) {
                CoachPly ply = new CoachPly();
                ply.index = i;
                ply.uci = moves.get(i);
                ply.white = i % 2 == 0;
                ply.fenBefore = fens.get(i);
                ply.scoreBefore = found[i].score;
                ply.scoreAfter = found[i + 1].score;
                ply.bestMove = found[i].best;
                ply.judgment = judgments[i];
                if (clocks) ply.clock = raw.clocks.get(i);
                if (lines.get(i) != null) ply.alternatives.addAll(alternatives(lines.get(i), ply));
                ply.lineAfter.addAll(found[i + 1].line);
                game.plies.add(ply);
            }
            game.id = CoachStore.key(game);
            return game;
        }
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
