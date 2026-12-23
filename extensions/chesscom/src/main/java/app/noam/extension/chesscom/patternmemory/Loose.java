package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import app.noam.extension.chesscom.gamereview.BoardUtil;

/** Positions from your own games in which some of your pieces have no protection. Plain Java. */
final class Loose {
    static final class Task {
        String fen, opponent, date;
        boolean white;
        /** The squares of your pieces that nothing protects; kings and pawns are left out. */
        List<Integer> squares;
    }

    private static final int MOST = 5, SKIP = 10;

    private Loose() {}

    /** Your unprotected pieces, without king and pawns. */
    static List<Integer> squares(char[] board, boolean white) {
        List<Integer> out = new ArrayList<>();
        for (int s = 0; s < 64; s++) {
            char piece = Character.toLowerCase(board[s]);
            if (!yours(board, s, white) || piece == 'k' || piece == 'p') continue;
            boolean covered = false;
            for (int from = 0; from < 64 && !covered; from++) {
                covered = yours(board, from, white) && Geo.attacks(board, from, s);
            }
            if (!covered) out.add(s);
        }
        return out;
    }

    static boolean yours(char[] board, int square, boolean white) {
        return board[square] != '.' && Character.isUpperCase(board[square]) == white;
    }

    /** {@code count} positions, one per game at most; the ones where you then lost a piece come first. */
    static List<Task> of(List<CoachGame> games, String user, int count, Random random) {
        List<Task> lost = new ArrayList<>(), others = new ArrayList<>();
        List<CoachGame> mixed = new ArrayList<>(games);
        Collections.shuffle(mixed, random);
        for (CoachGame game : mixed) {
            Boolean white = PatternMiner.sideOf(game, user);
            if (white == null) continue;
            Task slip = null;
            List<Task> quiet = new ArrayList<>();
            for (CoachPly ply : game.plies) {
                if (ply.white != white) continue;
                if (slip == null && ply.isMistake()) {
                    Motif motif = Motifs.classify(ply).motif;
                    if (motif == Motif.HANGING_PIECE || motif == Motif.IGNORED_THREAT) {
                        slip = task(game, Repertoire.after(ply.fenBefore, ply.uci), white);
                    }
                }
                if (ply.index >= SKIP) {
                    Task task = task(game, ply.fenBefore, white);
                    if (task != null) quiet.add(task);
                }
            }
            if (slip != null) lost.add(slip);
            else if (!quiet.isEmpty()) others.add(quiet.get(random.nextInt(quiet.size())));
            if (lost.size() >= count) break;
        }
        lost.addAll(others);
        return new ArrayList<>(lost.subList(0, Math.min(count, lost.size())));
    }

    private static Task task(CoachGame game, String fen, boolean white) {
        if (fen == null) return null;
        List<Integer> squares = squares(BoardUtil.parseBoard(fen), white);
        if (squares.isEmpty() || squares.size() > MOST) return null;
        Task task = new Task();
        task.fen = fen;
        task.white = white;
        task.squares = squares;
        task.opponent = white ? game.black : game.white;
        task.date = game.date;
        return task;
    }

    /** Which of the pieces the opponent attacks right now, in words; what matters most about the position. */
    static String danger(Task task) {
        char[] board = BoardUtil.parseBoard(task.fen);
        List<String> attacked = new ArrayList<>();
        for (int s : task.squares) {
            for (int from = 0; from < 64; from++) {
                if (board[from] == '.' || yours(board, from, task.white) || !Geo.attacks(board, from, s)) continue;
                attacked.add(name(board, s));
                break;
            }
        }
        if (attacked.isEmpty()) return "Gerade greift der Gegner keine davon an. Ungedeckte Figuren sind aber leichte Ziele für Gabeln.";
        return "Davon greift der Gegner gerade an: " + String.join(", ", attacked) + ".";
    }

    static String name(char[] board, int square) {
        return Motifs.name(board[square]).trim() + " " + BoardUtil.squareName(square);
    }
}
