package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which of your mistakes to practise first: the ones that cost most, the kinds you make often, from your latest
 * games, and as hard as you can handle right now. Plain Java.
 */
final class Choice {
    /** How hard the better move is to see: it wins something at once, it threatens or saves something, it is quiet. */
    static final int EASY = 0, MIDDLE = 1, HARD = 2;
    /** What a puzzle that far from your level counts. */
    private static final float[] FIT = {1f, 0.6f, 0.3f};
    /** A lost queen is about as bad as it gets; a mate would push everything else out. */
    private static final float MOST = 9f;
    /** After this many games a mistake counts half. */
    private static final int HALF = 25;

    private Choice() {}

    /** @param idea what the solution does, from {@link Strategy#idea} */
    static int hardness(String idea) {
        if (idea.contains("matt") || idea.contains("gewinnt") || idea.contains("zurück")) return EASY;
        return Strategy.forcing(idea) || idea.contains("Sicherheit") || idea.contains("deckt") ? MIDDLE : HARD;
    }

    /**
     * @param ago   how many of your games came after this one
     * @param share how much of your latest mistakes is of this kind, 0 to 1
     */
    static float weight(Puzzle puzzle, int ago, float share, int level) {
        double cost = Math.sqrt(Math.min(MOST, Math.max(0.3f, puzzle.loss)));
        double fresh = 0.25 + 0.75 * Math.pow(0.5, (double) Math.max(0, ago) / HALF);
        double again = Math.min(2, 0.5 + 0.5 * puzzle.times);
        return (float) (cost * fresh * again * (1 + 2 * share) * FIT[Math.abs(puzzle.hardness - level)]);
    }

    /**
     * The first {@code limit} puzzles by weight, mixed: another kind of mistake and another game count more than the
     * same again.
     */
    static List<Puzzle> pick(List<Puzzle> puzzles, List<Integer> ago, int level, int limit) {
        if (level < HARD) {
            // A quiet move only the engine finds teaches a beginner nothing.
            List<Puzzle> clear = new ArrayList<>();
            List<Integer> when = new ArrayList<>();
            for (int i = 0; i < puzzles.size(); i++) {
                Puzzle puzzle = puzzles.get(i);
                if (puzzle.hardness == HARD && puzzle.motif != null && Family.of(puzzle.motif) == Family.OTHER) continue;
                clear.add(puzzle);
                when.add(ago.get(i));
            }
            puzzles = clear;
            ago = when;
        }
        Map<Motif, Integer> kinds = new HashMap<>();
        int recent = 0;
        for (int i = 0; i < puzzles.size(); i++) {
            if (ago.get(i) >= Repeated.WINDOW) continue;
            kinds.merge(puzzles.get(i).motif, 1, Integer::sum);
            recent++;
        }
        float[] weights = new float[puzzles.size()];
        for (int i = 0; i < weights.length; i++) {
            Integer same = kinds.get(puzzles.get(i).motif);
            weights[i] = weight(puzzles.get(i), ago.get(i), same == null ? 0 : (float) same / recent, level);
        }
        List<Puzzle> picked = new ArrayList<>();
        boolean[] used = new boolean[weights.length];
        while (picked.size() < Math.min(limit, weights.length)) {
            int best = -1;
            float most = -1;
            for (int i = 0; i < weights.length; i++) {
                if (used[i]) continue;
                float weight = weights[i];
                for (int back = 1; back <= 2 && back <= picked.size(); back++) {
                    Puzzle before = picked.get(picked.size() - back);
                    if (before.motif == puzzles.get(i).motif) weight *= 0.6f;
                    if (before.gameLink != null && before.gameLink.equals(puzzles.get(i).gameLink)) weight *= 0.6f;
                }
                if (weight > most) {
                    most = weight;
                    best = i;
                }
            }
            used[best] = true;
            picked.add(puzzles.get(best));
        }
        return picked;
    }
}
