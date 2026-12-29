package app.noam.extension.chesscom.patternmemory;

/** Tells a real change from luck, so that the coach does not praise or scold for nothing. Plain Java. */
final class Rates {
    /** So many standard errors apart: for one comparison, and for the biggest of many. */
    static final double ONE = 2, MANY = 3;

    private Rates() {}

    /** 1 when something happens clearly more often per move than before, -1 when less often, 0 when nobody can tell. */
    static int change(int now, int nowMoves, int before, int beforeMoves, double apart) {
        if (nowMoves <= 0 || beforeMoves <= 0 || now + before == 0) return 0;
        double all = (double) (now + before) / (nowMoves + beforeMoves);
        double error = Math.sqrt(all * (1.0 / nowMoves + 1.0 / beforeMoves));
        return sign((double) now / nowMoves - (double) before / beforeMoves, error * apart);
    }

    /** The same for points per game, from 0 to 1. */
    static int points(double now, int nowGames, double before, int beforeGames, double apart) {
        if (nowGames <= 0 || beforeGames <= 0) return 0;
        return sign(now - before, 0.5 * Math.sqrt(1.0 / nowGames + 1.0 / beforeGames) * apart);
    }

    private static int sign(double difference, double needed) {
        return Math.abs(difference) < needed ? 0 : difference > 0 ? 1 : -1;
    }
}
