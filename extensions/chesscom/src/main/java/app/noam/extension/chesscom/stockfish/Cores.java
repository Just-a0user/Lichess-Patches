package app.noam.extension.chesscom.stockfish;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The phone's fast cores and its small, power-saving ones, from what Linux tells every app. A search on a small
 * core takes several times as long, so engines are counted by the fast ones. Plain Java, no Android types.
 */
public final class Cores {
    /** ARM's small cores (A53, A35, A55, A510, A520, A320) and Qualcomm's names for its own, as implementer/part. */
    private static final Set<String> SMALL = new HashSet<>(Arrays.asList("0x41/0xd03", "0x41/0xd04", "0x41/0xd05",
        "0x41/0xd46", "0x41/0xd80", "0x41/0xd8f", "0x51/0x801", "0x51/0x803", "0x51/0x805"));
    /**
     * Without the names, the slowest group counts as small below these shares of the fastest core. Clock rates lie
     * closer together than speeds, because a small core also does less per tick.
     */
    private static final double SMALL_CAPACITY = 0.4, SMALL_CLOCK = 0.65;

    /** Cores worth an engine each, at least 1, and the rest. */
    public final int fast, slow;
    /** Whether the processor has the dot product instructions Stockfish's quicker build needs; null when it is not said. */
    public final Boolean dotProduct;

    private Cores(int fast, int total, Boolean dotProduct) {
        this.fast = Math.max(1, fast);
        this.slow = Math.max(0, total - this.fast);
        this.dotProduct = dotProduct;
    }

    /** Read anew every time: a power-saving mode can switch cores off and on. */
    public static Cores phone() {
        return of(new File("/sys/devices/system/cpu"), new File("/proc/cpuinfo"), Runtime.getRuntime().availableProcessors());
    }

    static Cores of(File cpus, File cpuinfo, int processors) {
        List<String> info = lines(cpuinfo);
        Boolean dot = null;
        String implementer = "";
        List<String> kinds = new ArrayList<>();
        int listed = 0;
        for (String line : info) {
            int colon = line.indexOf(':');
            if (colon < 0) continue;
            String key = line.substring(0, colon).trim(), value = line.substring(colon + 1).trim();
            if (key.equals("processor")) listed++;
            else if (key.equals("CPU implementer")) implementer = value.toLowerCase(java.util.Locale.ROOT);
            else if (key.equals("CPU part")) kinds.add(implementer + "/" + value.toLowerCase(java.util.Locale.ROOT));
            else if (key.equals("Features")) {
                boolean has = Arrays.asList(value.split("\\s+")).contains("asimddp");
                dot = dot == null ? has : dot && has;
            }
        }

        File[] folders = cpus.listFiles((dir, name) -> name.matches("cpu\\d+"));
        int total = Math.max(1, Math.max(processors, folders == null ? 0 : folders.length));
        // Old kernels name one core for all of them; then the names say nothing.
        if (!kinds.isEmpty() && kinds.size() == listed) {
            int small = 0;
            for (String kind : kinds) if (SMALL.contains(kind)) small++;
            // Only the cores that are on are listed. A phone with nothing but small ones uses those.
            return new Cores(small == kinds.size() ? small : kinds.size() - small, total, dot);
        }
        int fast = fast(folders, "cpu_capacity", SMALL_CAPACITY);
        if (fast == 0) fast = fast(folders, "cpufreq/cpuinfo_max_freq", SMALL_CLOCK);
        // Nothing can be read: half of them, as most phones have it.
        return new Cores(fast > 0 ? fast : total / 2, total, dot);
    }

    /** The cores that are not in the slowest group, by one number per core; 0 when no core has it. */
    private static int fast(File[] folders, String file, double small) {
        List<Long> speeds = new ArrayList<>();
        for (File folder : folders == null ? new File[0] : folders) {
            List<String> text = lines(new File(folder, file));
            try {
                long speed = text.isEmpty() ? 0 : Long.parseLong(text.get(0).trim());
                if (speed > 0) speeds.add(speed);
            } catch (NumberFormatException ignored) {
                // Not a number: this core says nothing.
            }
        }
        if (speeds.isEmpty()) return 0;
        long top = java.util.Collections.max(speeds), low = java.util.Collections.min(speeds);
        if (low >= top * small) return speeds.size();
        int fast = 0;
        for (long speed : speeds) if (speed > low) fast++;
        return fast;
    }

    /** Empty when the file is not there or the phone does not let apps read it. */
    private static List<String> lines(File file) {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) lines.add(line);
        } catch (IOException | SecurityException ignored) {
            // What was read so far is all there is.
        }
        return lines;
    }

    @Override
    public String toString() {
        return fast + " fast, " + slow + " small";
    }
}
