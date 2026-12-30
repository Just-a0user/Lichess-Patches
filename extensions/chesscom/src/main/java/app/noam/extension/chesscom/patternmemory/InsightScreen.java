package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.List;
import java.util.TimeZone;

/** Pages that are only there to read: the week, when and against what you lose, and the won positions to choose from. */
final class InsightScreen extends CoachUi {
    private static final int LIMIT = 30;

    private InsightScreen(Activity activity) {
        super(activity);
    }

    static void week(Activity activity, List<CoachGame> games, String user) {
        InsightScreen screen = new InsightScreen(activity);
        LinearLayout root = screen.page("Wochenbericht");
        Week week = Week.of(games, user, CoachSettings.today());
        week.theme = CoachSettings.theme();
        if (week.now.games == 0) {
            screen.row(screen.card(), "Keine Partien", week.spoken(), null);
        } else {
            LinearLayout card = screen.card();
            screen.row(card, "Letzte 7 Tage", week.results() + "\n" + week.numbers(), null);
            screen.header("Verglichen mit der Woche davor");
            LinearLayout change = screen.card();
            screen.row(change, "Besser", week.better(), null);
            if (!week.worse().isEmpty()) {
                screen.divider(change);
                screen.row(change, "Schlechter", week.worse(), null);
            }
            screen.header("Dein Ziel für die nächste Woche");
            screen.row(screen.card(), week.goal(), "", null);
            screen.addButton(screen.button("Vorlesen", true, () -> CoachVoice.read(activity, week.spoken())));
        }
        screen.showFullScreen(root);
    }

    static void habits(Activity activity, List<CoachGame> games, String user) {
        InsightScreen screen = new InsightScreen(activity);
        LinearLayout root = screen.page("Gegner-Muster");
        Habits habits = Habits.of(games, user, TimeZone.getDefault());
        screen.header("Eröffnungen, die schwächsten zuerst");
        if (habits.openings.isEmpty()) {
            screen.row(screen.card(), "Noch zu wenig Partien", "Eine Eröffnung zählt ab " + Habits.ENOUGH + " Partien.", null);
        } else {
            screen.groups(habits.openings);
        }
        screen.header("Uhrzeit");
        if (habits.times.isEmpty()) {
            screen.row(screen.card(), "Noch keine Uhrzeiten", "Sie kommen mit der nächsten Analyse dazu.", null);
        } else {
            String advice = habits.advice();
            if (advice != null) screen.row(screen.card(), advice, "", null);
            screen.groups(habits.times);
            if (habits.untimed > 0) screen.note("Bei " + habits.untimed + " älteren Partien fehlt die Uhrzeit noch.");
        }
        screen.showFullScreen(root);
    }

    private void groups(List<Habits.Group> groups) {
        LinearLayout card = card();
        for (int i = 0; i < Math.min(8, groups.size()); i++) {
            if (i > 0) divider(card);
            row(card, groups.get(i).name, groups.get(i).describe(), null);
        }
    }

    static void progress(Activity activity, List<CoachGame> games, String user) {
        InsightScreen screen = new InsightScreen(activity);
        LinearLayout root = screen.page("Fortschritt");
        Progress progress = Progress.of(games, user, CoachSettings.today());
        screen.row(screen.card(), "Wirkt das Üben?", progress.describe(), null);
        int count = progress.points.size();
        if (progress.weeks() >= 2) {
            float[] mistakes = new float[count], accuracy = new float[count];
            String[] labels = new String[count];
            boolean rated = false;
            for (int i = 0; i < count; i++) {
                Progress.Point point = progress.points.get(i);
                mistakes[i] = point.mistakes();
                accuracy[i] = point.accuracy();
                labels[i] = point.label();
                rated |= !Float.isNaN(accuracy[i]);
            }
            screen.header("Fehler pro Partie");
            screen.card().addView(new LineChart(activity, mistakes, labels, " Fehler", 1, true, screen.accent, screen.card));
            if (rated) {
                screen.header("Genauigkeit");
                screen.card().addView(new LineChart(activity, accuracy, labels, " %", 0, false, screen.accent, screen.card));
            }
        }
        if (count > 0) {
            screen.header("Woche für Woche");
            LinearLayout weeks = screen.card();
            for (int i = count - 1; i >= 0; i--) {
                Progress.Point point = progress.points.get(i);
                if (point.span.games == 0) continue;
                if (weeks.getChildCount() > 0) screen.divider(weeks);
                screen.row(weeks, "Ab " + point.label(), String.format(java.util.Locale.GERMAN, "%d %s, %.1f Fehler pro Partie",
                    point.span.games, point.span.games == 1 ? "Partie" : "Partien", point.mistakes())
                    + (point.span.rated == 0 ? "" : String.format(java.util.Locale.GERMAN, ", %.0f %% Genauigkeit", point.accuracy())), null);
            }
        }
        screen.showFullScreen(root);
    }

    /** How the puzzles go, kind by kind, the hardest for you first. */
    static void training(Activity activity) {
        InsightScreen screen = new InsightScreen(activity);
        LinearLayout root = screen.page("Dein Training");
        Answers answers = CoachSettings.answers();
        screen.row(screen.card(), "Stufe: " + Answers.name(answers.level()), "Löst du viele auf Anhieb, kommen schwerere Puzzles "
            + "zuerst. Klappt es oft nicht, werden sie leichter.", null);
        java.util.List<java.util.Map.Entry<Motif, int[]>> kinds = new java.util.ArrayList<>(answers.kinds().entrySet());
        kinds.sort((a, b) -> Float.compare((float) a.getValue()[0] / a.getValue()[1], (float) b.getValue()[0] / b.getValue()[1]));
        if (kinds.isEmpty()) {
            screen.note("Sobald du Puzzles gelöst hast, steht hier, welche Fehler du schon gut erkennst.");
        } else {
            screen.header("Auf Anhieb gelöst");
            LinearLayout list = screen.card();
            for (java.util.Map.Entry<Motif, int[]> kind : kinds) {
                if (list.getChildCount() > 0) screen.divider(list);
                int right = kind.getValue()[0], tried = kind.getValue()[1];
                screen.row(list, kind.getKey().label, right + " von " + tried + " (" + Math.round(100f * right / tried) + " %)", null);
            }
        }
        screen.showFullScreen(root);
    }

    static void endgames(Activity activity) {
        InsightScreen screen = new InsightScreen(activity);
        LinearLayout root = screen.page("Einfache Endspiele");
        LinearLayout card = screen.card();
        for (Endgames endgame : Endgames.values()) {
            if (card.getChildCount() > 0) screen.divider(card);
            screen.row(card, endgame.label, Explainer.brief(endgame.method), () -> PlayOnScreen.show(activity,
                endgame.chance(new java.util.Random())));
        }
        screen.note("Vom leichtesten zum schwersten. Du bist immer Weiß und spielst gegen Stockfish.");
        screen.showFullScreen(root);
    }

    /** The positions before your costliest mistakes, to play on from. */
    static void again(Activity activity, List<CoachGame> games, String user) {
        InsightScreen screen = new InsightScreen(activity);
        LinearLayout root = screen.page("Ab dem Fehler");
        List<WonGames.Chance> chances = Replays.of(games, user);
        LinearLayout card = screen.card();
        for (int i = 0; i < Math.min(LIMIT, chances.size()); i++) {
            WonGames.Chance chance = chances.get(i);
            if (i > 0) screen.divider(card);
            screen.row(card, "Gegen " + chance.opponent(), "Zug " + chance.moveNumber + " · statt "
                + Texts.dative(Texts.move(chance.fen, chance.played.uci)) + (chance.game.date == null ? "" : " · " + Texts.date(chance.game.date)),
                () -> PlayOnScreen.show(activity, chance));
        }
        if (chances.isEmpty()) screen.row(card, "Noch keine Stelle", "Sie kommen aus Partien mit einem größeren Fehler.", null);
        screen.note("Du spielst ab der Stellung vor deinem teuersten Fehler weiter, gegen einen Gegner, der selbst Fehler macht. "
            + "Nach " + Replays.LOOK_AFTER + " Zügen sagt der Coach, ob es besser läuft als in der Partie.");
        screen.showFullScreen(root);
    }

    static void won(Activity activity, List<WonGames.Chance> chances) {
        InsightScreen screen = new InsightScreen(activity);
        LinearLayout root = screen.page("Zu Ende spielen");
        screen.header("Du standest auf Gewinn", chances.size());
        LinearLayout card = screen.card();
        for (int i = 0; i < Math.min(LIMIT, chances.size()); i++) {
            WonGames.Chance chance = chances.get(i);
            if (i > 0) screen.divider(card);
            screen.row(card, "Gegen " + chance.opponent(), chance.advantage() + " · Zug " + chance.moveNumber
                + (chance.game.date == null ? "" : " · " + Texts.date(chance.game.date)), () -> PlayOnScreen.show(activity, chance));
        }
        if (chances.isEmpty()) screen.row(card, "Nichts liegen gelassen", "Deine gewonnenen Stellungen hast du auch gewonnen.", null);
        screen.note("Du spielst ab der letzten Stellung weiter, in der du klar vorne warst.");
        screen.showFullScreen(root);
    }

    @Override
    protected void onDismissed() {
        CoachVoice.stop();
    }
}
