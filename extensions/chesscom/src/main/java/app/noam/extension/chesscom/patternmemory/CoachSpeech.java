package app.noam.extension.chesscom.patternmemory;

/** What the coach says out loud after a puzzle, in words a speech engine reads well. Plain Java. */
public final class CoachSpeech {
    private CoachSpeech() {}

    public static String afterPuzzle(Puzzle puzzle, boolean correct) {
        StringBuilder text = new StringBuilder();
        if (correct) text.append("Richtig. ");
        else text.append("Das war es nicht. Der beste Zug war ").append(move(puzzle.solutionSan)).append(". ");
        String kind = "blunder".equals(puzzle.judgment) ? "ein Patzer"
            : "mistake".equals(puzzle.judgment) ? "ein Fehler" : "eine Ungenauigkeit";
        text.append("In deiner Partie hast du hier ").append(move(puzzle.playedSan)).append(" gespielt. Das war ")
            .append(kind).append(". ");
        if (puzzle.explanation != null) text.append(puzzle.explanation);
        return text.toString();
    }

    /** A move as it is said: pieces by their German names, captures and checks in words. */
    static String move(String san) {
        if (san == null) return "";
        if (san.startsWith("O-O-O")) return "lange Rochade";
        if (san.startsWith("O-O")) return "kurze Rochade";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < san.length(); i++) {
            char c = san.charAt(i);
            if (i == 0 && "KQRBN".indexOf(c) >= 0) {
                out.append(c == 'K' ? "König " : c == 'Q' ? "Dame " : c == 'R' ? "Turm "
                    : c == 'B' ? "Läufer " : "Springer ");
            } else if (c == 'x') {
                out.append(" schlägt ");
            } else if (c == '+') {
                out.append(" Schach");
            } else if (c == '#') {
                out.append(" Matt");
            } else if (c == '=') {
                out.append(" wird ");
            } else {
                out.append(c);
            }
        }
        return out.toString().trim();
    }
}
