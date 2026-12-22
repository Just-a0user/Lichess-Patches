package app.noam.extension.chesscom.patternmemory;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

import app.noam.extension.chesscom.gamereview.LichessMath;

/** The last seven days against the seven before: results, accuracy, mistakes, and one goal. Plain Java. */
final class Week {
    /** Fewer moves than this say nothing about a week. */
    private static final int ENOUGH = 40;

    static final class Span {
        int games, wins, draws, losses, moves, mistakes, rated;
        float accuracy;
        final Map<Motif, Integer> motifs = new EnumMap<>(Motif.class);

        /** Mistakes in 100 moves. */
        float rate() {
            return moves == 0 ? 0 : 100f * mistakes / moves;
        }

        float accuracy() {
            return rated == 0 ? 0 : accuracy / rated;
        }

        /** How often a motif came up in 100 moves. */
        float rate(Motif motif) {
            Integer count = motifs.get(motif);
            return moves == 0 || count == null ? 0 : 100f * count / moves;
        }
    }

    final Span now = new Span(), before = new Span();

    /** {@code today} counts days since 1970, like the days of the games. */
    static Week of(List<CoachGame> games, String user, long today) {
        Week week = new Week();
        for (CoachGame game : games) {
            Boolean white = PatternMiner.sideOf(game, user);
            long day = day(game);
            if (white == null || day < 0) continue;
            long ago = today - day;
            // The date is London's, so a game of this evening can be dated tomorrow.
            Span span = ago >= -1 && ago < 7 ? week.now : ago >= 7 && ago < 14 ? week.before : null;
            if (span != null) add(span, game, white);
        }
        return week;
    }

    private static void add(Span span, CoachGame game, boolean white) {
        span.games++;
        if (game.result != null) {
            if (game.result.startsWith("1/2")) span.draws++;
            else if (game.result.startsWith("1") == white) span.wins++;
            else span.losses++;
        }
        float[] accuracy = game.chesscomReviewed() ? new float[]{game.chesscomWhite, game.chesscomBlack}
            : LichessMath.accuracy(game);
        if (accuracy != null) {
            span.accuracy += accuracy[white ? 0 : 1];
            span.rated++;
        }
        for (CoachPly ply : game.plies) {
            if (ply.white != white) continue;
            span.moves++;
            if (!ply.isMistake()) continue;
            span.mistakes++;
            span.motifs.merge(Motifs.classify(ply).motif, 1, Integer::sum);
        }
    }

    static long day(CoachGame game) {
        if (game.date == null) return -1;
        SimpleDateFormat format = new SimpleDateFormat("yyyy.MM.dd", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            return format.parse(game.date).getTime() / 86_400_000L;
        } catch (ParseException e) {
            return -1;
        }
    }

    private boolean comparable() {
        return now.moves >= ENOUGH && before.moves >= ENOUGH;
    }

    /** The motif whose rate changed the most: down for {@code better}, else up; null when none did clearly. */
    private Motif changed(boolean better) {
        if (!comparable()) return null;
        Motif found = null;
        float most = 0.5f;
        for (Motif motif : Motif.values()) {
            float change = now.rate(motif) - before.rate(motif);
            if (better) change = -change;
            if (change > most) {
                most = change;
                found = motif;
            }
        }
        return found;
    }

    String results() {
        return now.games + (now.games == 1 ? " Partie: " : " Partien: ") + now.wins + (now.wins == 1 ? " Sieg, " : " Siege, ")
            + now.draws + " Remis, " + now.losses + (now.losses == 1 ? " Niederlage." : " Niederlagen.");
    }

    String numbers() {
        String text = String.format(Locale.GERMAN, "%.0f Fehler auf 100 Züge, im Schnitt %.0f %% Genauigkeit.", now.rate(),
            now.accuracy());
        if (!comparable()) return text;
        return text + String.format(Locale.GERMAN, " In der Woche davor waren es %.0f Fehler und %.0f %%.", before.rate(),
            before.accuracy());
    }

    String better() {
        if (!comparable()) return "Für einen Vergleich fehlen noch Partien aus beiden Wochen.";
        Motif motif = changed(true);
        if (motif != null) return motif.label + " kommt seltener vor als in der Woche davor.";
        return now.rate() < before.rate() - 1 ? "Du machst insgesamt weniger Fehler." : "Kein Fehler ist deutlich seltener geworden.";
    }

    String worse() {
        if (!comparable()) return "";
        Motif motif = changed(false);
        if (motif != null) return motif.label + " kommt öfter vor als in der Woche davor.";
        return now.rate() > before.rate() + 1 ? "Du machst insgesamt mehr Fehler." : "Nichts ist deutlich schlechter geworden.";
    }

    /** One thing to do next week, against the mistake that came up most. */
    String goal() {
        Motif most = null;
        for (Map.Entry<Motif, Integer> entry : now.motifs.entrySet()) {
            if (most == null || entry.getValue() > now.motifs.get(most)) most = entry.getKey();
        }
        if (most == null) return "Spiel ein paar Partien und lass sie analysieren.";
        switch (most) {
            case MISSED_MATE: return "Schau bei jedem Zug zuerst alle deine Schachs an.";
            case ALLOWED_MATE: return "Prüf vor jedem Zug, welche Schachs dein Gegner hat.";
            case HANGING_PIECE: return "Frag dich vor jedem Zug: Ist danach alles gedeckt?";
            case IGNORED_THREAT: return "Frag dich nach jedem Zug des Gegners: Was droht er?";
            case MISSED_CAPTURE: return "Geh vor jedem Zug alle Schlagzüge durch.";
            case ALLOWED_FORK:
            case ALLOWED_PIN:
            case ALLOWED_SKEWER: return "Achte darauf, welche deiner Figuren auf einer Linie oder in Springerweite stehen.";
            case OPENING_MISTAKE: return "Übe jeden Tag eine Eröffnung im Eröffnungs-Trainer.";
            case ENDGAME_MISTAKE: return "Spiel jeden Tag eine gewonnene Stellung zu Ende.";
            default: return "Nimm dir vor jedem Zug Zeit für die Frage, welche Figur am schlechtesten steht.";
        }
    }

    String spoken() {
        if (now.games == 0) return "In den letzten sieben Tagen gibt es keine analysierten Partien.";
        return ("Dein Wochenbericht. " + results() + " " + numbers() + " " + better() + " " + worse() + " Dein Ziel: " + goal())
            .replace("%", "Prozent").replace("  ", " ");
    }
}
