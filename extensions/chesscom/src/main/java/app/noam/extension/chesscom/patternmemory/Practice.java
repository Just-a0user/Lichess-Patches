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
    static void answered(Puzzle puzzle, boolean right) {
        Answers answers = CoachSettings.answers();
        answers.add(puzzle.motif, right);
        CoachSettings.setAnswers(answers);
        count(CoachSettings.repetition().due(puzzle.key, CoachSettings.today()) ? DayPlan.REPEATS
            : puzzle.threat ? DayPlan.THREATS : DayPlan.FRESH);
    }

    /** Where the puzzle stands in its game, as {@link Kept} names it: without the mark for threats and mates. */
    static String position(Puzzle puzzle) {
        return puzzle.key.replaceAll("[!^]$", "");
    }

    static void wentThrough(CoachGame game) {
        CoachSettings.addGameSeen(CoachGame.key(game));
        count(DayPlan.GAME);
    }
}
