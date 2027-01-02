package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import app.noam.extension.chesscom.Utils;

/** The way up in seven stages: what to learn now, how to practise it, and how your last games did. */
final class LearnScreen extends CoachUi {
    private final PatternMiner.Report report;
    private final List<CoachGame> games;
    private final Runnable closed;
    /** The stage on screen; the current one unless another was tapped. */
    private LearnPlan.Stage open;

    private LearnScreen(Activity activity, PatternMiner.Report report, List<CoachGame> games, Runnable closed) {
        super(activity);
        this.report = report;
        this.games = games;
        this.closed = closed;
    }

    static void show(Activity activity, PatternMiner.Report report, List<CoachGame> games, Runnable closed) {
        LearnScreen screen = new LearnScreen(activity, report, games, closed);
        LinearLayout root = screen.page("Lernplan");
        screen.fill();
        screen.setOnDismissListener(d -> {
            CoachVoice.stop();
            closed.run();
        });
        screen.showFullScreen(root);
    }

    /** Works the plan out and keeps the stages it finds done. */
    static LearnPlan plan(List<CoachGame> games, String user) {
        LearnPlan plan = LearnPlan.of(games, user, CoachSettings.stagesPassed());
        CoachSettings.setStagesPassed(plan.passed());
        CoachSettings.setTheme(plan.current() == null ? null : plan.current().stage);
        return plan;
    }

    /** The plan's line in the report. */
    static String summary(LearnPlan plan) {
        LearnPlan.Step now = plan.current();
        return now == null ? "Alle Stufen geschafft" : "Stufe " + (now.stage.ordinal() + 1) + " von " + plan.steps.size()
            + ": " + now.stage.title + " · " + now.good() + " von " + now.stage.need;
    }

    /** Says once that a stage is done; called when games were added. The first look only takes them down. */
    static void announce(List<CoachGame> games, String user) {
        Set<String> before = CoachSettings.stagesPassed();
        boolean first = !CoachSettings.stagesKnown();
        LearnPlan plan = plan(games, user);
        if (first) return;
        LearnPlan.Step done = null;
        for (LearnPlan.Step step : plan.steps) if (step.passed && !before.contains(step.stage.name())) done = step;
        if (done == null) return;
        LearnPlan.Step now = plan.current();
        Utils.toast("Lernplan: " + done.stage.title + " geschafft!" + (now == null ? "" : " Weiter mit " + now.stage.title + "."));
    }

    private void fill() {
        column.removeAllViews();
        CoachVoice.stop();
        LearnPlan plan = plan(games, report.user);
        LearnPlan.Step now = plan.current();
        if (open == null) open = now == null ? LearnPlan.Stage.SAFE : now.stage;
        LearnPlan.Step step = plan.steps.get(open.ordinal());

        LinearLayout top = card();
        LinearLayout words = row(top, "Stufe " + (open.ordinal() + 1) + ": " + open.title, step.goal() + ".", null);
        ((LinearLayout) words.getChildAt(0)).addView(track(step), trackParams());
        divider(top);
        row(top, step.passed ? "Geschafft" + (step.slipping() ? ", aber zuletzt wieder schwächer" : "")
            : step.samples.isEmpty() ? "Noch keine passende Partie" : step.count(),
            step.samples.isEmpty() ? games.isEmpty() ? "Lass den Coach zuerst Partien analysieren."
                : "In deinen analysierten Partien kam das noch nicht vor." : "Gezählt werden nur deine echten Partien.", null);

        header("Darum geht es");
        LinearLayout lesson = card();
        row(lesson, "Merk dir", open.lesson, null);
        // First seen, then done: the examples come before the practice until they were gone through.
        boolean seen = CoachSettings.lessons().contains(open.name());
        TextView lessons = button(seen ? "Beispiele noch mal ansehen" : "Erst 3 Beispiele ansehen", !seen, () -> {
            CoachVoice.stop();
            LessonScreen.show(activity, open, this::fill);
        });
        TextView practice = button(practice(open), seen, () -> practise(open));
        addButton(seen ? practice : lessons);
        addButton(seen ? lessons : practice);
        LinearLayout tools = tools();
        tool(tools, "Vorlesen", () -> CoachVoice.read(activity, open.title + ". " + open.lesson));

        if (!step.samples.isEmpty()) {
            header("Deine letzten Partien");
            LinearLayout list = card();
            for (int i = 0; i < step.samples.size(); i++) {
                LearnPlan.Sample sample = step.samples.get(i);
                if (i > 0) divider(list);
                Boolean white = PatternMiner.sideOf(sample.game, report.user);
                String opponent = Boolean.TRUE.equals(white) ? sample.game.black : sample.game.white;
                LinearLayout row = row(list, "Gegen " + opponent, sample.good ? "Geschafft" : "Hier hat es nicht geklappt · ansehen",
                    () -> RecapScreen.show(activity, sample.game));
                row.addView(mark(sample.good ? "✓" : "–", sample.good), 0, markParams());
            }
        }

        header("Geschafft: " + plan.done() + " von " + plan.steps.size());
        LinearLayout all = card();
        for (LearnPlan.Step other : plan.steps) {
            LearnPlan.Stage stage = other.stage;
            if (stage.ordinal() > 0) divider(all);
            boolean next = now != null && now.stage == stage;
            LinearLayout row = row(all, stage.title, other.passed ? "Geschafft" + (other.slipping() ? " · wieder üben" : "")
                : next ? "Jetzt dran · " + other.count() : "Kommt später · " + other.count(), () -> {
                    open = stage;
                    fill();
                    ((android.widget.ScrollView) column.getParent()).scrollTo(0, 0);
                });
            row.addView(mark(other.passed ? "✓" : String.valueOf(stage.ordinal() + 1), other.passed || next), 0, markParams());
        }
        note("Klappt eine geschaffte Stufe in deinen Partien nicht mehr, ist sie wieder dran. Bullet zählt nicht. Der Plan sagt dir, was du als Nächstes übst. Eine bestimmte Wertung "
            + "kann er nicht versprechen.");
    }

    private View track(LearnPlan.Step step) {
        LinearLayout track = new LinearLayout(getContext());
        track.setBackground(CoachStyle.fill(0x22FFFFFF, dp(3)));
        float part = step.passed && !step.slipping() ? 1f : Math.min(1f, (float) step.good() / step.stage.need);
        View bar = new View(getContext());
        bar.setBackground(CoachStyle.fill(accent, dp(3)));
        track.addView(bar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, part));
        track.addView(new View(getContext()), new LinearLayout.LayoutParams(0, 1, 1f - part));
        return track;
    }

    private LinearLayout.LayoutParams trackParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        params.topMargin = dp(10);
        return params;
    }

    private View mark(String sign, boolean on) {
        android.widget.TextView mark = text(sign, 15, on ? onAccent() : SOFT);
        mark.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        mark.setGravity(android.view.Gravity.CENTER);
        mark.setBackground(CoachStyle.fill(on ? accent : 0x22FFFFFF, dp(16)));
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return mark;
    }

    private LinearLayout.LayoutParams markParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(32), dp(32));
        params.setMarginEnd(dp(14));
        return params;
    }

    private static String practice(LearnPlan.Stage stage) {
        switch (stage) {
            case SAFE: return "Üben: Was ist zu holen?";
            case LISTEN: return "Üben: Was droht der Gegner?";
            case TAKE: return "Üben: Verpasste Gewinne";
            case MATE: return "Üben: Matt-Training";
            case OPENING_PLAY: return "Üben: Deine Eröffnungen";
            case WIN: return "Üben: Gewonnene Stellungen";
            default: return "Üben: Einfache Endspiele";
        }
    }

    private void practise(LearnPlan.Stage stage) {
        CoachVoice.stop();
        switch (stage) {
            case SAFE:
                LooseScreen.show(activity, games, report.user, column == null ? closed : null);
                break;
            case LISTEN:
            case TAKE:
            case MATE:
                puzzles(material(report, stage));
                break;
            case OPENING_PLAY:
                OpeningScreen.show(activity, Repertoire.of(games, report.user, moreOftenWhite()));
                break;
            case WIN:
                InsightScreen.won(activity, report.chances);
                break;
            default:
                InsightScreen.endgames(activity);
                break;
        }
    }

    /** The side the opening trainer starts with: the one you have played more. */
    private boolean moreOftenWhite() {
        int white = 0, black = 0;
        for (CoachGame game : games) {
            Boolean side = PatternMiner.sideOf(game, report.user);
            if (side == null) continue;
            if (side) white++;
            else black++;
        }
        return white >= black;
    }

    /** The puzzles that train a stage: yours, then easy ones from Lichess. Empty where it is trained otherwise. */
    static List<Puzzle> material(PatternMiner.Report report, LearnPlan.Stage stage) {
        List<Puzzle> all = new ArrayList<>(report.threats);
        all.addAll(report.puzzles);
        all.addAll(report.mates);
        all.addAll(report.easy);
        List<Puzzle> fitting = new ArrayList<>();
        for (Puzzle puzzle : all) if (stage.trains(puzzle)) fitting.add(puzzle);
        return fitting;
    }

    /** Opens the exercise of a stage. */
    static void practise(Activity activity, PatternMiner.Report report, List<CoachGame> games, LearnPlan.Stage stage, Runnable closed) {
        LearnScreen screen = new LearnScreen(activity, report, games, closed);
        screen.practise(stage);
    }

    private void puzzles(List<Puzzle> all) {
        if (all == null || all.isEmpty()) {
            Utils.toast("Dazu gibt es noch keine Stellungen aus deinen Partien. Übe so lange deine anderen Fehler.");
            return;
        }
        List<Puzzle> today = CoachSettings.repetition().today(all, CoachSettings.donePuzzles(), CoachSettings.today(),
            CoachSettings.puzzleCount());
        PuzzleScreen.show(activity, today.isEmpty() ? all.subList(0, Math.min(CoachSettings.puzzleCount(), all.size())) : today, column == null ? closed : this::fill);
    }
}
