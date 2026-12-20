package app.noam.extension.chesscom.patternmemory;

import app.noam.extension.chesscom.gamereview.BoardUtil;

/**
 * Finds out why a move was bad, from the position, the move and the engine's line. Everything
 * here is board geometry and static exchange: deterministic, no language model.
 */
public final class Motifs {
    private Motifs() {}

    /** The verdict on one move. */
    public static final class Result {
        public final Motif motif;
        /** Squares/pieces the explanation talks about, e.g. "Sg4". May be empty. */
        public final String detail;

        Result(Motif motif, String detail) {
            this.motif = motif;
            this.detail = detail;
        }
    }

    private static final int[][] ORTHOGONAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] DIAGONAL = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    public static Result classify(CoachPly ply) {
        boolean mover = ply.white;
        char[] before = BoardUtil.parseBoard(ply.fenBefore);
        char[] after = before.clone();
        BoardUtil.apply(after, ply.uci);
        Phase phase = phase(before, indexOfPly(ply));

        // 1) Forced mates.
        boolean hadMate = mover ? ply.scoreBefore >= 90 : ply.scoreBefore <= -90;
        boolean stillMate = mover ? ply.scoreAfter >= 90 : ply.scoreAfter <= -90;
        if (hadMate && !stillMate) return new Result(Motif.MISSED_MATE, "");
        boolean mated = mover ? ply.scoreAfter <= -90 : ply.scoreAfter >= 90;
        boolean wasMated = mover ? ply.scoreBefore <= -90 : ply.scoreBefore >= 90;
        if (mated && !wasMated) return new Result(Motif.ALLOWED_MATE, "");

        // 2) A piece you can lose for nothing.
        int to = BoardUtil.square(ply.uci, 2);
        int from = BoardUtil.square(ply.uci, 0);
        String hungNow = null, hungBefore = null;
        for (int sq = 0; sq < 64; sq++) {
            char p = after[sq];
            if (p == '.' || Character.isUpperCase(p) != mover || Character.toLowerCase(p) == 'k') continue;
            if (BoardUtil.see(after, sq, !mover) <= 0) continue;
            boolean unchanged = sq != to && before[sq] == p;
            if (unchanged && BoardUtil.see(before, sq, !mover) > 0) {
                if (hungBefore == null) hungBefore = name(p) + BoardUtil.squareName(sq);
            } else if (hungNow == null) {
                hungNow = name(p) + BoardUtil.squareName(sq);
            }
        }
        if (hungNow != null) return new Result(Motif.HANGING_PIECE, hungNow);

        // 3) Free material you did not take.
        if (ply.bestMove != null && ply.bestMove.length() >= 4) {
            int bestTo = BoardUtil.square(ply.bestMove, 2);
            if (bestTo >= 0 && before[bestTo] != '.' && BoardUtil.see(before, bestTo, mover) > 0
                && Character.isUpperCase(before[bestTo]) != mover) {
                return new Result(Motif.MISSED_CAPTURE, name(before[bestTo]) + BoardUtil.squareName(bestTo));
            }
        }
        if (hungBefore != null) return new Result(Motif.IGNORED_THREAT, hungBefore);

        // 4) What the opponent's best reply does.
        if (!ply.lineAfter.isEmpty()) {
            char[] reply = after.clone();
            String r = ply.lineAfter.get(0);
            int rFrom = BoardUtil.square(r, 0), rTo = BoardUtil.square(r, 2);
            if (rFrom >= 0 && rTo >= 0 && after[rFrom] != '.' && Character.isUpperCase(after[rFrom]) != mover) {
                BoardUtil.apply(reply, r);
                char attacker = reply[rTo];
                Result tactic = tactic(reply, rTo, attacker, mover);
                if (tactic != null) return tactic;
            }
        }

        // 5) Nothing sharper: name the phase.
        switch (phase) {
            case OPENING: return new Result(Motif.OPENING_MISTAKE, "");
            case ENDGAME: return new Result(Motif.ENDGAME_MISTAKE, "");
            default: return new Result(Motif.POSITIONAL, "");
        }
    }

    /** Fork, pin or skewer made by the piece that just moved to {@code at}. */
    private static Result tactic(char[] b, int at, char attacker, boolean victimsWhite) {
        String who = name(attacker) + BoardUtil.squareName(at);
        // Fork: two or more targets that are worth more than the attacker or not defended.
        int targets = 0;
        for (int sq = 0; sq < 64; sq++) {
            char p = b[sq];
            if (p == '.' || Character.isUpperCase(p) != victimsWhite || !Geo.attacks(b, at, sq)) continue;
            boolean king = Character.toLowerCase(p) == 'k';
            boolean worth = king || BoardUtil.pieceValue(p) > BoardUtil.pieceValue(attacker);
            boolean loose = !BoardUtil.attacked(b, sq, victimsWhite);
            if (worth || loose) targets++;
        }
        if (targets >= 2 && BoardUtil.pieceValue(attacker) > 0 || targets >= 2 && Character.toLowerCase(attacker) == 'k') {
            return new Result(Motif.ALLOWED_FORK, who);
        }
        // Pin / skewer along a line of a bishop, rook or queen.
        char type = Character.toLowerCase(attacker);
        if (type == 'b' || type == 'r' || type == 'q') {
            for (int[] d : directions(type)) {
                int first = -1, second = -1;
                int r = at / 8 + d[0], f = at % 8 + d[1];
                while (r >= 0 && r < 8 && f >= 0 && f < 8) {
                    int sq = r * 8 + f;
                    if (b[sq] != '.') {
                        if (first < 0) first = sq;
                        else { second = sq; break; }
                    }
                    r += d[0];
                    f += d[1];
                }
                if (first < 0 || second < 0) continue;
                char a = b[first], c = b[second];
                if (Character.isUpperCase(a) != victimsWhite || Character.isUpperCase(c) != victimsWhite) continue;
                boolean aKing = Character.toLowerCase(a) == 'k', cKing = Character.toLowerCase(c) == 'k';
                int va = aKing ? 100 : BoardUtil.pieceValue(a), vc = cKing ? 100 : BoardUtil.pieceValue(c);
                String line = name(a) + BoardUtil.squareName(first) + " / " + name(c) + BoardUtil.squareName(second);
                if (vc > va && va > 0 || cKing && !aKing) return new Result(Motif.ALLOWED_PIN, who + ": " + line);
                if (va > vc && vc > 0 || aKing && !cKing) return new Result(Motif.ALLOWED_SKEWER, who + ": " + line);
            }
        }
        return null;
    }

    private static int[][] directions(char type) {
        if (type == 'r') return ORTHOGONAL;
        if (type == 'b') return DIAGONAL;
        int[][] all = new int[8][];
        System.arraycopy(ORTHOGONAL, 0, all, 0, 4);
        System.arraycopy(DIAGONAL, 0, all, 4, 4);
        return all;
    }

    /** Opening for the first 20 half-moves, endgame once little material is left. */
    static Phase phase(char[] board, int ply) {
        int material = 0;
        for (char p : board) if (p != '.' && Character.toLowerCase(p) != 'k') {
            if (Character.toLowerCase(p) != 'p') material += BoardUtil.pieceValue(p);
        }
        if (material <= 13) return Phase.ENDGAME;
        if (ply < 20) return Phase.OPENING;
        return Phase.MIDDLEGAME;
    }

    private static int indexOfPly(CoachPly ply) {
        return ply.index;
    }

    static String name(char p) {
        switch (Character.toLowerCase(p)) {
            case 'p': return "Bauer ";
            case 'n': return "Springer ";
            case 'b': return "Läufer ";
            case 'r': return "Turm ";
            case 'q': return "Dame ";
            default: return "König ";
        }
    }
}
