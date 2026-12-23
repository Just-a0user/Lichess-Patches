package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the coach says out loud, in words a speech engine reads well. Plain Java. */
public final class CoachSpeech {
    /** A move in a German text: castling, a piece move, or a pawn move that captures, promotes or checks. */
    private static final Pattern MOVE = Pattern.compile("(?<![\\p{L}\\d-])(O-O-O|O-O|[KDTLS][a-h]?[1-8]?x?[a-h][1-8]|"
        + "[a-h]x[a-h][1-8](?:=[DTLS])?|[a-h][18]=[DTLS]|[a-h][1-8](?=[+#]))[+#]?(?![\\p{L}\\d-])");

    private static final Pattern SQUARE = Pattern.compile("(?<![\\p{L}\\d])([a-h])([1-8])(?![\\p{L}\\d])");

    private CoachSpeech() {}

    /** What is said right after an answer: the verdict and the point, nothing more. */
    public static String brief(Puzzle puzzle, boolean correct) {
        return (correct ? "Richtig. " : "Das war es nicht. Der beste Zug war " + puzzle.solutionText + ". ")
            + spoken(Explainer.brief(puzzle.explanation));
    }

    public static String afterPuzzle(Puzzle puzzle, boolean correct) {
        StringBuilder text = new StringBuilder();
        if (puzzle.threat || puzzle.mate > 0) {
            text.append(correct ? "Richtig. " : "Das war es nicht. ");
            return puzzle.explanation == null ? text.toString() : text + spoken(puzzle.explanation);
        }
        if (correct) text.append("Richtig. ");
        else text.append("Das war es nicht. Der beste Zug war ").append(puzzle.solutionText).append(". ");
        String kind = kind(puzzle.judgment);
        text.append("In deiner Partie hast du hier ").append(puzzle.playedText).append(" gespielt. Das war ")
            .append(kind).append(". ");
        if (puzzle.explanation != null) text.append(spoken(puzzle.explanation));
        return text.toString();
    }

    /** Sentences, without splitting move numbers and decimals; very short ones stay with the next. */
    static List<String> sentences(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder now = new StringBuilder();
        for (String part : text.trim().split("(?<=[.!?:])\\s+(?=\\p{Lu})")) {
            if (now.length() > 0) now.append(' ');
            now.append(part);
            if (now.length() < 25) continue;
            out.add(now.toString());
            now.setLength(0);
        }
        if (now.length() > 0) out.add(now.toString());
        return out;
    }

    /** How long the sound that is written but not yet played still takes, with some time for the phone's own buffers. */
    static long leftMs(int written, int played, int rate) {
        return rate <= 0 ? 0 : Math.min(3_000, Math.max(0, written - played) * 1000L / rate + 250);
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

    /** Squares spelled out, "g5" as "G fünf": speech models stumble over the short form. */
    static String squares(String text) {
        String[] numbers = {"eins", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht"};
        Matcher matcher = SQUARE.matcher(text);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(out, matcher.group(1).toUpperCase(java.util.Locale.ROOT) + " "
                + numbers[matcher.group(2).charAt(0) - '1']);
        }
        return matcher.appendTail(out).toString();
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
                // "Sef3": the letter says which of two knights, so it is kept apart from the square.
                String rest = san.replaceAll("[+#]", "");
                if (rest.matches(".[a-h]?[1-8]?[a-h][1-8]") && rest.length() > 3) {
                    out.append(rest, 1, rest.length() - 2).append(" nach ").append(rest.substring(rest.length() - 2));
                    break;
                }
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
