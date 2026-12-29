package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import app.noam.extension.chesscom.gamereview.LichessMath;
import app.noam.extension.chesscom.lichesspuzzle.San;

/**
 * A finished game in three sentences: something you did well, the mistake that cost the most, and what to take
 * along. Also picks the moments worth guessing again. Plain Java.
 */
final class Recap {
    /** How many moments one game asks you to guess, at most. */
    static final int MOMENTS = 5;

    final CoachGame game;
    final boolean white;
    final String opponent, result, good, lesson;
    /** Your accuracy in percent, NaN when unknown. */
    final float accuracy;
    /** Your costliest mistake, or null in a clean game. */
    final CoachPly worst;

    private Recap(CoachGame game, boolean white) {
        this.game = game;
        this.white = white;
        String other = white ? game.black : game.white;
        opponent = other == null || other.isEmpty() ? "?" : other;
        result = game.result == null || !game.result.startsWith("1") && !game.result.startsWith("0") ? "Beendet"
            : game.result.startsWith("1/2") ? "Remis" : won(game, white) ? "Gewonnen" : "Verloren";
        accuracy = accuracy(game, white);
        worst = worst(game, white);
        good = good(game, white, accuracy);
        lesson = worst == null ? "Kein Fehler in dieser Partie. Spiel weiter so ruhig."
            : advice(Motifs.classify(worst).motif);
    }

    /** Null when neither player is you. */
    static Recap of(CoachGame game, String user) {
        Boolean white = PatternMiner.sideOf(game, user);
        return white == null || game.plies.isEmpty() ? null : new Recap(game, white);
    }

    static boolean won(CoachGame game, boolean white) {
        return game.result != null && !game.result.startsWith("1/2") && game.result.startsWith(white ? "1" : "0");
    }

    static float accuracy(CoachGame game, boolean white) {
        if (game.chesscomReviewed()) return white ? game.chesscomWhite : game.chesscomBlack;
        float[] both = LichessMath.accuracy(game);
        return both == null ? Float.NaN : both[white ? 0 : 1];
    }

    /** Whether your last move was mate. */
    static boolean mated(CoachGame game, boolean white) {
        CoachPly last = game.plies.get(game.plies.size() - 1);
        return last.white == white && San.checkmate(Repertoire.after(last.fenBefore, last.uci));
    }

    private static CoachPly worst(CoachGame game, boolean white) {
        CoachPly worst = null;
        for (CoachPly ply : game.plies) {
            if (ply.white == white && ply.isMistake() && (worst == null || ply.loss() > worst.loss())) worst = ply;
        }
        return worst;
    }

    /** The first of these that is true; the last one always is. */
    private static String good(CoachGame game, boolean white, float accuracy) {
        if (mated(game, white)) return "Du hast mit Matt gewonnen.";
        CoachPly punished = null;
        float most = 0;
        for (CoachPly ply : game.plies) {
            if (!punishes(game, ply, white)) continue;
            float loss = game.plies.get(ply.index - 1).loss();
            if (loss > most) {
                most = loss;
                punished = ply;
            }
        }
        if (punished != null) {
            return "Bei Zug " + (punished.index / 2 + 1) + " hast du einen Fehler deines Gegners bestraft: "
                + Texts.move(punished.fenBefore, punished.uci) + " war der beste Zug.";
        }
        int moves = 0, best = 0, first = 0;
        for (CoachPly ply : game.plies) {
            if (ply.white != white) continue;
            moves++;
            if (ply.uci.equals(ply.bestMove)) best++;
            if (first == 0 && ply.isMistake()) first = ply.index / 2 + 1;
        }
        if (first == 0 && moves >= 10) return "Du hast die ganze Partie ohne Fehler gespielt.";
        if (first > 10) return "Deine ersten " + (first - 1) + " Züge waren ohne Fehler.";
        if (accuracy >= 75) return String.format(Locale.GERMAN, "Deine Genauigkeit war mit %.0f %% gut.", accuracy);
        return best == 0 ? "Du hast dir die Partie noch mal angesehen, das bringt dich weiter."
            : best + " von " + moves + " Zügen waren genau der beste Zug.";
    }

    /** Your move was the best answer to a mistake just made. */
    private static boolean punishes(CoachGame game, CoachPly ply, boolean white) {
        if (ply.white != white || ply.index == 0 || ply.index >= game.plies.size()) return false;
        return punishes(game.plies.get(ply.index - 1), ply);
    }

    static boolean punishes(CoachPly before, CoachPly ply) {
        return before != null && ply.uci.equals(ply.bestMove)
            && ("mistake".equals(before.judgment) || "blunder".equals(before.judgment));
    }

    /** The moments to guess: your costliest mistakes and the chances you took, in the order of the game. */
    static List<CoachPly> moments(CoachGame game, boolean white) {
        List<CoachPly> found = new ArrayList<>();
        for (CoachPly ply : game.plies) {
            boolean missed = ply.white == white && ply.isMistake() && ply.bestMove != null;
            if ((missed || punishes(game, ply, white)) && San.legal(ply.fenBefore).size() > 1) found.add(ply);
        }
        Comparator<CoachPly> weight = Comparator.comparingDouble(
            ply -> ply.isMistake() ? ply.loss() : game.plies.get(ply.index - 1).loss() / 2);
        Collections.sort(found, weight.reversed());
        List<CoachPly> picked = new ArrayList<>(found.subList(0, Math.min(MOMENTS, found.size())));
        Collections.sort(picked, Comparator.comparingInt(ply -> ply.index));
        return picked;
    }

    /** The moments, and a quiet one among them: not every question may have a trick to it. */
    static List<CoachPly> questions(CoachGame game, boolean white) {
        List<CoachPly> picked = moments(game, white);
        if (picked.size() < 2) return picked;
        for (CoachPly ply : game.plies) {
            if (ply.white != white || picked.contains(ply) || !Calm.quiet(game, ply)) continue;
            if (picked.size() == MOMENTS) picked.remove(cheapest(game, picked));
            picked.add(ply);
            Collections.sort(picked, Comparator.comparingInt(one -> one.index));
            break;
        }
        return picked;
    }

    private static CoachPly cheapest(CoachGame game, List<CoachPly> moments) {
        return Collections.min(moments, Comparator.comparingDouble(
            ply -> ply.isMistake() ? ply.loss() : game.plies.get(ply.index - 1).loss() / 2));
    }

    /** Whether a guess is as good as the engine's move; any mate is. */
    static boolean right(CoachPly ply, String uci) {
        return uci.equals(ply.bestMove) || ply.alternatives.contains(uci) || Mates.inOne(ply.fenBefore).contains(uci);
    }

    /** One habit against a kind of mistake. */
    static String advice(Motif motif) {
        switch (motif) {
            case MISSED_MATE: return "Schau bei jedem Zug zuerst alle deine Schachs an.";
            case ALLOWED_MATE: return "Prüf vor jedem Zug, welche Schachs dein Gegner hat.";
            case HANGING_PIECE: return "Frag dich vor jedem Zug: Was kann mein Gegner danach mit Gewinn schlagen?";
            case BAD_TRADE: return "Zähl vor jedem Schlagen: Was bekommst du, und was nimmt der Gegner danach?";
            case ALLOWED_ATTACK:
            case IGNORED_THREAT: return "Frag dich nach jedem Zug des Gegners: Was droht er?";
            case MISSED_TACTIC: return "Such vor jedem Zug nach Schachs, Schlagzügen und Angriffen, in dieser Reihenfolge.";
            case STALEMATE: return "Wenn du klar vorne bist: Lass dem König des Gegners immer ein Feld, oder gib Schach.";
            case MISSED_CAPTURE: return "Geh vor jedem Zug alle Schlagzüge durch.";
            case ALLOWED_FORK:
            case ALLOWED_PIN:
            case ALLOWED_SKEWER: return "Achte darauf, welche deiner Figuren auf einer Linie oder in Springerweite stehen.";
            case OPENING_MISTAKE: return "Am Anfang reichen drei Dinge: ein Bauer in die Mitte, Springer und Läufer heraus, dann rochieren.";
            case ENDGAME_MISTAKE: return "Spiel jeden Tag eine gewonnene Stellung zu Ende.";
            default: return "Nimm dir vor jedem Zug Zeit für die Frage, welche Figur am schlechtesten steht.";
        }
    }

    /** "Zug 12: Springer g5 war ein Patzer." and the point of why. */
    String mistake() {
        if (worst == null) return "Keiner. Stark!";
        return "Zug " + (worst.index / 2 + 1) + ": " + Texts.move(worst.fenBefore, worst.uci) + " war "
            + CoachSpeech.kind(worst.judgment) + ". " + Explainer.brief(Explainer.explain(worst));
    }

    String spoken() {
        return CoachSpeech.spoken("Dein Fazit gegen " + opponent + ". " + good.replace("%", "Prozent") + " "
            + (worst == null ? "" : "Dein teuerster Fehler. " + mistake() + " ") + "Nimm das mit: " + lesson);
    }
}
