package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Brings a puzzle you got wrong back after 1, 3, 7, 21 and 60 days, until it sits. A wrong answer starts it
 * again at one day. One solved at once comes back a single time, after a week: it may have been luck. Plain data, no Android types; days are counted from the epoch in local time.
 */
public final class Repetition {
    /** Days until a puzzle comes back, by how often it was solved since the last wrong answer. */
    private static final int[] DAYS = {1, 3, 7, 21, 60};
    /** The stage of one that was solved at once, and how long it waits. */
    private static final int CHECK = DAYS.length, CHECK_DAYS = 7;

    private static final class Entry {
        int stage;
        long due;
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    /** Reads what {@link #encode()} wrote; lines it cannot read are dropped. */
    public static Repetition decode(String text) {
        Repetition repetition = new Repetition();
        if (text == null) return repetition;
        for (String line : text.split("\n")) {
            String[] f = line.split("\t");
            if (f.length != 3) continue;
            try {
                Entry entry = new Entry();
                entry.stage = Math.max(0, Math.min(CHECK, Integer.parseInt(f[1])));
                entry.due = Long.parseLong(f[2]);
                repetition.entries.put(f[0], entry);
            } catch (NumberFormatException ignored) {
                // A damaged line only loses its own puzzle.
            }
        }
        return repetition;
    }

    public String encode() {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, Entry> e : entries.entrySet()) {
            out.append(e.getKey()).append('\t').append(e.getValue().stage).append('\t').append(e.getValue().due).append('\n');
        }
        return out.toString();
    }

    /**
     * Records an answer. True when the puzzle is finished: solved
     * after its last wait. Solving one again before it is due does not move it forward.
     */
    public boolean answer(String key, boolean correct, long today) {
        Entry entry = entries.get(key);
        if (!correct) {
            if (entry == null) entries.put(key, entry = new Entry());
            entry.stage = 0;
            entry.due = today + DAYS[0];
            return false;
        }
        if (entry == null) {
            entries.put(key, entry = new Entry());
            entry.stage = CHECK;
            entry.due = today + CHECK_DAYS;
            return false;
        }
        if (left(entry, today) > 0) return false;
        if (entry.stage + 1 >= DAYS.length) {
            entries.remove(key);
            return true;
        }
        entry.stage++;
        entry.due = today + DAYS[entry.stage];
        return false;
    }

    public boolean scheduled(String key) {
        return entries.containsKey(key);
    }

    public boolean due(String key, long today) {
        Entry entry = entries.get(key);
        return entry != null && left(entry, today) == 0;
    }

    /** Days until the puzzle is back, or -1 when it is not scheduled. */
    public int daysLeft(String key, long today) {
        Entry entry = entries.get(key);
        return entry == null ? -1 : left(entry, today);
    }

    /** A wait longer than there is comes from a clock that was wrong: such a puzzle is due. */
    private static int left(Entry entry, long today) {
        long days = entry.due - today;
        return days <= 0 || days > DAYS[DAYS.length - 1] ? 0 : (int) days;
    }

    /** How many were solved at once and only wait for their one check. */
    public int once() {
        int count = 0;
        for (Entry entry : entries.values()) if (entry.stage == CHECK) count++;
        return count;
    }

    public int size() {
        return entries.size();
    }

    /** How many of these puzzles are due today. */
    public int dueCount(List<Puzzle> puzzles, long today) {
        int count = 0;
        for (Puzzle puzzle : puzzles) if (due(puzzle.key, today)) count++;
        return count;
    }

    /**
     * What to practise today: the due puzzles, then new ones in the order given (worst first), without
     * the finished ones and those still waiting for their day.
     */
    public List<Puzzle> today(List<Puzzle> puzzles, Set<String> done, long today, int limit) {
        List<Puzzle> due = new ArrayList<>(), fresh = new ArrayList<>();
        for (Puzzle puzzle : puzzles) {
            if (due(puzzle.key, today)) due.add(puzzle);
            else if (!scheduled(puzzle.key) && !done.contains(puzzle.key)) fresh.add(puzzle);
        }
        Collections.sort(due, (a, b) -> Long.compare(entries.get(a.key).due, entries.get(b.key).due));
        due.addAll(fresh);
        return new ArrayList<>(due.subList(0, Math.min(Math.max(0, limit), due.size())));
    }
}
