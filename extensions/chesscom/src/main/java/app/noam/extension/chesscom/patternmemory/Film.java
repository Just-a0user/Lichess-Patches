package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A finished game told in about two minutes: the moves run by while the coach says how it stands, and it stops at the
 * places that mattered for you to find the move. Plain Java.
 */
final class Film {
    /** More stops than this and it is no film any more. */
    private static final int STOPS = 4;

    static final class Scene {
        /** The half-moves to play while {@link #text} is said: from the first up to but without the second. */
        final int from, to;
        final String text;
        /** Where you are asked for the move, or null; the game's move is then half-move {@link #to}. */
        final CoachPly stop;

        Scene(int from, int to, String text, CoachPly stop) {
            this.from = from;
            this.to = to;
            this.text = text;
            this.stop = stop;
        }
    }

    private Film() {}

    static List<Scene> of(CoachGame game, boolean white) {
        List<CoachPly> stops = new ArrayList<>(Recap.questions(game, white));
        while (stops.size() > STOPS) stops.remove(cheapest(stops));
        Collections.sort(stops, (a, b) -> Integer.compare(a.index, b.index));
        List<Scene> scenes = new ArrayList<>();
        int at = 0;
        for (CoachPly stop : stops) {
            // A question about the move after the last one would only repeat its answer.
            if (stop.index < at) continue;
            scenes.add(new Scene(at, stop.index, scenes.isEmpty() ? start(game, white, stop.index) : between(game, white, stop.index), stop));
            at = stop.index + 1;
        }
        scenes.add(new Scene(at, game.plies.size(), scenes.isEmpty() ? start(game, white, game.plies.size()) + " " + end(game, white)
            : end(game, white), null));
        return scenes;
    }

    private static CoachPly cheapest(List<CoachPly> stops) {
        CoachPly least = stops.get(0);
        for (CoachPly ply : stops) if (ply.loss() < least.loss()) least = ply;
        return least;
    }

    private static String start(CoachGame game, boolean white, int until) {
        return "Deine Partie gegen " + (white ? game.black : game.white) + ". Du hast " + (white ? "Weiß" : "Schwarz") + "."
            + (until < 2 ? "" : " " + stand(game, white, until));
    }

    private static String between(CoachGame game, boolean white, int until) {
        return "Weiter geht es. " + stand(game, white, until);
    }

    private static String stand(CoachGame game, boolean white, int until) {
        if (until >= game.plies.size()) return "";
        CoachPly ply = game.plies.get(until);
        return "Vor Zug " + (ply.index / 2 + 1) + " " + Replays.stand(white ? ply.scoreBefore : -ply.scoreBefore) + ".";
    }

    private static String end(CoachGame game, boolean white) {
        int result = GameFilter.result(game, white);
        String over = game.plies.isEmpty() ? "" : "Nach " + ((game.plies.size() + 1) / 2) + " Zügen ist Schluss. ";
        Recap recap = Recap.of(game, white ? game.white : game.black);
        return over + (result == GameFilter.WON ? "Du hast gewonnen." : result == GameFilter.LOST ? "Diesmal hast du verloren."
            : result == GameFilter.DRAWN ? "Es ist remis." : "") + (recap == null ? "" : " Nimm das mit: " + recap.lesson);
    }

    /** Milliseconds between two moves of a scene: with the words, but never a blur and never a crawl. */
    static long pace(Scene scene, float speed) {
        int moves = scene.to - scene.from;
        if (moves <= 0) return 0;
        long words = (long) (scene.text.length() * 62 / Math.max(0.5f, speed));
        return Math.max(320, Math.min(900, words / moves));
    }
}
