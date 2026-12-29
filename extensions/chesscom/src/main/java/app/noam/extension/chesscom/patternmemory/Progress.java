package app.noam.extension.chesscom.patternmemory;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Mistakes per game and accuracy, week by week. Plain Java. */
final class Progress {
    static final int WEEKS = 12;

    static final class Point {
        /** The first day of the seven, counted since 1970. */
        long start;
        final Week.Span span = new Week.Span();

        String label() {
            SimpleDateFormat format = new SimpleDateFormat("dd.MM.", Locale.GERMAN);
            format.setTimeZone(TimeZone.getTimeZone("UTC"));
            return format.format(new Date(start * 86_400_000L));
        }

        /** The value for a chart, or NaN for a week without games. */
        float mistakes() {
            return span.games == 0 ? Float.NaN : (float) span.mistakes / span.games;
        }

        float accuracy() {
            return span.rated == 0 ? Float.NaN : span.accuracy();
        }
    }

    /** Oldest week first, starting with the first one that has games. */
    final List<Point> points = new ArrayList<>();

    static Progress of(List<CoachGame> games, String user, long today) {
        Progress progress = new Progress();
        for (int i = WEEKS - 1; i >= 0; i--) {
            Point point = new Point();
            point.start = today - 7L * i - 6;
            progress.points.add(point);
        }
        for (CoachGame game : games) {
            Boolean white = PatternMiner.sideOf(game, user);
            long day = Week.day(game);
            if (white == null || day < 0) continue;
            // The date is London's, so a game of this evening can be dated tomorrow.
            long ago = Math.max(0, today - day);
            if (day > today + 1 || ago / 7 >= WEEKS) continue;
            Week.add(progress.points.get(WEEKS - 1 - (int) (ago / 7)).span, game, white);
        }
        while (!progress.points.isEmpty() && progress.points.get(0).span.games == 0) progress.points.remove(0);
        return progress;
    }

    /** Weeks with games. */
    int weeks() {
        int count = 0;
        for (Point point : points) if (point.span.games > 0) count++;
        return count;
    }

    /** The first half of the weeks against the second, each game counting the same. */
    String describe() {
        if (weeks() < 2) return "Für eine Kurve braucht es Partien aus mindestens zwei Wochen.";
        int half = points.size() / 2;
        Week.Span now = new Week.Span(), before = new Week.Span();
        for (int i = 0; i < points.size(); i++) {
            Week.Span span = points.get(i).span, into = i < half ? before : now;
            into.games += span.games;
            into.moves += span.moves;
            into.mistakes += span.mistakes;
        }
        if (before.games == 0 || now.games == 0) return "Es fehlen noch Partien für einen Vergleich.";
        String numbers = String.format(Locale.GERMAN, "%.1f Fehler pro Partie, davor waren es %.1f.", (float) now.mistakes / now.games,
            (float) before.mistakes / before.games);
        int change = Rates.change(now.mistakes, now.moves, before.mistakes, before.moves, Rates.ONE);
        if (change < 0) return "Du machst weniger Fehler: zuletzt " + numbers;
        if (change > 0) return "Zuletzt waren es mehr Fehler: " + numbers;
        return "Noch kein klarer Unterschied: zuletzt " + numbers;
    }
}
