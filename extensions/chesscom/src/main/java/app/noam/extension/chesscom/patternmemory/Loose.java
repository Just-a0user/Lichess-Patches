package app.noam.extension.chesscom.patternmemory;

import app.noam.extension.chesscom.gamereview.BoardUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Positions from your own games: which pieces, yours and the opponent's, can be taken for a gain? Plain Java. */
final class Loose {
    static final class Task {
        String fen, opponent, date;
        boolean white;
        /** The squares of the pieces that can be won; none in a quiet position. */
        List<Integer> squares;
    }

    private static final int MOST = 4, SKIP = 10;
    /** One position out of so many has nothing to find. */
    private static final int QUIET = 4;

    private Loose() {}

    /** Every piece that its opponent wins something by taking, pawns included, whoever is to move. */
    static List<Integer> squares(char[] board) {
        List<Integer> out = new ArrayList<>();
        for (int s = 0; s < 64; s++) {
            if (board[s] != '.' && Exchange.wins(board, s, !Character.isUpperCase(board[s])) >= 1) out.add(s);
        }
        return out;
    }

    static boolean yours(char[] board, int square, boolean white) {
        return board[square] != '.' && Character.isUpperCase(board[square]) == white;
    }

    /** {@code count} positions, one per game at most; the ones where you then lost a piece come first. */
    static List<Task> of(List<CoachGame> games, String user, int count, Random random) {
        List<Task> lost = new ArrayList<>(), others = new ArrayList<>(), quiet = new ArrayList<>();
        List<CoachGame> mixed = new ArrayList<>(games);
        Collections.shuffle(mixed, random);
        for (CoachGame game : mixed) {
            Boolean white = PatternMiner.sideOf(game, user);
            if (white == null) continue;
            Task slip = null;
            List<Task> some = new ArrayList<>(), none = new ArrayList<>();
            for (CoachPly ply : game.plies) {
                if (ply.white != white) continue;
                if (slip == null && ply.isMistake()) {
                    Motif motif = Motifs.classify(ply).motif;
                    if (motif == Motif.HANGING_PIECE || motif == Motif.IGNORED_THREAT) {
                        slip = task(game, Repertoire.after(ply.fenBefore, ply.uci), white);
                        if (slip != null && slip.squares.isEmpty()) slip = null;
                    }
                }
                Task task = ply.index < SKIP ? null : task(game, ply.fenBefore, white);
                if (task != null) (task.squares.isEmpty() ? none : some).add(task);
            }
            if (slip != null) lost.add(slip);
            else if (!some.isEmpty()) others.add(some.get(random.nextInt(some.size())));
            else if (!none.isEmpty()) quiet.add(none.get(random.nextInt(none.size())));
            if (slip != null && !none.isEmpty()) quiet.add(none.get(random.nextInt(none.size())));
            if (lost.size() >= count && quiet.size() >= count / QUIET) break;
        }
        lost.addAll(others);
        int calm = Math.min(quiet.size(), Math.max(count / QUIET, count - lost.size()));
        List<Task> picked = new ArrayList<>(lost.subList(0, Math.min(Math.max(0, count - calm), lost.size())));
        picked.addAll(quiet.subList(0, calm));
        Collections.shuffle(picked, random);
        return picked;
    }

    private static Task task(CoachGame game, String fen, boolean white) {
        if (fen == null) return null;
        char[] board = BoardUtil.parseBoard(fen);
        // In check nothing else can be taken, which would only confuse.
        if (Exchange.check(board, true) || Exchange.check(board, false)) return null;
        List<Integer> squares = squares(board);
        if (squares.size() > MOST) return null;
        Task task = new Task();
        task.fen = fen;
        task.white = white;
        task.squares = squares;
        task.opponent = white ? game.black : game.white;
        task.date = game.date;
        return task;
    }

    /** Who takes what, in words. */
    static String danger(Task task) {
        if (task.squares.isEmpty()) return "Hier kann keiner etwas mit Gewinn schlagen. Auch das musst du sehen: Dann hast du Zeit für einen ruhigen Zug.";
        char[] board = BoardUtil.parseBoard(task.fen);
        StringBuilder out = new StringBuilder();
        for (boolean yours : new boolean[]{true, false}) {
            for (int s : task.squares) {
                if (yours(board, s, task.white) != yours) continue;
                boolean white = Character.isUpperCase(board[s]);
                int from = Exchange.taker(board, s, !white);
                boolean covered = Exchange.taker(Exchange.take(board, from, s), s, white) >= 0;
                out.append(out.length() == 0 ? "" : " ").append(yours ? "Deine Figur in Gefahr: " : "Das kannst du holen: ").append(name(board, s))
                    .append(", geschlagen von ").append(name(board, from))
                    .append(covered ? " (gedeckt, aber mehr wert)." : " (ungedeckt).");
            }
        }
        return out.toString();
    }

    static String name(char[] board, int square) {
        return Motifs.name(board[square]).trim() + " " + BoardUtil.squareName(square);
    }
}
