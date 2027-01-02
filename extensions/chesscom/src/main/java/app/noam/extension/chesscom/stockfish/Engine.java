/*
 * Copyright 2026 PrathxmOp
 * https://github.com/PrathxmOp/Prathxm-Patches
 *
 * Ported into Noam's chess.com patches (GPL-3.0).
 */

package app.noam.extension.chesscom.stockfish;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import app.noam.extension.chesscom.Utils;

/**
 * Stockfish as a child process spoken to over UCI. The binary ships as lib/arm64-v8a/libstockfish.so,
 * or lib/armeabi-v7a/libstockfish.so on a phone whose Android is 32-bit, so Android extracts it into
 * the native library folder, the one place an app may run a program from.
 */
/**
 * Game Review (in the {@code gamereview} package) runs its own Engine instance rather than
 * sharing this one: the two features are independently toggleable, and a review's exclusive
 * use of the process for up to a minute would otherwise stall live analysis arrows.
 */
public class Engine {
    /** Loading the network embedded in the binary takes a few seconds on slow phones. */
    private static final int READY_TIMEOUT_MS = 30_000;
    /** After this a search ends with what it has; the longer one is for deep searches nobody watches. */
    private static final int SEARCH_TIMEOUT_MS = 60_000, LONG_TIMEOUT_MS = 120_000;
    /** How long it may take to answer a stop before the engine counts as hung. */
    private static final int STOP_TIMEOUT_MS = 10_000;
    /**
     * Every engine gives way to the app, and one in the background to one somebody waits for. Both stay below
     * Android's own background priority (10), which would also put them on a slower footing with the scheduler.
     */
    private static final int WATCHED_NICE = 4, BACKGROUND_NICE = 9;
    private static final Pattern MOVE = Pattern.compile("[a-h][1-8][a-h][1-8][qrbn]?");
    /** Ends searches and engines that take too long; reading from an engine that hangs would wait forever. */
    private static final ScheduledThreadPoolExecutor WATCHDOG = new ScheduledThreadPoolExecutor(1, runnable -> {
        Thread thread = new Thread(runnable, "MorpheEngineWatch");
        thread.setDaemon(true);
        return thread;
    });

    static {
        WATCHDOG.setRemoveOnCancelPolicy(true);
    }

    /** Mates are scored as +/-(99 - moves) pawns so they stay ordered. */
    public static final float MATE_SCORE = 99f;
    /** Results while a search deepens are published from this depth on, at most this often. */
    private static final int PROGRESS_MIN_DEPTH = 10;
    private static final long PROGRESS_INTERVAL_MS = 300;

    public interface Progress {
        void onProgress(Result partial);

        /** False ends the search early; asked with every line the engine sends. */
        default boolean wanted() {
            return true;
        }
    }

    public static final class Result {
        /** First move of each line, best first, in UCI ("e2e4"). */
        public final List<String> moves;
        /** The best line's score in pawns from White's side. */
        public final float score;
        /** Moves to mate from White's side (positive: White mates), or 0. */
        public final int mate;
        public final int depth;
        /** No legal moves: checkmate or stalemate. */
        public final boolean over;
        /** The best line's full principal variation, in UCI, starting with its first move. */
        public final List<String> pv;
        /** The second line's full principal variation, in UCI, when two lines were requested. */
        public final List<String> secondPv;
        /** Every requested line's score in pawns from White's side, in line order. */
        public final float[] lineScores;
        /** Positions looked at. */
        public final long nodes;

        public Result(List<String> moves, float score, int mate, int depth, boolean over, List<String> pv,
                      List<String> secondPv, float[] lineScores, long nodes) {
            this.moves = moves;
            this.score = score;
            this.mate = mate;
            this.depth = depth;
            this.over = over;
            this.pv = pv;
            this.secondPv = secondPv;
            this.lineScores = lineScores;
            this.nodes = nodes;
        }

        public boolean valid() {
            return !moves.isEmpty() || over;
        }
    }

    private volatile Process process;
    private volatile PrintWriter stdin;
    private BufferedReader stdout;
    private volatile boolean ready;
    private int multiPv = -1;
    /** Threads, and hash in MB; 0 sizes them for the phone. */
    private final int threads, hash;
    private final boolean background;
    /** How the engine on this phone was built ("armv8-dotprod, 64bit NEON_DOTPROD POPCNT"), once one has said so. */
    private static volatile String build;

    /** Sized for the phone: one thread, and a hash from its memory. */
    public Engine() {
        this(0, 0);
    }

    public Engine(int threads, int hashMb) {
        this(threads, hashMb, false);
    }

    /** {@code background}: nobody waits for it, so it gives way to everything else. */
    public Engine(int threads, int hashMb, boolean background) {
        this.threads = threads;
        this.hash = hashMb;
        this.background = background;
    }

    public boolean start(Context context) {
        File binary = new File(context.getApplicationInfo().nativeLibraryDir, "libstockfish.so");
        if (!binary.canExecute()) {
            // Which folder the app runs from, and the phone's own ABIs: a patch run for another ABI
            // leaves the engine in a folder Android never extracts.
            Utils.log("Stockfish is not in " + binary.getParent() + " (ABIs: " + Arrays.toString(Build.SUPPORTED_ABIS) + ")");
            return false;
        }
        try {
            ProcessBuilder builder = new ProcessBuilder(binary.getAbsolutePath());
            builder.redirectErrorStream(true);
            process = launch(builder);
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()), 1 << 16);
            PrintWriter writer = new PrintWriter(new OutputStreamWriter(process.getOutputStream()), true);
            return handshake(context, reader, writer);
        } catch (IOException e) {
            Utils.logError("Stockfish did not start", e);
            return failed();
        }
    }

    /** A new process has the priority of the thread that starts it, so that is lowered for a moment. */
    private Process launch(ProcessBuilder builder) throws IOException {
        int before = 0;
        boolean lowered = false;
        try {
            before = android.os.Process.getThreadPriority(android.os.Process.myTid());
            android.os.Process.setThreadPriority(background ? BACKGROUND_NICE : WATCHED_NICE);
            lowered = true;
        } catch (RuntimeException e) {
            Utils.logError("Stockfish keeps the app's priority", e);
        }
        try {
            return builder.start();
        } finally {
            try {
                if (lowered) android.os.Process.setThreadPriority(before);
            } catch (RuntimeException ignored) {
                // The thread stays a bit slower.
            }
        }
    }

    /** See {@link #build}; null before the first engine ran. */
    public static String build() {
        return build;
    }

    /**
     * The UCI opening moves on a pipe that is already open: the phone's own process, or (NetEngine)
     * a socket to the computer. Threads and hash are sized from the phone unless a subclass says
     * otherwise.
     */
    protected boolean handshake(Context context, BufferedReader reader, PrintWriter writer) {
        stdout = reader;
        stdin = writer;
        multiPv = -1;
        Future<?> hung = WATCHDOG.schedule(this::quit, READY_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        try {
            send("uci");
            if (!waitFor("uciok")) return failed();
            // Threads before Hash, as Stockfish asks.
            send("setoption name Threads value " + (threads > 0 ? threads : autoThreads(context)));
            send("setoption name Hash value " + (hash > 0 ? hash : autoHashMb(context)));
            // Not UCI, but Stockfish says with it which of its builds the phone's processor got.
            if (process != null && build == null) send("compiler");
            send("isready");
            if (!waitFor("readyok")) return failed();
            ready = true;
            return true;
        } catch (IOException e) {
            Utils.logError("Stockfish did not answer UCI", e);
            return failed();
        } finally {
            hung.cancel(false);
        }
    }

    public boolean ready() {
        if (!ready) return false;
        if (!alive()) {
            ready = false;
            return false;
        }
        return true;
    }

    /** Whether the far end is still there: the process is running, or the socket is open. */
    protected boolean alive() {
        Process current = process;
        if (current == null) return false;
        try {
            current.exitValue();
            return false;
        } catch (IllegalThreadStateException running) {
            return true;
        }
    }

    public Result analyse(String fen, int depth, int lines, Progress progress) {
        return search("position fen " + fen, !fen.contains(" b "), depth, 0, lines, progress);
    }

    /**
     * Analyses one position of a game review, with the full move history so Stockfish sees
     * repetitions and the 50-move rule. Falls back to the bare FEN when the history is unknown
     * or does not apply ({@code history} null or empty).
     */
    public Result analyseGame(String startFen, List<String> history, String positionFen, int depth, long nodes,
                              int lines) {
        String position = history != null && !history.isEmpty()
            ? "position fen " + startFen + " moves " + String.join(" ", history)
            : "position fen " + positionFen;
        return search(position, !positionFen.contains(" b "), depth, nodes, lines, null);
    }

    /** Clears the transposition table between reviewed games. */
    public void newGame() {
        send("ucinewgame");
    }

    /** Plays like a player of this rating (Stockfish's lowest is 1320); 0 is full strength again. */
    public void setStrength(int elo) {
        send("setoption name UCI_LimitStrength value " + (elo > 0));
        if (elo > 0) send("setoption name UCI_Elo value " + elo);
    }

    /** Searches to the depth and until the node budget is spent, each only when above 0. */
    private Result search(String position, boolean whiteToMove, int depth, long nodes, int lines, Progress progress) {
        if (!ready()) return empty();
        boolean deep = progress == null && (depth > 16 || depth == 0 && nodes > 2_000_000);
        Limit limit = new Limit(deep ? LONG_TIMEOUT_MS : SEARCH_TIMEOUT_MS);
        try {
            while (stdout.ready()) {
                if (stdout.readLine() == null) break;
            }
            if (lines != multiPv) {
                send("setoption name MultiPV value " + lines);
                multiPv = lines;
            }
            send(position);
            send("go" + (depth > 0 ? " depth " + depth : "") + (nodes > 0 ? " nodes " + nodes : ""));
            return readSearch(lines, whiteToMove, depth, progress);
        } catch (IOException e) {
            ready = false;
            return empty();
        } finally {
            limit.cancel();
        }
    }

    /** Asks a search that takes too long to stop, and ends the engine when it does not even do that. */
    private final class Limit implements Runnable {
        private Future<?> next;
        private boolean asked, cancelled;

        Limit(long delayMs) {
            schedule(delayMs);
        }

        private synchronized void schedule(long delayMs) {
            next = WATCHDOG.schedule(this, delayMs, TimeUnit.MILLISECONDS);
        }

        @Override
        public synchronized void run() {
            if (cancelled) return;
            if (asked) {
                Utils.log("Stockfish hangs and is ended");
                quit();
                return;
            }
            asked = true;
            stopSearch();
            schedule(STOP_TIMEOUT_MS);
        }

        synchronized void cancel() {
            cancelled = true;
            next.cancel(false);
        }
    }

    /** Ends the running search early; its best result so far is still returned. */
    public void stopSearch() {
        send("stop");
    }

    public void quit() {
        ready = false;
        try {
            send("quit");
        } catch (Throwable ignored) {
            // Gone already.
        }
        Process current = process;
        process = null;
        if (current != null) {
            if (Build.VERSION.SDK_INT >= 26) current.destroyForcibly();
            else current.destroy();
        }
        closeTransport();
    }

    /** Hangs up the pipe, when it is not a process the JVM can destroy (NetEngine's socket). */
    protected void closeTransport() {}

    private Result readSearch(int lines, boolean whiteToMove, int targetDepth, Progress progress) throws IOException {
        String[] firstMoves = new String[lines];
        float[] scores = new float[lines];
        boolean[] exact = new boolean[lines];
        @SuppressWarnings("unchecked")
        List<String>[] pvs = new List[lines];
        int mate = 0, reached = 0, reported = 0;
        boolean over = false, stopSent = false;
        String bestmove = null;
        long nodes = 0, lastReport = 0;

        while (true) {
            String line = stdout.readLine();
            if (line == null) {
                ready = false;
                break;
            }
            // A search nobody wants any more ends here, also when the stop came before it had begun.
            if (!stopSent && progress != null && !progress.wanted()) {
                stopSearch();
                stopSent = true;
            }
            if (line.startsWith("bestmove")) {
                String[] parts = line.trim().split(" +");
                if (parts.length > 1 && isMove(parts[1])) bestmove = parts[1];
                else if (parts.length > 1 && parts[1].equals("(none)")) over = true;
                // Anything else is no answer: without a move the result is not valid.
                else return empty();
                break;
            }
            if (!line.startsWith("info ") || line.startsWith("info string") || !line.contains(" score ")) continue;

            String[] t = line.split(" ");
            int pv = 1, depth = 0, value = 0, pvStart = -1;
            boolean bound = false, isMate = false, scored = false;
            for (int i = 1; i < t.length; i++) {
                switch (t[i]) {
                    case "depth":
                        if (i + 1 < t.length) depth = number(t[++i]);
                        break;
                    case "multipv":
                        if (i + 1 < t.length) pv = number(t[++i]);
                        break;
                    case "score":
                        if (i + 2 < t.length) {
                            isMate = "mate".equals(t[i + 1]);
                            value = number(t[i + 2]);
                            scored = true;
                            i += 2;
                        }
                        break;
                    case "nodes":
                        if (i + 1 < t.length) nodes = Math.max(nodes, count(t[++i]));
                        break;
                    case "lowerbound":
                    case "upperbound":
                        bound = true;
                        break;
                    case "pv":
                        pvStart = i + 1;
                        i = t.length;
                        break;
                    default:
                        break;
                }
            }
            if (!scored || pv < 1 || pv > lines) continue;
            int index = pv - 1;
            // A fail-high or fail-low line only carries a bound.
            if (bound && exact[index]) continue;
            if (depth == 0 && pvStart < 0) over = true;

            float score;
            int whiteMate = 0;
            if (isMate) {
                whiteMate = whiteToMove ? value : -value;
                if (value == 0) score = whiteToMove ? -MATE_SCORE : MATE_SCORE;
                else score = whiteMate > 0 ? MATE_SCORE - whiteMate : -MATE_SCORE - whiteMate;
            } else {
                score = (whiteToMove ? value : -value) / 100f;
            }
            scores[index] = score;
            if (!bound) exact[index] = true;
            if (pvStart > 0 && pvStart < t.length && isMove(t[pvStart])) {
                firstMoves[index] = t[pvStart];
                if (!bound) {
                    List<String> fullLine = new ArrayList<>(t.length - pvStart);
                    for (int k = pvStart; k < t.length; k++) fullLine.add(t[k]);
                    pvs[index] = fullLine;
                }
            }
            if (index == 0) {
                reached = Math.max(reached, depth);
                mate = isMate && value != 0 ? whiteMate : 0;
            }

            if (progress != null && index == 0 && !bound && depth >= PROGRESS_MIN_DEPTH && depth > reported
                && depth < targetDepth && firstMoves[0] != null) {
                long now = System.currentTimeMillis();
                if (now - lastReport >= PROGRESS_INTERVAL_MS) {
                    reported = depth;
                    lastReport = now;
                    progress.onProgress(result(firstMoves, scores, mate, depth, false, null, pvs, nodes));
                }
            }
        }
        // An engine that died did not finish: what it had said so far is not a result.
        if (!over && bestmove == null) return empty();
        return result(firstMoves, scores, mate, reached, over, bestmove, pvs, nodes);
    }

    private static Result result(String[] firstMoves, float[] scores, int mate, int depth, boolean over,
                                  String bestmove, List<String>[] pvs, long nodes) {
        String[] moves = firstMoves.clone();
        if (bestmove != null) moves[0] = bestmove;
        List<String> list = new ArrayList<>();
        for (String move : moves) {
            if (move != null && !list.contains(move)) list.add(move);
        }
        boolean finished = over && list.isEmpty();
        List<String> pv = pvs.length > 0 && pvs[0] != null ? pvs[0]
            : list.isEmpty() ? new ArrayList<>() : new ArrayList<>(Collections.singletonList(list.get(0)));
        List<String> secondPv = pvs.length > 1 && pvs[1] != null ? pvs[1] : new ArrayList<>();
        return new Result(list, scores[0], mate, depth, finished, pv, secondPv, scores.clone(), nodes);
    }

    private static Result empty() {
        return new Result(new ArrayList<>(), 0f, 0, 0, false, new ArrayList<>(), new ArrayList<>(), new float[0], 0);
    }

    /**
     * Threads when the settings say Auto: one on the phone, where every search goes to a set depth and more
     * threads only make it later and hotter (see {@link EngineSetup}). A review on the computer has a node budget
     * and your computer's cores to spend on it.
     */
    protected int autoThreads(Context context) {
        return 1;
    }

    /** The transposition table when the settings say Auto: the phone's own memory. */
    protected int autoHashMb(Context context) {
        return hashMb(context);
    }

    /** The transposition table, sized from the phone's memory. */
    private static int hashMb(Context context) {
        long totalMb = memory(context).totalMem >> 20;
        if (totalMb >= 7_000) return 256;
        if (totalMb >= 3_000) return 128;
        return 32;
    }

    /** All zero when Android does not say. */
    private static ActivityManager.MemoryInfo memory(Context context) {
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (manager != null) manager.getMemoryInfo(info);
        return info;
    }

    /** Engines side by side that fit into this phone's memory now; see {@link EngineSetup#plan}. */
    public static EngineSetup sideBySide(Context context, int engines, int hashMb, int depth) {
        ActivityManager.MemoryInfo info = memory(context);
        return EngineSetup.plan(engines, hashMb, depth, info.totalMem >> 20, info.availMem >> 20, info.threshold >> 20,
            info.lowMemory);
    }

    private boolean failed() {
        quit();
        return false;
    }

    private void send(String command) {
        PrintWriter writer = stdin;
        if (writer != null) writer.println(command);
    }

    private boolean waitFor(String token) throws IOException {
        String architecture = null;
        while (true) {
            String line = stdout.readLine();
            if (line == null) return false;
            if (line.startsWith("Compilation architecture")) architecture = after(line);
            else if (line.startsWith("Compilation settings") && build == null) {
                build = architecture == null ? after(line) : architecture + ", " + after(line);
                Utils.log("Stockfish on this phone: " + build);
            }
            if (line.startsWith(token)) return true;
        }
    }

    private static String after(String line) {
        return line.substring(line.indexOf(':') + 1).trim();
    }

    /** "e2e4" or "e7e8q". */
    private static boolean isMove(String text) {
        return MOVE.matcher(text).matches();
    }

    private static long count(String text) {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
