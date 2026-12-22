package app.noam.extension.chesscom.patternmemory;

/** Counts what you practise towards the day's plan, in the coach's settings. */
final class Practice {
    private Practice() {}

    static DayPlan today() {
        return DayPlan.decode(CoachSettings.dayPlan(), CoachSettings.today());
    }

    private static void count(int step) {
        DayPlan plan = today();
        plan.did(step);
        CoachSettings.setDayPlan(plan.encode());
    }

    /** Called with the first answer to a puzzle, before the answer moves its next date. */
    static void answered(Puzzle puzzle) {
        count(CoachSettings.repetition().due(puzzle.key, CoachSettings.today()) ? DayPlan.REPEATS
            : puzzle.threat ? DayPlan.THREATS : DayPlan.FRESH);
    }

    static void wentThrough(CoachGame game) {
        CoachSettings.addGameSeen(CoachGame.key(game));
        count(DayPlan.GAME);
    }
}
