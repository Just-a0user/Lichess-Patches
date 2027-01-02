package app.noam.extension.chesscom.gamereview;

import app.noam.extension.chesscom.lichesspuzzle.San;

import app.noam.extension.chesscom.patternmemory.FenReplay;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** What Brilliant and Tricky need beyond the scores: whether an offer is real, and whether a reply is hard. Plain Java. */
final class MoveMarks {
    /** Half-moves after the capture in which the material may come back: two of the mover's own. */
    private static final int SOON = 4, LONGEST = 8;
    /** In expected points: how much worse the opponent's second choice is, and how good the mover stands then. */
    private static final double ONLY = 0.20, PAYS = 0.50, FINE = 0.25;
    private static final int CHOICE = 6;
    /** In pawns: what taking the offer has to cost the opponent for it to be a trap and not a trade. */
    static final int PIECE = 3;

    private MoveMarks() {}

    /**
     * The captures that take up the offer: legal ones only, so a pinned piece takes nothing. Empty when the
     * played move offers nothing ({@link BoardUtil#isSacrifice}).
     */
    static List<String> captures(char[] before, boolean moverWhite, String played, String fenAfter) {
        List<String> captures = new ArrayList<>();
        if (fenAfter == null || !BoardUtil.isSacrifice(before, moverWhite, played)) return captures;
        boolean[] offered = BoardUtil.offered(before, moverWhite, played);
        for (String uci : San.legal(fenAfter)) {
            int to = BoardUtil.square(uci, 2);
            if (to >= 0 && offered[to]) captures.add(uci);
        }
        return captures;
    }

    /** The position after one move, or null. */
    static String after(String fen, String uci) {
        List<String> fens = FenReplay.fens(fen, Arrays.asList(uci, ""));
        return fens.size() < 2 ? null : fens.get(1);
    }

    /** The mover's material minus the opponent's. */
    static int balance(char[] board, boolean moverWhite) {
        int sum = 0;
        for (char piece : board) {
            if (piece != '.') sum += Character.isUpperCase(piece) == moverWhite ? BoardUtil.pieceValue(piece) : -BoardUtil.pieceValue(piece);
        }
        return sum;
    }

    /**
     * Whether the offer was more than a trade once it was taken and both sides played on: the mover is still at
     * least a pawn down (a piece for two pawns is a sacrifice), or has won a piece more than it cost. Won back even within two moves it was a
     * tactic, not a sacrifice.
     *
     * @param taken    the board after the capture, the mover to move
     * @param line     the engine's line from there
     * @param material the mover's {@link #balance} before the offer
     */
    static boolean given(char[] taken, List<String> line, boolean moverWhite, int material) {
        char[] board = taken.clone();
        for (int i = 0; i < line.size() && i < LONGEST; i++) {
            int to = BoardUtil.square(line.get(i), 2);
            // Past the first moves only an exchange under way is played out.
            if (i >= SOON && (to < 0 || board[to] == '.')) break;
            BoardUtil.apply(board, line.get(i));
        }
        int won = balance(board, moverWhite) - material;
        return won <= -1 || won >= PIECE;
    }

    /**
     * chess.com's Tricky: a move that is fine without being the best, against which only one reply is good, and
     * not one that plays itself. Expected points from the mover's side.
     *
     * @param best   after the opponent's best reply
     * @param second after the second-best one
     * @param reply  the best reply, in UCI
     */
    static boolean tricky(String fenAfter, String played, String reply, double best, double second) {
        if (fenAfter == null || played == null || reply == null || second - best < ONLY || second < PAYS || best < FINE) return false;
        // Taking back, and the only ways out of a check, are found by everyone.
        if (BoardUtil.square(reply, 2) == BoardUtil.square(played, 2)) return false;
        return San.legal(fenAfter).size() >= CHOICE;
    }
}
