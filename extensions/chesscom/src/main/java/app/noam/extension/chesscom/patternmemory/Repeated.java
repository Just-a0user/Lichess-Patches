package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tells a habit from a slip. A mistake is repeated when the same position went wrong in another game too, or when
 * the same kind of mistake is in several of your latest games. Which time controls only count habits is a
 * setting: a slip with seconds on the clock teaches nothing. Plain Java.
 */
final class Repeated {
    /** Time controls as bits. */
    static final int BULLET = 1, BLITZ = 2, RAPID = 4, DAILY = 8;
    /** How many of your latest games show what you do wrong now; over all of them everything repeats. */
    static final int WINDOW = 30;

    private final int classes, times;
    private final Map<String, Integer> kinds = new HashMap<>(), positions = new HashMap<>();

    /**
     * @param classes the time controls (as bits) in which only repeated mistakes count
     * @param times   in how many of the latest games a kind has to be
     */
    Repeated(List<CoachGame> games, String user, int classes, int times) {
        this.classes = classes;
        this.times = times;
        if (classes == 0) return;
        List<CoachGame> mine = new ArrayList<>();
        for (CoachGame game : games) if (PatternMiner.sideOf(game, user) != null) mine.add(game);
        Collections.sort(mine, Comparator.comparing((CoachGame g) -> g.date == null ? "" : g.date).reversed());
        for (int i = 0; i < mine.size(); i++) {
            CoachGame game = mine.get(i);
            boolean white = PatternMiner.sideOf(game, user);
            Set<String> kindsHere = new HashSet<>(), positionsHere = new HashSet<>();
            for (CoachPly ply : game.plies) {
                if (ply.white != white || !ply.isMistake()) continue;
                positionsHere.add(position(ply));
                if (i < WINDOW) kindsHere.add(kind(ply, Motifs.classify(ply)));
            }
            for (String kind : kindsHere) kinds.merge(kind, 1, Integer::sum);
            for (String position : positionsHere) positions.merge(position, 1, Integer::sum);
        }
    }

    /** Whether the mistake counts: always in a time control without the filter, else only as a habit. */
    boolean counts(CoachGame game, CoachPly ply, Motifs.Result why) {
        if ((classes & timeClass(game)) == 0) return true;
        return positions.getOrDefault(position(ply), 0) >= 2 || kinds.getOrDefault(kind(ply, why), 0) >= times;
    }

    /** What went wrong, in which phase and with which piece. */
    private static String kind(CoachPly ply, Motifs.Result why) {
        char[] board = app.noam.extension.chesscom.gamereview.BoardUtil.parseBoard(ply.fenBefore);
        String piece = why.detail.isEmpty()
            ? Motifs.name(board[app.noam.extension.chesscom.gamereview.BoardUtil.square(ply.uci, 0)]) : why.detail;
        return why.motif + "/" + Motifs.phase(board, ply.index) + "/" + piece.trim().split(" ")[0];
    }

    private static String position(CoachPly ply) {
        String[] fields = ply.fenBefore.split(" ");
        return fields[0] + " " + fields[1];
    }

    /** chess.com's own limits: the base time plus 40 increments. 0 when the time control is unknown. */
    static int timeClass(CoachGame game) {
        if (game.link != null && game.link.contains("daily/")) return DAILY;
        if (game.baseSeconds <= 0) return 0;
        int seconds = game.baseSeconds + 40 * game.incrementSeconds;
        return seconds < 180 ? BULLET : seconds < 600 ? BLITZ : RAPID;
    }
}
