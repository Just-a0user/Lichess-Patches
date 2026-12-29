package app.noam.extension.chesscom.patternmemory;

import app.noam.extension.chesscom.gamereview.BoardUtil;

import java.util.EnumSet;
import java.util.Set;

/**
 * The same three questions before every move, for training only: what does the opponent want, what can be checked
 * and taken, is my move safe. And what the right answer is to "what is going on here?". Plain Java.
 */
final class Think {
    enum Kind {
        WIN("Etwas gewinnen", "Hier gab es etwas zu gewinnen."), SAVE("Etwas retten", "Hier war etwas in Gefahr."),
        CALM("Normaler Zug", "Hier war nichts los, da reicht ein sicherer Zug.");

        final String label, told;

        Kind(String label, String told) {
            this.label = label;
            this.told = told;
        }
    }

    static final String ROUTINE = "1. Was will dein Gegner?\n2. Welche Schachs, Schlagzüge und Drohungen gibt es, für dich und für ihn?\n"
        + "3. Ist dein Zug danach sicher?";

    private Think() {}

    static Set<Kind> of(Puzzle puzzle) {
        if (puzzle.calm) return EnumSet.of(Kind.CALM);
        Set<Kind> kinds = danger(puzzle.fen) ? EnumSet.of(Kind.SAVE) : EnumSet.noneOf(Kind.class);
        String idea = Strategy.idea(puzzle.fen, puzzle.solutionUci);
        if (puzzle.mate > 0 || idea.contains("matt") || idea.contains("gewinnt")
            || puzzle.motif != null && (Family.of(puzzle.motif) == Family.GIFT || puzzle.motif == Motif.MISSED_MATE)) kinds.add(Kind.WIN);
        if (kinds.isEmpty()) kinds.add(Kind.CALM);
        return kinds;
    }

    /** What the coach says to an answer. */
    static String reply(Set<Kind> right, Kind picked) {
        if (right.contains(picked)) return "Gut erkannt: " + picked.told;
        return right.iterator().next().told;
    }

    /** Whether the side to move is in check, would lose something if it did nothing, or be mated. */
    static boolean danger(String fen) {
        boolean white = fen.contains(" w ");
        char[] board = BoardUtil.parseBoard(fen);
        if (Exchange.check(board, white)) return true;
        for (int s = 0; s < 64; s++) if (Exchange.wins(board, s, !white) >= 1) return true;
        String[] fields = fen.split(" ");
        fields[1] = white ? "b" : "w";
        if (fields.length > 3) fields[3] = "-";
        return !Mates.inOne(String.join(" ", fields)).isEmpty();
    }

    /** Whether the side to move can take something for nothing or mate. */
    static boolean gain(String fen) {
        boolean white = fen.contains(" w ");
        char[] board = BoardUtil.parseBoard(fen);
        for (int s = 0; s < 64; s++) if (Exchange.wins(board, s, white) >= 1) return true;
        return !Mates.inOne(fen).isEmpty();
    }

    /** Without an engine: nothing hangs after the move, and there is no mate. */
    static boolean safe(String fen, String uci) {
        String after = Repertoire.after(fen, uci);
        return after != null && !gain(after);
    }
}
