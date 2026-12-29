package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Plain self-check, no test framework. Run from the repo root:
 * javac -encoding UTF-8 -d out -sourcepath extensions/chesscom/src/main/java extensions/chesscom/src/test/java/app/noam/extension/chesscom/patternmemory/PatternMemoryCheck.java && java -cp out app.noam.extension.chesscom.patternmemory.PatternMemoryCheck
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
        repetition();
        heat();
        clock();
        board();
        explanations();
        saver();
        printed();
        words();
        trainers();
        basics();
        repeated();
        recaps();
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

    private static void repetition() {
        Repetition r = new Repetition();
        check("solved at once is checked once", !r.answer("a", true, 100) && r.daysLeft("a", 100) == 7 && r.once() == 1 && r.answer("a", true, 107) && !r.scheduled("a"));
        check("wrong waits a day", !r.answer("b", false, 100) && !r.due("b", 100) && r.due("b", 101));
        check("too early does not count", !r.answer("b", true, 100) && r.daysLeft("b", 100) == 1);
        r = Repetition.decode(r.encode());
        check("then three days", !r.answer("b", true, 101) && r.daysLeft("b", 101) == 3);
        check("then seven days", !r.answer("b", true, 104) && r.daysLeft("b", 104) == 7);
        check("wrong again starts over", !r.answer("b", false, 111) && r.daysLeft("b", 111) == 1);
        r.answer("b", true, 112);
        r.answer("b", true, 115);
        check("then three weeks", !r.answer("b", true, 122) && r.daysLeft("b", 122) == 21);
        check("then two months", !r.answer("b", true, 143) && r.daysLeft("b", 143) == 60);
        check("finished after the last wait", r.answer("b", true, 203) && !r.scheduled("b"));
        check("damaged text is dropped", Repetition.decode("x\ty\n\nz\t1\t5\n").size() == 1);

        List<Puzzle> puzzles = new ArrayList<>();
        for (String key : new String[]{"new", "waiting", "due", "done"}) {
            Puzzle puzzle = new Puzzle();
            puzzle.key = key;
            puzzles.add(puzzle);
        }
        r.answer("waiting", false, 200);
        r.answer("due", false, 190);
        List<Puzzle> today = r.today(puzzles, new java.util.HashSet<>(Arrays.asList("done")), 200, 10);
        check("due first, then new", today.size() == 2 && today.get(0).key.equals("due") && today.get(1).key.equals("new"));
        check("practice limit", r.today(puzzles, new java.util.HashSet<>(), 200, 1).size() == 1 && r.dueCount(puzzles, 200) == 1);
    }

    private static void heat() {
        HeatGuard g = new HeatGuard(40, true);
        check("cool is full power", g.update(30, 0, true, 80) == HeatGuard.Mode.FULL);
        check("warm is half power", g.update(38.5f, 0, true, 80) == HeatGuard.Mode.SLOW);
        check("stays slow until cool", g.update(37, 0, true, 80) == HeatGuard.Mode.SLOW
            && g.update(36, 0, true, 80) == HeatGuard.Mode.FULL);
        check("hot pauses", g.update(40, 0, true, 80) == HeatGuard.Mode.PAUSE && g.reason() == HeatGuard.Reason.HEAT);
        check("pause holds until cool", g.update(37, 0, true, 80) == HeatGuard.Mode.PAUSE
            && g.update(35.9f, 2, true, 80) == HeatGuard.Mode.PAUSE && g.update(35.9f, 1, true, 80) == HeatGuard.Mode.FULL);
        check("Android's warning pauses", g.update(30, 3, true, 80) == HeatGuard.Mode.PAUSE);
        check("unplugged pauses", new HeatGuard(40, true).update(30, 0, false, 80) == HeatGuard.Mode.PAUSE);
        HeatGuard free = new HeatGuard(40, false);
        check("low battery pauses until charged", free.update(30, 0, false, 19) == HeatGuard.Mode.PAUSE
            && free.reason() == HeatGuard.Reason.BATTERY && free.update(30, 0, false, 25) == HeatGuard.Mode.PAUSE
            && free.update(30, 0, false, 30) == HeatGuard.Mode.FULL);
        check("no sensor is never full power", free.update(Float.NaN, -1, true, 80) == HeatGuard.Mode.SLOW);
        check("hard limit", new HeatGuard(60, false).update(45, 0, true, 80) == HeatGuard.Mode.PAUSE);
    }

    private static void clock() {
        List<Float> clocks = PgnMoves.clocks("1. e4 {[%clk 0:02:59.9]} 1... e5 {[%clk 1:00:01]}", 2);
        check("clocks", clocks.size() == 2 && clocks.get(0) == 179.9f && clocks.get(1) == 3601f);
        check("missing clock", PgnMoves.clocks("1. e4 {[%clk 0:02:59]} 1... e5", 2).isEmpty());
        check("time control", PgnMoves.timeControl("180+2")[0] == 180 && PgnMoves.timeControl("180+2")[1] == 2
            && PgnMoves.timeControl("1/86400")[0] == 0 && PgnMoves.timeControl("")[0] == 0);
        check("time groups", TimeStats.group(600, 50, 10) == TimeStats.TROUBLE
            && TimeStats.group(600, 300, 2) == TimeStats.FAST && TimeStats.group(600, 300, 10) == TimeStats.CALM);
        CoachGame game = new CoachGame();
        game.baseSeconds = 600;
        for (int i = 0; i < 80; i++) {
            CoachPly p = new CoachPly();
            p.index = i;
            p.white = i % 2 == 0;
            p.clock = 600 - (i / 2 + 1) * 10;
            if (i == 20 || i == 21) p.judgment = "blunder";
            game.plies.add(p);
        }
        TimeStats stats = new TimeStats();
        stats.add(game, true);
        check("time stats count one side", stats.games == 1 && stats.moves[TimeStats.CALM] == 35
            && stats.mistakes[TimeStats.CALM] == 1 && stats.moves[TimeStats.TROUBLE] == 0);
        game.baseSeconds = 0;
        stats.add(game, true);
        check("no clock, no stats", stats.games == 1);
    }

    private static void board() {
        List<String> legal = app.noam.extension.chesscom.lichesspuzzle.San.legal(FenReplay.START);
        check("legal moves", legal.size() == 20 && legal.contains("g1f3") && !legal.contains("e1e2"));
        for (char piece : "PNBRQKpnbrqk".toCharArray()) check("art " + piece, PieceArt.layers(piece).length > 0);
        Puzzle puzzle = new Puzzle();
        puzzle.solutionUci = "e2e4";
        puzzle.alternatives.add("d2d4");
        check("equal move solves", puzzle.solvedBy("e2e4") && puzzle.solvedBy("d2d4") && !puzzle.solvedBy("a2a3"));
        check("speech", CoachSpeech.move("Nxe5+").equals("Springer schlägt e5 Schach")
            && CoachSpeech.move("Sxe5+").equals("Springer schlägt e5 Schach")
            && CoachSpeech.move("e8=D#").equals("e8 wird Dame Matt"));
        check("spoken text", CoachSpeech.spoken("Nach Sf3 folgt exd5. Der f-Bauer auf e4 bleibt, dann O-O.")
            .equals("Nach Springer f3 folgt e schlägt d5. Der f-Bauer auf e4 bleibt, dann kurze Rochade."));
        check("German letters", Texts.san("Nxe5").equals("Sxe5") && Texts.san("e8=Q+").equals("e8=D+")
            && Texts.san("bxc3").equals("bxc3") && Texts.san("O-O").equals("O-O") && Texts.san("Rab1").equals("Tab1"));
    }

    private static CoachPly ply(String fen, int index, String uci, String best, float before, float after, String... line) {
        CoachPly p = new CoachPly();
        p.fenBefore = fen;
        p.index = index;
        p.white = fen.contains(" w ");
        p.uci = uci;
        p.bestMove = best;
        p.scoreBefore = before;
        p.scoreAfter = after;
        p.judgment = "mistake";
        p.lineAfter.addAll(Arrays.asList(line));
        return p;
    }

    private static void explains(String name, CoachPly ply, String... parts) {
        String text = Explainer.explain(ply);
        boolean ok = true;
        for (String part : parts) ok &= part.startsWith("!") ? !text.contains(part.substring(1)) : text.contains(part);
        check("explains " + name, ok);
        System.out.println("      " + text);
    }

    private static void explanations() {
        String italian = "r1bqk1nr/pppp1ppp/2n5/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4";
        explains("a king walk", ply(italian, 6, "e1e2", "e1g1", 0.3f, -1f, "d7d6"),
            "darf er in dieser Partie nicht mehr rochieren", "Besser war die kurze Rochade", "König in Sicherheit", "so viel aus wie ein Bauer");
        explains("castling left out", ply(italian, 6, "b1c3", "e1g1", 0.3f, -0.4f, "g8f6"), "König steht noch in der Mitte");
        explains("a rook that gives up castling", ply(italian, 6, "h1g1", "d2d3", 0.3f, -0.5f, "g8f6"),
            "nicht mehr rochieren", "greift den Bauern auf e4 an");
        explains("an early queen", ply("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", 2, "d1h5", "g1f3",
            0.3f, -0.3f, "b8c6"), "Dame kommt zu früh", "Besser war Springer f3", "greift den Bauer");
        explains("a bishop in the way", ply("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", 2, "f1d3",
            "g1f3", 0.3f, -0.3f, "g8f6"), "d-Bauern im Weg");
        explains("the f-pawn", ply("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", 2, "f2f3", "g1f3",
            0.3f, -0.4f, "d7d5"), "f-Bauer deckt deinen König");
        explains("Black's castled pawns", ply("r1bq1rk1/ppp2ppp/2np1n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQ1RK1 b - - 0 7", 25,
            "g7g5", "c8g4", 0f, 1.6f, "c1g5"), "Schutz vor deinem König");
        explains("an endgame king", ply("8/5pk1/6p1/8/8/6P1/5PK1/8 w - - 0 40", 80, "f2f3", "g2f3", 0f, -0.5f, "g7f6"),
            "König eine starke Figur", "König näher zur Mitte", "!rochieren");
        explains("a hanging piece", ply("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 0 3", 4, "f3g5", "f3e5",
            0.5f, -3f, "d8g5"), "Nach Springer g5 schlägt die Dame auf d8 deinen Springer", "Du kannst nicht zurückschlagen", "gewinnt den Bauern", "wie ein Springer oder Läufer");
        explains("a mate without a price", ply("rnbqkbnr/pppp1ppp/8/4p3/8/5P2/PPPPP1PP/RNBQKBNR w KQkq - 0 2", 2, "g2g4",
            "e2e4", 0f, -99f, "d8h4"), "bist du sofort matt: Dame h4", "!so viel aus");
        CoachPly quiet = ply("4k3/8/8/8/8/8/8/R3K2R w - - 0 40", 80, "a1a2", "a1a3", 5f, 4f);
        explains("nothing found is said", quiet, "im Endspiel war klar mehr drin");
        check("no reasons without a rule", Strategy.reasons(quiet).isEmpty());
        CoachPly noBest = ply("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", 2, "a2a3", null, 0.3f, -0.4f);
        explains("no best move", noBest, "Randbauern", "!Besser war");
    }

    private static final class Row {
        private final long id;
        private final Double white;
        private final String title;

        Row(long id, Double white, String title) {
            this.id = id;
            this.white = white;
            this.title = title;
        }

        @Override
        public String toString() {
            return "Game(gameId=" + id + ", whiteAccuracy=" + white + ", title=" + title + ")";
        }
    }

    private static final class Extra {
        private final int a = 5, b = 5;

        @Override
        public String toString() {
            return "Extra(size=" + a + ")";
        }
    }

    private static void printed() {
        java.util.Map<String, String> parts = Printed.parts("A(x=1, y=B(p=2, q=[3, 4]), z=null)");
        check("printed parts", parts.size() == 3 && parts.get("y").equals("B(p=2, q=[3, 4])") && parts.get("z").equals("null"));
        check("not a data class", Printed.parts("java.lang.Object@12").isEmpty() && Printed.parts("[a, b]").isEmpty());
        try {
            java.util.Map<String, java.lang.reflect.Field> fields = Printed.fields(new Row(12345678, null, "x, y"));
            check("fields by printed name", fields == null || fields.get("whiteAccuracy").getName().equals("white"));
            fields = Printed.fields(new Shortened());
            check("shortened names", fields != null && fields.get("accuracy").getName().equals("b"));
            check("an unprinted field is not guessed", Printed.fields(new Extra()) == null);
        } catch (IllegalAccessException e) {
            check("fields readable", false);
        }
    }

    private static final class Shortened {
        private final long a = 7;
        private final Double b = null;
        private final String c = "t";

        @Override
        public String toString() {
            return "Item(id=" + a + ", accuracy=" + b + ", title=" + c + ")";
        }
    }

    private static void words() {
        String two = "rnbqkb1r/ppp1pppp/8/3pN3/8/8/PPPNPPPP/R1BQKB1R w KQkq - 0 5";
        check("two knights by their squares", Texts.move(two, "e5f3").equals("Springer e5 nach f3")
            && Texts.move(two, "d2f3").equals("Springer d2 nach f3"));
        check("one piece by its target", Texts.move(FenReplay.START, "g1f3").equals("Springer f3")
            && Texts.move(FenReplay.START, "e2e4").equals("Bauer e4"));
        check("captures in words", Texts.move("4k3/8/8/3p4/4P3/8/8/4K3 w - - 0 1", "e4d5").equals("e-Bauer schlägt d5"));
        check("promotion in words", Texts.move("7k/P7/8/8/8/8/8/K7 w - - 0 1", "a7a8q").equals("Bauer a8 (wird Dame)"));
        check("notation is spoken with its square", CoachSpeech.move("Sef3").equals("Springer e nach f3"));
        CoachPly good = ply(FenReplay.START, 0, "g1f3", "g1f3", 0.2f, 0.2f);
        good.judgment = null;
        check("a good move has words", Explainer.comment(good, true).startsWith("Das war der beste Zug."));
        CoachPly theirs = ply(FenReplay.START, 0, "f2f3", "e2e4", 0.2f, -0.6f, "e7e5");
        String text = Explainer.comment(theirs, false);
        System.out.println("      " + text);
        check("the opponent's mistake is theirs", text.contains("dein Gegner") && text.contains("Bauer e5"));
        List<String> parts = CoachSpeech.sentences("Das war es nicht. Das macht etwa so viel aus wie zwei Bauern. Zug 3. e4 war gut. Schau.");
        check("sentences keep their text", String.join(" ", parts).endsWith("war gut. Schau.") && parts.size() >= 2);
    }

    private static CoachGame game(int n, boolean white, String result, String date, String... moves) {
        CoachGame game = new CoachGame();
        game.white = white ? "Me" : "Opp";
        game.black = white ? "Opp" : "Me";
        game.result = result;
        game.date = date;
        game.link = "https://www.chess.com/game/live/" + (9000000 + n);
        List<String> fens = FenReplay.fens(null, Arrays.asList(moves));
        for (int i = 0; i < moves.length; i++) {
            CoachPly ply = ply(fens.get(i), i, moves[i], moves[i], 0, 0);
            ply.judgment = null;
            game.plies.add(ply);
        }
        game.id = CoachGame.key(game);
        return game;
    }

    private static CoachGame slip(int n, String move, int base, String... moves) {
        CoachGame game = game(n, true, "0-1", "2026.12." + (10 + n % 10), moves);
        game.baseSeconds = base;
        for (CoachPly ply : game.plies) {
            if (!ply.white || !ply.uci.equals(move)) continue;
            ply.judgment = "blunder";
            ply.bestMove = "d2d4";
            ply.scoreAfter = -4f;
        }
        return game;
    }

    private static void basics() {
        // Fool's mate the other way round: 3. Qh5 is mate, and White plays a pawn move instead.
        CoachGame fool = game(40, true, "0-1", "2026.12.20", "e2e4", "f7f6", "b1c3", "g7g5", "d2d4", "e7e5");
        fool.plies.get(4).scoreBefore = 98f;
        List<Puzzle> mates = Mates.of(Arrays.asList(fool), "me");
        check("a missed mate in one", mates.size() == 1 && mates.get(0).mate == 1 && mates.get(0).solvedBy("d1h5")
            && !mates.get(0).solvedBy("d2d4") && mates.get(0).playedUci.equals("d2d4"));
        System.out.println("      " + mates.get(0).explanation);
        String ladder = "7k/8/R7/1R6/8/8/8/K7 w - - 0 1";
        check("mate in two", Mates.inOne(ladder).isEmpty() && Mates.inTwo(ladder, "b5b7") && !Mates.inTwo(ladder, "a1a2"));
        String cornered = Repertoire.after(ladder, "b5b7");
        check("a defence, then mate", Mates.inOne(Repertoire.after(cornered, Mates.defence(cornered))).contains("a6a8"));
        CoachGame two = game(41, true, "1-0", "2026.12.20", "a1a2");
        two.plies.get(0).fenBefore = ladder;
        two.plies.get(0).bestMove = "b5b7";
        two.plies.get(0).scoreBefore = 97f;
        check("a missed mate in two", Mates.of(Arrays.asList(two), "me").get(0).mate == 2);
        check("promotion mates", Mates.inOne("k7/2P5/1K6/8/8/8/8/8 w - - 0 1").contains("c7c8q"));

        char[] board = app.noam.extension.chesscom.gamereview.BoardUtil.parseBoard("4k3/8/8/6q1/8/2N5/1P6/R3K2N w - - 0 1");
        check("what can be taken", Loose.squares(board).isEmpty());
        CoachGame hangs = game(42, true, "0-1", "2026.12.20", "e2e4", "e7e5", "g1f3", "d7d6", "f3g5", "d8g5");
        hangs.plies.get(4).judgment = "blunder";
        hangs.plies.get(4).lineAfter.add("d8g5");
        List<Loose.Task> tasks = Loose.of(Arrays.asList(hangs), "me", 5, new java.util.Random(1));
        check("after your slip", tasks.size() == 1 && tasks.get(0).squares.contains(30)
            && Loose.danger(tasks.get(0)).contains("Springer g5, geschlagen von Dame d8"));
        System.out.println("      " + Loose.danger(tasks.get(0)));

        java.util.Random random = new java.util.Random(7);
        boolean fine = true;
        for (Endgames endgame : Endgames.values()) {
            for (int i = 0; i < 200; i++) {
                String fen = endgame.position(random);
                fine &= !app.noam.extension.chesscom.lichesspuzzle.San.legal(fen).isEmpty();
            }
        }
        check("endgames to play", fine);

        CoachGame old = slip(43, "f3g5", 600, "e2e4", "e7e5", "g1f3", "d7d6", "f3g5", "d8g5");
        old.date = "2026.11.20";
        CoachGame recent = game(44, true, "1-0", "2026.12.20", "e2e4", "e7e5");
        Progress progress = Progress.of(Arrays.asList(old, recent), "me", 20808);
        check("weeks", progress.weeks() == 2 && progress.points.get(0).mistakes() == 1f
            && progress.points.get(progress.points.size() - 1).mistakes() == 0f && progress.describe().startsWith("Noch kein klarer"));
        check("squares spelled out", CoachSpeech.squares("Nach Springer g5, Zug 12, a8.").equals("Nach Springer G fünf, Zug 12, A acht."));
        check("one sentence", Explainer.brief("Nach Dame d1 nach h5 ist es aus. Mehr dazu.").equals("Nach Dame d1 nach h5 ist es aus."));
    }

    private static void repeated() {
        String[] knight = {"e2e4", "e7e5", "g1f3", "d7d6", "f3g5", "d8g5"};
        CoachGame once = slip(1, "f3g5", 60, knight);
        PatternMiner.Options options = new PatternMiner.Options();
        options.repeatedClasses = Repeated.BULLET;
        PatternMiner.Report report = PatternMiner.mine(Arrays.asList(once), "me", options);
        check("a slip in bullet is left out", report.puzzles.isEmpty() && report.patterns.isEmpty() && report.slips == 1
            && report.mistakes == 1);
        once.baseSeconds = 600;
        check("the same slip in rapid counts", PatternMiner.mine(Arrays.asList(once), "me", options).puzzles.size() == 1);
        once.baseSeconds = 60;
        CoachGame again = slip(2, "f3g5", 60, knight);
        check("the same position twice is a habit", PatternMiner.mine(Arrays.asList(once, again), "me", options).slips == 0);
        CoachGame b = slip(3, "f3g5", 60, "e2e4", "e7e6", "g1f3", "a7a6", "f3g5", "d8g5");
        check("a kind needs enough games", PatternMiner.mine(Arrays.asList(once, b), "me", options).slips == 2);
        options.repeatedTimes = 2;
        check("the same kind in two games", PatternMiner.mine(Arrays.asList(once, b), "me", options).slips == 0);
        check("threats follow", Threats.of(Arrays.asList(once), "me", new Repeated(Arrays.asList(once), "me",
            Repeated.BULLET, 3)).isEmpty());
        CoachGame timed = game(4, true, "1-0", "2026.12.01", "e2e4");
        timed.baseSeconds = 120;
        timed.incrementSeconds = 1;
        check("2|1 is bullet", Repeated.timeClass(timed) == Repeated.BULLET);
        timed.baseSeconds = 180;
        check("3|1 is blitz", Repeated.timeClass(timed) == Repeated.BLITZ);

        String pgn = "[White \"Me\"]\n[Black \"Opp\"]\n[SetUp \"1\"]\n[FEN \"" + FenReplay.START + "\"]\n\n1. e4 e5 2. Nf3 d6 3. Ng5 Qxg5 0-1";
        check("the normal start may be named", PgnMoves.sans(pgn) != null && PgnMoves.sans(pgn).size() == 6);
        check("another start is not read", PgnMoves.sans("[FEN \"4k3/8/8/8/8/8/8/4K3 w - - 0 1\"]\n\n1. Kd1 *") == null);
    }

    private static void recaps() {
        CoachGame lost = game(60, true, "0-1", "2026.12.20", "e2e4", "e7e5", "g1f3", "d7d6", "f3g5", "d8g5");
        for (CoachPly ply : lost.plies) ply.bestMove = ply.uci;
        CoachPly bad = lost.plies.get(4), punish = lost.plies.get(5);
        bad.judgment = "blunder";
        bad.bestMove = "d2d4";
        bad.alternatives.add("f1c4");
        bad.scoreAfter = -4f;
        bad.lineAfter.add("d8g5");
        Recap mine = Recap.of(lost, "me"), theirs = Recap.of(lost, "opp");
        check("a recap", mine.worst == bad && "Verloren".equals(mine.result) && mine.lesson.contains("mit Gewinn schlagen"));
        check("a clean side", theirs.worst == null && "Gewonnen".equals(theirs.result) && theirs.good.contains("bestraft"));
        check("not your game", Recap.of(lost, "someone") == null);
        check("moments of both kinds", Recap.moments(lost, true).equals(Arrays.asList(bad))
            && Recap.moments(lost, false).equals(Arrays.asList(punish)));
        check("guesses", Recap.right(bad, "d2d4") && Recap.right(bad, "f1c4") && !Recap.right(bad, "f3g5"));
        System.out.println("      " + mine.spoken());
        String bubble = Explainer.bubble(bad, true), answer = Explainer.bubble(bad, false);
        System.out.println("      Blase: " + bubble + " / " + answer);
        check("the bubble has the point and the better move", bubble.startsWith("Nach Springer g5") && bubble.endsWith("Besser war Bauer d4."));
        check("the opponent's mistake has your answer", answer.contains("Deine beste Antwort ist") && !answer.contains("Besser"));

        List<CoachGame> games = new ArrayList<>();
        for (int g = 0; g < 7; g++) {
            // Ten quiet moves each: the knights out and back.
            String[] moves = new String[20];
            for (int i = 0; i < 20; i++) moves[i] = new String[]{"g1f3", "g8f6", "f3g1", "f6g8"}[i % 4];
            CoachGame game = game(70 + g, true, "1-0", "2026.12.0" + (g + 1), moves);
            game.plies.get(8).scoreBefore = g < 3 ? -5f : 0f;
            games.add(game);
        }
        CoachPly queen = games.get(1).plies.get(0);
        queen.fenBefore = "3rk3/8/8/8/8/8/8/4K2Q w - - 0 1";
        queen.uci = "h1d5";
        queen.judgment = "blunder";
        queen.lineAfter.add("d8d5");
        java.util.Collections.reverse(games);
        Badges badges = Badges.of(games, "me", 7, 3, 0);
        java.util.Map<String, Badges.Badge> by = new java.util.HashMap<>();
        for (Badges.Badge badge : badges.all) by.put(badge.id, badge);
        check("a hung queen breaks the row", by.get("queen").have == 5 && by.get("queen").level() == 1);
        check("wins from behind", by.get("comeback").have == 3);
        check("the streak", by.get("streak").level() == 2 && by.get("streak").describe().startsWith("30 Tage"));
        check("new steps once", badges.fresh(new java.util.HashSet<>()).size() > 0 && badges.fresh(badges.keys()).isEmpty());
        check("no games, no badge", Badges.of(new ArrayList<>(), "me", 0, 0, 0).done() == 0);
    }

    private static void trainers() {
        // 3. Ng5 loses the knight: the threat is Qxg5, and White was four pawns up before it.
        CoachGame lost = game(1, true, "0-1", "2026.12.20", "e2e4", "e7e5", "g1f3", "d7d6", "f3g5", "d8g5");
        CoachPly bad = lost.plies.get(4);
        bad.judgment = "blunder";
        bad.bestMove = "d2d4";
        bad.scoreBefore = 4f;
        bad.scoreAfter = -3f;
        bad.lineAfter.add("d8g5");
        List<Puzzle> threats = Threats.of(Arrays.asList(lost), "me");
        check("a threat to see", threats.size() == 1 && threats.get(0).solvedBy("d8g5") && !threats.get(0).solvedBy("h7h6")
            && !threats.get(0).whiteToMove && threats.get(0).yourWhite());
        System.out.println("      " + threats.get(0).explanation);
        List<WonGames.Chance> chances = WonGames.of(Arrays.asList(lost), "me");
        check("a won position", chances.size() == 1 && chances.get(0).moveNumber == 3 && chances.get(0).ahead == 4f);
        lost.result = "1-0";
        check("a game that was won is none", WonGames.of(Arrays.asList(lost), "me").isEmpty());
        lost.result = "0-1";

        CoachGame other = game(2, true, "1-0", "2026.12.08", "e2e4", "c7c5", "g1f3", "d7d6");
        Repertoire tree = Repertoire.of(Arrays.asList(lost, other), "me", true);
        Repertoire.Node start = tree.at(FenReplay.START);
        check("the usual move is fine", tree.games == 2 && start.answer().equals("e2e4") && start.fine("e2e4") && !start.fine("a2a3"));
        String afterE4 = Repertoire.after(FenReplay.START, "e2e4");
        check("the reply with your mistake comes first", "e7e5".equals(tree.reply(afterE4)));
        tree.at(Repertoire.after(afterE4, "e7e5")).visits++;
        check("then the one not practised", "c7c5".equals(tree.reply(afterE4)));
        check("a line ends", tree.reply(other.plies.get(3).fenBefore) == null);

        Week week = Week.of(Arrays.asList(lost, other), "me", 20808);
        check("the week by day", Week.day(lost) == 20807 && week.now.games == 1 && week.before.games == 0 + (20808 - Week.day(other) < 14 ? 1 : 0)
            && week.now.losses == 1 && week.goal().contains("mit Gewinn schlagen"));
        System.out.println("      " + week.spoken());

        List<CoachGame> many = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            CoachGame game = game(10 + i, i % 2 == 0, i % 2 == 0 ? "1-0" : "1-0", "2026.12.10", "e2e4", "e7e5");
            game.end = 1_700_000_000L / 86400 * 86400 + (i % 2 == 0 ? 10 : 20) * 3600;
            game.opening = "Kings Pawn Opening Kings Knight Variation";
            many.add(game);
        }
        Habits habits = Habits.of(many, "me", java.util.TimeZone.getTimeZone("UTC"));
        check("the weakest opening first", habits.openings.size() == 2 && habits.openings.get(0).name.equals("Mit Schwarz: Kings Pawn Opening")
            && habits.openings.get(0).score() == 0);
        check("time of day", habits.times.size() == 2 && habits.advice().startsWith("Abends holst du am wenigsten"));
        check("opening from the link", "Kings Pawn Opening Kings Knight Variation".equals(PgnMoves.opening(
            "https://www.chess.com/openings/Kings-Pawn-Opening-Kings-Knight-Variation-2...Nc6-3.Bb5")));

        DayPlan plan = DayPlan.decode("", 100);
        check("an empty day does not count", !plan.finish(new int[4]) && plan.streak() == 0);
        plan.did(DayPlan.FRESH);
        check("not done yet", !plan.finish(new int[]{0, 5, 0, 0}) && plan.left(DayPlan.FRESH, 5) == 2);
        check("done when nothing is left", plan.finish(new int[]{0, 0, 0, 0}) && plan.streak() == 1 && plan.finishedToday());
        plan = DayPlan.decode(plan.encode(), 101);
        plan.did(DayPlan.GAME);
        check("a streak grows", plan.streak() == 1 && plan.finish(new int[4]) && plan.streak() == 2);
        plan = DayPlan.decode(plan.encode(), 104);
        check("a missed day ends it", plan.streak() == 0 && plan.best() == 2);
    }

    private static void saver() {
        Bounce box = new Bounce(7);
        boolean inside = true;
        java.util.Set<String> spots = new java.util.HashSet<>();
        for (int i = 0; i < 60_000; i++) {
            box.step(0.04f, 500, 1500, 180, false);
            inside &= box.x >= 0 && box.x <= 500 && box.y >= 0 && box.y <= 1500;
            spots.add((int) box.x / 50 + "/" + (int) box.y / 50);
        }
        check("the saver stays on the screen", inside && box.bounces > 100);
        check("the saver visits the whole screen", spots.size() > 300);
        for (int i = 0; i < 100; i++) box.step(0.04f, 500, 1500, 180, true);
        check("moving the phone slows it down", box.speed() < 0.15f && box.speed() > 0.1f);
        for (int i = 0; i < 100; i++) box.step(0.04f, 500, 1500, 180, false);
        check("and it speeds up again", box.speed() > 0.95f);
        box.step(0.04f, -5, -5, 180, false);
        check("a screen without room is no crash", box.x == 0 && box.y == 0);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + name);
        if (!ok) failures++;
    }
}
