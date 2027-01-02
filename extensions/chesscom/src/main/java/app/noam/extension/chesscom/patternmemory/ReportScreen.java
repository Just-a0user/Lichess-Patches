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
public final class ReportScreen extends CoachUi {
    private static final int OPENINGS = 5, QUICK = 3;

    private final PatternMiner.Report report;
    private final String note;
    /** Runs when the page is left; null while another page takes over. */
    private Runnable closed;
    private static int showing;
    /** Games you played since the newest one the coach has, once the look for them is back. */
    private List<GameFetcher.Raw> found;
    /** The exercises beyond the three that matter most are unfolded. */
    private boolean more;
    private final List<CoachGame> games;
    private final List<Puzzle> threats;
    private final List<WonGames.Chance> chances;
    private int tab;
    /** The long list of mistakes is unfolded. */
    private boolean detailed;

    private ReportScreen(Activity activity, PatternMiner.Report report, List<CoachGame> games, String note, Runnable closed) {
        super(activity);
        this.games = games;
        this.report = report;
        this.note = note;
        this.closed = closed;
        threats = report.threats;
        chances = report.chances;
    }

    static void show(Activity activity, PatternMiner.Report report, List<CoachGame> games, String note, Runnable closed) {
        ReportScreen screen = new ReportScreen(activity, report, games, note, closed);
        LinearLayout root = screen.page("Coach");
        screen.action("settings", "Einstellungen", () -> MorpheSettingsActivity.show(activity, Features.PAGE_PATTERN_MEMORY));
        screen.fill();
        screen.showFullScreen(root);
        showing++;
        PatternMemoryScreen.look(activity, games, raws -> {
            if (!screen.isShowing()) return;
            screen.found = raws;
            screen.fill();
        });
    }

    /** Whether the coach is open already, below the page that asks. */
    public static boolean isOpen() {
        return showing > 0;
    }

    @Override
    protected void onDismissed() {
        showing = Math.max(0, showing - 1);
        Runnable run = closed;
        closed = null;
        if (run != null) run.run();
    }

    /** The page with the new games comes in place of this one. */
    private void replaced() {
        closed = null;
        dismiss();
    }

    private void fill() {
        column.removeAllViews();
        if (note != null) row(card(), "info", "Hinweis", note, null);
        if (found != null) {
            int count = found.size();
            row(card(), "history", count == 1 ? "1 neue Partie" : count + (count >= CoachSettings.gameCount() ? " oder mehr" : "") + " neue Partien",
                "Der Coach kennt sie noch nicht", null);
            addButton(button("Analysieren", false, () -> PatternMemoryScreen.analyse(activity, found, false, this::replaced)));
        }
        // One thing to do today; everything else is in the tabs.
        DayPlan plan = Practice.today();
        LearnPlan.Step step = LearnScreen.plan(games, report.user).current();
        row(card(), plan.finishedToday() ? "done" : plan.streak() > 0 ? "flame" : "calendar",
            plan.finishedToday() ? "Heute geschafft" : "Heute dran" + (step == null ? "" : ": " + step.stage.title),
            (plan.finishedToday() ? "Morgen geht es weiter" : "Etwa 10 Minuten, der Coach hat schon ausgesucht")
                + (plan.streak() > 0 ? " · " + plan.streak() + (plan.streak() == 1 ? " Tag" : " Tage in Folge") : ""), () -> day(false));
        if (!plan.finishedToday()) addButton(button("Heute üben", true, () -> day(true)));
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

    /** {@code start}: with the first exercise right away, the plan waits behind it. */
    private void day(boolean start) {
        DayScreen.show(activity, report, games, start, this::fill);
    }

    private void train() {
        LinearLayout tactics = card();
        CoachGame last = newest(null);
        if (last != null) {
            row(tactics, "star", "Letzte Partie", "Dein Fazit gegen " + Recap.of(last, report.user).opponent, () -> RecapScreen.show(activity, last));
            divider(tactics);
        }
        row(tactics, "book", "Lernplan", LearnScreen.summary(LearnScreen.plan(games, report.user)),
            () -> LearnScreen.show(activity, report, games, this::fill));
        divider(tactics);
        List<Puzzle> quick = quick();
        row(tactics, "timer", "Kurze Runde", quick.isEmpty() ? "Gerade ist kein Puzzle offen" : quick.size() == 1 ? "1 Puzzle für unterwegs"
            : quick.size() + " Puzzles für unterwegs", quick.isEmpty() ? null : () -> practise(quick));
        LinearLayout unfold = card();
        row(unfold, "target", more ? "Weniger anzeigen" : "Mehr Übungen", more ? null : "Film, Matt, Endspiele, Eröffnungen und mehr", () -> {
            more = !more;
            fill();
        });
        if (!more) return;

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
        row(tactics, "puzzle", "Offene Fehler-Puzzles", "Zum Aussuchen, mit kleinen Brettern", () -> PuzzleGridScreen.show(activity, report,
            null, null));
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
        row(play, "swords", "Gewonnene Stellungen zu Ende spielen", chances.isEmpty() ? "Noch keine solche Partie gefunden"
            : chances.size() == 1 ? "1 Partie, in der du vorne warst" : chances.size() + " Partien, in denen du vorne warst",
            chances.isEmpty() ? null : () -> InsightScreen.won(activity, chances));

        header("Eröffnungen");
        LinearLayout openings = card();
        for (boolean white : new boolean[]{true, false}) {
            if (!white) divider(openings);
            boolean any = false;
            for (CoachGame game : games) any |= Boolean.valueOf(white).equals(PatternMiner.sideOf(game, report.user));
            row(openings, "book", white ? "Mit Weiß" : "Mit Schwarz", any ? "Zug für Zug, wie in deinen Partien"
                : "Noch keine Partie mit " + (white ? "Weiß" : "Schwarz"), any ? () -> opening(games, white) : null);
        }

        header("Nebenbei");
        LinearLayout extras = card();
        float best = CoachSettings.squaresBest();
        row(extras, "target", "Felder finden", best <= 0 ? "Der Coach nennt ein Feld, du tippst es an" : String.format(Locale.GERMAN,
            "Rekord: %.1f Sekunden pro Feld", best), () -> SquareScreen.show(activity));
        divider(extras);
        row(extras, "puzzle", "Widget hinzufügen", "Jeden Tag ein Puzzle auf dem Startbildschirm", () -> CoachWidget.add(activity));
    }

    /** Three for in between: what is due, then your costliest mistakes, then easy ones from Lichess. */
    private List<Puzzle> quick() {
        List<Puzzle> quick = new ArrayList<>(CoachSettings.repetition().today(report.puzzles, CoachSettings.donePuzzles(),
            CoachSettings.today(), QUICK));
        for (Puzzle easy : report.easy) if (quick.size() < QUICK) quick.add(easy);
        return quick;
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
        row(list, "history", "Deine Partien", "Fazit, Genauigkeit und jeder Fehler erklärt", () -> GamesScreen.show(activity, games));
        divider(list);
        String special = Marks.count(Marks.of(games, report.user, null));
        row(list, "star", "Besondere Züge", special.isEmpty() ? "Brillante, großartige und trickreiche Züge in einer Liste" : special,
            () -> SpecialScreen.show(activity, games));
        row(card(), "person", report.user, String.format(Locale.GERMAN, "%d Partien, %d Züge, %d Fehler", report.games, report.moves,
            report.mistakes) + (report.slips == 0 ? "" : ", davon " + report.slips + " einmalige ausgeblendet"), null);

        header("Analyse");
        LinearLayout actions = card();
        row(actions, "play", "Neue Partien analysieren", "Alles seit der letzten, die der Coach kennt",
            () -> PatternMemoryScreen.analyse(activity, null, false, this::replaced));
        divider(actions);
        row(actions, "history", "Ältere Partien nachholen", "Die nächsten " + CoachSettings.gameCount() + " von früher, Tiefe " + CoachSettings.depth(),
            () -> PatternMemoryScreen.analyse(activity, null, true, this::replaced));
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
        return open.isEmpty() ? puzzles.subList(0, Math.min(CoachSettings.puzzleCount(), puzzles.size())) : open;
    }

    private void practise(List<Puzzle> puzzles) {
        try {
            PuzzleScreen.show(activity, puzzles, this::fill);
        } catch (RuntimeException e) {
            Utils.logError("The puzzle board did not open", e);
        }
    }
}
