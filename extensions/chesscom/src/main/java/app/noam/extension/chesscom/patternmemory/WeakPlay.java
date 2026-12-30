package app.noam.extension.chesscom.patternmemory;

import java.util.Random;

/**
 * An opponent below what Stockfish offers itself: of its best lines it takes one by chance, the worse the rarer. So it
 * gives small things away but takes what you leave hanging. Plain Java.
 */
final class WeakPlay {
    /** How many lines there are to choose from, and how deep it looks. */
    static final int LINES = 8, DEPTH = 6;
    /** A move worse by this many pawns is taken a third as often as the best one. */
    private static final float SLACK = 1.1f;
    /** Beyond this a move is as bad as any. */
    private static final float WORST = 12f;

    private WeakPlay() {}

    /** The line to play. {@code scores} are the lines' values from White's side, the best line first. */
    static int pick(float[] scores, int lines, boolean white, Random random) {
        int count = scores == null ? 0 : Math.min(lines, scores.length);
        if (count < 2) return 0;
        double[] weights = new double[count];
        double sum = 0;
        for (int i = 0; i < count; i++) {
            float behind = white ? scores[0] - scores[i] : scores[i] - scores[0];
            // A line without a value is one the search did not get to.
            weights[i] = Float.isNaN(behind) ? 0 : Math.exp(-Math.max(0, Math.min(WORST, behind)) / SLACK);
            sum += weights[i];
        }
        double at = random.nextDouble() * sum;
        for (int i = 0; i < count; i++) {
            at -= weights[i];
            if (at < 0) return i;
        }
        return 0;
    }
}
