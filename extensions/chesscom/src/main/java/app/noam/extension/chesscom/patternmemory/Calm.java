package app.noam.extension.chesscom.patternmemory;

import app.noam.extension.chesscom.lichesspuzzle.San;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Positions from your own games in which nothing was going on and you played well. Mixed into the puzzles, so that
 * being asked does not already say there is something to find. Plain Java.
 */
final class Calm {
    /** One quiet position after so many puzzles. */
    static final int AFTER = 3;
    private static final int LIMIT = 20, FROM = 12;
    private static final float EVEN = 2.5f;

    private Calm() {}

    /** One per game at most, the newest games first. */
    static List<Puzzle> of(List<CoachGame> games, String user, Random random) {
        List<CoachGame> newest = new ArrayList<>(games);
        newest.sort((a, b) -> Badges.order(b).compareTo(Badges.order(a)));
        List<Puzzle> calm = new ArrayList<>();
        for (CoachGame game : newest) {
            if (calm.size() >= LIMIT) break;
            Boolean white = PatternMiner.sideOf(game, user);
            if (white == null) continue;
            List<CoachPly> plies = new ArrayList<>();
            for (CoachPly ply : game.plies) if (ply.white == white) plies.add(ply);
            java.util.Collections.shuffle(plies, random);
            // The first that fits: looking at every move of every game would take too long.
            for (CoachPly ply : plies) {
                if (!quiet(game, ply)) continue;
                calm.add(puzzle(game, ply));
                break;
            }
        }
        return calm;
    }

    static boolean quiet(CoachGame game, CoachPly ply) {
        if (ply.index < FROM || ply.index >= game.plies.size() || ply.isMistake() || ply.bestMove == null || ply.loss() > 0.4f
            || Math.abs(ply.scoreBefore) > EVEN || game.plies.get(ply.index - 1).isMistake()) return false;
        String idea = Strategy.idea(ply.fenBefore, ply.bestMove);
        return !idea.contains("gewinnt") && !idea.contains("matt") && San.legal(ply.fenBefore).size() > 5
            && !Think.gain(ply.fenBefore) && !Think.danger(ply.fenBefore) && Think.safe(ply.fenBefore, ply.uci);
    }

    private static Puzzle puzzle(CoachGame game, CoachPly ply) {
        Puzzle puzzle = PatternMiner.puzzle(game, ply, new Motifs.Result(Motif.POSITIONAL));
        puzzle.calm = true;
        puzzle.key += "~";
        // What you played was fine, so there is nothing to show in red.
        if (!puzzle.solvedBy(ply.uci)) puzzle.alternatives.add(ply.uci);
        puzzle.playedUci = null;
        puzzle.source = null;
        puzzle.explanation = "Hier war nichts zu gewinnen und nichts zu retten. Dann reicht ein sicherer Zug. In der Partie hast du "
            + puzzle.playedText + " gespielt, das war gut.";
        return puzzle;
    }

    /** The puzzles in an order that gives nothing away, with quiet positions in between. */
    static List<Puzzle> mix(List<Puzzle> puzzles, List<Puzzle> calm, Random random) {
        List<Puzzle> all = new ArrayList<>(puzzles);
        int quiet = Math.min(calm.size(), puzzles.size() / AFTER);
        List<Puzzle> some = new ArrayList<>(calm);
        java.util.Collections.shuffle(some, random);
        all.addAll(some.subList(0, quiet));
        java.util.Collections.shuffle(all, random);
        return all;
    }
}
