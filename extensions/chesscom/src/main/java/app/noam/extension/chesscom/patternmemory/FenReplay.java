package app.noam.extension.chesscom.patternmemory;

import app.noam.extension.chesscom.gamereview.BoardUtil;

import java.util.ArrayList;
import java.util.List;

/** Plays UCI moves from a start FEN and returns the full FEN before every move. */
public final class FenReplay {
    public static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    private FenReplay() {}

    /** FENs before each move of {@code moves}; stops early at a move it cannot read. */
    public static List<String> fens(String startFen, List<String> moves) {
        String start = startFen == null ? START : startFen;
        String[] f = start.trim().split(" +");
        char[] board = BoardUtil.parseBoard(start);
        boolean white = f.length < 2 || f[1].equals("w");
        String castling = f.length > 2 ? f[2] : "-";
        String ep = f.length > 3 ? f[3] : "-";
        int half = f.length > 4 ? parse(f[4], 0) : 0;
        int full = f.length > 5 ? parse(f[5], 1) : 1;
        List<String> out = new ArrayList<>();
        for (String move : moves) {
            out.add(BoardUtil.placement(board) + " " + (white ? "w" : "b") + " " + castling + " " + ep + " " + half + " " + full);
            if (move == null || move.length() < 4) break;
            int from = BoardUtil.square(move, 0), to = BoardUtil.square(move, 2);
            if (from < 0 || to < 0 || board[from] == '.') break;
            char piece = board[from];
            char target = board[to];
            char lower = Character.toLowerCase(piece);
            // Castling rights.
            castling = strip(castling, from);
            castling = strip(castling, to);
            if (lower == 'k') castling = castling.replaceAll(white ? "[KQ]" : "[kq]", "");
            if (castling.isEmpty()) castling = "-";
            // En passant square after a double pawn push.
            ep = "-";
            if (lower == 'p' && Math.abs(to / 8 - from / 8) == 2) ep = BoardUtil.squareName((from + to) / 2);
            half = (lower == 'p' || target != '.') ? 0 : half + 1;
            BoardUtil.apply(board, move);
            if (!white) full++;
            white = !white;
        }
        return out;
    }

    private static String strip(String rights, int square) {
        if (rights.equals("-")) return rights;
        String remove = "";
        if (square == 63) remove = "K";
        else if (square == 56) remove = "Q";
        else if (square == 7) remove = "k";
        else if (square == 0) remove = "q";
        if (remove.isEmpty()) return rights;
        String result = rights.replace(remove, "");
        return result.isEmpty() ? "-" : result;
    }

    private static int parse(String s, int fallback) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
