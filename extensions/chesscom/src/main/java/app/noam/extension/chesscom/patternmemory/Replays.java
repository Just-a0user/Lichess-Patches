package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

/** Your lost chances: from each game the position before the mistake that cost the most, to play on from. Plain Java. */
final class Replays {
    /** Further behind than this there is not much left to play for. */
    private static final float LOST = -2.5f;
    /** So many of your own moves, and the coach looks at how it went. */
    static final int LOOK_AFTER = 6;

    private Replays() {}

    /** The position before a move of yours, to play again. */
    static WonGames.Chance from(CoachGame game, CoachPly ply, boolean white) {
        WonGames.Chance chance = new WonGames.Chance();
        chance.game = game;
        chance.white = white;
        chance.fen = ply.fenBefore;
        chance.before = ply.index > 0 && ply.index <= game.plies.size() ? game.plies.get(ply.index - 1).uci : null;
        chance.ahead = white ? ply.scoreBefore : -ply.scoreBefore;
        chance.moveNumber = ply.index / 2 + 1;
        chance.played = ply;
        chance.again = true;
        return chance;
    }

    /** The costliest mistake of a game that was not lost already, or null. */
    static CoachPly turning(CoachGame game, boolean white) {
        CoachPly worst = null;
        for (CoachPly ply : game.plies) {
            if (ply.white != white || !ply.isMistake() || (white ? ply.scoreBefore : -ply.scoreBefore) < LOST) continue;
            if (worst == null || ply.loss() > worst.loss()) worst = ply;
        }
        return worst;
    }

    /** One position per game, the newest games first. */
    static List<WonGames.Chance> of(List<CoachGame> games, String user) {
        List<WonGames.Chance> found = new ArrayList<>();
        for (CoachGame game : games) {
            Boolean white = PatternMiner.sideOf(game, user);
            CoachPly ply = white == null ? null : turning(game, white);
            if (ply != null) found.add(from(game, ply, white));
        }
        found.sort((a, b) -> Badges.order(b.game).compareTo(Badges.order(a.game)));
        return found;
    }

    /** How it stands after your moves, against how it stood after the mistake; all from your side, in pawns. */
    static String verdict(float now, float mistake) {
        String stand = "Nach " + LOOK_AFTER + " Zügen " + stand(now) + ".";
        if (now >= mistake + 1) return stand + " Das ist besser als in der Partie nach deinem Fehler.";
        if (now <= mistake - 1) return stand + " In der Partie stand es nach dem Fehler noch etwas besser. Mit Von vorn versuchst du es noch mal.";
        if (now > -1) return stand + " Du hast die Stellung gehalten.";
        return stand + " Das ist etwa wie in der Partie nach dem Fehler. Mit Von vorn versuchst du es noch mal.";
    }

    /** "stehst du auf Gewinn": from your side. */
    static String stand(float ahead) {
        return ahead >= 3 ? "stehst du auf Gewinn" : ahead >= 1 ? "stehst du besser" : ahead > -1 ? "steht es etwa gleich"
            : ahead > -3 ? "stehst du schlechter" : "stehst du auf Verlust";
    }
}
