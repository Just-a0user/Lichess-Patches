package app.noam.extension.chesscom.gamereview;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.stockfish.Analysis;

/**
 * Positions as the app's own boards take them, made by the app's own parser and move converter. Each one is read
 * back and only handed out when its pieces are the ones asked for. Main thread only.
 */
public final class AppPositions {
    private static final int KEEP = 200;
    private static final Map<String, Object> KNOWN = new LinkedHashMap<String, Object>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Object> eldest) {
            return size() > KEEP;
        }
    };
    /** Whether a position could be made since the app started. */
    public static boolean working() {
        return !KNOWN.isEmpty();
    }

    /** Why the last position could not be made, for the report. */
    private static String problem = "";

    private AppPositions() {}

    /** The app's position for a FEN, or null. */
    public static Object of(String fen) {
        if (fen == null) return null;
        Object known = KNOWN.get(key(fen));
        if (known != null) return known;
        for (String pgn : new String[]{
            "[Event \"?\"]\n[Result \"*\"]\n[SetUp \"1\"]\n[FEN \"" + fen + "\"]\n\n*",
            "[SetUp \"1\"]\n[FEN \"" + fen + "\"]\n\n",
        }) {
            try {
                Object position = LocalAnalysisFlow.startOf(LocalAnalysisFlow.parseGame(pgn));
                if (keep(fen, position)) return position;
                problem = "parser gave " + LocalAnalysisFlow.extractFen(position);
            } catch (Throwable t) {
                problem = cause(t);
            }
        }
        return null;
    }

    /**
     * Learns the positions of a game by playing it from the start, the way Game Review does; a FEN alone may not be
     * enough for the app's parser. {@code fens} are the positions before each move and after the last one.
     */
    public static void learn(List<String> moves, List<String> fens) {
        if (moves.isEmpty() || fens.size() < 2 || KNOWN.containsKey(key(fens.get(fens.size() - 1)))) return;
        try {
            Object position = of(fens.get(0));
            if (position == null) position = LocalAnalysisFlow.startOf(LocalAnalysisFlow.parseGame("[Event \"?\"]\n[Result \"*\"]\n\n1. e4 *"));
            if (!keep(fens.get(0), position)) return;
            for (int i = 0; i < moves.size() && i + 1 < fens.size(); i++) {
                position = after(position, moves.get(i));
                if (!keep(fens.get(i + 1), position)) return;
            }
        } catch (Throwable t) {
            problem = cause(t);
            Utils.logError("The app's own positions of a game are not available", t);
        }
    }

    /** The position after a move from one that is known already; null when the app refuses it. */
    public static Object after(String fen, String uci, String next) {
        Object known = KNOWN.get(key(next));
        if (known != null) return known;
        try {
            Object position = after(of(fen), uci);
            return keep(next, position) ? position : null;
        } catch (Throwable t) {
            problem = cause(t);
            return null;
        }
    }

    private static Object after(Object position, String uci) {
        LocalAnalysisFlow.AppMoves moves = LocalAnalysisFlow.AppMoves.create(position);
        if (moves == null) {
            problem = "no move converter";
            return null;
        }
        Object move = moves.convert(position, uci);
        if (move == null && LocalAnalysisFlow.otherCastle(uci) != null) move = moves.convert(position, LocalAnalysisFlow.otherCastle(uci));
        return move == null ? null : moves.next(position, move);
    }

    public static String fen(Object position) {
        if (position == null) return null;
        String fen = Analysis.fen(position);
        if (fen == null) fen = LocalAnalysisFlow.extractFen(position);
        // Other objects have texts to give as well.
        return fen != null && fen.trim().matches("([pnbrqkPNBRQK1-8]+/){7}[pnbrqkPNBRQK1-8]+ [wb]( .*)?") ? fen : null;
    }

    public static String problem() {
        return problem;
    }

    private static boolean keep(String fen, Object position) {
        String made = fen(position);
        if (made == null || !key(made).equals(key(fen))) return false;
        KNOWN.put(key(fen), position);
        return true;
    }

    /** The pieces and the side to move. */
    public static String key(String fen) {
        String[] fields = fen.trim().split(" +");
        return fields.length < 2 ? fen : fields[0] + ' ' + fields[1];
    }

    private static String cause(Throwable t) {
        while (t.getCause() != null && t.getCause() != t) t = t.getCause();
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }
}
