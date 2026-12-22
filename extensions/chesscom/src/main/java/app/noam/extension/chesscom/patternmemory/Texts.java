package app.noam.extension.chesscom.patternmemory;

import java.util.Locale;

/** The coach's wording. The explanations are filled from facts the checks found. */
final class Texts {
    private Texts() {}

    /** What went wrong on the board, for the motifs that name something concrete. */
    static String what(Motif motif, String detail, String played) {
        switch (motif) {
            case MISSED_MATE:
                return "Hier gab es ein erzwungenes Matt, und " + played + " lässt es aus. Schau bei jedem Zug zuerst alle Schachs an.";
            case ALLOWED_MATE:
                return "Nach " + played + " kann der Gegner Matt erzwingen. Prüf vor jedem Zug, welche Schachs er hat.";
            case HANGING_PIECE:
                return "Nach " + played + " ist " + piece(detail, "dein ", "deine ") + " nicht genug gedeckt und geht verloren. Frag dich vor jedem Zug: Ist alles gedeckt?";
            case IGNORED_THREAT:
                return piece(detail, "Dein ", "Deine ") + " war schon angegriffen, und " + played + " tut nichts dagegen. Schau zuerst, was der letzte Zug des Gegners droht.";
            case MISSED_CAPTURE:
                return "Du konntest " + piece(detail, "den ", "die ").replace("Bauer ", "Bauern ") + " gewinnen und hast stattdessen " + played + " gespielt. Prüf zuerst alle Schlagzüge.";
            case ALLOWED_FORK:
                return "Nach " + played + " greift der Gegner mit " + piece(detail, "dem ", "der ").replace("Bauer ", "Bauern ") + " zwei Figuren gleichzeitig an (Gabel). Nur eine kannst du retten.";
            case ALLOWED_PIN:
                return "Nach " + played + " kann der Gegner fesseln (" + detail + "). Die vordere Figur darf nicht weg, weil sonst die hintere fällt.";
            case ALLOWED_SKEWER:
                return "Nach " + played + " droht ein Spieß (" + detail + "): Die vordere Figur muss weichen, die dahinter geht verloren.";
            default:
                return "";
        }
    }

    /** "Springer g5" as "dein Springer auf g5", with the words for a masculine piece and for the queen. */
    private static String piece(String detail, String masculine, String feminine) {
        String text = detail == null ? "" : detail.trim();
        int space = text.indexOf(' ');
        if (space < 0) return text;
        return (text.startsWith("Dame") ? feminine : masculine) + text.substring(0, space) + " auf" + text.substring(space);
    }

    /** When no rule names a reason: say so instead of inventing one. */
    static String nothingSharp(Motif motif, String played, float loss) {
        String where = motif == Motif.OPENING_MISTAKE ? "in der Eröffnung" : motif == Motif.ENDGAME_MISTAKE ? "im Endspiel" : "hier";
        if (loss >= 1.5f) {
            return "Nach " + played + " wird deine Stellung deutlich schlechter. Der Schaden zeigt sich erst ein paar Züge später.";
        }
        return played + " verliert nichts sofort, aber " + where + " war klar mehr drin.";
    }

    /** The price in pawns; empty for mates, where the number means nothing, and for next to nothing. */
    static String cost(float loss) {
        if (loss < 0.3f || loss > 15f) return "";
        return String.format(Locale.GERMAN, "Der Unterschied ist etwa %.1f Bauern wert.", loss);
    }

    /** A move in German letters: Nf3 is Sf3, and a promotion to =Q is =D. */
    static String san(String san) {
        if (san == null || san.isEmpty() || san.startsWith("O-O")) return san;
        StringBuilder out = new StringBuilder(san);
        for (int i = 0; i < out.length(); i++) {
            if (i > 0 && out.charAt(i - 1) != '=') continue;
            int at = "QRBN".indexOf(out.charAt(i));
            if (at >= 0) out.setCharAt(i, "DTLS".charAt(at));
        }
        return out.toString();
    }

    /** A whole line, "1. e4 e5 2. Nf3", in German letters. */
    static String line(String moves) {
        StringBuilder out = new StringBuilder();
        for (String word : moves.split(" ")) out.append(out.length() > 0 ? " " : "").append(san(word));
        return out.toString();
    }

    static String trend(int recent, int earlier) {
        if (earlier == 0 && recent == 0) return "";
        if (recent > earlier) return "steigt";
        if (recent < earlier) return "sinkt";
        return "gleich";
    }
}
