package app.noam.extension.chesscom.patternmemory;

import java.util.Locale;

/**
 * Whether your mistakes come from the clock: how often you go wrong in time trouble, in moves played
 * at once and in the calm rest. Only games whose clock chess.com gave count. Plain Java.
 */
public final class TimeStats {
    /** Your first moves of a game are known by heart, so playing them fast says nothing. */
    private static final int SKIPPED_MOVES = 5;
    /** Fewer moves than this in a group are too few for a percentage. */
    private static final int ENOUGH = 20;

    public static final int TROUBLE = 0, FAST = 1, CALM = 2;
    public final int[] moves = new int[3];
    public final int[] mistakes = new int[3];
    public int games;

    /** Counts one game for the side given; does nothing without a clock. */
    void add(CoachGame game, boolean white) {
        if (game.baseSeconds <= 0) return;
        boolean counted = false;
        for (CoachPly ply : game.plies) {
            if (ply.white != white || ply.index / 2 < SKIPPED_MOVES || ply.clock < 0) continue;
            CoachPly before = ply.index >= 2 ? game.plies.get(ply.index - 2) : null;
            if (before == null || before.clock < 0) continue;
            int group = group(game.baseSeconds, before.clock, before.clock - ply.clock + game.incrementSeconds);
            moves[group]++;
            if ("mistake".equals(ply.judgment) || "blunder".equals(ply.judgment)) mistakes[group]++;
            counted = true;
        }
        if (counted) games++;
    }

    /** The group of a move played with {@code left} seconds on the clock that took {@code spent}. */
    static int group(int base, float left, float spent) {
        if (left <= Math.max(10f, base * 0.1f)) return TROUBLE;
        if (spent <= Math.max(1.5f, Math.min(3f, base / 200f))) return FAST;
        return CALM;
    }

    /** Mistakes per 100 moves. */
    public float rate(int group) {
        return moves[group] == 0 ? 0f : 100f * mistakes[group] / moves[group];
    }

    public boolean empty() {
        return games == 0;
    }

    public String describe() {
        String[] names = {"In Zeitnot", "Sofort gezogen", "In Ruhe gezogen"};
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            if (moves[i] == 0) continue;
            out.append(String.format(Locale.GERMAN, "%s: %d Fehler in %d Zügen (%.0f %%)\n", names[i], mistakes[i],
                moves[i], rate(i)));
        }
        return out.append(advice()).toString().trim();
    }

    private String advice() {
        if (moves[CALM] < ENOUGH) return "Für ein Fazit fehlen noch Partien.";
        float calm = Math.max(1f, rate(CALM));
        boolean trouble = moves[TROUBLE] >= ENOUGH && rate(TROUBLE) >= 1.5f * calm;
        boolean fast = moves[FAST] >= ENOUGH && rate(FAST) >= 1.3f * calm;
        if (trouble && fast) return "Du verlierst durch beides: zu schnelle Züge und Zeitnot am Ende.";
        if (trouble) return "Die Zeitnot kostet dich am meisten. Spiel am Anfang zügiger oder mit mehr Bedenkzeit.";
        if (fast) return "Du ziehst oft zu schnell. Nimm dir vor jedem Zug kurz Zeit und prüfe, was hängt.";
        return "Die Uhr ist nicht dein Hauptproblem. Deine Fehler passieren auch in Ruhe.";
    }
}
