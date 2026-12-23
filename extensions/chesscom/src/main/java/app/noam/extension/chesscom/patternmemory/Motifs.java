package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.lichesspuzzle.San;

/**
 * Finds out why a move was bad: what falls in the engine's line after it, what the better move would have won, and
 * how that comes about on the board. Everything here is geometry and counted exchanges: deterministic, no language
 * model. What the line does not show is not claimed.
 */
public final class Motifs {
    private Motifs() {}

    /** How a piece is lost or won; the words for each are in {@link Texts}. */
    enum How {
        NONE,
        /** The piece moved to where it can be taken, or took something worth less than itself. */
        MOVED_THERE, BAD_TRADE,
        /** The move took a guard away, put itself in a guard's way, or opened an enemy line. */
        GUARD_LEFT, GUARD_BLOCKED, LINE_OPENED, UNGUARDED,
        /** Counting the captures it was safe, but taking back does not work out. */
        COSTS,
        /** It was in danger before the move already: by the opponent's last move, or for longer. */
        JUST_ATTACKED, LEFT_HANGING,
        /** What a quiet-looking move does before the capture. */
        FORK, SKEWER, PIN, DISCOVERED, TRAPPED, ATTACKED, GUARD_TAKEN, LURED, CHECK_FIRST, LATER, PROMOTES,
        /** A capture at once: for nothing, taking back, or worth it. */
        FREE, TAKES_BACK, WORTH_IT
    }

    /** The verdict on one move. */
    public static final class Result {
        public final Motif motif;
        /** The piece the explanation is about, e.g. "Springer g4". May be empty. */
        public final String detail;
        final How how;
        /** The piece lost or won and where it stands when the tactic starts; '.' without one. */
        char piece = '.';
        int square = -1;
        /** A second piece: the other half of a fork, what stands behind, or the guard. */
        char other = '.';
        int otherSquare = -1;
        /** Who takes, or who attacks. */
        char by = '.';
        int bySquare = -1;
        /** The move that starts it: the opponent's answer, or the better move. */
        String move = "", fen = "";
        /** Moves until it happens, or until mate; 0 when unknown. */
        int moves;
        /** Yours to win, where the motif alone does not say so. */
        boolean missed;
        /** Material goes with the best move as well; or only after the move played; or the best one wins some. */
        boolean losing, costs, wins;

        /** Whether something concrete on the board is the reason, not only a worse position. */
        boolean named() {
            return how != How.NONE || motif == Motif.MISSED_MATE || motif == Motif.ALLOWED_MATE || motif == Motif.STALEMATE;
        }

        Result(Motif motif, How how, char piece, int square) {
            this.motif = motif;
            this.how = how;
            this.piece = piece;
            this.square = square;
            detail = piece == '.' ? "" : name(piece) + BoardUtil.squareName(square);
        }

        Result(Motif motif) {
            this(motif, How.NONE, '.', -1);
        }
    }

    private static final int[][] ORTHOGONAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] DIAGONAL = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    /** A mate further away than this is not what a loss of a piece is about. */
    private static final int NEAR_MATE = 3;

    public static Result classify(CoachPly ply) {
        boolean white = ply.white;
        char[] before = BoardUtil.parseBoard(ply.fenBefore), after = before.clone();
        char got = BoardUtil.apply(after, ply.uci);
        String fenAfter = Repertoire.after(ply.fenBefore, ply.uci);
        float was = white ? ply.scoreBefore : -ply.scoreBefore, is = white ? ply.scoreAfter : -ply.scoreAfter;

        if (fenAfter != null && was >= 1 && was > is) {
            if (San.stalemate(fenAfter)) return new Result(Motif.STALEMATE);
            if (is == 0 && repeats(ply, fenAfter)) {
                Result again = new Result(Motif.STALEMATE);
                again.moves = 3;
                return again;
            }
        }

        // What falls after the move, and what the better one would have brought.
        List<String> answer = ply.lineAfter.isEmpty() ? capture(after, !white) : ply.lineAfter;
        Line theirs = new Line(after, answer, !white, before, ply.uci), mine = new Line(before, bestLine(ply), white, null, null);
        int lost = theirs.net, won = mine.net;

        Result mate = mate(ply, was, is, fenAfter);
        if (mate != null && (mate.moves <= NEAR_MATE || lost < 3)) return mate;
        Result loses = lost >= 1 && lost > -won ? loses(ply, before, after, got, theirs, fenAfter) : null;
        Result missed = won >= 1 && won > -lost ? missed(ply, mine) : null;
        if (loses != null && (missed == null || lost >= won)) return loses;
        if (missed != null) return missed;
        if (mate != null) return mate;

        // A line of a single move ends before the capture, so the threat itself has to do.
        if (theirs.steps.size() == 1) {
            Result threat = tactic(theirs, -1, fenAfter, false);
            if (threat != null) return threat;
        }
        Phase phase = phase(before, ply.index);
        Result vague = new Result(phase == Phase.OPENING ? Motif.OPENING_MISTAKE : phase == Phase.ENDGAME ? Motif.ENDGAME_MISTAKE
            : Motif.POSITIONAL);
        vague.losing = lost >= 1 && won <= -1;
        vague.costs = lost >= 1 && lost > -won;
        vague.wins = won >= 1 && won > -lost;
        return vague;
    }

    /** The engine's line from the position before the move, as far as it is known; empty without a better move. */
    static List<String> bestLine(CoachPly ply) {
        if (ply.bestMove == null || ply.bestMove.length() < 4 || ply.bestMove.equals(ply.uci)) return Collections.emptyList();
        List<String> line = ply.before == null ? null : ply.before.lineAfter;
        return line != null && !line.isEmpty() && line.get(0).equals(ply.bestMove) ? line : Collections.singletonList(ply.bestMove);
    }

    private static Result mate(CoachPly ply, float was, float is, String fenAfter) {
        if (was >= 90 && is < 90) {
            Result missed = new Result(Motif.MISSED_MATE);
            missed.moves = Math.max(1, Math.round(99 - was));
            missed.fen = ply.fenBefore;
            missed.move = ply.bestMove == null ? "" : ply.bestMove;
            // The number has to hold up: a score from elsewhere may count differently.
            boolean now = San.checkmate(Repertoire.after(ply.fenBefore, missed.move));
            if (now != (missed.moves == 1)) missed.moves = now ? 1 : 0;
            return missed;
        }
        if (is <= -90 && was > -90) {
            Result allowed = new Result(Motif.ALLOWED_MATE);
            allowed.moves = Math.max(1, Math.round(99 + is));
            allowed.fen = fenAfter == null ? "" : fenAfter;
            allowed.move = ply.lineAfter.isEmpty() ? "" : ply.lineAfter.get(0);
            boolean now = San.checkmate(Repertoire.after(allowed.fen, allowed.move));
            if (now != (allowed.moves == 1)) allowed.moves = now ? 1 : 0;
            return allowed;
        }
        return null;
    }

    /** Whether the position after the move was on the board twice before. */
    private static boolean repeats(CoachPly ply, String fenAfter) {
        int count = 0;
        for (CoachPly past = ply.before; past != null; past = past.before) if (same(past.fenBefore, fenAfter)) count++;
        return count >= 2;
    }

    private static boolean same(String fen, String other) {
        String[] a = fen.split(" "), b = other.split(" ");
        return a[0].equals(b[0]) && a[1].equals(b[1]) && a[2].equals(b[2]);
    }

    /** The capture that wins the most at once, for a move without an engine's answer. */
    private static List<String> capture(char[] board, boolean white) {
        int best = -1, most = 0;
        for (int sq = 0; sq < 64; sq++) {
            int wins = Exchange.wins(board, sq, white);
            if (wins > most) {
                most = wins;
                best = sq;
            }
        }
        if (best < 0) return Collections.emptyList();
        int from = Exchange.taker(board, best, white);
        return Collections.singletonList(BoardUtil.squareName(from) + BoardUtil.squareName(best));
    }

    /** What you lose after the move, and why. */
    private static Result loses(CoachPly ply, char[] before, char[] after, char got, Line line, String fenAfter) {
        int at = line.decisive();
        if (at < 0) return null;
        boolean white = ply.white;
        Line.Step step = line.steps.get(at);
        if (step.promotes) return promotes(step, at, line, fenAfter, false);
        int square = origin(line, at, step.square, 1);
        char piece = at == 0 ? step.taken : line.steps.get(0).after[square];
        int from = BoardUtil.square(ply.uci, 0), to = moved(before, ply.uci);
        // Falls at once, or could: whatever the opponent does first.
        boolean open = Exchange.wins(after, square, !white) > (square == to ? BoardUtil.pieceValue(got) : 0);
        if (at == 0 || open && after[square] == piece) {
            int taker = at == 0 ? step.from : Exchange.taker(after, square, !white);
            Result result;
            if (square == to) {
                result = got != '.' ? new Result(Motif.BAD_TRADE, How.BAD_TRADE, piece, square)
                    : new Result(Motif.HANGING_PIECE, open ? How.MOVED_THERE : How.COSTS, piece, square);
                result.other = got;
            } else if (!open) {
                result = new Result(Motif.HANGING_PIECE, How.COSTS, piece, square);
            } else if (Exchange.wins(before, square, !white) > 0 && before[square] == piece) {
                result = new Result(Motif.IGNORED_THREAT, attackedJustNow(ply, before, square) ? How.JUST_ATTACKED
                    : How.LEFT_HANGING, piece, square);
            } else {
                result = unguarded(before, after, from, to, square, taker);
            }
            result.by = after[taker];
            result.bySquare = taker;
            result.fen = fenAfter;
            result.move = line.steps.get(0).uci;
            return result;
        }
        return tactic(line, at, fenAfter, false);
    }

    /** Why a piece that was safe can be taken after a move of another one. */
    private static Result unguarded(char[] before, char[] after, int from, int to, int square, int taker) {
        char piece = after[square];
        How how = How.UNGUARDED;
        int guard = -1;
        if (Geo.attacks(before, from, square) && !Geo.attacks(after, to, square)) {
            how = How.GUARD_LEFT;
            guard = from;
        } else if (!Geo.attacks(before, taker, square) && before[taker] == after[taker] && between(taker, from, square)) {
            how = How.LINE_OPENED;
        } else {
            for (int sq = 0; sq < 64 && guard < 0; sq++) {
                char p = after[sq];
                if (p == '.' || sq == to || Character.isUpperCase(p) != Character.isUpperCase(piece) || !between(sq, to, square)) continue;
                if (Geo.attacks(before, sq, square) && !Geo.attacks(after, sq, square)) {
                    how = How.GUARD_BLOCKED;
                    guard = sq;
                }
            }
        }
        Result result = new Result(Motif.HANGING_PIECE, how, piece, square);
        if (guard >= 0) {
            result.other = before[guard];
            result.otherSquare = guard;
        }
        return result;
    }

    /** Whether the opponent's last move made the threat. */
    private static boolean attackedJustNow(CoachPly ply, char[] before, int square) {
        if (ply.before == null) return false;
        char[] earlier = BoardUtil.parseBoard(ply.before.fenBefore);
        return earlier[square] == before[square] && Exchange.wins(earlier, square, !ply.white) == 0;
    }

    /** What the better move would have won. */
    private static Result missed(CoachPly ply, Line line) {
        int at = line.decisive();
        if (at < 0) return null;
        Line.Step step = line.steps.get(at);
        if (step.promotes) return promotes(step, at, line, ply.fenBefore, true);
        if (at > 0) return tactic(line, at, ply.fenBefore, true);
        boolean white = ply.white;
        boolean back = owed(ply.before, ply.fenBefore, step.uci) > 0;
        boolean free = Exchange.taker(step.after, step.to, !white) < 0;
        Result result = new Result(Motif.MISSED_CAPTURE, back ? How.TAKES_BACK : free ? How.FREE : How.WORTH_IT, step.taken, step.square);
        result.by = step.piece;
        result.bySquare = step.from;
        result.fen = ply.fenBefore;
        result.move = step.uci;
        return result;
    }

    /** What the last move took on the square a move goes to now, in pawns: taking back only makes that good. */
    static int owed(CoachPly last, String fen, String uci) {
        if (last == null) return 0;
        char[] before = BoardUtil.parseBoard(last.fenBefore), now = BoardUtil.parseBoard(fen);
        if (BoardUtil.square(uci, 2) < 0 || moved(before, last.uci) != BoardUtil.square(uci, 2)) return 0;
        return Math.max(0, Exchange.material(before, !last.white) - Exchange.material(now, !last.white));
    }

    private static Result promotes(Line.Step step, int at, Line line, String fen, boolean missed) {
        // Where the pawn stands now, before it starts to run.
        Result result = new Result(Motif.ENDGAME_MISTAKE, How.PROMOTES, step.piece, origin(line, at, step.from, 0));
        result.missed = missed;
        result.moves = at / 2 + 1;
        result.move = line.steps.get(0).uci;
        result.fen = fen;
        return result;
    }

    /** Where the piece on {@code square} at a step came from, back to step {@code first}, which one of its side made. */
    private static int origin(Line line, int at, int square, int first) {
        for (int i = at - 1; i >= first; i--) if (line.steps.get(i).to == square) square = line.steps.get(i).from;
        return square;
    }

    /**
     * What the first move of a line does so that the capture at step {@code at} wins something; with -1 whatever it
     * attacks. Null when nothing can be named for sure.
     */
    private static Result tactic(Line line, int at, String fen, boolean missed) {
        Line.Step first = line.steps.get(0);
        boolean white = line.white;
        char[] now = first.after;
        int to = moved(first.before, first.uci);
        boolean safe = Exchange.wins(now, to, !white) == 0;
        List<Integer> targets = targets(now, to, white);
        if (at < 0) {
            if (!safe) return null;
            if (targets.size() >= 2) return fork(now, to, targets, targets.get(0), first, fen, missed);
            Result pinned = pinned(now, to, white, first, fen);
            return pinned != null ? pinned : skewered(now, to, white, first, fen);
        }
        Line.Step takes = line.steps.get(at);
        int square = origin(line, at, takes.square, 1);
        char piece = now[square];
        if (piece == '.' || Character.isUpperCase(piece) == white) return null;
        int taker = origin(line, at, takes.from, 2);
        Line.Step reply = line.steps.get(1);

        How how = How.LATER;
        int other = -1;
        if (safe && taker == to && targets.contains(square)) {
            if (targets.size() >= 2) return fork(now, to, targets, square, first, fen, missed);
            other = behind(now, to, square);
            if (other >= 0 && now[other] == (white ? 'k' : 'K')) how = How.PIN;
            else if (trapped(now, square)) how = How.TRAPPED;
            else how = How.ATTACKED;
        } else if (safe && taker == to && between(to, reply.from, square) && Geo.attacks(now, to, reply.from)
            && behind(now, to, reply.from) == square) {
            how = How.SKEWER;
            other = reply.from;
        } else if (taker != to && !Geo.attacks(first.before, taker, square) && Geo.attacks(now, taker, square)
            && between(taker, first.from, square)) {
            how = How.DISCOVERED;
            other = taker;
        } else if (first.taken != '.' && first.square == to && Geo.attacks(first.before, to, square)
            && Exchange.wins(first.before, square, white) == 0) {
            how = How.GUARD_TAKEN;
            other = to;
        } else if (reply.to == to && reply.taken != '.' && Geo.attacks(now, reply.from, square)
            && Exchange.wins(reply.after, square, white) > 0) {
            how = How.LURED;
            other = reply.from;
        } else if (Exchange.check(now, !white) && Geo.attacks(now, taker, square)) {
            how = How.CHECK_FIRST;
        } else if (safe && Exchange.wins(now, square, white) > 0 && Geo.attacks(now, to, square)) {
            how = trapped(now, square) ? How.TRAPPED : How.ATTACKED;
        }
        Result result = new Result(motif(how, missed), how, piece, square);
        if (other >= 0) {
            result.other = how == How.GUARD_TAKEN ? first.taken : now[other];
            result.otherSquare = other;
        }
        return start(result, now, to, first, fen, at / 2 + 1);
    }

    private static Result start(Result result, char[] now, int to, Line.Step first, String fen, int moves) {
        result.by = now[to];
        result.bySquare = to;
        result.move = first.uci;
        result.fen = fen;
        result.moves = moves;
        return result;
    }

    /** The names for the same thing done to you and missed by you. */
    private static Motif motif(How how, boolean missed) {
        if (missed) return Motif.MISSED_TACTIC;
        switch (how) {
            case FORK: return Motif.ALLOWED_FORK;
            case PIN: return Motif.ALLOWED_PIN;
            case SKEWER: return Motif.ALLOWED_SKEWER;
            default: return Motif.ALLOWED_ATTACK;
        }
    }

    /** What a piece attacks that is lost if nothing is done: the king, and pieces it could take with a gain. */
    static List<Integer> targets(char[] board, int at, boolean white) {
        List<Integer> targets = new ArrayList<>();
        for (int sq = 0; sq < 64; sq++) {
            char p = board[sq];
            if (p == '.' || Character.isUpperCase(p) == white || !Geo.attacks(board, at, sq)) continue;
            if (Character.toLowerCase(p) == 'k') targets.add(0, sq);
            else if (gains(board, at, sq, white)) targets.add(sq);
        }
        return targets;
    }

    /** Whether this very piece wins something by taking there. */
    static boolean gains(char[] board, int from, int square, boolean white) {
        char[] next = Exchange.take(board, from, square);
        return !Exchange.check(next, white)
            && BoardUtil.pieceValue(board[square]) > Exchange.wins(next, square, !white);
    }

    private static Result fork(char[] now, int to, List<Integer> targets, int square, Line.Step first, String fen,
                               boolean missed) {
        int other = -1;
        for (int target : targets) {
            if (target == square) continue;
            if (other < 0 || Character.toLowerCase(now[target]) == 'k'
                || Character.toLowerCase(now[other]) != 'k' && BoardUtil.pieceValue(now[target]) > BoardUtil.pieceValue(now[other])) other = target;
        }
        // The piece that falls is never the king.
        if (Character.toLowerCase(now[square]) == 'k') {
            int swap = square;
            square = other;
            other = swap;
        }
        Result result = new Result(motif(How.FORK, missed), How.FORK, now[square], square);
        result.other = now[other];
        result.otherSquare = other;
        return start(result, now, to, first, fen, 1);
    }

    /** A piece that may not move because the king stands behind it. */
    private static Result pinned(char[] now, int to, boolean white, Line.Step first, String fen) {
        int[] pair = line(now, to, white);
        if (pair == null || now[pair[1]] != (white ? 'k' : 'K')) return null;
        Result result = new Result(Motif.ALLOWED_PIN, How.PIN, now[pair[0]], pair[0]);
        result.other = now[pair[1]];
        result.otherSquare = pair[1];
        return start(result, now, to, first, fen, 1);
    }

    /** A piece that has to move, and one behind it that falls then. */
    private static Result skewered(char[] now, int to, boolean white, Line.Step first, String fen) {
        int[] pair = line(now, to, white);
        if (pair == null || Character.toLowerCase(now[pair[1]]) == 'k') return null;
        if (Character.toLowerCase(now[pair[0]]) != 'k' && !gains(now, to, pair[0], white)) return null;
        char[] without = now.clone();
        without[pair[0]] = '.';
        if (!gains(without, to, pair[1], white)) return null;
        Result result = new Result(Motif.ALLOWED_SKEWER, How.SKEWER, now[pair[1]], pair[1]);
        result.other = now[pair[0]];
        result.otherSquare = pair[0];
        return start(result, now, to, first, fen, 1);
    }

    /** The first two pieces of the other side in a row on a line of the piece, or null. */
    private static int[] line(char[] board, int at, boolean white) {
        for (int[] d : directions(board[at])) {
            int front = next(board, at, d);
            if (front < 0 || Character.isUpperCase(board[front]) == white || Character.toLowerCase(board[front]) == 'p') continue;
            int back = next(board, front, d);
            if (back >= 0 && Character.isUpperCase(board[back]) != white) return new int[]{front, back};
        }
        return null;
    }

    /** The piece behind {@code square} as seen from the one at {@code at}, or -1. */
    private static int behind(char[] board, int at, int square) {
        for (int[] d : directions(board[at])) if (next(board, at, d) == square) return next(board, square, d);
        return -1;
    }

    private static int next(char[] board, int from, int[] d) {
        int r = from / 8 + d[0], f = from % 8 + d[1];
        for (; r >= 0 && r < 8 && f >= 0 && f < 8; r += d[0], f += d[1]) if (board[r * 8 + f] != '.') return r * 8 + f;
        return -1;
    }

    private static int[][] directions(char piece) {
        switch (Character.toLowerCase(piece)) {
            case 'r': return ORTHOGONAL;
            case 'b': return DIAGONAL;
            case 'q':
                int[][] all = new int[8][];
                System.arraycopy(ORTHOGONAL, 0, all, 0, 4);
                System.arraycopy(DIAGONAL, 0, all, 4, 4);
                return all;
            default: return new int[0][];
        }
    }

    /** Whether {@code middle} is on the straight line between the two squares. */
    private static boolean between(int a, int middle, int b) {
        int dr = b / 8 - a / 8, df = b % 8 - a % 8, mr = middle / 8 - a / 8, mf = middle % 8 - a % 8;
        if (dr != 0 && df != 0 && Math.abs(dr) != Math.abs(df) || dr == 0 && df == 0 || mr == 0 && mf == 0) return false;
        int steps = Math.max(Math.abs(mr), Math.abs(mf));
        return steps < Math.max(Math.abs(dr), Math.abs(df)) && mr == Integer.signum(dr) * steps && mf == Integer.signum(df) * steps;
    }

    /** Whether a piece has no square it could go to without being lost. Pawns do not count as trapped. */
    private static boolean trapped(char[] board, int square) {
        char piece = board[square];
        boolean white = Character.isUpperCase(piece);
        if (Character.toLowerCase(piece) == 'p' || Character.toLowerCase(piece) == 'k') return false;
        for (int to = 0; to < 64; to++) {
            if (!Geo.attacks(board, square, to) || board[to] != '.' && Character.isUpperCase(board[to]) == white) continue;
            char[] next = Exchange.take(board, square, to);
            if (Exchange.check(next, white)) continue;
            if (Exchange.wins(next, to, !white) <= BoardUtil.pieceValue(board[to])) return false;
        }
        return true;
    }

    /** Where the piece that moves ends up: castling may be written as the king taking its own rook. */
    static int moved(char[] board, String uci) {
        return BoardUtil.square(BoardUtil.normalizeCastling(board, uci), 2);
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
