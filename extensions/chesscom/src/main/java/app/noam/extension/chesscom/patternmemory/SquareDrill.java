package app.noam.extension.chesscom.patternmemory;

import java.util.Locale;
import java.util.Random;

/** One round of finding squares by their names. Squares count from 0 = a8. Plain Java. */
final class SquareDrill {
    static final int ROUND = 20;

    private final Random random;
    private int square = -1, asked, right;
    /** Whether the square asked for now was missed already. */
    private boolean missed;
    private long time, shown;

    SquareDrill(Random random) {
        this.random = random;
    }

    /** The next square, never the same twice in a row; -1 when the round is over. */
    int next(long now) {
        if (asked == ROUND) return -1;
        int old = square;
        while (square == old) square = random.nextInt(64);
        asked++;
        missed = false;
        shown = now;
        return square;
    }

    /** Whether it was the square asked for; only then the next one is due. */
    boolean tap(int tapped, long now) {
        if (tapped != square) {
            missed = true;
            return false;
        }
        if (!missed) right++;
        time += Math.max(0, now - shown);
        return true;
    }

    int number() {
        return asked;
    }

    int right() {
        return right;
    }

    /** Seconds per square. */
    float seconds() {
        return time / 1000f / ROUND;
    }

    String result() {
        return String.format(Locale.GERMAN, "%d von %d auf Anhieb, %.1f Sekunden pro Feld", right, ROUND, seconds());
    }

    /** A round to remember: nearly all right, and faster than the best one so far; 0 is no best yet. */
    boolean beats(float best) {
        return right >= ROUND * 9 / 10 && (best <= 0 || seconds() < best);
    }
}
