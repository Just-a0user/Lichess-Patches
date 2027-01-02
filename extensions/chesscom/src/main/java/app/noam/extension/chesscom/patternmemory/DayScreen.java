package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Today's plan: four short steps, the streak, and one button that starts whatever is next. */
final class DayScreen extends CoachUi {
    private final PatternMiner.Report report;
    private final List<CoachGame> games;
    /** An exercise was opened that does not say when it ends: look again once this page is back. */
    private boolean left;
    private Runnable closed;
    /** What is next, for who wants to begin without reading the list. */
    private Runnable first;

    private DayScreen(Activity activity, PatternMiner.Report report, List<CoachGame> games, Runnable closed) {
        super(activity);
        this.report = report;
        this.games = games;
        this.closed = closed;
    }

    static void show(Activity activity, PatternMiner.Report report, List<CoachGame> games, Runnable closed) {
        show(activity, report, games, false, closed);
    }

    static void show(Activity activity, PatternMiner.Report report, List<CoachGame> games, boolean start, Runnable closed) {
        DayScreen screen = new DayScreen(activity, report, games, closed);
        LinearLayout root = screen.page("Tagesplan");
        screen.fill();
        screen.showFullScreen(root);
        if (start && screen.first != null) screen.first.run();
    }

    private void fill() {
        column.removeAllViews();
        long today = CoachSettings.today();
        Repetition repetition = CoachSettings.repetition();
        Set<String> done = CoachSettings.donePuzzles();
        List<Puzzle> every = new ArrayList<>(report.puzzles);
        every.addAll(report.threats);
        every.addAll(report.mates);
        List<Puzzle> due = new ArrayList<>();
        for (Puzzle puzzle : repetition.today(every, done, today, Integer.MAX_VALUE)) if (repetition.due(puzzle.key, today)) due.add(puzzle);
        // The same theme as in the learning plan, so that all pages ask for one thing.
        LearnPlan.Step step = LearnScreen.plan(games, report.user).current();
        LearnPlan.Stage theme = step == null ? null : step.stage;
        List<Puzzle> material = theme == null ? Collections.emptyList() : fresh(LearnScreen.material(report, theme), repetition, done);
        boolean board = theme == LearnPlan.Stage.LISTEN || theme == LearnPlan.Stage.TAKE || theme == LearnPlan.Stage.MATE;
        List<Puzzle> fresh = new ArrayList<>();
        for (Puzzle puzzle : fresh(report.puzzles, repetition, done)) if (theme == null || !theme.trains(puzzle)) fresh.add(puzzle);
        // Few mistakes of your own left: easy ones from Lichess fill up.
        for (Puzzle puzzle : report.easy) {
            if (fresh.size() >= DayPlan.GOALS[DayPlan.FRESH]) break;
            if (theme == null || !theme.trains(puzzle)) fresh.add(puzzle);
        }
        CoachGame game = nextGame();
        int[] open = {due.size(), fresh.size(), board ? material.size() : exercises(theme), game == null ? 0 : 1};

        DayPlan plan = Practice.today();
        boolean now = plan.finish(open);
        if (now) {
            CoachSettings.setDayPlan(plan.encode());
            CoachWidget.refresh(activity.getApplicationContext());
        }
        int streak = plan.streak(), rests = plan.rests();
        row(card(), streak == 0 ? "Noch keine Serie" : streak == 1 ? "1 Tag" : streak + " Tage in Folge",
            (plan.finishedToday() ? "Heute geschafft. Dein Rekord: " + plan.best() + (plan.best() == 1 ? " Tag" : " Tage")
                : "Mach heute alle Schritte, dann zählt der Tag.") + (rests == 0 ? "" : " Du hast " + (rests == 1 ? "einen freien Tag"
                : Texts.number(rests) + " freie Tage") + " gut, falls du mal nicht kannst."), null);

        Runnable[] actions = {
            () -> puzzles(first(due, plan.left(DayPlan.REPEATS, due.size()))),
            () -> puzzles(first(fresh, plan.left(DayPlan.FRESH, fresh.size()))),
            board ? () -> PuzzleScreen.show(activity, first(material, plan.left(DayPlan.THEME, material.size())), this::fill) : () -> {
                left = true;
                LearnScreen.practise(activity, report, games, theme, this::fill);
            },
            () -> GuessScreen.show(activity, game, this::fill),
        };
        // All of today's puzzles in one go, in no order that gives something away.
        List<Puzzle> mixed = new ArrayList<>();
        mixed.addAll(due.subList(0, plan.left(DayPlan.REPEATS, due.size())));
        mixed.addAll(fresh.subList(0, plan.left(DayPlan.FRESH, fresh.size())));
        if (board) mixed.addAll(material.subList(0, plan.left(DayPlan.THEME, material.size())));
        String[] names = {"Wiederholen", "Neue Puzzles", theme == null ? "Dein Thema" : "Thema: " + theme.title, "Rate den Zug"};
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
        // With the quiet ones, so that the number on the button is the number that comes.
        List<Puzzle> round = mixed.isEmpty() ? mixed : Calm.mix(mixed, report.calm, new Random());
        first = round.isEmpty() ? next : () -> PuzzleScreen.today(activity, round, this::fill);
        if (first != null) {
            addButton(button(round.isEmpty() ? "Los" : "Los (" + round.size() + (round.size() == 1 ? " Puzzle)" : " Puzzles)"), true, first));
        }
        note("Etwa 10 Minuten. Du kannst jederzeit aufhören und später weitermachen.");

        header("Dein Training");
        LinearLayout more = card();
        Answers answers = CoachSettings.answers();
        row(more, "Puzzle-Niveau: " + Answers.name(answers.level()), answers.tried() == 0 ? "Die Puzzles werden schwerer, wenn du viele löst."
            : "Wie gut du welche Fehler-Puzzles löst", () -> InsightScreen.training(activity));
        divider(more);
        int kept = CoachSettings.kept().positions.size();
        row(more, "Gemerkte Stellungen", kept == 0 ? "Noch keine" : kept == 1 ? "1 Stellung" : kept + " Stellungen",
            () -> KeptScreen.show(activity, games, this::fill));
    }

    /** Mixed with quiet positions, so that you have to look for yourself whether there is something to find. */
    private void puzzles(List<Puzzle> puzzles) {
        PuzzleScreen.today(activity, Calm.mix(puzzles, report.calm, new Random()), this::fill);
    }

    /** How much there is of a theme that is no puzzle. */
    private int exercises(LearnPlan.Stage theme) {
        int goal = DayPlan.GOALS[DayPlan.THEME];
        if (theme == null) return 0;
        switch (theme) {
            case SAFE: return Loose.of(games.subList(Math.max(0, games.size() - 15), games.size()), report.user, goal, new Random()).size();
            case OPENING_PLAY: return report.openings.isEmpty() ? 0 : goal;
            case WIN: return report.chances.isEmpty() ? 0 : goal;
            default: return goal;
        }
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused || !left) return;
        left = false;
        fill();
    }

    private static List<Puzzle> fresh(List<Puzzle> puzzles, Repetition repetition, Set<String> done) {
        List<Puzzle> fresh = new ArrayList<>();
        for (Puzzle puzzle : puzzles) if (!repetition.scheduled(puzzle.key) && !done.contains(puzzle.key)) fresh.add(puzzle);
        return fresh;
    }

    private static List<Puzzle> first(List<Puzzle> puzzles, int count) {
        return puzzles.subList(0, Math.max(1, Math.min(count, puzzles.size())));
    }

    /** The newest game with something to guess that you have not gone through. */
    private CoachGame nextGame() {
        Set<String> seen = new HashSet<>(CoachSettings.gamesSeen());
        List<CoachGame> newest = new ArrayList<>(games);
        Collections.sort(newest, (a, b) -> Badges.order(b).compareTo(Badges.order(a)));
        for (CoachGame game : newest) {
            Boolean white = Explained.side(game);
            if (white != null && !seen.contains(CoachGame.key(game)) && !Recap.moments(game, white).isEmpty()) return game;
        }
        return null;
    }

    private static String opponent(CoachGame game) {
        String name = Boolean.TRUE.equals(Explained.side(game)) ? game.black : game.white;
        return (name == null ? "?" : name) + (game.date == null ? "" : " (" + Texts.date(game.date) + ")");
    }

    @Override
    protected void onDismissed() {
        Runnable run = closed;
        closed = null;
        if (run != null) run.run();
    }
}
