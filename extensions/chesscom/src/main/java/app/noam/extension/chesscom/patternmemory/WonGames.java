package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

/** Games you were winning and did not win, with the last position in which you still were. Plain Java. */
final class WonGames {
    /** Pawns ahead that should be enough. */
    static final float WINNING = 3f;

    private WonGames() {}

    static final class Chance {
        CoachGame game;
        boolean white;
        /** The position to play on from, with you to move, and the move that led to it. */
        String fen, before;
        /** Pawns ahead in it, from your side; above 90 it is a forced mate. */
        float ahead;
        int moveNumber;
        /** One of the endgames to practise instead of a game of yours; the game and the move played are null then. */
        Endgames endgame;
        /** From {@link Replays}: a position before a mistake, not one you were winning in. */
        boolean again;
        /** What you played there. */
        CoachPly played;

        String opponent() {
            return white ? game.black : game.white;
        }

        String advantage() {
            if (ahead > 90) return "Matt war möglich";
            return String.format(java.util.Locale.GERMAN, "%.0f Bauern vorne", ahead);
        }
    }

    /** One position per game, the newest games first. */
    static List<Chance> of(List<CoachGame> games, String user) {
        List<Chance> chances = new ArrayList<>();
        for (CoachGame game : games) {
            Boolean white = PatternMiner.sideOf(game, user);
            int result = white == null ? GameFilter.ALL : GameFilter.result(game, white);
            if (result != GameFilter.LOST && result != GameFilter.DRAWN) continue;
            Chance last = null;
            for (CoachPly ply : game.plies) {
                float ahead = white ? ply.scoreBefore : -ply.scoreBefore;
                if (ply.white != white || ahead < WINNING) continue;
                last = new Chance();
                last.game = game;
                last.white = white;
                last.fen = ply.fenBefore;
                last.before = ply.index > 0 ? game.plies.get(ply.index - 1).uci : null;
                last.ahead = ahead;
                last.moveNumber = ply.index / 2 + 1;
                last.played = ply;
            }
            if (last != null) chances.add(last);
        }
        chances.sort((a, b) -> Badges.order(b.game).compareTo(Badges.order(a.game)));
        return chances;
    }
}
