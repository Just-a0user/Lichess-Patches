package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Plain self-check, no test framework. Run from the repo root:
 * javac -d out $(find extensions/chesscom/src -path '*gamereview/BoardUtil.java' -o -path '*lichesspuzzle/San.java' -o -path '*patternmemory/*.java') && java -cp out app.noam.extension.chesscom.patternmemory.PatternMemoryCheck
 */
public final class PatternMemoryCheck {
    private static int failures;

    public static void main(String[] args) {
        motif("hanging piece", "2b1k3/8/8/8/8/8/8/3QK3 w - - 0 1", "d1g4", null, 0.5f, 0.5f, Motif.HANGING_PIECE);
        motif("missed capture", "4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1", "e1e2", "d1d5", 9f, 0f, Motif.MISSED_CAPTURE);
        motif("fork", "3k4/r6p/8/8/3N4/8/8/4K3 b - - 0 1", "h7h6", null, 0f, 0f, Motif.ALLOWED_FORK, "d4c6");
        motif("pin", "4k3/3n3p/8/8/8/8/8/2B1K3 b - - 0 1", "h7h5", null, 0f, 0f, Motif.ALLOWED_PIN, "c1b5");
        motif("skewer", "4k2q/7p/8/8/8/8/8/R3K3 b - - 0 1", "h7h6", null, 0f, 0f, Motif.ALLOWED_SKEWER, "a1a8");
        motif("missed mate", "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1a2", null, 96f, 2f, Motif.MISSED_MATE);
        motif("allowed mate", "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1a2", null, 2f, -96f, Motif.ALLOWED_MATE);

        replay();
        mining();
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static void motif(String name, String fen, String uci, String best, float before, float after,
                              Motif expected, String... reply) {
        CoachPly ply = new CoachPly();
        ply.fenBefore = fen;
        ply.uci = uci;
        ply.white = fen.contains(" w ");
        ply.bestMove = best;
        ply.scoreBefore = before;
        ply.scoreAfter = after;
        ply.index = 30;
        ply.judgment = "blunder";
        ply.lineAfter.addAll(Arrays.asList(reply));
        Motifs.Result r = Motifs.classify(ply);
        check(name + " -> " + r.motif + " " + r.detail, r.motif == expected);
    }

    private static void replay() {
        List<String> fens = FenReplay.fens(null, Arrays.asList("e2e4", "e7e5", "g1f3", "b8c6"));
        check("replay size", fens.size() == 4);
        check("replay start", fens.get(0).equals(FenReplay.START));
        check("replay ep", fens.get(1).equals("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1"));
        check("replay 4th", fens.get(3).equals("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2"));
        List<String> castle = FenReplay.fens(null, Arrays.asList("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6", "e1g1", "f6e4"));
        check("castling rights gone", castle.get(7).contains(" b kq "));
    }

    private static void mining() {
        List<CoachGame> games = new ArrayList<>();
        for (int g = 0; g < 4; g++) {
            CoachGame game = new CoachGame();
            game.id = "g" + g;
            game.white = "Me";
            game.black = g % 2 == 0 ? "Opp" : "Other";
            game.date = "2026.12.0" + (g + 1);
            game.link = "https://www.chess.com/game/live/" + g;
            List<String> moves = Arrays.asList("e2e4", "e7e5", "g1f3", "b8c6");
            List<String> fens = FenReplay.fens(null, moves);
            for (int i = 0; i < moves.size(); i++) {
                CoachPly p = new CoachPly();
                p.index = i;
                p.uci = moves.get(i);
                p.white = i % 2 == 0;
                p.fenBefore = fens.get(i);
                game.plies.add(p);
            }
            // My third move is a blunder (the same one in every game).
            CoachPly bad = game.plies.get(2);
            bad.judgment = "blunder";
            bad.scoreBefore = 0.3f;
            bad.scoreAfter = -3f;
            bad.bestMove = "d2d4";
            games.add(game);
        }
        check("user detected", "me".equals(PatternMiner.detectUser(games)));
        PatternMiner.Report report = PatternMiner.mine(games, PatternMiner.detectUser(games));
        check("games", report.games == 4);
        check("mistakes", report.mistakes == 4);
        check("one pattern", report.patterns.size() == 1 && report.patterns.get(0).count == 4);
        check("one puzzle (same position deduplicated)", report.puzzles.size() == 1);
        check("puzzle solution san", "d4".equals(report.puzzles.get(0).solutionSan));
        check("opening stat", report.openings.size() == 1 && report.openings.get(0).games == 4
            && report.openings.get(0).mistakes == 4);
        System.out.println("pattern: " + report.patterns.get(0).motif + " / " + report.patterns.get(0).phase
            + " x" + report.patterns.get(0).count + " trend=" + report.patterns.get(0).trend);
        System.out.println("opening: " + report.openings.get(0).moves);
        System.out.println("puzzle: " + report.puzzles.get(0).explanation);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + name);
        if (!ok) failures++;
    }
}
