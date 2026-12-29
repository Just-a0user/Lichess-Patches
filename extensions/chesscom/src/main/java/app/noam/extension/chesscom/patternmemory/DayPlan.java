package app.noam.extension.chesscom.patternmemory;

/**
 * About ten minutes a day: puzzles that are due again, new ones, the theme you are on and one game to guess again.
 * Counts what was done today and for how many days in a row. The counting is plain Java.
 */
final class DayPlan {
    static final int REPEATS = 0, FRESH = 1, THEME = 2, GAME = 3;
    /** Every so many days in a row you may miss one, and so many of these you can save up. */
    static final int REST_AFTER = 5, RESTS = 2;
    /** How much of each a day asks for, where there is that much. */
    static final int[] GOALS = {5, 3, 3, 1};

    /** The day the counts are for, and the last one that was finished. */
    private long day, finished;
    private final int[] done = new int[GOALS.length];
    private int streak, best, rests;

    static DayPlan decode(String text, long today) {
        DayPlan plan = new DayPlan();
        String[] fields = text == null ? new String[0] : text.split("\\|");
        // Older versions had no days to miss at the end.
        if (fields.length == 4 + GOALS.length || fields.length == 5 + GOALS.length) {
            try {
                plan.day = Long.parseLong(fields[0]);
                plan.finished = Long.parseLong(fields[1]);
                plan.streak = Integer.parseInt(fields[2]);
                plan.best = Integer.parseInt(fields[3]);
                for (int i = 0; i < GOALS.length; i++) plan.done[i] = Integer.parseInt(fields[4 + i]);
                if (fields.length > 4 + GOALS.length) plan.rests = Math.max(0, Math.min(RESTS, Integer.parseInt(fields[4 + GOALS.length])));
            } catch (NumberFormatException e) {
                plan = new DayPlan();
            }
        }
        // Another time zone can put the last day into tomorrow. Later than that, the clock was wrong.
        if (plan.finished > today + 1) plan.finished = today - 1;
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
        return out.append('|').append(rests).toString();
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
        if (finishedToday()) return false;
        int did = 0;
        for (int i = 0; i < GOALS.length; i++) {
            if (left(i, open[i]) > 0) return false;
            did += done[i];
        }
        if (did == 0) return false;
        long missed = day - finished - 1;
        if (missed > rests) {
            streak = 0;
            rests = 0;
        } else {
            rests -= (int) missed;
        }
        streak++;
        if (streak % REST_AFTER == 0) rests = Math.min(RESTS, rests + 1);
        best = Math.max(best, streak);
        finished = day;
        return true;
    }

    boolean finishedToday() {
        return finished >= day;
    }

    /** Days in a row; a day that is not over yet does not break it, and neither do the days you may miss. */
    int streak() {
        return finished >= day - 1 - rests ? streak : 0;
    }

    /** How many days you may still miss, after the ones already missed. */
    int rests() {
        return streak() == 0 ? 0 : (int) Math.min(rests, rests - Math.max(0, day - finished - 1));
    }

    int best() {
        return best;
    }
}
