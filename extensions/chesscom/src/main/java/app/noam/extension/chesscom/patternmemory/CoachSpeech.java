package app.noam.extension.chesscom.patternmemory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the coach says out loud, in words a speech engine reads well. Plain Java. */
public final class CoachSpeech {
    /** A move in a German text: castling, a piece move, or a pawn move that captures, promotes or checks. */
    private static final Pattern MOVE = Pattern.compile("(?<![\\p{L}\\d-])(O-O-O|O-O|[KDTLS][a-h]?[1-8]?x?[a-h][1-8]|"
        + "[a-h]x[a-h][1-8](?:=[DTLS])?|[a-h][18]=[DTLS]|[a-h][1-8](?=[+#]))[+#]?(?![\\p{L}\\d-])");

    private CoachSpeech() {}

    public static String afterPuzzle(Puzzle puzzle, boolean correct) {
        StringBuilder text = new StringBuilder();
        if (correct) text.append("Richtig. ");
        else text.append("Das war es nicht. Der beste Zug war ").append(move(puzzle.solutionSan)).append(". ");
        String kind = kind(puzzle.judgment);
        text.append("In deiner Partie hast du hier ").append(move(puzzle.playedSan)).append(" gespielt. Das war ")
            .append(kind).append(". ");
        if (puzzle.explanation != null) text.append(spoken(puzzle.explanation));
        return text.toString();
    }

    static String kind(String judgment) {
        return "blunder".equals(judgment) ? "ein Patzer" : "mistake".equals(judgment) ? "ein Fehler" : "eine Ungenauigkeit";
    }

    /** A text with its moves written out: "Nach Sf3 ..." becomes "Nach Springer f3 ...". */
    public static String spoken(String text) {
        Matcher matcher = MOVE.matcher(text);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) matcher.appendReplacement(out, Matcher.quoteReplacement(move(matcher.group())));
        matcher.appendTail(out);
        return out.toString().replace(" / ", " und ");
    }

    /** A move as it is said: pieces by their German names, captures and checks in words. Takes both alphabets. */
    static String move(String san) {
        if (san == null) return "";
        String end = san.endsWith("#") ? " Matt" : san.endsWith("+") ? " Schach" : "";
        if (san.startsWith("O-O-O")) return "lange Rochade" + end;
        if (san.startsWith("O-O")) return "kurze Rochade" + end;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < san.length(); i++) {
            char c = san.charAt(i);
            if (i == 0 && piece(c) != null) {
                out.append(piece(c)).append(' ');
            } else if (c == 'x') {
                out.append(" schlägt ");
            } else if (c == '=') {
                out.append(" wird ");
            } else if (i > 0 && san.charAt(i - 1) == '=' && piece(c) != null) {
                out.append(piece(c));
            } else if (c != '+' && c != '#') {
                out.append(c);
            }
        }
        return out.append(end).toString().replaceAll(" +", " ").trim();
    }

    private static String piece(char c) {
        switch (c) {
            case 'K': return "König";
            case 'Q': case 'D': return "Dame";
            case 'R': case 'T': return "Turm";
            case 'B': case 'L': return "Läufer";
            case 'N': case 'S': return "Springer";
            default: return null;
        }
    }
}
