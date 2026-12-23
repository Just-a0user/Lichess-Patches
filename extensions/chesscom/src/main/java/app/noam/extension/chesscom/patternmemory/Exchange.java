package app.noam.extension.chesscom.patternmemory;

import app.noam.extension.chesscom.gamereview.BoardUtil;

/**
 * What a series of captures on one square wins, counting only captures the rules allow: a pinned piece does not
 * take, and nobody takes while in check from elsewhere. Plain Java; squares as in {@link BoardUtil}.
 */
final class Exchange {
    private Exchange() {}

    /** What the side wins by starting to take on the square, either side free to stop; 0 or more. */
    static int wins(char[] board, int square, boolean byWhite) {
        return wins(board, square, byWhite, 0);
    }

    private static int wins(char[] board, int square, boolean byWhite, int depth) {
        char victim = board[square];
        if (victim == '.' || Character.isUpperCase(victim) == byWhite || Character.toLowerCase(victim) == 'k' || depth > 16) return 0;
        int from = taker(board, square, byWhite);
        if (from < 0) return 0;
        char[] next = take(board, from, square);
        return Math.max(0, BoardUtil.pieceValue(victim) + BoardUtil.pieceValue(next[square]) - BoardUtil.pieceValue(board[from])
            - wins(next, square, !byWhite, depth + 1));
    }

    /** The square of the cheapest piece that may take there, or -1. */
    static int taker(char[] board, int square, boolean byWhite) {
        int best = -1;
        for (int from = 0; from < 64; from++) {
            char piece = board[from];
            if (piece == '.' || Character.isUpperCase(piece) != byWhite || !Geo.attacks(board, from, square)) continue;
            if (best >= 0 && worth(piece) >= worth(board[best])) continue;
            if (!check(take(board, from, square), byWhite)) best = from;
        }
        return best;
    }

    /** A king takes last, although it counts nothing. */
    private static int worth(char piece) {
        return Character.toLowerCase(piece) == 'k' ? 100 : BoardUtil.pieceValue(piece);
    }

    static int king(char[] board, boolean white) {
        for (int i = 0; i < 64; i++) if (board[i] == (white ? 'K' : 'k')) return i;
        return -1;
    }

    static boolean check(char[] board, boolean white) {
        int king = king(board, white);
        return king >= 0 && BoardUtil.attacked(board, king, !white);
    }

    /** The board after a capture; a pawn on the last row becomes a queen. */
    static char[] take(char[] board, int from, int to) {
        char[] next = board.clone();
        char piece = next[from];
        next[from] = '.';
        next[to] = Character.toLowerCase(piece) == 'p' && (to < 8 || to > 55) ? (piece == 'P' ? 'Q' : 'q') : piece;
        return next;
    }

    /** White's or Black's material in pawns, without the king. */
    static int material(char[] board, boolean white) {
        int sum = 0;
        for (char piece : board) {
            if (piece != '.' && Character.isUpperCase(piece) == white) sum += BoardUtil.pieceValue(piece);
        }
        return sum;
    }

    static int balance(char[] board, boolean white) {
        return material(board, white) - material(board, !white);
    }
}
