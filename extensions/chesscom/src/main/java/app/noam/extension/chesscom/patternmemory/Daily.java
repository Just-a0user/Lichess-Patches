package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

/** The puzzles put aside for the widget, one for each of the next days. Plain Java. */
final class Daily {
    static final int DAYS = 14;

    static final class Entry {
        final String key, fen;
        final boolean white;

        Entry(String key, String fen, boolean white) {
            this.key = key;
            this.fen = fen;
            this.white = white;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    /** The day the first one is for, and the last day one was solved on. */
    private long first, solved;

    static Daily decode(String text) {
        Daily daily = new Daily();
        String[] lines = text == null ? new String[0] : text.split("\n");
        try {
            for (int i = 0; i < lines.length; i++) {
                String[] fields = lines[i].split("\t");
                if (i == 0) {
                    if (fields.length != 2) return daily;
                    daily.first = Long.parseLong(fields[0]);
                    daily.solved = Long.parseLong(fields[1]);
                } else if (fields.length == 3) {
                    daily.entries.add(new Entry(fields[0], fields[1], fields[2].equals("w")));
                }
            }
        } catch (NumberFormatException e) {
            return new Daily();
        }
        return daily;
    }

    String encode() {
        StringBuilder out = new StringBuilder().append(first).append('\t').append(solved);
        for (Entry entry : entries) {
            out.append('\n').append(entry.key).append('\t').append(entry.fen).append('\t').append(entry.white ? "w" : "b");
        }
        return out.toString();
    }

    /** Today's, or null before there are any; after the last one they begin again. */
    Entry today(long today) {
        return entries.isEmpty() ? null : entries.get((int) Math.floorMod(today - first, (long) entries.size()));
    }

    /** New ones from today on; today's stays the same all day. */
    void fill(List<Puzzle> puzzles, long today) {
        Entry now = today(today);
        List<Entry> fresh = new ArrayList<>();
        if (now != null) fresh.add(now);
        for (Puzzle puzzle : puzzles) {
            if (fresh.size() == DAYS) break;
            if (now != null && now.key.equals(puzzle.key)) continue;
            fresh.add(new Entry(puzzle.key, puzzle.fen, puzzle.whiteToMove));
        }
        entries.clear();
        entries.addAll(fresh);
        first = today;
    }

    boolean solved(long today) {
        return solved == today;
    }

    /** True when it was today's puzzle. */
    boolean answered(String key, long today) {
        Entry now = today(today);
        if (now == null || !now.key.equals(key)) return false;
        solved = today;
        return true;
    }
}
