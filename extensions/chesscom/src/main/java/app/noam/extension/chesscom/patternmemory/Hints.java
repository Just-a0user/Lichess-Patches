package app.noam.extension.chesscom.patternmemory;

import app.noam.extension.chesscom.gamereview.BoardUtil;

/** Tips in three steps, so there is still something to find: the idea, then the piece, then its square. Plain Java. */
final class Hints {
    static final int STEPS = 3;

    private Hints() {}

    /**
     * @param step from 1 to {@link #STEPS}
     * @param theirs the move to find is the opponent's
     */
    static String of(String fen, String solution, int step, boolean theirs) {
        int from = BoardUtil.square(solution, 0);
        char[] board = BoardUtil.parseBoard(fen);
        if (from < 0 || board[from] == '.') return "";
        if (step == 1) return theirs ? threat(Strategy.idea(fen, solution)) : idea(Strategy.idea(fen, solution), board[from]);
        String piece = Texts.piece(theirs ? "der" : "dein", board[from], from);
        if (step == 2) return "Es ist " + piece + ".";
        return Texts.upper(piece) + " geht nach " + BoardUtil.squareName(Motifs.moved(board, solution)) + ".";
    }

    private static String idea(String idea, char piece) {
        if (idea.contains("matt")) return "Es gibt ein Matt. Schau dir alle Schachs an.";
        if (idea.contains("macht aus")) return "Ein Bauer kommt durch.";
        if (idea.contains("gewinnt")) return "Du kannst etwas gewinnen. Geh alle Schlagzüge durch.";
        if (idea.contains("zurück")) return "Dein Gegner hat gerade geschlagen. Was ist die Antwort darauf?";
        if (idea.contains("Rochade") || idea.contains("König in Sicherheit")) return "Denk an deinen König.";
        if (idea.contains("Schach")) return "Such ein Schach.";
        if (idea.contains("in Sicherheit")) return "Eine deiner Figuren ist in Gefahr.";
        if (idea.contains("deckt")) return "Eine deiner Figuren braucht Schutz.";
        if (idea.contains("greift")) return "Du kannst etwas angreifen.";
        if (idea.contains("tauscht")) return "Ein Tausch hilft dir hier.";
        if (idea.contains("schlägt")) return "Es ist ein Schlagzug.";
        if (idea.contains("ins Spiel")) return "Eine deiner Figuren steht noch am Anfang.";
        return Character.toLowerCase(piece) == 'p' ? "Es ist ein Bauernzug." : "Es ist ein ruhiger Zug mit einer Figur.";
    }

    private static String threat(String idea) {
        if (idea.contains("matt")) return "Dein Gegner kann dich mattsetzen.";
        if (idea.contains("macht aus")) return "Dein Gegner hat einen Bauern, der durchkommt.";
        if (idea.contains("gewinnt")) return "Eine deiner Figuren kann er schlagen.";
        if (idea.contains("Schach")) return "Dein Gegner kann Schach geben.";
        return "Dein Gegner kann etwas angreifen.";
    }
}
