package app.noam.extension.chesscom.gamereview;

import app.noam.extension.chesscom.lichesspuzzle.RulesCheck;
import app.noam.extension.chesscom.patternmemory.CoachGame;
import app.noam.extension.chesscom.patternmemory.CoachPly;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The review's boards and numbers, without a test framework. The checksums come from tools/chess_oracle.py,
 * which works the same things out with python-chess and from Lichess's sources.
 */
public final class ReviewCheck {
    private static int failures;

    public static void main(String[] args) {
        moves();
        sacrifices();
        noSacrifice();
        offers();
        tricky();
        numbers();
        coachGame();
        texts();
        boards();
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static void boards() {
        List<String> lines = new ArrayList<>();
        boolean played = true, named = true, taken = true, possible = true;
        for (int at = 0; at < RulesCheck.STARTS.length; at++) {
            for (int seed = 0; seed < 2; seed++) {
                List<String> moves = new ArrayList<>();
                String[] fens = RulesCheck.walk(RulesCheck.STARTS[at], 500 + 100 * at + seed, 90, moves).toArray(new String[0]);
                for (int i = 0; i < moves.size(); i++) {
                    String move = moves.get(i);
                    char[] before = BoardUtil.parseBoard(fens[i]), after = BoardUtil.parseBoard(fens[i + 1]);
                    boolean white = fens[i].contains(" w ");
                    lines.add((i % 8 == 0 ? reachable(fens[i]) : "") + " " + attacked(before, true) + attacked(before, false) + " "
                        + (BoardUtil.isSacrifice(before, white, move) ? 1 : 0));
                    possible &= BoardUtil.plausible(fens[i], move);
                    // The app writes castling as the king taking its rook; both ways must end on the same board.
                    String own = BoardUtil.coordinate(before, after);
                    named &= move.equals(BoardUtil.normalizeCastling(before, own));
                    char[] board = before.clone();
                    char captured = BoardUtil.apply(board, own);
                    played &= BoardUtil.placement(board).equals(BoardUtil.placement(fens[i + 1]));
                    taken &= count(before) - count(after) == (captured == '.' ? 0 : 1)
                        && (captured == '.' || Character.isUpperCase(captured) != white);
                }
                int[] division = LichessMath.division(fens);
                lines.add(division[0] + " " + division[1]);
                StringBuilder middle = new StringBuilder();
                for (String fen : fens) {
                    middle.append(middle.length() > 0 ? " " : "").append(LichessMath.division(new String[]{fen})[0]);
                }
                lines.add(middle.toString());
            }
        }
        StringBuilder bits = new StringBuilder();
        RulesCheck.Rand rand = new RulesCheck.Rand(11);
        for (int i = 0; i < 600; i++) {
            char[] board = BoardUtil.parseBoard("rnbqkbnr/8/8/8/8/8/8/RNBQKBNR");
            int white = rand.next(45), black = rand.next(45);
            for (int square = 8; square < 56; square++) {
                int dice = rand.next(100);
                board[square ^ 56] = dice < white ? 'P' : dice < white + black ? 'p' : '.';
            }
            bits.append(LichessMath.division(new String[]{BoardUtil.placement(board)})[0] + 1);
        }
        lines.add(bits.toString());
        String crc = RulesCheck.crc(lines);
        check("attacks, possible moves, sacrifices and phases of 20 random games, " + crc, crc.equals("83c93dd7"));
        check("every legal move is possible", possible);
        check("a move is found from two boards", named);
        check("a move leads from one board to the next", played);
        check("what was taken", taken);
    }

    private static String reachable(String fen) {
        StringBuilder out = new StringBuilder();
        for (char a = 'a'; a <= 'h'; a++) for (char b = '1'; b <= '8'; b++) {
            for (char c = 'a'; c <= 'h'; c++) for (char d = '1'; d <= '8'; d++) {
                String move = "" + a + b + c + d;
                if (BoardUtil.plausible(fen, move)) out.append(move);
            }
        }
        return out.toString();
    }

    private static String attacked(char[] board, boolean byWhite) {
        StringBuilder out = new StringBuilder();
        for (int square = 0; square < 64; square++) out.append(BoardUtil.attacked(board, square, byWhite) ? 1 : 0);
        return out.toString();
    }

    private static int count(char[] board) {
        int count = 0;
        for (char c : board) if (c != '.') count++;
        return count;
    }

    private static void moves() {
        char[] castles = BoardUtil.parseBoard("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        for (String[] pair : new String[][]{{"e1h1", "e1g1"}, {"e1a1", "e1c1"}, {"e8h8", "e8g8"}, {"e8a8", "e8c8"},
                {"e1g1", "e1g1"}, {"e1h8", "e1h8"}, {"a1a8", "a1a8"}, {"e1", "e1"}, {"x1y1", "x1y1"}, {null, null}}) {
            String got = BoardUtil.normalizeCastling(castles, pair[0]);
            check("castling " + pair[0] + " -> " + got, pair[1] == null ? got == null : pair[1].equals(got));
        }
        for (String[] castle : new String[][]{{"e1g1", "e1h1", "r3k2r/8/8/8/8/8/8/R4RK1"}, {"e1c1", "e1a1", "r3k2r/8/8/8/8/8/8/2KR3R"},
                {"e8g8", "e8h8", "r4rk1/8/8/8/8/8/8/R3K2R"}, {"e8c8", "e8a8", "2kr3r/8/8/8/8/8/8/R3K2R"}}) {
            for (int way = 0; way < 2; way++) {
                char[] board = castles.clone();
                check("castling played as " + castle[way], BoardUtil.apply(board, castle[way]) == '.'
                    && BoardUtil.placement(board).equals(castle[2]) && castle[1].equals(BoardUtil.coordinate(castles, board)));
            }
        }
        // Both ranks of en passant, and a pawn that promotes while taking.
        for (String[] pawn : new String[][]{{"4k3/8/8/3pP3/8/8/8/4K3", "e5d6", "4k3/8/3P4/8/8/8/8/4K3", "p"},
                {"4k3/8/8/8/2pP4/8/8/4K3", "c4d3", "4k3/8/8/8/8/3p4/8/4K3", "P"}, {"3rk3/4P3/8/8/8/8/8/4K3", "e7d8n", "3Nk3/8/8/8/8/8/8/4K3", "r"}}) {
            char[] board = BoardUtil.parseBoard(pawn[0]), before = board.clone();
            check("pawn " + pawn[1], BoardUtil.apply(board, pawn[1]) == pawn[3].charAt(0) && BoardUtil.placement(board).equals(pawn[2])
                && pawn[1].equals(BoardUtil.coordinate(before, board)));
        }
        check("a position cut off", BoardUtil.placement(BoardUtil.parseBoard("4k3/8 w")).equals("4k3/8/8/8/8/8/8/8")
            && !BoardUtil.plausible("4k3/8/8/8/8/8/8/4K3 w - - 0 1", "e1x9") && !BoardUtil.plausible("4k3/8/8/8/8/8/8/4K3 w - - 0 1", "x1e2")
            && BoardUtil.placement("4k3/8 w").equals("4k3/8") && BoardUtil.placement("4k3/8").equals("4k3/8"));
        char[] queen = BoardUtil.parseBoard("4k3/8/8/8/8/8/8/K3Q2R w - - 0 1");
        check("a queen may go from e1 to h1", "e1h1".equals(BoardUtil.normalizeCastling(queen, "e1h1"))
            && "e1h1".equals(BoardUtil.normalizeCastling(BoardUtil.parseBoard(null), "e1h1")));
        check("the same square twice is a recapture", BoardUtil.isRecapture("e4d5", true, "f6d5")
            && !BoardUtil.isRecapture("e4d5", false, "f6d5") && !BoardUtil.isRecapture("e4d5", true, "f6d4")
            && !BoardUtil.isRecapture(null, true, "f6d5") && !BoardUtil.isRecapture("e4d5", true, "f6")
            && !BoardUtil.isRecapture("e4", true, "f6d5"));
        char[] board = BoardUtil.parseBoard(null);
        check("no board is an empty one", count(board) == 0 && BoardUtil.apply(board, "e2e4") == '.' && count(board) == 0);
        check("nothing changed, no move", BoardUtil.coordinate(castles, castles.clone()) == null
            && BoardUtil.coordinate(null, castles) == null && BoardUtil.coordinate(castles, null) == null);
        check("squares outside the board", BoardUtil.square("i1", 0) == -1 && BoardUtil.square("a9", 0) == -1
            && BoardUtil.square("a0", 0) == -1 && BoardUtil.square("a", 0) == -1 && !BoardUtil.attacked(castles, 64, true)
            && !BoardUtil.attacked(castles, -1, true) && !BoardUtil.attacked(null, 0, true));
        check("piece values", BoardUtil.pieceValue('P') == 1 && BoardUtil.pieceValue('n') == 3 && BoardUtil.pieceValue('B') == 3
            && BoardUtil.pieceValue('r') == 5 && BoardUtil.pieceValue('Q') == 9 && BoardUtil.pieceValue('k') == 0);
    }

    private static void sacrifices() {
        String greek = "rnbq1rk1/pppnbppp/4p3/3pP3/3P4/2NB1N2/PPP2PPP/R1BQK2R w KQ - 0 1";
        sacrifice("the bishop on h7", greek, "d3h7", true);
        sacrifice("a quiet move", greek, "a2a3", false);
        sacrifice("a trade of rooks on a pawn", "3r2k1/3p4/8/8/8/8/3R4/3R2K1 w - - 0 1", "d2d7", false);
        sacrifice("rook takes rook", "3r2k1/8/8/6b1/8/8/8/3R2K1 w - - 0 1", "d1d8", false);
        sacrifice("a pawn is not a sacrifice", "4k3/8/8/3p4/8/4P3/8/4K3 w - - 0 1", "e3e4", false);
        check("exchange: a defended pawn", BoardUtil.see(BoardUtil.parseBoard("4k3/2p5/3p4/8/8/8/3R4/3RK3 w"), 19, true) == 0);
        check("exchange: a hanging queen", BoardUtil.see(BoardUtil.parseBoard("4k3/8/3q4/8/8/8/3R4/4K3 w"), 19, true) == 9);
        check("exchange: two takers behind each other",
            BoardUtil.see(BoardUtil.parseBoard("3rk3/8/3n4/8/8/8/3R4/3RK3 w"), 19, true) == 3);
    }

    private static void noSacrifice() {
        char[] board = BoardUtil.parseBoard("4k3/8/8/8/8/8/8/3RK3 w - - 0 1");
        check("no move, no sacrifice", !BoardUtil.isSacrifice(null, true, "d1d2") && !BoardUtil.isSacrifice(board, true, null)
            && !BoardUtil.isSacrifice(board, true, "d1") && !BoardUtil.isSacrifice(board, true, "d1x9"));
    }

    /** A piece that can be taken is only a sacrifice when it does not come straight back. */
    private static void offers() {
        String greek = "rnbq1rk1/pppnbppp/4p3/3pP3/3P4/2NB1N2/PPP2PPP/R1BQK2R w KQ - 0 1";
        check("the bishop is really gone", down(greek, "d3h7", "g8h7", "f3g5 h7g8 d1h5 f8e8"));
        // The fork trick: the knight takes on e5, and the pawn to d4 wins a piece back.
        check("won back at once", !down("r1bqk1nr/pppp1ppp/2n5/2b1p3/4P3/2N2N2/PPPP1PPP/R1BQKB1R w KQkq - 0 1", "f3e5", "c6e5", "d2d4 c5d6 d4e5 d6e5"));
        check("a piece for two pawns is a sacrifice", down("rn2kb1r/p3qppp/2p2n2/1p2p1B1/2B1P3/1QN5/PPP2PPP/R3K2R w KQkq - 0 10",
            "c3b5", "c6b5", "c4b5 b8d7 e1c1 a8d8"));
        check("an exchange under way is played out", !MoveMarks.given(BoardUtil.parseBoard("3rk3/3r4/8/8/8/8/3R4/3RK3 w"),
            Arrays.asList("e1e2", "e8e7", "e2e3", "e7e6", "d2d7", "d8d7", "d1d7", "e6d7"), true, 0));
        // The pawn on g7 is pinned to its king: nothing takes the knight on h6.
        String pinned = "6k1/6p1/8/8/6N1/8/8/K5R1 w - - 0 1";
        check("a pinned pawn takes nothing", BoardUtil.see(BoardUtil.parseBoard(MoveMarks.after(pinned, "g4h6")), 23, false) == 3
            && MoveMarks.captures(BoardUtil.parseBoard(pinned), true, "g4h6", MoveMarks.after(pinned, "g4h6")).isEmpty());
        check("the king takes on h7", MoveMarks.captures(BoardUtil.parseBoard(greek), true, "d3h7", MoveMarks.after(greek, "d3h7"))
            .equals(java.util.Collections.singletonList("g8h7")));
    }

    private static boolean down(String fen, String move, String capture, String line) {
        String after = MoveMarks.after(MoveMarks.after(fen, move), capture);
        return MoveMarks.given(BoardUtil.parseBoard(after), Arrays.asList(line.split(" ")), true,
            MoveMarks.balance(BoardUtil.parseBoard(fen), true));
    }

    private static void tricky() {
        String after = "rnbqkbnr/pppp1ppp/8/4p2Q/4P3/8/PPPP1PPP/RNB1KBNR b KQkq - 1 2";
        check("only one good reply is tricky", MoveMarks.tricky(after, "d1h5", "b8c6", 0.45, 0.80));
        check("two good replies are not", !MoveMarks.tricky(after, "d1h5", "b8c6", 0.45, 0.55));
        check("nor one that only saves the mover", !MoveMarks.tricky(after, "d1h5", "b8c6", 0.10, 0.45));
        check("nor a losing move with a trap", !MoveMarks.tricky(after, "d1h5", "b8c6", 0.20, 0.90));
        check("nor taking back", !MoveMarks.tricky(after, "d1h5", "g6h5", 0.45, 0.95));
        check("nor a check with few ways out", !MoveMarks.tricky("4k3/8/8/8/8/8/8/4RK2 b - - 0 1", "a1e1", "e8d7", 0.45, 0.95));
    }

    private static void sacrifice(String name, String fen, String move, boolean expected) {
        check(name, BoardUtil.isSacrifice(BoardUtil.parseBoard(fen), true, move) == expected);
    }

    private static final float[] SCORES = {0f, 0.15f, 0.5f, -0.5f, 1f, -1.25f, 2.5f, -3f, 6f, -7.5f, 9.5f, -9.5f, 12f, -14f, 97f, -96f};

    private static void numbers() {
        List<String> lines = new ArrayList<>();
        for (float before : SCORES) for (float after : SCORES) for (boolean white : new boolean[]{true, false}) {
            lines.add(LichessMath.judgment(before, 0, after, 0, white) + " " + tenth(LichessMath.winPercent(after, 0)));
        }
        RulesCheck.Rand rand = new RulesCheck.Rand(7);
        for (int wild : new int[]{SCORES.length, 6}) for (int plies : new int[]{1, 2, 3, 9, 24, 40, 77, 120})
                for (boolean whiteStarts : new boolean[]{true, false}) {
            double[] wins = new double[plies];
            for (int i = 0; i < plies; i++) wins[i] = LichessMath.winPercent(SCORES[rand.next(wild)], 0);
            List<double[]> white = new ArrayList<>(), black = new ArrayList<>();
            List<double[]> moves = LichessMath.weightedMoves(wins, whiteStarts);
            for (int i = 0; i < moves.size(); i++) ((i % 2 == 0) == whiteStarts ? white : black).add(moves.get(i));
            lines.add(tenth(LichessMath.accuracy(white)) + " " + tenth(LichessMath.accuracy(black)));
            for (int[] division : new int[][]{{0, -1}, {12, -1}, {12, 30}, {plies, -1}, {20, 21}}) {
                StringBuilder text = new StringBuilder();
                Float[][] phases = LichessMath.phaseAccuracies(division, wins, whiteStarts, 0);
                for (int phase = 0; phase < 3; phase++) {
                    if (phases[0][phase] == null) continue;
                    text.append(text.length() > 0 ? " " : "").append(phase).append(':').append(tenth(phases[0][phase]))
                        .append('/').append(tenth(phases[1][phase]));
                }
                lines.add(text.toString());
            }
        }
        check("judgments and accuracies, " + RulesCheck.crc(lines), RulesCheck.crc(lines).equals("cf339f70"));
        check("no phases without a middlegame", Arrays.deepEquals(LichessMath.phaseAccuracies(new int[]{-1, 8}, new double[9], true, 0),
            new Float[2][3]));

        check("a mate counts as one however far", LichessMath.winPercent(0, 7) == LichessMath.winPercent(97, 0)
            && LichessMath.winPercent(0, -1) == LichessMath.winPercent(-90, 0));
        check("the first move cost 100 for white", LichessMath.acpl(new int[]{-85, -85, -285}, true, true) == 150
            && LichessMath.acpl(new int[]{-85, 15, 15}, true, false) == 100);
        check("black starts", LichessMath.acpl(new int[]{115, 15}, false, false) == 100 && LichessMath.acpl(new int[]{115, 15}, false, true) == 100);
        check("no moves, no loss", LichessMath.acpl(new int[0], true, true) == 0 && LichessMath.accuracy(new ArrayList<>()) == 100f);
        check("centipawns stop at 1000", LichessMath.cp(12f, 0) == 1000 && LichessMath.cp(-12f, 0) == -1000
            && LichessMath.cp(0, 3) == 1000 && LichessMath.cp(0, -3) == -1000 && LichessMath.cp(1.234f, 0) == 123);
        check("mates in one", LichessMath.judgment(0, 1, 0, 0, true) == LichessMath.BLUNDER && LichessMath.judgment(0, 0, 0, -1, true) == LichessMath.BLUNDER
            && LichessMath.judgment(0, -1, 0, 0, false) == LichessMath.BLUNDER && LichessMath.judgment(0, 1, 0, -1, true) == LichessMath.BLUNDER
            && LichessMath.judgment(0, 1, 0, 1, true) == null && LichessMath.judgment(0, 1, 0, 1, false) == null
            && LichessMath.lostMate(0, 1, 0, 0, true) && !LichessMath.lostMate(0, 1, 0, 1, true));
        check("letting a mate in is less bad when lost anyway", LichessMath.judgment(-7.1f, 0, -97, 0, true) == LichessMath.MISTAKE
            && LichessMath.judgment(-10f, 0, -97, 0, true) == LichessMath.INACCURACY && LichessMath.judgment(-6.9f, 0, -97, 0, true) == LichessMath.BLUNDER);
        check("losing a mate is less bad when still winning", LichessMath.judgment(97, 0, 7.1f, 0, true) == LichessMath.MISTAKE
            && LichessMath.judgment(97, 0, 10f, 0, true) == LichessMath.INACCURACY && LichessMath.judgment(97, 0, 6.9f, 0, true) == LichessMath.BLUNDER);
        check("a stricter scale marks more", LichessMath.judgment(0, 0, -0.9f, 0, true, 1) == LichessMath.INACCURACY
            && LichessMath.judgment(0, 0, -0.9f, 0, true, 2) == null && LichessMath.judgment(0, 0, 0.9f, 0, false, 0.5) == LichessMath.BLUNDER);
        check("nearly as good is as good", LichessMath.asGood(1f, 0.9f, true) && !LichessMath.asGood(1f, 0.5f, true)
            && LichessMath.asGood(-1f, -0.9f, false) && !LichessMath.asGood(-1f, -0.5f, false));
        check("a mate is only as good as a mate", LichessMath.asGood(97, 95, true) && !LichessMath.asGood(97, 9, true)
            && LichessMath.asGood(3, 97, true) && LichessMath.asGood(-97, -95, true) && !LichessMath.asGood(0, -95, true)
            && LichessMath.asGood(-97, -95, false) && !LichessMath.asGood(-97, -9, false));
        check("excellent, then good", LichessMath.unjudged(0, 0, -0.2f, 0, true) == LichessMath.EXCELLENT
            && LichessMath.unjudged(0, 0, -0.5f, 0, true) == LichessMath.GOOD && LichessMath.unjudged(0, 0, 0.5f, 0, false) == LichessMath.GOOD
            && LichessMath.unjudged(0, 0, 0.5f, 0, true) == LichessMath.EXCELLENT && LichessMath.unjudged(97, 0, 9, 0, true) == LichessMath.EXCELLENT
            && LichessMath.unjudged(0, 0, -97, 0, true) == LichessMath.EXCELLENT);
        check("a mate let go", LichessMath.lostMate(97, 0, 5, 0, true) && LichessMath.lostMate(0, -2, 0, 1, false)
            && !LichessMath.lostMate(97, 0, 96, 0, true) && !LichessMath.lostMate(97, 0, 5, 0, false) && !LichessMath.lostMate(5, 0, 4, 0, true));
        check("plies before a position", LichessMath.startPly("x w - - 0 1") == 0 && LichessMath.startPly("x b - - 0 12") == 23
            && LichessMath.startPly(null) == 0 && LichessMath.startPly("x b") == 1);
    }

    /** The accuracy the coach shows for a game it has analysed itself. */
    private static void coachGame() {
        CoachGame game = new CoachGame();
        check("a game without moves", LichessMath.accuracy(game) == null);
        for (float score : new float[]{0.15f, 0.15f, -3f, 99f}) {
            CoachPly ply = new CoachPly();
            ply.scoreAfter = score;
            game.plies.add(ply);
        }
        float[] mated = LichessMath.accuracy(game);
        game.plies.remove(3);
        float[] open = LichessMath.accuracy(game);
        check("white's third move was bad, black's fine", open[0] < 80 && open[1] == 100);
        check("the mate itself does not count", Arrays.equals(mated, open));
        double[] wins = new double[3];
        for (int i = 0; i < 3; i++) wins[i] = LichessMath.winPercent(game.plies.get(i).scoreAfter, 0);
        List<double[]> moves = LichessMath.weightedMoves(wins, true);
        check("as in a review", open[0] == Math.round(LichessMath.accuracy(Arrays.asList(moves.get(0), moves.get(2)))));
    }

    private static String tenth(double value) {
        return String.valueOf((long) Math.floor(value * 10 + 0.5));
    }

    private static void texts() {
        String text = LichessMath.summary("Italian Game", 81.4f, 40, 1, 2, 0, 60.5f, 95, 0, 1, 3);
        check("the summary", text.equals("Italian Game.\nWhite: 81% accuracy, 40 average centipawn loss, 1 inaccuracy, 2 mistakes, 0 blunders.\n"
            + "Black: 61% accuracy, 95 average centipawn loss, 0 inaccuracies, 1 mistake, 3 blunders."));
        check("without an opening", LichessMath.summary(null, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1).startsWith("White: 1%"));
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + name);
        if (!ok) failures++;
    }
}
