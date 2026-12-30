package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.settings.MorpheSettingsActivity;

/** The coach's report: what to do today on top, then tabs to practise, to see how it goes, and for the games. */
final class ReportScreen extends CoachUi {
    private static final int OPENINGS = 5;

    private final PatternMiner.Report report;
    private final String note;
    private final Runnable analyse;
    private final List<CoachGame> games;
    private final List<Puzzle> threats;
    private final List<WonGames.Chance> chances;
    private int tab;
    /** The long list of mistakes is unfolded. */
    private boolean detailed;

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
        screen.action("settings", "Einstellungen", () -> MorpheSettingsActivity.show(activity, Features.PAGE_PATTERN_MEMORY));
        screen.fill();
        screen.showFullScreen(root);
    }

    private void fill() {
        column.removeAllViews();
        if (note != null) row(card(), "info", "Hinweis", note, null);
        // One thing to do today; everything else is in the tabs.
        DayPlan plan = Practice.today();
        LearnPlan.Step step = LearnScreen.plan(games, report.user).current();
        row(card(), plan.finishedToday() ? "done" : plan.streak() > 0 ? "flame" : "calendar",
            plan.finishedToday() ? "Heute geschafft" : "Heute dran" + (step == null ? "" : ": " + step.stage.title),
            (plan.finishedToday() ? "Morgen geht es weiter" : "Etwa 10 Minuten, der Coach hat schon ausgesucht")
                + (plan.streak() > 0 ? " · " + plan.streak() + (plan.streak() == 1 ? " Tag" : " Tage in Folge") : ""), this::day);
        if (!plan.finishedToday()) addButton(button("Heute üben", true, this::day));
        String advice = PlayAdvice.of(games, report.user, System.currentTimeMillis() / 1000);
        if (advice != null) row(card(), "timer", "Tipp zum Spielen", advice, null);

        tabs(new String[]{"Üben", "Auswertung", "Partien"}, tab, picked -> {
            tab = picked;
            fill();
        });
        if (tab == 0) train();
        else if (tab == 1) insights();
        else games();
    }

    private void day() {
        DayScreen.show(activity, report, games, this::fill);
    }

    private void train() {
        LinearLayout tactics = card();
        row(tactics, "book", "Lernplan", LearnScreen.summary(LearnScreen.plan(games, report.user)),
            () -> LearnScreen.show(activity, report, games, this::fill));
        divider(tactics);
        int lessons = CoachSettings.lessons().size(), stages = LearnPlan.Stage.values().length;
        row(tactics, "eye", "Lektionen", lessons == 0 ? "Vorgemachte Beispiele zu jeder Stufe" : lessons + " von " + stages + " gemacht",
            () -> LessonScreen.list(activity, this::fill));

        header("Aus deinen Partien");
        tactics = card();
        row(tactics, "play", "Partie als Film", "Etwa zwei Minuten, mit Stopps zum Mitraten", this::film);
        divider(tactics);
        row(tactics, "question", "Rate den Zug", "Die wichtigsten Stellen deiner letzten Partien", this::guess);
        divider(tactics);
        row(tactics, "king", "Matt-Training", report.mates.isEmpty() ? "Noch kein verpasstes Matt gefunden" : count(report.mates,
            "verpasstes Matt", "verpasste Matts") + " in 1 oder 2 Zügen", report.mates.isEmpty() ? null
            : () -> practise(open(report.mates)));
        divider(tactics);
        row(tactics, "shield", "Was ist zu holen?", "Welche Figuren sind in Gefahr, deine und seine?", () -> LooseScreen.show(activity, games, report.user, null));
        divider(tactics);
        row(tactics, "eye", "Was droht der Gegner?", threats.isEmpty() ? "Noch keine Stellungen" : count(threats, "Stellung",
            "Stellungen") + " aus deinen Partien", threats.isEmpty() ? null : () -> practise(open(threats)));
        divider(tactics);
        row(tactics, "puzzle", "Alle Fehler-Puzzles", "Als Raster mit kleinen Brettern", () -> PuzzleGridScreen.show(activity, report,
            null, () -> { }));
        divider(tactics);
        int kept = CoachSettings.kept().positions.size();
        row(tactics, "star", "Gemerkte Stellungen", kept == 0 ? "Tipp bei einem Puzzle auf Merken" : kept + (kept == 1 ? " Stellung mit deiner Notiz" : " Stellungen mit deinen Notizen"),
            kept == 0 ? null : () -> KeptScreen.show(activity, games, this::fill));

        header("Gegen Stockfish");
        LinearLayout play = card();
        row(play, "history", "Ab dem Fehler weiterspielen", "Deine teuersten Fehler, diesmal besser", () -> InsightScreen.again(activity,
            games, report.user));
        divider(play);
        row(play, "flag", "Einfache Endspiele", "Matt mit Dame oder Turm, Bauernendspiele", () -> InsightScreen.endgames(activity));
        divider(play);
        row(play, "swords", "Gewonnene Stellungen zu Ende spielen", chances.size() + (chances.size() == 1 ? " Partie" : " Partien")
            + ", in denen du vorne warst", () -> InsightScreen.won(activity, chances));

        header("Eröffnungen");
        LinearLayout openings = card();
        row(openings, "book", "Mit Weiß", "Zug für Zug, wie in deinen Partien", () -> opening(games, true));
        divider(openings);
        row(openings, "book", "Mit Schwarz", "Zug für Zug, wie in deinen Partien", () -> opening(games, false));

        header("Nebenbei");
        LinearLayout extras = card();
        float best = CoachSettings.squaresBest();
        row(extras, "target", "Felder finden", best <= 0 ? "Der Coach nennt ein Feld, du tippst es an" : String.format(Locale.GERMAN,
            "Rekord: %.1f Sekunden pro Feld", best), () -> SquareScreen.show(activity));
        divider(extras);
        row(extras, "puzzle", "Widget", "Jeden Tag ein Puzzle auf dem Startbildschirm", () -> CoachWidget.add(activity));
    }

    private static String count(List<Puzzle> puzzles, String one, String many) {
        return puzzles.size() + " " + (puzzles.size() == 1 ? one : many);
    }

    private void insights() {
        LinearLayout insights = card();
        Badges badges = BadgesScreen.count(games);
        Badges.Badge next = badges.next();
        row(insights, "cup", "Abzeichen", badges.done() + " von " + badges.total() + (next == null ? "" : " · als Nächstes: "
            + next.title), () -> BadgesScreen.show(activity, games));
        divider(insights);
        row(insights, "eye", "Dein Training", "Welche Fehler du beim Üben schon gut löst", () -> InsightScreen.training(activity));
        divider(insights);
        row(insights, "trend", "Fortschritt", "Fehler und Genauigkeit Woche für Woche", () -> InsightScreen.progress(activity, games,
            report.user));
        divider(insights);
        row(insights, "chart", "Wochenbericht", "Was besser wurde, was schlechter, und ein Ziel", () -> InsightScreen.week(activity,
            games, report.user));

        if (!report.patterns.isEmpty()) {
            header("Deine häufigsten Fehler", report.mistakes);
            LinearLayout list = card();
            for (Family.Group group : Family.of(report)) {
                if (list.getChildCount() > 0) divider(list);
                row(list, group.family.label, group.count + "×" + (group.trend.isEmpty() ? "" : ", " + group.trend)
                    + (group.examples.isEmpty() ? "" : " · antippen zum Üben"),
                    group.examples.isEmpty() ? null : () -> practise(open(group.examples)));
            }
            divider(list);
            row(list, "Alle Fehlerarten", detailed ? "Wieder einklappen" : "Genauer aufgeteilt, nach Art und Phase der Partie", () -> {
                detailed = !detailed;
                fill();
            });
            if (detailed) patterns();
        }

        header("Deine Bedenkzeit");
        row(card(), "timer", report.time.empty() ? "Noch keine Uhrzeiten" : report.time.games + " Partien mit Uhr",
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

        LinearLayout opponents = card();
        row(opponents, "person", "Gegner-Rückblick", "Leute, gegen die du öfter gespielt hast", () -> RivalScreen.show(activity, games,
            report.user));
        divider(opponents);
        row(opponents, "target", "Gegner-Muster", "Gegen was und wann du am meisten verlierst", () -> InsightScreen.habits(activity,
            games, report.user));
    }

    /** Every kind of mistake with the part of the game it happens in. */
    private void patterns() {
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

    private void games() {
        LinearLayout list = card();
        CoachGame last = newest(null);
        if (last != null) {
            row(list, "star", "Fazit der letzten Partie", "Gegen " + Recap.of(last, report.user).opponent, () -> RecapScreen.show(activity, last));
            divider(list);
        }
        row(list, "history", "Deine Partien", "Fazit, Genauigkeit und jeder Fehler erklärt", () -> GamesScreen.show(activity, games));
        row(card(), "person", report.user, String.format(Locale.GERMAN, "%d Partien, %d Züge, %d Fehler", report.games, report.moves,
            report.mistakes) + (report.slips == 0 ? "" : ", davon " + report.slips + " einmalige ausgeblendet"), null);

        header("Analyse");
        LinearLayout actions = card();
        row(actions, "play", "Jetzt analysieren", CoachSettings.gameCount() + " neue Partien, Tiefe " + CoachSettings.depth(), () -> {
            dismiss();
            analyse.run();
        });
        if (!CoachSettings.nightOn() && !Overnight.isRunning()) return;
        divider(actions);
        row(actions, "night", "Nacht-Analyse", Overnight.isRunning() ? Overnight.status
            : "Viele Partien, tiefer, mit der ganzen Power des Handys", () -> Overnight.open(activity));
    }

    /** Your newest game that is not in {@code seen}, and then one with something to guess; null when there is none. */
    private CoachGame newest(java.util.Set<String> seen) {
        CoachGame newest = null;
        for (CoachGame game : games) {
            Boolean white = PatternMiner.sideOf(game, report.user);
            if (white == null || game.plies.isEmpty()) continue;
            if (newest != null && Badges.order(newest).compareTo(Badges.order(game)) >= 0) continue;
            if (seen != null && (seen.contains(CoachGame.key(game)) || Recap.moments(game, white).isEmpty())) continue;
            newest = game;
        }
        return newest;
    }

    private void guess() {
        CoachGame game = newest(CoachSettings.gamesSeen());
        if (game == null) Utils.toast("Alle Partien durch. Über Deine Partien kannst du jede noch mal raten.");
        else GuessScreen.show(activity, game, this::fill);
    }

    /** The newest game you have not gone through, else the newest one. */
    private void film() {
        CoachGame game = newest(CoachSettings.gamesSeen());
        if (game == null) game = newest(null);
        if (game == null) Utils.toast("Es ist noch keine deiner Partien analysiert.");
        else FilmScreen.show(activity, game, this::fill);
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
