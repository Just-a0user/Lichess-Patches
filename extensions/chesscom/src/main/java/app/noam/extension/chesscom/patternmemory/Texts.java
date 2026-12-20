package app.noam.extension.chesscom.patternmemory;

import java.util.Locale;

/** All wording in one place. The explanations are filled from facts the checks found. */
final class Texts {
    private Texts() {}

    static String explain(Motif motif, String detail, String played, String best, float loss) {
        String d = detail == null ? "" : detail;
        String cost = String.format(Locale.GERMAN, "Das kostete etwa %.1f Bauern.", loss);
        switch (motif) {
            case MISSED_MATE:
                return "Hier gab es ein erzwungenes Matt. Mit " + best + " hättest du es gehabt. " + cost;
            case ALLOWED_MATE:
                return played + " lässt den Gegner ein erzwungenes Matt spielen. Vor jedem Zug prüfen: Welche Schachs und Mattdrohungen hat der Gegner? Besser war " + best + ".";
            case HANGING_PIECE:
                return "Nach " + played + " steht " + d + " ungeschützt oder zu schwach gedeckt und kann gewonnen werden. Frage dich vor jedem Zug: Ist alles gedeckt? Besser war " + best + ". " + cost;
            case IGNORED_THREAT:
                return d + " wurde schon angegriffen und du hast die Drohung mit " + played + " nicht beachtet. Schau zuerst, was der Gegner mit seinem letzten Zug droht. Besser war " + best + ".";
            case MISSED_CAPTURE:
                return "Du konntest " + d + " gewinnen und hast stattdessen " + played + " gespielt. Prüfe zuerst alle Schlagzüge. Richtig war " + best + ". " + cost;
            case ALLOWED_FORK:
                return "Nach " + played + " kann der Gegner mit " + d + " zwei Figuren gleichzeitig angreifen (Gabel). Suche vor dem Ziehen Felder, von denen aus er zwei Ziele trifft. Besser war " + best + ".";
            case ALLOWED_PIN:
                return "Nach " + played + " kann der Gegner eine Fesselung spielen (" + d + "). Die vordere Figur darf sich nicht mehr bewegen. Besser war " + best + ".";
            case ALLOWED_SKEWER:
                return "Nach " + played + " droht ein Spiess (" + d + "): die wertvolle Figur muss weichen und die dahinter geht verloren. Besser war " + best + ".";
            case OPENING_MISTAKE:
                return played + " schwächt deine Stellung schon in der Eröffnung. Besser war " + best + ". " + cost;
            case ENDGAME_MISTAKE:
                return played + " war im Endspiel ungenau. Besser war " + best + ". " + cost;
            default:
                return played + " verschlechtert die Stellung, ohne dass ein einzelnes Motiv dahintersteckt. Besser war " + best + ". " + cost;
        }
    }

    static String trend(int recent, int earlier) {
        if (earlier == 0 && recent == 0) return "";
        if (recent > earlier) return "steigt";
        if (recent < earlier) return "sinkt";
        return "gleich";
    }
}
