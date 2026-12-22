package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

/** Which moves of a game are yours to learn from. */
public final class Explained {
    private Explained() {}

    /** TRUE when you had White, FALSE for Black, null when neither player is you. */
    static Boolean side(CoachGame game) {
        String user = CoachSettings.username();
        if (user.isEmpty()) return null;
        if (user.equalsIgnoreCase(game.white)) return Boolean.TRUE;
        if (user.equalsIgnoreCase(game.black)) return Boolean.FALSE;
        return null;
    }

    /** Whether a text about the move says "you" to its player: always, unless the other side is yours. */
    public static boolean speaksToMover(CoachGame game, CoachPly ply) {
        Boolean side = side(game);
        return side == null || side == ply.white;
    }

    /** Your mistakes in the game, or everyone's when neither player is you. */
    static List<CoachPly> mistakes(CoachGame game) {
        Boolean side = side(game);
        List<CoachPly> mistakes = new ArrayList<>();
        for (CoachPly ply : game.plies) if (ply.isMistake() && (side == null || side == ply.white)) mistakes.add(ply);
        return mistakes;
    }
}
