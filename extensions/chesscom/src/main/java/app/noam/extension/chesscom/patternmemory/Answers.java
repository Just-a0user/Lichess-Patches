package app.noam.extension.chesscom.patternmemory;

import java.util.EnumMap;
import java.util.Map;

/** How your first tries at puzzles went: the latest ones, and all of them by kind of mistake. Plain Java. */
final class Answers {
    /** The latest answers say how hard the next puzzles may be; before {@link #ENOUGH} of them they stay easy. */
    private static final int LATEST = 20, ENOUGH = 8;

    /** '1' for right and '0' for wrong, the newest last. */
    private String latest = "";
    /** Right and tried by kind. */
    private final Map<Motif, int[]> kinds = new EnumMap<>(Motif.class);

    /** Reads what {@link #encode} wrote; what it cannot read is left out. */
    static Answers decode(String text) {
        Answers answers = new Answers();
        if (text == null) return answers;
        String[] parts = text.split("\\|", -1);
        if (parts[0].matches("[01]*")) answers.latest = shorter(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            String[] f = parts[i].split(":");
            try {
                int right = Integer.parseInt(f[1]), tried = Integer.parseInt(f[2]);
                if (right >= 0 && right <= tried && tried > 0) answers.kinds.put(Motif.valueOf(f[0]), new int[]{right, tried});
            } catch (RuntimeException ignored) {
                // A kind of mistake this version does not know, or a damaged entry.
            }
        }
        return answers;
    }

    String encode() {
        StringBuilder out = new StringBuilder(latest);
        for (Map.Entry<Motif, int[]> kind : kinds.entrySet()) {
            out.append('|').append(kind.getKey().name()).append(':').append(kind.getValue()[0]).append(':').append(kind.getValue()[1]);
        }
        return out.toString();
    }

    void add(Motif motif, boolean right) {
        latest = shorter(latest + (right ? '1' : '0'));
        if (motif == null) return;
        int[] kind = kinds.computeIfAbsent(motif, m -> new int[2]);
        if (right) kind[0]++;
        kind[1]++;
    }

    private static String shorter(String answers) {
        return answers.substring(Math.max(0, answers.length() - LATEST));
    }

    /** From {@link Choice#EASY} to {@link Choice#HARD}: harder once most of your answers are right. */
    int level() {
        if (latest.length() < ENOUGH) return Choice.EASY;
        int right = 0;
        for (char answer : latest.toCharArray()) if (answer == '1') right++;
        float share = (float) right / latest.length();
        return share >= 0.8f ? Choice.HARD : share >= 0.55f ? Choice.MIDDLE : Choice.EASY;
    }

    static String name(int level) {
        return level == Choice.HARD ? "Schwer" : level == Choice.MIDDLE ? "Mittel" : "Leicht";
    }

    /** Right and tried of one kind, or null before the first try. */
    int[] of(Motif motif) {
        return kinds.get(motif);
    }

    Map<Motif, int[]> kinds() {
        return kinds;
    }

    int tried() {
        int tried = 0;
        for (int[] kind : kinds.values()) tried += kind[1];
        return tried;
    }
}
