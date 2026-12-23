package app.noam.extension.chesscom.stockfish;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import app.noam.extension.chesscom.patternmemory.HeatGuard;

/** Plain self-check of the core model, the sizing and the pool, with engines that misbehave. See PatternMemoryCheck. */
public final class EnginePoolCheck {
    private static int failures;

    public static void main(String[] args) throws Exception {
        cores();
        setup();
        normal();
        dying();
        badPosition();
        dead();
        pausing();
        ending();
        fewer();
        silent();
        headroom();
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        // An engine thread that is left over would keep a program without this alive; none may be.
        if (failures > 0) System.exit(1);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) failures++;
    }

    // The core model.

    private static void cores() throws IOException {
        // Galaxy S25 FE: Exynos 2400, 4x A520, 3x A720, 2x A720, 1x X4.
        Cores s25 = phone(10, "0x41", "4x0xd80 5x0xd81 1x0xd82", null, "4x1956000 3x2592000 2x2900000 1x3207000", true);
        check("S25 FE has 6 fast cores: " + s25, s25.fast == 6 && s25.slow == 4 && s25.dotProduct);
        check("5 for you, 6 overnight", EngineSetup.autoCores(s25, false) == 5 && EngineSetup.autoCores(s25, true) == 6);
        Cores clocks = phone(10, null, null, null, "4x1956000 3x2592000 2x2900000 1x3207000", null);
        check("the same by clock rates alone", clocks.fast == 6 && clocks.slow == 4 && clocks.dotProduct == null);
        Cores capacity = phone(10, null, null, "4x280 5x790 1x1024", "10x1000000", null);
        check("the capacity comes before the clock", capacity.fast == 6);
        // Snapdragon 6 Gen 1 (Honor Magic 7 Lite): the clock rates lie close together, the names do not lie.
        Cores honor = phone(8, "0x41", "4x0xd05 4x0xd41", "4x558 4x1024", "4x1804800 4x2208000", true);
        check("4 fast ones by their names: " + honor, honor.fast == 4 && honor.slow == 4);
        Cores kryo = phone(8, "0x51", "4x0x803 4x0x802", null, null, false);
        check("Qualcomm's own names", kryo.fast == 4 && !kryo.dotProduct);
        Cores same = phone(8, "0x41", "8x0xd03", null, "4x1512000 4x2016000", false);
        check("only small ones count as they are", same.fast == 8 && same.slow == 0);
        Cores middle = phone(8, null, null, "4x160 2x490 2x1024", null, null);
        check("only the slowest group is small", middle.fast == 4);
        Cores big = phone(8, null, null, "6x450 2x1024", null, null);
        check("two groups of big cores", big.fast == 8);
        Cores saving = phone(10, "0x41", "4x0xd80 3x0xd81", null, null, true);
        check("switched off cores do not count: " + saving, saving.fast == 3 && saving.slow == 7);
        Cores old = phone(4, "0x41", "1x0xc07", null, "4x1200000", null);
        check("an old kernel names one core for all", old.fast == 4);
        Cores none = Cores.of(new File("/does/not/exist"), new File("/does/not/exist"), 8);
        check("nothing readable: half of them", none.fast == 4 && none.slow == 4);
        check("a single core", Cores.of(new File("/none"), new File("/none"), 1).fast == 1);
        Cores broken = phone(4, null, null, "4xgarbage", "4x0", null);
        check("numbers that are none", broken.fast == 2);
    }

    /** A made-up /sys and /proc; each text is "count x value" per group, null where the phone does not let apps read. */
    private static Cores phone(int processors, String implementer, String kinds, String capacities, String clocks,
                               Boolean dot) throws IOException {
        File root = Files.createTempDirectory("cores").toFile();
        File cpus = new File(root, "cpu");
        List<String> capacity = expand(capacities), clock = expand(clocks), kind = expand(kinds);
        for (int i = 0; i < processors; i++) {
            File cpu = new File(cpus, "cpu" + i + "/cpufreq");
            if (!cpu.mkdirs()) throw new IOException("no folder");
            if (i < capacity.size()) write(new File(cpu.getParentFile(), "cpu_capacity"), capacity.get(i) + "\n");
            if (i < clock.size()) write(new File(cpu, "cpuinfo_max_freq"), clock.get(i) + "\n");
        }
        // Folders next to them that are no cores.
        if (!new File(cpus, "cpufreq").mkdirs() || !new File(cpus, "cpuidle").mkdirs()) throw new IOException("no folder");
        StringBuilder info = new StringBuilder();
        for (int i = 0; i < Math.max(kind.size(), kind.size() == 1 ? processors : 0); i++) {
            info.append("processor\t: ").append(i).append('\n');
            if (i >= kind.size()) continue;
            info.append("Features\t: fp asimd aes").append(Boolean.TRUE.equals(dot) ? " asimddp" : "").append('\n')
                .append("CPU implementer\t: ").append(implementer).append("\nCPU part\t: ").append(kind.get(i)).append("\n\n");
        }
        File cpuinfo = new File(root, "cpuinfo");
        if (kinds != null) write(cpuinfo, info.toString());
        return Cores.of(cpus, cpuinfo, processors);
    }

    private static List<String> expand(String groups) {
        List<String> out = new ArrayList<>();
        for (String group : groups == null ? new String[0] : groups.split(" ")) {
            int x = group.indexOf('x');
            for (int i = 0; i < Integer.parseInt(group.substring(0, x)); i++) out.add(group.substring(x + 1));
        }
        return out;
    }

    private static void write(File file, String text) throws IOException {
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static void setup() {
        EngineSetup s = EngineSetup.plan(6, 0, 18, 7_300, 2_800, 220, false);
        check("8 GB: six engines with 16 MB", s.engines == 6 && s.hashMb == 16);
        check("8 GB, little of it free", EngineSetup.plan(6, 0, 18, 7_300, 1_300, 220, false).engines == 2);
        check("memory is short", EngineSetup.plan(6, 0, 18, 7_300, 2_800, 220, true).engines == 1);
        check("4 GB", EngineSetup.plan(6, 0, 12, 3_700, 1_900, 150, false).engines == 3);
        check("2 GB", EngineSetup.plan(4, 0, 12, 1_900, 700, 100, false).engines == 1);
        check("nothing known", EngineSetup.plan(4, 0, 12, 0, 0, 0, false).engines == 1);
        EngineSetup hash = EngineSetup.plan(5, 256, 12, 7_300, 2_800, 220, false);
        check("a hash set by hand is shared: " + hash.engines + " x " + hash.hashMb, hash.engines == 5 && hash.hashMb == 51);
        check("a deep night gets more hash", EngineSetup.plan(6, 0, 22, 7_300, 3_500, 220, false).hashMb == 32);
        check("one short game needs one engine", EngineSetup.worth(5, 12, 60) == 1);
        check("a deep one takes them all", EngineSetup.worth(5, 18, 60) == 5 && EngineSetup.worth(5, 12, 2_000) == 5);
        check("limits grow with the depth", EngineSetup.nodeLimit(12) == 1_000_000 && EngineSetup.nodeLimit(22) > EngineSetup.nodeLimit(18));
    }

    // The pool.

    /** What one engine does wrong. */
    private enum Fault { NONE, DIES_ONCE, NEVER_STARTS, DIES_ALWAYS, THROWS }

    private static class Fake implements EnginePool.Worker<String> {
        final Fault fault;
        final AtomicInteger running, most;
        final int bad;
        final long takesMs;
        volatile boolean up, stop;
        int searches, starts;
        volatile int quits;

        Fake(Fault fault, long takesMs, int bad, AtomicInteger running, AtomicInteger most) {
            this.fault = fault;
            this.takesMs = takesMs;
            this.bad = bad;
            this.running = running;
            this.most = most;
        }

        @Override
        public boolean start() {
            starts++;
            return up = fault != Fault.NEVER_STARTS;
        }

        @Override
        public void newGame() {}

        @Override
        public String search(EnginePool.Task<String> task, int position, boolean second) {
            if (!up) return null;
            stop = false;
            int now = running.incrementAndGet();
            synchronized (most) {
                most.set(Math.max(most.get(), now));
            }
            long until = System.nanoTime() + takesMs * 1_000_000L;
            while (System.nanoTime() < until && !stop) sleep(1);
            running.decrementAndGet();
            searches++;
            if (fault == Fault.THROWS && searches == 2) throw new IllegalStateException("broken");
            if (fault == Fault.DIES_ALWAYS || fault == Fault.DIES_ONCE && searches == 3 || position == bad && ((Game) task).number == 0) {
                up = false;
                return null;
            }
            return stop ? "cut off" : "found";
        }

        @Override
        public void stop() {
            stop = true;
        }

        @Override
        public void quit() {
            up = false;
            quits++;
        }
    }

    private static final class Game extends EnginePool.Task<String> {
        final int number, positions;
        final int[] first, second;
        final List<String> wrong = new ArrayList<>();

        Game(int number, int from, int to) {
            super(from, to);
            this.number = number;
            positions = to;
            first = new int[to];
            second = new int[to];
        }

        @Override
        protected void found(int position, boolean again, String result) {
            if (!result.equals("found")) wrong.add(position + " " + result);
            if (again) second[position]++;
            else {
                first[position]++;
                // Every seventh move is a mistake.
                if (position % 7 == 3) again(position);
            }
        }

        boolean complete(int from) {
            for (int i = 0; i < positions; i++) {
                if (first[i] != (i < from ? 0 : 1) || second[i] != (i >= from && i % 7 == 3 ? 1 : 0)) return false;
            }
            return wrong.isEmpty();
        }
    }

    private static class Work implements EnginePool.Control<String> {
        final int games, positions, from;
        final List<Game> done = new ArrayList<>();
        final Thread caller = Thread.currentThread();
        int next, allowed, lastGame = -1, lastFound = -1;
        boolean orderly = true;

        Work(int games, int positions, int from, int allowed) {
            this.games = games;
            this.positions = positions;
            this.from = from;
            this.allowed = allowed;
        }

        @Override
        public EnginePool.Task<String> next() {
            return next < games ? new Game(next++, from, positions) : null;
        }

        @Override
        public int allowed() {
            orderly &= Thread.currentThread() == caller;
            return allowed;
        }

        @Override
        public void progress(EnginePool.Task<String> task, int found) {
            int game = ((Game) task).number;
            orderly &= Thread.currentThread() == caller && (game > lastGame || game == lastGame && found >= lastFound);
            lastGame = game;
            lastFound = found;
        }

        @Override
        public void done(EnginePool.Task<String> task) {
            Game game = (Game) task;
            orderly &= Thread.currentThread() == caller && game.number == done.size();
            done.add(game);
        }

        boolean complete() {
            int complete = 0;
            for (Game game : done) if (!game.failed() && game.complete(from)) complete++;
            return complete == games && orderly;
        }
    }

    private static final AtomicInteger RUNNING = new AtomicInteger(), MOST = new AtomicInteger();

    private static List<Fake> engines(long takesMs, int bad, Fault... faults) {
        MOST.set(0);
        List<Fake> engines = new ArrayList<>();
        for (Fault fault : faults) engines.add(new Fake(fault, takesMs, bad, RUNNING, MOST));
        return engines;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static boolean gone(List<Fake> engines) {
        for (Fake engine : engines) if (engine.up || engine.quits == 0) return false;
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if (thread.getName().startsWith("coach-engine-") && thread.isAlive()) {
                try {
                    thread.join(500);
                } catch (InterruptedException e) {
                    return false;
                }
                if (thread.isAlive()) return false;
            }
        }
        return RUNNING.get() == 0;
    }

    private static void normal() {
        for (int count : new int[]{1, 2, 5}) {
            Fault[] none = new Fault[count];
            Arrays.fill(none, Fault.NONE);
            List<Fake> engines = engines(1, -1, none);
            Work work = new Work(6, 61, 0, count);
            EnginePool.End end = new EnginePool<>(engines).run(work);
            check(count + " engines: every position once, games in order", end == EnginePool.End.FINISHED && work.complete() && gone(engines));
            check(count + " engines search side by side: " + MOST.get(), MOST.get() == count);
        }
        List<Fake> engines = engines(1, -1, Fault.NONE, Fault.NONE);
        Work known = new Work(3, 20, 8, 2);
        check("known positions are left out", new EnginePool<>(engines).run(known) == EnginePool.End.FINISHED && known.complete());
        Work empty = new Work(5, 0, 0, 2);
        check("games with nothing to search", new EnginePool<>(engines(1, -1, Fault.NONE, Fault.NONE)).run(empty) == EnginePool.End.FINISHED
            && empty.done.size() == 5);
        check("no games at all", new EnginePool<>(engines(1, -1, Fault.NONE)).run(new Work(0, 0, 0, 1)) == EnginePool.End.FINISHED);
    }

    private static void dying() {
        for (Fault fault : new Fault[]{Fault.DIES_ONCE, Fault.NEVER_STARTS, Fault.DIES_ALWAYS}) {
            List<Fake> engines = engines(1, -1, fault, Fault.NONE, Fault.NONE);
            Work work = new Work(4, 40, 0, 3);
            EnginePool.End end = new EnginePool<>(engines).run(work);
            check(fault + ": the others do its share", end == EnginePool.End.FINISHED && work.complete() && gone(engines));
        }
        List<Fake> alone = engines(1, -1, Fault.DIES_ONCE);
        Work work = new Work(2, 30, 0, 1);
        check("a single engine is started again", new EnginePool<>(alone).run(work) == EnginePool.End.FINISHED && work.complete()
            && alone.get(0).starts == 2);
        // With the first engine gone for good, "one engine only" must mean one of the others.
        List<Fake> first = engines(1, -1, Fault.NEVER_STARTS, Fault.NONE);
        Work half = new Work(2, 30, 0, 2) {
            @Override
            public int allowed() {
                return first.get(0).starts >= 3 ? 1 : 2;
            }
        };
        check("half power without the first engine", new EnginePool<>(first).run(half) == EnginePool.End.FINISHED && half.complete());
        List<Fake> throwing = engines(1, -1, Fault.THROWS, Fault.NONE);
        EnginePool<String> pool = new EnginePool<>(throwing);
        check("a bug ends the run, not the app", pool.run(new Work(3, 40, 0, 2)) == EnginePool.End.FAILED && pool.problem() != null && gone(throwing));
    }

    private static void badPosition() {
        for (Fault[] faults : new Fault[][]{{Fault.NONE}, {Fault.NONE, Fault.NONE, Fault.NONE}}) {
            List<Fake> engines = engines(1, 17, faults);
            Work work = new Work(4, 40, 0, faults.length);
            EnginePool.End end = new EnginePool<>(engines).run(work);
            boolean others = work.done.size() == 4 && work.done.get(0).failed();
            for (int i = 1; others && i < 4; i++) others = !work.done.get(i).failed() && work.done.get(i).complete(0);
            check(faults.length + " engines: a position that kills every one costs its game only", end == EnginePool.End.FINISHED && others && gone(engines));
        }
    }

    private static void dead() {
        long began = System.nanoTime();
        List<Fake> never = engines(1, -1, Fault.NEVER_STARTS, Fault.NEVER_STARTS, Fault.NEVER_STARTS);
        check("none starts", new EnginePool<>(never).run(new Work(9, 40, 0, 3)) == EnginePool.End.NO_START && gone(never));
        List<Fake> dead = engines(1, -1, Fault.DIES_ALWAYS);
        Work work = new Work(9, 40, 0, 1);
        check("one that always dies", new EnginePool<>(dead).run(work) == EnginePool.End.NO_START && gone(dead));
        for (Game game : work.done) check("no half game is handed out as a whole one", game.failed());
        check("and that is noticed soon", System.nanoTime() - began < 3_000_000_000L);
    }

    private static void pausing() {
        List<Fake> engines = engines(40, -1, Fault.NONE, Fault.NONE, Fault.NONE, Fault.NONE);
        long began = System.nanoTime();
        List<Integer> duringPause = Collections.synchronizedList(new ArrayList<>());
        Work work = new Work(2, 60, 0, 4) {
            @Override
            public int allowed() {
                long ms = (System.nanoTime() - began) / 1_000_000L;
                boolean pause = ms > 300 && ms < 2_500;
                // Everything stops within one look after the pause began.
                if (ms > 700 && ms < 2_400) duringPause.add(RUNNING.get());
                return pause ? 0 : 4;
            }
        };
        EnginePool.End end = new EnginePool<>(engines).run(work);
        check("a pause stops every engine: " + duringPause, !duringPause.isEmpty() && Collections.max(duringPause) == 0);
        check("nothing cut off counts, nothing is lost", end == EnginePool.End.FINISHED && work.complete() && gone(engines));
    }

    private static void ending() {
        List<Fake> engines = engines(5_000, -1, Fault.NONE, Fault.NONE, Fault.NONE);
        long began = System.nanoTime();
        Work work = new Work(2, 60, 0, 3) {
            @Override
            public int allowed() {
                return System.nanoTime() - began > 300_000_000L ? -1 : 3;
            }
        };
        EnginePool.End end = new EnginePool<>(engines).run(work);
        long took = (System.nanoTime() - began) / 1_000_000L;
        check("cancelled in the middle of long searches: " + took + " ms", end == EnginePool.End.STOPPED && took < 1_500 && gone(engines));
        List<Fake> unused = engines(1, -1, Fault.NONE);
        check("cancelled before it began", new EnginePool<>(unused).run(new Work(2, 60, 0, -1)) == EnginePool.End.STOPPED
            && unused.get(0).starts == 0 && gone(unused));
        List<Fake> thrown = engines(20, -1, Fault.NONE, Fault.NONE);
        boolean passed = false;
        try {
            new EnginePool<>(thrown).run(new Work(2, 60, 0, 2) {
                @Override
                public void progress(EnginePool.Task<String> task, int found) {
                    if (found > 5) throw new IllegalStateException("the screen is gone");
                }
            });
        } catch (IllegalStateException e) {
            passed = true;
        }
        check("an error in the caller leaves no engine behind", passed && gone(thrown));
    }

    private static void fewer() {
        List<Fake> engines = engines(4, -1, Fault.NONE, Fault.NONE, Fault.NONE, Fault.NONE);
        Work work = new Work(2, 60, 0, 2);
        check("half power", new EnginePool<>(engines).run(work) == EnginePool.End.FINISHED && work.complete() && MOST.get() == 2
            && engines.get(2).starts == 0);
    }

    /** One that never answers while it starts takes no position with it and is ended with the work. */
    private static void silent() {
        List<Fake> engines = engines(1, -1, Fault.NONE);
        Fake mute = new Fake(Fault.NONE, 1, -1, RUNNING, MOST) {
            @Override
            public boolean start() {
                starts++;
                while (quits == 0) sleep(5);
                return false;
            }
        };
        engines.add(0, mute);
        long began = System.nanoTime();
        Work work = new Work(3, 40, 0, 2);
        EnginePool.End end = new EnginePool<>(engines).run(work);
        check("one that never starts holds up nobody", end == EnginePool.End.FINISHED && work.complete() && gone(engines)
            && System.nanoTime() - began < 2_000_000_000L);
    }

    private static void headroom() {
        HeatGuard guard = new HeatGuard(40, true);
        check("Android's forecast slows it down", guard.update(30, 0, 0.97f, true, 80) == HeatGuard.Mode.SLOW);
        check("until it is clearly cooler", guard.update(30, 0, 0.9f, true, 80) == HeatGuard.Mode.SLOW
            && guard.update(30, 0, 0.7f, true, 80) == HeatGuard.Mode.FULL);
        check("no forecast changes nothing", guard.update(30, 0, Float.NaN, true, 80) == HeatGuard.Mode.FULL);
    }
}
