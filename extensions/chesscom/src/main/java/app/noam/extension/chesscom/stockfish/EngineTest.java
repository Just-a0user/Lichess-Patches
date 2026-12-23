package app.noam.extension.chesscom.stockfish;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachAnalyzer;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.patternmemory.CoachSettings;

/**
 * "Stockfish-Test": measures for about ten seconds how many engines side by side this phone does best with. The
 * result is what the settings mean by Auto from then on.
 */
public final class EngineTest {
    private static final String RESULT = "stockfish_test";
    private static final long STEP_MS = 1_600, POLL_MS = 100, START_MS = 20_000;
    /** The fewest engines that reach this share of the best speed win: the rest would only make the phone warm. */
    private static final double ENOUGH = 0.95;
    /** Deeper than any engine gets in the time, so the clock ends every search. */
    private static final int ENDLESS = 60;
    /** Positions out of a game, the opening's and the last ones included. */
    private static final int GAME = 70;
    /** Middlegames, one for each engine. */
    private static final String[] FENS = {
        "r1bq1rk1/pp2ppbp/2np1np1/8/2BNP3/2N1BP2/PPPQ2PP/R3K2R w KQ - 0 10",
        "r2q1rk1/ppp2ppp/2npbn2/2b1p3/4P3/2PP1N2/PPBN1PPP/R1BQR1K1 w - - 0 10",
        "r1bqk2r/pp1nbppp/2p1pn2/3p4/2PP4/2N1PN2/PPQ2PPP/R1B1KB1R w KQkq - 0 7",
        "2rq1rk1/pb1nbppp/1p2pn2/2pp4/3P1B2/2PBPN2/PP1NQPPP/R4RK1 w - - 0 12",
        "r1b2rk1/1pq1bppp/p1nppn2/8/3NP3/1BN1B3/PPP1QPPP/2KR3R w - - 0 11",
        "r2qkb1r/1b1n1ppp/p2ppn2/1p6/3NP3/1BN2P2/PPP3PP/R1BQ1RK1 w kq - 0 11",
        "r1bq1rk1/ppp1npbp/3p2p1/3Pp2n/2P1P3/2N2N2/PP2BPPP/R1BQR1K1 w - - 0 10",
        "3r1rk1/pp3ppp/2pq1n2/3p1b2/3P4/2PB1Q2/PP1N1PPP/R3R1K1 w - - 0 15",
    };

    public interface Listener {
        /** Called on the thread that runs the test, {@code step} from 1 to {@code steps}. */
        void step(int step, int steps, String text);

        boolean cancelled();
    }

    public static final class Report {
        /** The engines side by side that Auto uses from now on, and the phone's fast cores. */
        public final int engines, fastCores;
        /** Positions Stockfish looks at per second, with one engine and with all of them. */
        public final long single, together;
        /** The build of Stockfish the processor got ("armv8-dotprod, …"), or an empty text. */
        public final String build;

        private Report(int engines, int fastCores, long single, long together, String build) {
            this.engines = engines;
            this.fastCores = fastCores;
            this.single = single;
            this.together = together;
            this.build = build;
        }

        /** About how long a game takes to this depth, in seconds. */
        public int secondsPerGame(int depth) {
            return (int) Math.max(1, Math.round((double) GAME * EngineSetup.nodes(depth) / Math.max(1, together)));
        }

        /** The result in German, for the settings. */
        public String text() {
            StringBuilder out = new StringBuilder();
            out.append(engines == 1 ? "Am besten läuft eine Engine allein" : "Am besten laufen " + engines + " Engines gleichzeitig");
            out.append(fastCores == 1 ? " (1 schneller Kern)." : " (" + fastCores + " schnelle Kerne).");
            out.append(engines == 1 ? " Sie schafft " : " Zusammen schaffen sie ").append(millions(together))
                .append(" Millionen Stellungen pro Sekunde").append(engines == 1 ? "." : ", eine allein " + millions(single) + ".");
            int depth = CoachSettings.depth(), seconds = secondsPerGame(depth);
            out.append(" Eine Partie in Tiefe ").append(depth).append(" dauert damit etwa ")
                .append(seconds == 1 ? "eine Sekunde." : seconds + " Sekunden.");
            String variant = variant(build, Cores.phone().dotProduct);
            return variant.isEmpty() ? out.toString() : out.append(' ').append(variant).toString();
        }

        private static String millions(long perSecond) {
            return String.format(Locale.GERMAN, perSecond < 95_000 ? "%.2f" : "%.1f", perSecond / 1e6);
        }
    }

    private EngineTest() {}

    /** What is known about the build that runs: from Stockfish itself, else only what the processor can do. */
    static String variant(String build, Boolean dotProduct) {
        String lower = build == null ? "" : build.toLowerCase(Locale.ROOT);
        if (lower.contains("dotprod")) return "Stockfish läuft in der schnellen Variante für deinen Prozessor (Dotprod).";
        if (lower.contains("32bit")) return "Stockfish läuft in der 32-Bit-Variante, weil deine App eine 32-Bit-App ist.";
        if (lower.contains("neon")) return "Stockfish läuft in der normalen Variante (NEON). Die schnellere braucht Dotprod, das meldet dein Handy nicht.";
        return Boolean.TRUE.equals(dotProduct) ? "Dein Prozessor kann Dotprod, das braucht die schnelle Variante von Stockfish." : "";
    }

    /** The engines found best on this phone, or 0 when it was never tested here. */
    public static int best() {
        Report report = last();
        return report == null ? 0 : report.engines;
    }

    /** The engines side by side that Auto means: by the phone's cores, or fewer when the test found that enough. */
    public static int autoEngines(boolean background) {
        int tested = best(), auto = EngineSetup.autoCores(Cores.phone(), background);
        return tested > 0 ? Math.min(tested, auto) : auto;
    }

    /** The last result, or null. One from another phone, brought along with its settings, does not count. */
    public static Report last() {
        SharedPreferences preferences = Features.preferences();
        String[] parts = (preferences == null ? "" : preferences.getString(RESULT, "")).split("\\|", -1);
        if (parts.length != 6 || !parts[0].equals(phone())) return null;
        try {
            int engines = Integer.parseInt(parts[1]);
            if (engines < 1) return null;
            return new Report(engines, Integer.parseInt(parts[2]), Long.parseLong(parts[3]), Long.parseLong(parts[4]), parts[5]);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Auto goes by the phone's cores again. */
    public static void forget() {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().remove(RESULT).apply();
    }

    private static String phone() {
        return String.valueOf(Build.MODEL).replace('|', ' ');
    }

    /** Why the test cannot run now, or null. */
    public static String problem() {
        if (!Features.stockfishPatched()) return "Dafür brauchst du den Patch \"Stockfish analysis\".";
        if (GameReview.isLiveMatch(Utils.topActivity())) return "Erst nach deiner Partie.";
        if (CoachAnalyzer.busy()) return "Der Coach analysiert gerade. Starte den Test danach.";
        return null;
    }

    /**
     * Runs the test and keeps its result; never on the main thread.
     *
     * @return null when it was cancelled
     * @throws IOException with what went wrong, in German
     */
    public static Report run(Context context, Listener listener) throws IOException {
        String problem = problem();
        if (problem != null) throw new IOException(problem);
        Cores cores = Cores.phone();
        int most = Engine.sideBySide(context, cores.fast, 0, 0).engines;
        TreeSet<Integer> counts = new TreeSet<>();
        for (int count : new int[]{1, most / 2, most - 2, most - 1, most}) if (count > 0) counts.add(count);
        int steps = counts.size() + 1, step = 1;
        listener.step(step, steps, "Stockfish startet …");
        List<Engine> engines = start(context, most);
        try {
            if (engines.isEmpty()) throw new IOException("Stockfish ließ sich nicht starten.");
            List<long[]> speeds = new ArrayList<>();
            for (int count : counts) {
                if (count > engines.size()) break;
                listener.step(++step, steps, count == 1 ? "Eine Engine allein …" : count + " Engines gleichzeitig …");
                long speed = measure(engines.subList(0, count), listener);
                if (speed < 0) return null;
                if (speed == 0) throw new IOException("Stockfish hat aufgehört zu antworten.");
                Utils.log("Stockfish test: " + count + " engines, " + speed + " nodes per second");
                speeds.add(new long[]{count, speed});
            }
            long[] best = best(speeds);
            String build = Engine.build() == null ? "" : Engine.build().replace('|', ' ');
            Report report = new Report((int) best[0], cores.fast, speeds.get(0)[1], best[1], build);
            SharedPreferences preferences = Features.preferences();
            if (preferences != null) {
                preferences.edit().putString(RESULT, phone() + '|' + report.engines + '|' + report.fastCores + '|'
                    + report.single + '|' + report.together + '|' + build).apply();
            }
            return report;
        } finally {
            for (Engine engine : engines) engine.quit();
        }
    }

    /** The fewest engines that are nearly as fast as the fastest number of them. */
    static long[] best(List<long[]> speeds) {
        long top = 0;
        for (long[] speed : speeds) top = Math.max(top, speed[1]);
        for (long[] speed : speeds) if (speed[1] >= top * ENOUGH) return speed;
        throw new IllegalArgumentException("nothing measured");
    }

    private static List<Engine> start(Context context, int count) {
        List<Engine> engines = new ArrayList<>();
        CountDownLatch started = new CountDownLatch(count);
        for (int i = 0; i < count; i++) {
            new Thread(() -> {
                Engine engine = new Engine(1, 16);
                try {
                    boolean ready = engine.start(context);
                    synchronized (engines) {
                        // One that comes too late is not waited for any more.
                        if (ready && started.getCount() > 0) engines.add(engine);
                        else engine.quit();
                    }
                } finally {
                    started.countDown();
                }
            }, "coach-test-start" + i).start();
        }
        try {
            if (!started.await(START_MS, TimeUnit.MILLISECONDS)) Utils.log("Stockfish test: not every engine started");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        synchronized (engines) {
            while (started.getCount() > 0) started.countDown();
            return new ArrayList<>(engines);
        }
    }

    /** Positions per second of these engines together, 0 when one died, below 0 when it was cancelled. */
    private static long measure(List<Engine> engines, Listener listener) {
        long[] speeds = new long[engines.size()];
        Thread[] threads = new Thread[engines.size()];
        for (int i = 0; i < threads.length; i++) {
            int index = i;
            threads[i] = new Thread(() -> {
                Engine engine = engines.get(index);
                engine.newGame();
                long began = System.nanoTime();
                Engine.Result result = engine.analyse(FENS[index % FENS.length], ENDLESS, 1, null);
                if (result.valid()) speeds[index] = result.nodes * 1_000_000_000L / Math.max(1, System.nanoTime() - began);
            }, "coach-test" + i);
            threads[i].start();
        }
        long until = System.nanoTime() + STEP_MS * 1_000_000L;
        boolean cancelled = false;
        try {
            while (System.nanoTime() < until && !cancelled) {
                Thread.sleep(POLL_MS);
                cancelled = listener.cancelled() || GameReview.isLiveMatch(Utils.topActivity());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cancelled = true;
        }
        for (int i = 0; i < threads.length; i++) {
            while (threads[i].isAlive()) {
                for (Engine engine : engines) engine.stopSearch();
                try {
                    threads[i].join(POLL_MS);
                } catch (InterruptedException e) {
                    // They are ended below; this thread keeps the interrupt for whoever asked for it.
                    for (Engine engine : engines) engine.quit();
                    Thread.currentThread().interrupt();
                    return -1;
                }
            }
        }
        if (cancelled) return -1;
        long sum = 0;
        for (long speed : speeds) {
            if (speed == 0) return 0;
            sum += speed;
        }
        return sum;
    }
}
