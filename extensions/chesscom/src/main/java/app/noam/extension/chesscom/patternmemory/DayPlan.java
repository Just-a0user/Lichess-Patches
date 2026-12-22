package app.noam.extension.chesscom.patternmemory;

/**
 * About ten minutes a day: puzzles that are due again, new ones, threats to see and one game to go through.
 * Counts what was done today and for how many days in a row. The counting is plain Java.
 */
final class DayPlan {
    static final int REPEATS = 0, FRESH = 1, THREATS = 2, GAME = 3;
    /** How much of each a day asks for, where there is that much. */
    static final int[] GOALS = {5, 3, 3, 1};

    /** The day the counts are for, and the last one that was finished. */
    private long day, finished;
    private final int[] done = new int[GOALS.length];
    private int streak, best;

    static DayPlan decode(String text, long today) {
        DayPlan plan = new DayPlan();
        String[] fields = text == null ? new String[0] : text.split("\\|");
        if (fields.length == 4 + GOALS.length) {
            try {
                plan.day = Long.parseLong(fields[0]);
                plan.finished = Long.parseLong(fields[1]);
                plan.streak = Integer.parseInt(fields[2]);
                plan.best = Integer.parseInt(fields[3]);
                for (int i = 0; i < GOALS.length; i++) plan.done[i] = Integer.parseInt(fields[4 + i]);
            } catch (NumberFormatException e) {
                plan = new DayPlan();
            }
        }
        if (plan.day != today) {
            plan.day = today;
            java.util.Arrays.fill(plan.done, 0);
        }
        return plan;
    }

    String encode() {
        StringBuilder out = new StringBuilder().append(day).append('|').append(finished).append('|').append(streak)
            .append('|').append(best);
        for (int count : done) out.append('|').append(count);
        return out.toString();
    }

    void did(int step) {
        done[step]++;
    }

    int done(int step) {
        return done[step];
    }

    /** How many are still to do today when {@code open} are left at all. */
    int left(int step, int open) {
        return Math.max(0, Math.min(GOALS[step] - done[step], open));
    }

    /** Closes the day once nothing is left; a day without any practice never counts. True when that was just now. */
    boolean finish(int[] open) {
        if (finished == day) return false;
        int did = 0;
        for (int i = 0; i < GOALS.length; i++) {
            if (left(i, open[i]) > 0) return false;
            did += done[i];
        }
        if (did == 0) return false;
        streak = finished == day - 1 ? streak + 1 : 1;
        best = Math.max(best, streak);
        finished = day;
        return true;
    }

    boolean finishedToday() {
        return finished == day;
    }

    /** Days in a row; a day that is not over yet does not break it. */
    int streak() {
        return finished >= day - 1 ? streak : 0;
    }

    int best() {
        return best;
    }
}
