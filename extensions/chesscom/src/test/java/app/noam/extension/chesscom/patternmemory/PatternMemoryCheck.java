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
        pgn();
        mining();
        options();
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
            game.result = g < 2 ? "1-0" : g == 2 ? "0-1" : "1/2-1/2";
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
        PatternMiner.OpeningStat opening = report.openings.get(0);
        check("repertoire results", opening.wins == 2 && opening.losses == 1 && opening.draws == 1);
        check("deviation found", opening.deviations.size() == 1 && opening.deviations.get(0).count == 4
            && opening.deviations.get(0).moveNumber == 2 && "Nf3".equals(opening.deviations.get(0).playedSan)
            && "d4".equals(opening.deviations.get(0).bestSan));
        PatternMiner.Options trainer = new PatternMiner.Options();
        trainer.trainer = PatternMiner.TRAINER_OPENINGS;
        check("opening trainer keeps the opening puzzle", PatternMiner.mine(games, "me", trainer).puzzles.size() == 1);
        trainer.trainer = PatternMiner.TRAINER_MISTAKES;
        check("mistake trainer drops it", PatternMiner.mine(games, "me", trainer).puzzles.isEmpty());
        System.out.println("pattern: " + report.patterns.get(0).motif + " / " + report.patterns.get(0).phase
            + " x" + report.patterns.get(0).count + " trend=" + report.patterns.get(0).trend);
        System.out.println("opening: " + report.openings.get(0).moves);
        System.out.println("puzzle: " + report.puzzles.get(0).explanation);
    }

    private static void pgn() {
        String pgn = "[Event \"Live Chess\"]\n[Site \"Chess.com\"]\n[Date \"2026.12.01\"]\n[White \"me\"]\n"
            + "[Black \"x\"]\n[Result \"1-0\"]\n[Link \"https://www.chess.com/game/live/123456789\"]\n\n"
            + "1. e4 {[%clk 0:09:58.6]} 1... e5 {[%clk 0:09:56.2]} 2. Nf3 {[%clk 0:09:55]} 2... Nc6 {[%clk 0:09:50]} "
            + "3. Bc4 {[%clk 0:09:40]} 3... Bc5 {[%clk 0:09:30]} 4. O-O {[%clk 0:09:20]} 4... Nf6 {[%clk 0:09:10]} "
            + "5. d3 {[%clk 0:09:00]} 5... O-O {[%clk 0:08:50]} 6. Bg5 {[%clk 0:08:40]} 6... h6 {[%clk 0:08:30]} "
            + "7. Bh4 {[%clk 0:08:20]} 7... d6 {[%clk 0:08:10]} 8. Nc3 {[%clk 0:08:00]} 8... Bg4 {[%clk 0:07:50]} 1-0";
        List<String> sans = PgnMoves.sans(pgn);
        check("pgn san count", sans != null && sans.size() == 16);
        check("pgn header", "https://www.chess.com/game/live/123456789".equals(PgnMoves.header(pgn, "Link")));
        List<String> uci = app.noam.extension.chesscom.lichesspuzzle.San.uci(FenReplay.START, sans);
        check("pgn to uci", uci.size() == 16 && uci.get(6).equals("e1g1") && uci.get(9).equals("e8g8"));
        List<String> padded = new ArrayList<>(uci);
        padded.add(null);
        List<String> fens = FenReplay.fens(null, padded);
        check("final position is kept", fens.size() == 17);
        check("castled", fens.get(7).startsWith("r1bqk1nr/pppp1ppp/2n5/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQ1RK1 b kq"));
        check("key from link", "live/123456789".equals(CoachGame.key("https://www.chess.com/game/live/123456789", "")));
        check("custom start is refused", PgnMoves.sans("[FEN \"8/8/8/8/8/8/8/K6k w - - 0 1\"]\n\n1. Kb1 Kg2") == null);
        List<String> promo = app.noam.extension.chesscom.lichesspuzzle.San.uci("8/P6k/8/8/8/8/8/K7 w - - 0 1",
            Arrays.asList("a8=Q+"));
        check("promotion", promo.size() == 1 && promo.get(0).equals("a7a8q"));
    }

    private static void options() {
        List<CoachGame> games = new ArrayList<>();
        for (int g = 0; g < 3; g++) {
            CoachGame game = new CoachGame();
            game.id = "g" + g;
            game.white = "me";
            game.black = "x";
            game.date = "2026.12.0" + (g + 1);
            game.startFen = FenReplay.START;
            List<String> moves = Arrays.asList("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6");
            List<String> fens = FenReplay.fens(null, moves);
            for (int i = 0; i < moves.size(); i++) {
                CoachPly p = new CoachPly();
                p.index = i;
                p.uci = moves.get(i);
                p.white = i % 2 == 0;
                p.fenBefore = fens.get(i);
                game.plies.add(p);
            }
            CoachPly inaccurate = game.plies.get(2);
            inaccurate.judgment = "inaccuracy";
            inaccurate.scoreBefore = 0.3f;
            inaccurate.scoreAfter = -0.4f;
            inaccurate.bestMove = "d2d4";
            games.add(game);
        }
        PatternMiner.Options strict = new PatternMiner.Options();
        check("inaccuracies are no puzzles by default", PatternMiner.mine(games, "me", strict).puzzles.isEmpty());
        strict.inaccuracyPuzzles = true;
        check("inaccuracy puzzles on request", PatternMiner.mine(games, "me", strict).puzzles.size() == 1);
        Puzzle first = PatternMiner.mine(games, "me", strict).puzzles.get(0);
        check("puzzle starts one move earlier", "e7e5".equals(first.setupUci) && first.setupFen != null
            && first.setupFen.startsWith("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b"));
        check("puzzle key and kind", first.key.endsWith("#2") && "inaccuracy".equals(first.judgment));
        strict.recentGames = 1;
        PatternMiner.Report report = PatternMiner.mine(games, "me", strict);
        check("trend window", report.patterns.get(0).recent == 1 && report.patterns.get(0).earlier == 2);
        strict.puzzleLimit = 0;
        check("puzzle limit", PatternMiner.mine(games, "me", strict).puzzles.isEmpty());
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + name);
        if (!ok) failures++;
    }
}
