package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Today's plan: four short steps, the streak, and one button that starts whatever is next. */
final class DayScreen extends CoachUi {
    private final PatternMiner.Report report;
    private final List<CoachGame> games;
    private final List<Puzzle> threats;
    private final Runnable closed;

    private DayScreen(Activity activity, PatternMiner.Report report, List<CoachGame> games, List<Puzzle> threats, Runnable closed) {
        super(activity);
        this.report = report;
        this.games = games;
        this.threats = threats;
        this.closed = closed;
    }

    static void show(Activity activity, PatternMiner.Report report, List<CoachGame> games, List<Puzzle> threats, Runnable closed) {
        DayScreen screen = new DayScreen(activity, report, games, threats, closed);
        LinearLayout root = screen.page("Tagesplan");
        screen.fill();
        screen.showFullScreen(root);
    }

    private void fill() {
        column.removeAllViews();
        long today = CoachSettings.today();
        Repetition repetition = CoachSettings.repetition();
        Set<String> done = CoachSettings.donePuzzles();
        List<Puzzle> every = new ArrayList<>(report.puzzles);
        every.addAll(threats);
        List<Puzzle> due = new ArrayList<>();
        for (Puzzle puzzle : repetition.today(every, done, today, Integer.MAX_VALUE)) if (repetition.due(puzzle.key, today)) due.add(puzzle);
        List<Puzzle> fresh = fresh(report.puzzles, repetition, done), unseen = fresh(threats, repetition, done);
        CoachGame game = nextGame();
        int[] open = {due.size(), fresh.size(), unseen.size(), game == null ? 0 : 1};

        DayPlan plan = Practice.today();
        boolean now = plan.finish(open);
        if (now) CoachSettings.setDayPlan(plan.encode());
        int streak = plan.streak();
        row(card(), streak == 0 ? "Noch keine Serie" : streak == 1 ? "1 Tag" : streak + " Tage in Folge",
            plan.finishedToday() ? "Heute geschafft. Dein Rekord: " + plan.best() + (plan.best() == 1 ? " Tag" : " Tage")
                : "Mach heute alle Schritte, dann zählt der Tag.", null);

        Runnable[] actions = {
            () -> PuzzleScreen.show(activity, first(due, plan.left(DayPlan.REPEATS, due.size())), this::fill),
            () -> PuzzleScreen.show(activity, first(fresh, plan.left(DayPlan.FRESH, fresh.size())), this::fill),
            () -> PuzzleScreen.show(activity, first(unseen, plan.left(DayPlan.THREATS, unseen.size())), this::fill),
            () -> ExplainScreen.show(activity, game, 0, this::fill),
        };
        String[] names = {"Wiederholen", "Neue Fehler-Puzzles", "Drohungen erkennen", "Eine Partie durchgehen"};
        Runnable next = null;
        header("Heute");
        LinearLayout steps = card();
        for (int i = 0; i < names.length; i++) {
            int left = plan.left(i, open[i]);
            if (i > 0) divider(steps);
            String detail = left > 0 ? i == DayPlan.GAME ? "Gegen " + opponent(game) : "Noch " + left
                : plan.done(i) > 0 ? "Fertig" : i == DayPlan.REPEATS ? "Heute ist nichts fällig" : "Gerade nichts Neues";
            row(steps, (left > 0 ? "○  " : "✓  ") + names[i], detail, left > 0 ? actions[i] : null);
            if (left > 0 && next == null) next = actions[i];
        }
        if (next != null) addButton(button(plan.finishedToday() ? "Weiter üben" : "Los", true, next));
        note("Etwa 10 Minuten. In den Coach-Einstellungen unter Puzzles und Stimme stellst du eine tägliche Erinnerung ein.");
    }

    private static List<Puzzle> fresh(List<Puzzle> puzzles, Repetition repetition, Set<String> done) {
        List<Puzzle> fresh = new ArrayList<>();
        for (Puzzle puzzle : puzzles) if (!repetition.scheduled(puzzle.key) && !done.contains(puzzle.key)) fresh.add(puzzle);
        return fresh;
    }

    private static List<Puzzle> first(List<Puzzle> puzzles, int count) {
        return puzzles.subList(0, Math.max(1, Math.min(count, puzzles.size())));
    }

    /** The newest game with a mistake of yours that you have not gone through. */
    private CoachGame nextGame() {
        Set<String> seen = new HashSet<>(CoachSettings.gamesSeen());
        List<CoachGame> newest = new ArrayList<>(games);
        Collections.sort(newest, (a, b) -> (b.date == null ? "" : b.date).compareTo(a.date == null ? "" : a.date));
        for (CoachGame game : newest) {
            if (Explained.side(game) != null && !seen.contains(CoachGame.key(game)) && !Explained.mistakes(game).isEmpty()) return game;
        }
        return null;
    }

    private static String opponent(CoachGame game) {
        String name = Boolean.TRUE.equals(Explained.side(game)) ? game.black : game.white;
        return (name == null ? "?" : name) + (game.date == null ? "" : " (" + game.date + ")");
    }

    @Override
    protected void onDismissed() {
        closed.run();
    }
}
