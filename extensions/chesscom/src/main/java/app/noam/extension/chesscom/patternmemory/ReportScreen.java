package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import app.noam.extension.chesscom.Utils;

/** The coach's report: what to practise today, your patterns, the clock and your openings, all tappable. */
final class ReportScreen extends CoachUi {
    private static final int OPENINGS = 5;

    private final PatternMiner.Report report;
    private final String note;
    private final Runnable analyse;
    private final List<CoachGame> games;
    private final List<Puzzle> threats;
    private final List<WonGames.Chance> chances;

    private ReportScreen(Activity activity, PatternMiner.Report report, List<CoachGame> games, String note, Runnable analyse) {
        super(activity);
        this.games = games;
        this.report = report;
        this.note = note;
        this.analyse = analyse;
        threats = report.threats;
        chances = report.chances;
    }

    static void show(Activity activity, PatternMiner.Report report, List<CoachGame> games, String note, Runnable analyse) {
        ReportScreen screen = new ReportScreen(activity, report, games, note, analyse);
        LinearLayout root = screen.page("Coach");
        screen.fill();
        screen.showFullScreen(root);
    }

    private void fill() {
        column.removeAllViews();
        Repetition repetition = CoachSettings.repetition();
        Set<String> done = CoachSettings.donePuzzles();
        long today = CoachSettings.today();
        int due = repetition.dueCount(report.puzzles, today);
        List<Puzzle> practice = repetition.today(report.puzzles, done, today, CoachSettings.puzzleCount());

        if (note != null) row(card(), "Hinweis", note, null);
        LinearLayout top = card();
        row(top, report.user, String.format(Locale.GERMAN, "%d Partien, %d Züge, %d Fehler", report.games, report.moves,
            report.mistakes) + (report.slips == 0 ? "" : ", davon " + report.slips + " einmalige ausgeblendet"), null);
        row(top, "Wiederholungen", due == 0 ? repetition.size() + " Puzzles warten auf ihren Tag"
            : due + (due == 1 ? " Puzzle ist" : " Puzzles sind") + " heute wieder dran", null);
        if (practice.isEmpty()) {
            row(card(), "Für heute fertig", "Neue Puzzles kommen mit neuen Partien, falsch gelöste in ein paar Tagen.", null);
        } else {
            addButton(button("Üben (" + practice.size() + ")", true, () -> practise(practice)));
        }
        DayPlan plan = Practice.today();
        row(card(), "Tagesplan", (plan.finishedToday() ? "Heute geschafft" : "Etwa 10 Minuten für heute")
            + (plan.streak() > 0 ? " · " + plan.streak() + (plan.streak() == 1 ? " Tag" : " Tage in Folge") : ""),
            () -> DayScreen.show(activity, report, games, threats, this::fill));

        header("Trainer");
        LinearLayout trainers = card();
        row(trainers, "Was droht der Gegner?", threats.isEmpty() ? "Noch keine Stellungen" : threats.size()
            + " Stellungen aus deinen Partien", threats.isEmpty() ? null : () -> practise(open(threats)));
        divider(trainers);
        row(trainers, "Gewonnene Stellungen zu Ende spielen", chances.size() + (chances.size() == 1 ? " Partie" : " Partien")
            + ", in denen du vorne warst", () -> InsightScreen.won(activity, chances));
        divider(trainers);
        row(trainers, "Eröffnungen mit Weiß", "Zug für Zug, wie in deinen Partien", () -> opening(games, true));
        divider(trainers);
        row(trainers, "Eröffnungen mit Schwarz", "Zug für Zug, wie in deinen Partien", () -> opening(games, false));

        header("Auswertung");
        LinearLayout insights = card();
        row(insights, "Wochenbericht", "Was besser wurde, was schlechter, und ein Ziel", () -> InsightScreen.week(activity,
            games, report.user));
        divider(insights);
        row(insights, "Gegner-Muster", "Gegen was und wann du am meisten verlierst", () -> InsightScreen.habits(activity,
            games, report.user));

        header("Partien und Puzzles");
        LinearLayout more = card();
        row(more, "Alle Fehler-Puzzles", "Als Raster mit kleinen Brettern", () -> PuzzleGridScreen.show(activity, report,
            null, () -> { }));
        divider(more);
        row(more, "Deine Partien", "Genauigkeit und jeder Fehler erklärt", () -> GamesScreen.show(activity, games));

        if (!report.patterns.isEmpty()) {
            header("Deine häufigsten Fehler", report.mistakes);
            LinearLayout patterns = card();
            int shown = 0;
            for (PatternMiner.Pattern p : report.patterns) {
                if (shown++ >= CoachSettings.patternCount()) break;
                List<Puzzle> examples = new ArrayList<>(p.examples);
                Collections.sort(examples, (a, b) -> Float.compare(b.loss, a.loss));
                row(patterns, p.motif.label + " (" + p.phase.label + ")", String.format(Locale.GERMAN,
                    "%d× in %d Partien%s%s", p.count, p.games, p.trend.isEmpty() ? "" : ", " + p.trend,
                    examples.isEmpty() ? "" : " · antippen zum Üben"),
                    examples.isEmpty() ? null : () -> practise(open(examples)));
            }
        }

        header("Deine Bedenkzeit");
        row(card(), report.time.empty() ? "Noch keine Uhrzeiten" : report.time.games + " Partien mit Uhr",
            report.time.empty() ? "Die Zeiten kommen mit der nächsten Analyse dazu." : report.time.describe(), null);

        if (!report.openings.isEmpty()) {
            header("Dein Eröffnungs-Repertoire");
            int shown = 0;
            for (PatternMiner.OpeningStat o : report.openings) {
                if (shown++ >= OPENINGS) break;
                LinearLayout opening = card();
                row(opening, (o.white ? "Weiß: " : "Schwarz: ") + Texts.line(o.moves), String.format(Locale.GERMAN,
                    "%d Partien (%d Siege, %d Remis, %d Niederlagen), %d Fehler in den ersten 10 Zügen", o.games, o.wins,
                    o.draws, o.losses, o.mistakes) + " · antippen zum Üben", () -> opening(o.played, o.white));
                if (o.deviations.isEmpty()) continue;
                PatternMiner.Deviation d = o.deviations.get(0);
                row(opening, "Hier weichst du ab: Zug " + d.moveNumber, String.format(Locale.GERMAN,
                    "Du spielst %s, besser ist %s (%d×) · antippen für das Brett", d.puzzle.playedText, d.puzzle.solutionText, d.count),
                    () -> practise(Collections.singletonList(d.puzzle)));
            }
        }

        header("Analyse");
        LinearLayout actions = card();
        row(actions, "Jetzt analysieren", CoachSettings.gameCount() + " neue Partien, Tiefe " + CoachSettings.depth(), () -> {
            dismiss();
            analyse.run();
        });
        row(actions, "Nacht-Analyse", Overnight.isRunning() ? Overnight.status
            : "Viele Partien, tiefer, mit der ganzen Power des Handys", () -> Overnight.open(activity));
    }

    private void opening(List<CoachGame> from, boolean white) {
        OpeningScreen.show(activity, Repertoire.of(from, report.user, white));
    }

    /** A pattern's unfinished puzzles, or all of them once every one is solved. */
    private static List<Puzzle> open(List<Puzzle> puzzles) {
        List<Puzzle> open = CoachSettings.repetition().today(puzzles, CoachSettings.donePuzzles(),
            CoachSettings.today(), CoachSettings.puzzleCount());
        return open.isEmpty() ? puzzles : open;
    }

    private void practise(List<Puzzle> puzzles) {
        try {
            PuzzleScreen.show(activity, puzzles, this::fill);
        } catch (RuntimeException e) {
            Utils.logError("The puzzle board did not open", e);
        }
    }
}
