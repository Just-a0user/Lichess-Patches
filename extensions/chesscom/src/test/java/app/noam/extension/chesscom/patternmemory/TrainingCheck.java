package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;

import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.lichesspuzzle.San;

/** The training pages' logic: exchanges, tips, the choice of puzzles, marks, the day's plan. Run like {@link PatternMemoryCheck}. */
public final class TrainingCheck {
    private static int failures;

    public static void main(String[] args) {
        exchanges();
        lines();
        tips();
        choice();
        answers();
        repeatedPositions();
        kept();
        filter();
        pgn();
        days();
        waits();
        week();
        habits();
        won();
        progress();
        clocks();
        badges();
        repertoire();
        mates();
        loose();
        recaps();
        goals();
        threats();
        rates();
        families();
        thinking();
        calm();
        easy();
        playing();
        openings();
        loosePieces();
        endgames();
        limits();
        games();
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static int wins(String fen, String square) {
        char[] board = BoardUtil.parseBoard(fen);
        int at = BoardUtil.square(square, 0);
        return Exchange.wins(board, at, Character.isLowerCase(board[at]));
    }

    private static void exchanges() {
        check("a free piece", wins("4k3/8/8/3n4/8/8/8/3RK3 w - - 0 1", "d5") == 3);
        check("a guarded piece is no gain for a rook", wins("4k3/8/2p5/3n4/8/8/8/3RK3 w - - 0 1", "d5") == 0);
        check("the pawn takes first", wins("4k3/8/2p5/3n4/4P3/8/8/3RK3 w - - 0 1", "d5") == 3);
        check("two takers win the pawn behind", wins("4k3/8/2p5/3r4/8/8/3R4/3RK3 w - - 0 1", "d5") == 1);
        check("a pinned guard does not count", wins("4k3/3r4/8/1B1n4/8/8/8/3RK3 w - - 0 1", "d5") == 3);
        check("a pinned taker does not take", wins("4r1k1/8/8/8/3n4/4R3/8/4K3 w - - 0 1", "d4") == 0
            && wins("4r1k1/8/8/8/8/8/3nR3/4K3 w - - 0 1", "d2") == 3);
        check("nobody takes while in check", wins("4k3/8/8/3n4/8/8/4r3/3RK3 w - - 0 1", "e2") == 5
            && wins("4k3/8/8/3n4/8/8/2B5/3RK1r1 w - - 0 1", "d5") == 0);
        check("a king only takes what is not guarded", wins("4k3/8/8/8/8/8/3r4/4K3 w - - 0 1", "d2") == 5
            && wins("3rk3/8/8/8/8/8/3r4/4K3 w - - 0 1", "d2") == 0);
        check("a pawn that takes on the last row", wins("3r3k/2P5/8/8/8/8/8/K7 w - - 0 1", "d8") == 13);
        char[] start = BoardUtil.parseBoard(FenReplay.START);
        check("material", Exchange.material(start, true) == 39 && Exchange.balance(start, false) == 0
            && Exchange.balance(BoardUtil.parseBoard("4k3/8/8/8/8/8/8/3QK2r w - - 0 1"), true) == 4);
        check("check", Exchange.check(BoardUtil.parseBoard("4k3/8/8/8/8/8/8/4R1K1 b - - 0 1"), false)
            && !Exchange.check(BoardUtil.parseBoard("4k3/8/8/8/8/8/8/4R1K1 b - - 0 1"), true)
            && !Exchange.check(BoardUtil.parseBoard("8/8/8/8/8/8/8/4R3 b - - 0 1"), false));
    }

    private static Line line(String fen, String... moves) {
        return new Line(BoardUtil.parseBoard(fen), Arrays.asList(moves), fen.contains(" w "), null, null);
    }

    private static void lines() {
        Line free = line("4k3/8/8/3n4/8/8/8/3RK3 w - - 0 1", "d1d5", "e8e7");
        check("a line that wins a piece", free.net == 3 && free.decisive() == 0 && free.steps.size() == 2);
        Line even = line("4k3/8/2p5/3r4/8/8/8/3RK3 w - - 0 1", "d1d5", "c6d5");
        check("an even trade wins nothing", even.net == 0 && even.decisive() == -1);
        check("an exchange in the middle is counted to its end",
            line("4k3/8/2p5/3n4/8/8/8/3RK3 w - - 0 1", "d1d5").net == -2);
        Line later = line("4k3/8/8/8/8/7n/8/3RK3 w - - 0 1", "d1d3", "e8e7", "d3h3");
        check("the winning move comes later", later.net == 3 && later.decisive() == 2);
        Line passant = line("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1", "e5d6");
        check("en passant", passant.net == 1 && passant.steps.get(0).square == BoardUtil.square("d5", 0));
        Line queen = line("7k/P7/8/8/8/8/8/K7 w - - 0 1", "a7a8q", "h8h7");
        check("a new queen", queen.net == 8 && queen.steps.get(0).promotes && queen.decisive() == 0);
        check("a line that does not fit stops", line("4k3/8/8/3n4/8/8/8/3RK3 w - - 0 1", "d1d5", "a1a2").steps.size() == 1
            && line("4k3/8/8/3n4/8/8/8/3RK3 w - - 0 1", "e8e7").steps.isEmpty()
            && line("4k3/8/8/3n4/8/8/8/3RK3 w - - 0 1", "xx").steps.isEmpty());
        // Black has just taken a knight on d5: taking back is no gain, not taking back a loss.
        char[] last = BoardUtil.parseBoard("4k3/3r4/8/3N4/8/8/8/3RK3 b - - 0 1");
        char[] now = BoardUtil.parseBoard("4k3/8/8/3r4/8/8/8/3RK3 w - - 0 1");
        check("taking back", new Line(now, Arrays.asList("d1d5"), true, last, "d7d5").net == 2
            && new Line(now, Arrays.asList("e1e2", "d5d1"), true, last, "d7d5").net == -3);
    }

    private static void tips() {
        String fen = "4k3/8/8/3n4/8/8/8/3RK3 w - - 0 1";
        check("first the idea", Hints.of(fen, "d1d5", 1, false).equals("Du kannst etwas gewinnen. Geh alle Schlagzüge durch."));
        check("then the piece", Hints.of(fen, "d1d5", 2, false).equals("Es ist dein Turm auf d1."));
        check("then the square", Hints.of(fen, "d1d5", 3, false).equals("Dein Turm auf d1 geht nach d5."));
        check("castling goes to the king's square", Hints.of("4k3/8/8/8/8/8/8/4K2R w K - 0 1", "e1h1", 3, false).endsWith("nach g1."));
        check("the opponent's move", Hints.of(fen.replace(" w ", " b "), "d5c3", 2, true).equals("Es ist der Springer auf d5."));
        check("a mate", Hints.of("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", "a1a8", 1, false).startsWith("Es gibt ein Matt")
            && Hints.of("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", "a1a8", 1, true).equals("Dein Gegner kann dich mattsetzen."));
        check("a pawn move", Hints.of("4k3/8/8/8/8/8/P7/4K3 w - - 0 1", "a2a3", 1, false).equals("Es ist ein Bauernzug."));
        check("no tip without a piece", Hints.of(fen, "a3a4", 1, false).isEmpty());
    }

    private static Puzzle puzzle(String key, Motif motif, float loss, int hardness, int times, String game) {
        Puzzle puzzle = new Puzzle();
        puzzle.key = key;
        puzzle.motif = motif;
        puzzle.loss = loss;
        puzzle.hardness = hardness;
        puzzle.times = times;
        puzzle.gameLink = game;
        return puzzle;
    }

    private static String keys(List<Puzzle> puzzles) {
        StringBuilder out = new StringBuilder();
        for (Puzzle puzzle : puzzles) out.append(puzzle.key);
        return out.toString();
    }

    private static void choice() {
        Puzzle plain = puzzle("a", Motif.HANGING_PIECE, 4, Choice.EASY, 1, "1");
        float base = Choice.weight(plain, 0, 0, Choice.EASY);
        check("weight", Math.abs(base - 2f) < 0.001f);
        check("costly ones count more, up to a queen",
            Choice.weight(puzzle("b", null, 9, 0, 1, "1"), 0, 0, 0) > base
                && Choice.weight(puzzle("b", null, 90, 0, 1, "1"), 0, 0, 0) == Choice.weight(puzzle("b", null, 9, 0, 1, "1"), 0, 0, 0));
        check("after 25 games it counts less", Math.abs(Choice.weight(plain, 25, 0, 0) - 2f * 0.625f) < 0.001f
            && Choice.weight(plain, -3, 0, 0) == base);
        check("a frequent kind counts more", Math.abs(Choice.weight(plain, 0, 0.5f, 0) - 4f) < 0.001f);
        check("the same mistake again counts more", Math.abs(Choice.weight(puzzle("b", null, 4, 0, 2, "1"), 0, 0, 0) - 3f) < 0.001f
            && Choice.weight(puzzle("b", null, 4, 0, 9, "1"), 0, 0, 0) == 4f);
        check("one that fits your level comes first", Choice.weight(plain, 0, 0, Choice.MIDDLE) < base
            && Choice.weight(plain, 0, 0, Choice.HARD) < Choice.weight(plain, 0, 0, Choice.MIDDLE));
        List<Puzzle> all = Arrays.asList(puzzle("a", Motif.HANGING_PIECE, 9, 0, 1, "1"), puzzle("b", Motif.HANGING_PIECE, 8, 0, 1, "1"),
            puzzle("c", Motif.HANGING_PIECE, 7, 0, 1, "2"), puzzle("d", Motif.ALLOWED_FORK, 5, 0, 1, "3"));
        List<Integer> now = Arrays.asList(0, 0, 0, 0);
        check("kinds and games are mixed", keys(Choice.pick(all, now, 0, 9)).equals("acdb"));
        check("the limit holds", Choice.pick(all, now, 0, 2).size() == 2 && Choice.pick(all, now, 0, 0).isEmpty());
        check("the latest games come first", keys(Choice.pick(all, Arrays.asList(200, 200, 200, 0), 0, 1)).equals("d"));
        check("how hard", Choice.hardness("ist matt") == Choice.EASY && Choice.hardness("gewinnt einen Turm") == Choice.EASY
            && Choice.hardness("bringt den König in Sicherheit") == Choice.MIDDLE && Choice.hardness("deckt den Bauern") == Choice.MIDDLE
            && Choice.hardness("gibt Schach") == Choice.MIDDLE && Choice.hardness("") == Choice.HARD);
    }

    private static void answers() {
        Answers answers = new Answers();
        for (int i = 0; i < 7; i++) answers.add(Motif.HANGING_PIECE, true);
        check("a few answers say nothing", answers.level() == Choice.EASY && answers.tried() == 7);
        answers.add(null, true);
        check("most right is hard", answers.level() == Choice.HARD && answers.tried() == 7);
        answers.add(Motif.ALLOWED_FORK, false);
        answers.add(Motif.ALLOWED_FORK, false);
        check("eight of ten still are", answers.level() == Choice.HARD);
        answers.add(Motif.ALLOWED_FORK, false);
        check("fewer are the middle", answers.level() == Choice.MIDDLE);
        for (int i = 0; i < 4; i++) answers.add(Motif.ALLOWED_FORK, false);
        check("half is easy", answers.level() == Choice.EASY);
        answers = Answers.decode(answers.encode());
        check("answers are kept", Arrays.equals(answers.of(Motif.HANGING_PIECE), new int[]{7, 7})
            && Arrays.equals(answers.of(Motif.ALLOWED_FORK), new int[]{0, 7}) && answers.of(Motif.ALLOWED_PIN) == null
            && answers.kinds().size() == 2 && answers.level() == Choice.EASY);
        for (int i = 0; i < 20; i++) answers.add(null, true);
        check("only the latest twenty count", answers.level() == Choice.HARD && answers.encode().indexOf('|') == 20);
        check("damaged answers", Answers.decode("12|HANGING_PIECE:3:2|X:1:2|ALLOWED_FORK:1:3|ALLOWED_PIN:a:3|ALLOWED_SKEWER:0:0")
            .encode().equals("|ALLOWED_FORK:1:3") && Answers.decode(null).tried() == 0 && Answers.decode("").level() == 0);
        check("names", Answers.name(0).equals("Leicht") && Answers.name(1).equals("Mittel") && Answers.name(2).equals("Schwer"));
    }

    /** A game with a verdict on some moves: "2 mistake 1.5 d2d4" is ply 2, 1.5 pawns lost, with the better move. */
    static CoachGame game(int number, String date, boolean white, String result, String moves, String... verdicts) {
        CoachGame game = new CoachGame();
        game.white = white ? "Ich" : "Gegner" + number;
        game.black = white ? "Gegner" + number : "Ich";
        game.date = date;
        game.result = result;
        game.link = "https://www.chess.com/game/live/" + number;
        List<String> played = Arrays.asList(moves.split(" "));
        List<String> fens = FenReplay.fens(null, played);
        for (int i = 0; i < played.size(); i++) {
            CoachPly ply = new CoachPly();
            ply.index = i;
            ply.uci = played.get(i);
            ply.white = i % 2 == 0;
            ply.fenBefore = fens.get(i);
            game.plies.add(ply);
        }
        for (String verdict : verdicts) {
            String[] f = verdict.split(" ");
            CoachPly ply = game.plies.get(Integer.parseInt(f[0]));
            ply.judgment = f[1];
            ply.scoreAfter = ply.white ? -Float.parseFloat(f[2]) : Float.parseFloat(f[2]);
            if (f.length > 3) ply.bestMove = f[3];
        }
        game.id = CoachGame.key(game);
        return game.connect();
    }

    private static void repeatedPositions() {
        List<CoachGame> games = new ArrayList<>();
        // The same position by two ways, with other move counters.
        games.add(game(1, "2026.01.01", true, "1-0", "g1f3 g8f6 b1c3 b8c6 e2e4", "4 mistake 2 d2d4"));
        games.add(game(2, "2026.01.02", true, "1-0", "b1c3 b8c6 g1f3 g8f6 a2a4", "4 blunder 3 d2d4"));
        games.add(game(3, "2026.01.03", true, "1-0", "g1f3 g8f6 f3g1 f6g8 g1f3 g8f6 b1c3 b8c6 h2h4", "8 mistake 2 d2d4"));
        check("a quiet move is nothing for a beginner", PatternMiner.mine(games, "Ich").puzzles.isEmpty());
        PatternMiner.Options hard = new PatternMiner.Options();
        hard.level = Choice.HARD;
        PatternMiner.Report report = PatternMiner.mine(games, "Ich", hard);
        check("one position is one puzzle", report.puzzles.size() == 1 && report.puzzles.get(0).times == 3
            && report.puzzles.get(0).key.equals("live/1#4"));
        check("it is a pattern of three games", report.mistakes == 3 && report.moves == 11);
        List<CoachGame> others = new ArrayList<>(games);
        for (int i = 10; i < 80; i++) others.add(game(i, "2026.02.01", true, "1-0", "e2e4 e7e5"));
        for (CoachGame game : others.subList(3, others.size())) game.white = "Fremder";
        PatternMiner.Pattern pattern = PatternMiner.mine(others, "Ich").patterns.get(0);
        check("games of others do not make yours old", pattern.recent == 3 && pattern.earlier == 0);
    }

    private static void kept() {
        Kept kept = new Kept();
        kept.put(new Kept.Position("live/1#4", FenReplay.START, "Gegen\tAnna", " Erst\nrochieren "));
        kept.put(new Kept.Position("moves:e2e4 e7e5#1", FenReplay.START, "B", null));
        kept = Kept.decode(kept.encode());
        Kept.Position first = kept.get("live/1#4");
        check("marks are kept", kept.positions.size() == 2 && kept.positions.get(1) == first && first.title.equals("Gegen Anna")
            && first.note.equals("Erst rochieren") && first.game().equals("live/1") && first.ply() == 4
            && first.fen.equals(FenReplay.START) && kept.get("live/1#5") == null);
        kept.put(new Kept.Position("live/1#4", FenReplay.START, "A", "neu"));
        check("a new note stays in its place", kept.positions.size() == 2 && kept.positions.get(1).note.equals("neu"));
        Kept backup = new Kept();
        backup.put(new Kept.Position("live/1#4", FenReplay.START, "A", "alt"));
        backup.put(new Kept.Position("live/9#0", FenReplay.START, "C", ""));
        kept.add(backup);
        check("a backup adds and overwrites nothing", kept.positions.size() == 3 && kept.get("live/1#4").note.equals("neu")
            && kept.positions.get(2).key.equals("live/9#0"));
        check("taking a mark away", kept.remove("live/9#0") && !kept.remove("live/9#0") && kept.positions.size() == 2);
        for (int i = 0; i < Kept.MOST + 5; i++) kept.put(new Kept.Position("x#" + i, "", "", ""));
        check("the oldest marks go", kept.positions.size() == Kept.MOST && kept.get("live/1#4") == null
            && kept.positions.get(0).key.equals("x#" + (Kept.MOST + 4)));
        kept.add(backup);
        check("a full list takes no more", kept.positions.size() == Kept.MOST);
        check("damaged marks", Kept.decode("a\tb\tc\td\nx#1\t\t\t\nx#1\tz\t\t\nx#1\t\t\n#3\t\t\t\nx#123456\t\t\t\n").positions.size() == 1
            && Kept.decode(null).positions.isEmpty());
        char[] text = new char[400];
        Arrays.fill(text, 'a');
        check("a note has an end", Kept.clean(new String(text)).length() == 300 && Kept.clean(null).isEmpty());
        Map<String, String> notes = Kept.notes("live/1\tmit\tTab\nohne\n\tleer\nlive/2\t\nlive/3\tb\n");
        check("notes", notes.size() == 2 && notes.get("live/1").equals("mit\tTab") && Kept.notes(Kept.encode(notes)).equals(notes)
            && Kept.notes(null).isEmpty());
        check("the key of a position", Kept.key("live/7", 12).equals("live/7#12"));
    }

    private static void filter() {
        List<CoachGame> games = Arrays.asList(
            game(1, "2026.12.05", true, "1-0", "e2e4 e7e5", "0 blunder 3"),
            game(2, "2026.12.04", true, "0-1", "e2e4 e7e5", "1 blunder 3"),
            game(3, "2026.12.03", false, "0-1", "e2e4 e7e5", "1 mistake 2"),
            game(4, "2026.12.02", false, "1/2-1/2", "e2e4 e7e5"),
            game(5, "2026.12.01", true, "*", "e2e4 e7e5"),
            game(6, "2026.11.30", true, "1-0", "e2e4 e7e5"));
        games.get(5).white = "Fremder";
        games.get(0).baseSeconds = 60;
        games.get(1).baseSeconds = 600;
        games.get(2).baseSeconds = 180;
        games.get(2).incrementSeconds = 2;
        games.get(3).opening = "Sicilian Defense";
        Map<String, String> notes = new HashMap<>();
        notes.put("live/2", "König zu früh");
        GameFilter filter = new GameFilter();
        check("no choice shows all", filter.empty() && found(filter, games, notes).equals("123456"));
        filter.result = GameFilter.WON;
        check("wins", !filter.empty() && found(filter, games, notes).equals("13"));
        filter.result = GameFilter.LOST;
        check("losses", found(filter, games, notes).equals("2"));
        filter.result = GameFilter.DRAWN;
        check("draws", found(filter, games, notes).equals("4"));
        filter = new GameFilter();
        filter.colour = GameFilter.BLACK;
        check("with Black", !filter.empty() && found(filter, games, notes).equals("34"));
        filter.colour = GameFilter.WHITE;
        check("with White", found(filter, games, notes).equals("125"));
        filter = new GameFilter();
        filter.blunders = true;
        check("only your own blunders", !filter.empty() && found(filter, games, notes).equals("1"));
        filter = new GameFilter();
        filter.time = Repeated.RAPID;
        check("time controls", !filter.empty() && found(filter, games, notes).equals("2")
            && GameFilter.times(games).equals(Arrays.asList(Repeated.BULLET, Repeated.BLITZ, Repeated.RAPID))
            && GameFilter.times(games.subList(0, 1)).isEmpty() && GameFilter.time(1).equals("Bullet")
            && GameFilter.time(2).equals("Blitz") && GameFilter.time(4).equals("Rapid") && GameFilter.time(8).equals("Täglich"));
        filter = new GameFilter();
        filter.words = " SICIL gegner4 ";
        check("words in name and opening", !filter.empty() && found(filter, games, notes).equals("4"));
        filter.words = "früh";
        check("words in the note", found(filter, games, notes).equals("2") && found(filter, games, null).isEmpty());
        filter.words = "ich";
        check("your own name is no hit", found(filter, games, notes).isEmpty());
        filter.words = "3.12.2026";
        check("the date", found(filter, games, notes).equals("3"));
        filter.words = "";
        filter.result = 2;
        filter.colour = 1;
        filter.time = 8;
        filter.blunders = true;
        GameFilter again = GameFilter.decode(filter.encode());
        check("the choice is kept", again.result == 2 && again.colour == 1 && again.time == 8 && again.blunders
            && GameFilter.decode("9:0:0:0").empty() && GameFilter.decode(null).empty() && !GameFilter.decode("0:0:0:1").empty());
        check("a result nobody knows", GameFilter.result(games.get(4), true) == GameFilter.ALL
            && GameFilter.result(new CoachGame(), true) == GameFilter.ALL);
        check("the day in German", Texts.date("2026.12.05").equals("5.12.2026") && Texts.date("????.??.??").equals("????.??.??")
            && Texts.date(null).isEmpty());
    }

    private static String found(GameFilter filter, List<CoachGame> games, Map<String, String> notes) {
        StringBuilder out = new StringBuilder();
        for (CoachGame game : filter.of(games, "ich", notes)) out.append(game.link.substring(game.link.length() - 1));
        return out.toString();
    }

    private static void pgn() {
        CoachGame game = game(7, "2026.12.05", true, "1-0", "e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7");
        game.black = "An\"na";
        game.baseSeconds = 180;
        game.incrementSeconds = 2;
        String text = Pgn.of(game);
        check("a game as PGN", text.contains("[Site \"https://www.chess.com/game/live/7\"]\n[Date \"2026.12.05\"]\n[White \"Ich\"]\n"
            + "[Black \"An\\\"na\"]\n[Result \"1-0\"]\n[TimeControl \"180+2\"]\n\n1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7# 1-0\n"));
        check("and back", San.uci(FenReplay.START, PgnMoves.sans(text)).size() == 7);
        CoachGame bare = new CoachGame();
        check("a game without anything", Pgn.of(bare).contains("[White \"?\"]") && Pgn.of(bare).endsWith("\n\n*\n"));
        bare.baseSeconds = 600;
        bare.opening = "Italian Game";
        bare.result = "0-1";
        check("time and opening", Pgn.of(bare).contains("[TimeControl \"600\"]\n[Opening \"Italian Game\"]") && Pgn.of(bare).endsWith("\n0-1\n"));
        StringBuilder shuffle = new StringBuilder("g1f3 g8f6 f3g1 f6g8");
        for (int i = 0; i < 12; i++) shuffle.append(" g1f3 g8f6 f3g1 f6g8");
        String[] rows = Pgn.of(game(8, null, true, "1/2-1/2", shuffle.toString())).split("\n");
        int longest = 0;
        for (String row : rows) longest = Math.max(longest, row.length());
        check("lines of eighty at most", longest <= 80 && longest > 70);
        check("a position", Pgn.position(FenReplay.START, "Gegen Anna, Zug 1").equals("Gegen Anna, Zug 1. Weiß am Zug.\n" + FenReplay.START)
            && Pgn.position("8/8/8/8/8/8/8/8 b - - 0 1", null).startsWith("Schwarz am Zug."));
        check("comments, variations and signs are skipped", PgnMoves.sans("[Event \"x\"]\n\n1. e4! {gut (so)} e5 (1... c5 (1... e6) 2. Nf3) 2.Nf3 $1 "
            + "Nc6?! 1/2-1/2").equals(Arrays.asList("e4", "e5", "Nf3", "Nc6")));
        check("a clock at the start of a line loses no move", PgnMoves.sans("1. e4 {\n[%clk 0:01:00]} 1... e5 *").equals(Arrays.asList("e4", "e5")));
        check("other variants are refused", PgnMoves.sans("[Variant \"Chess960\"]\n\n1. e4") == null && PgnMoves.sans(null) == null
            && PgnMoves.sans("[SetUp \"1\"]\n\n1. e4") == null && PgnMoves.sans("[Variant \"Standard\"]\n\n1. e4").size() == 1
            && PgnMoves.sans("[FEN \"" + FenReplay.START + "\"]\n[SetUp \"1\"]\n\n1. e4").size() == 1);
        check("the opening from its link", "Italian Game Two Knights Defense".equals(PgnMoves.opening(
            "https://www.chess.com/openings/Italian-Game-Two-Knights-Defense...4.Ng5-d5")) && PgnMoves.opening("x/Undefined") == null
            && PgnMoves.opening(null) == null);
    }

    private static final int[] NOTHING = new int[DayPlan.GOALS.length];

    /** Does a day's plan. */
    private static DayPlan done(String text, long day) {
        DayPlan plan = DayPlan.decode(text, day);
        plan.did(DayPlan.FRESH);
        plan.finish(NOTHING);
        return plan;
    }

    private static void days() {
        DayPlan plan = DayPlan.decode(null, 100);
        check("nothing done, nothing finished", !plan.finish(NOTHING) && plan.streak() == 0 && plan.rests() == 0);
        check("what is left", plan.left(DayPlan.REPEATS, 9) == 5 && plan.left(DayPlan.REPEATS, 2) == 2);
        plan.did(DayPlan.REPEATS);
        check("one less", plan.left(DayPlan.REPEATS, 9) == 4 && plan.done(DayPlan.REPEATS) == 1
            && !plan.finish(new int[]{1, 0, 0, 0}) && plan.finish(NOTHING) && !plan.finish(NOTHING) && plan.finishedToday());
        String text = plan.encode();
        for (int day = 101; day < 105; day++) text = done(text, day).encode();
        plan = DayPlan.decode(text, 105);
        check("five days earn a free one", plan.streak() == 5 && plan.rests() == 1 && !plan.finishedToday() && plan.done(DayPlan.FRESH) == 0);
        check("a missed day uses it", DayPlan.decode(text, 106).streak() == 5 && DayPlan.decode(text, 106).rests() == 0);
        check("two are too many", DayPlan.decode(text, 107).streak() == 0 && DayPlan.decode(text, 107).rests() == 0);
        plan = done(text, 106);
        check("it goes on after the free day", plan.streak() == 6 && plan.rests() == 0 && plan.best() == 6);
        check("a new start keeps the record", done(text, 107).streak() == 1 && done(text, 107).best() == 5);
        for (int day = 105; day < 130; day++) text = done(text, day).encode();
        plan = DayPlan.decode(text, 130);
        check("two free days are the most", plan.streak() == 30 && plan.rests() == 2 && DayPlan.decode(text, 132).rests() == 0
            && DayPlan.decode(text, 132).streak() == 30 && DayPlan.decode(text, 133).streak() == 0);
        check("the plan of older versions", DayPlan.decode("100|100|3|7|1|0|0|0", 101).streak() == 3
            && DayPlan.decode("100|100|3|7|1|0|0|0", 101).best() == 7 && DayPlan.decode("100|100|3|7|1|0|0|0", 100).done(0) == 1);
        check("a day back in another time zone", DayPlan.decode("101|101|3|7|1|0|0|0|0", 100).streak() == 3
            && DayPlan.decode("101|101|3|7|1|0|0|0|0", 100).finishedToday());
        plan = done("900|900|3|7|1|0|0|0|0", 100);
        check("a clock that was wrong", plan.streak() == 4 && plan.finishedToday());
        check("a damaged plan starts over", DayPlan.decode("1|2|x|4|5|6|7|8", 9).streak() == 0 && DayPlan.decode("1|2", 9).best() == 0);
        check("no more free days than there can be", DayPlan.decode("100|100|3|7|1|0|0|0|99", 100).rests() == 2
            && DayPlan.decode("100|100|3|7|1|0|0|0|-4", 100).rests() == 0);
    }

    private static void waits() {
        Repetition r = Repetition.decode("a\t4\t105\nb\t-1\t100\nc\t0\t5000");
        check("a stage that does not exist", r.daysLeft("a", 100) == 5 && r.answer("a", true, 105) && r.daysLeft("b", 100) == 0);
        check("a day from a wrong clock is due", r.due("c", 100) && r.daysLeft("c", 100) == 0 && !r.answer("c", true, 100)
            && r.daysLeft("c", 100) == 3);
        check("two months are a real wait", !Repetition.decode("a\t4\t160").due("a", 100) && Repetition.decode("a\t4\t161").due("a", 100));
        check("not scheduled", r.daysLeft("x", 100) == -1 && !r.due("x", 100) && !r.scheduled("x") && Repetition.decode(null).size() == 0);
        r = new Repetition();
        r.answer("late", false, 10);
        r.answer("later", false, 5);
        List<Puzzle> puzzles = Arrays.asList(puzzle("late", null, 1, 0, 1, null), puzzle("later", null, 1, 0, 1, null));
        check("the longest waiting first", keys(r.today(puzzles, new HashSet<>(), 20, 5)).equals("laterlate")
            && r.today(puzzles, new HashSet<>(), 20, -1).isEmpty());
    }

    private static void week() {
        long today = Week.day(game(1, "2026.12.10", true, "1-0", "e2e4"));
        check("days since 1970", today == 20797 && Week.day(new CoachGame()) == -1);
        List<CoachGame> games = new ArrayList<>();
        // Tomorrow's date is London's; after two weeks a game is out of both.
        String[] dates = {"2026.12.11", "2026.12.10", "2026.12.04", "2026.12.03", "2026.11.27", "2026.11.26", "2026.12.12", "????.??.??"};
        for (int i = 0; i < dates.length; i++) games.add(game(i, dates[i], true, "1-0", "e2e4"));
        Week week = Week.of(games, "Ich", today);
        check("this week and the one before", week.now.games == 3 && week.before.games == 2 && week.now.wins == 3);
        Week.Span span = new Week.Span();
        Week.add(span, game(1, null, false, "0-1", "e2e4 e7e5 g1f3 f7f6", "2 blunder 5", "3 mistake 2"), false);
        check("only your moves", span.wins == 1 && span.moves == 2 && span.mistakes == 1 && span.rate() == 50f);
        Week.add(span, game(1, null, false, "1-0", "e2e4"), false);
        Week.add(span, game(1, null, true, "1/2-1/2", "e2e4"), true);
        Week.add(span, game(1, null, false, "*", "e2e4"), false);
        Week.add(span, game(1, null, false, null, "e2e4"), false);
        check("a result nobody knows is nobody's", span.games == 5 && span.wins == 1 && span.losses == 1 && span.draws == 1);
        check("a week in words", new Week().spoken().contains("keine analysierten Partien") && week.results().equals(
            "3 Partien: 3 Siege, 0 Remis, 0 Niederlagen.") && week.better().startsWith("Für einen ehrlichen Vergleich") && week.worse().isEmpty());
        week = new Week();
        fill(week.now, 1000, 100, Motif.HANGING_PIECE, 20, Motif.ALLOWED_FORK, 80);
        fill(week.before, 500, 60, Motif.HANGING_PIECE, 60, Motif.ALLOWED_FORK, 0);
        check("what got better and worse", week.better().startsWith(Motif.HANGING_PIECE.label + " kommt seltener")
            && week.worse().startsWith(Motif.ALLOWED_FORK.label + " kommt öfter") && week.goal().equals(Recap.advice(Motif.ALLOWED_FORK))
            && week.numbers().startsWith("10 Fehler auf 100 Züge") && week.numbers().contains("davor waren es 12 Fehler"));
        week.theme = LearnPlan.Stage.TAKE;
        check("the goal is the plan's theme", week.goal().startsWith(LearnPlan.Stage.TAKE.title));
        week = new Week();
        fill(week.now, 1000, 100, Motif.HANGING_PIECE, 5, null, 0);
        fill(week.before, 1000, 112, Motif.HANGING_PIECE, 9, null, 0);
        check("a small difference is luck", week.better().contains("Zufall") && week.worse().startsWith("Nichts"));
        week = new Week();
        fill(week.now, 1000, 100, null, 0, null, 0);
        fill(week.before, 1000, 140, null, 0, null, 0);
        check("fewer mistakes in all", week.better().equals("Du machst insgesamt weniger Fehler.")
            && week.worse().equals("Nichts ist deutlich schlechter geworden."));
        week.before.mistakes = 60;
        check("more mistakes in all", week.worse().equals("Du machst insgesamt mehr Fehler.")
            && week.better().equals("Kein Fehler ist deutlich seltener geworden."));
        week.before.moves = 199;
        check("two hundred moves are needed", week.better().startsWith("Für einen ehrlichen Vergleich"));
    }

    private static void fill(Week.Span span, int moves, int mistakes, Motif one, int count, Motif two, int second) {
        span.games = 1;
        span.moves = moves;
        span.mistakes = mistakes;
        if (one != null) span.motifs.put(one, count);
        if (two != null && second > 0) span.motifs.put(two, second);
    }

    private static CoachGame ended(int number, boolean white, String result, long end, String opening) {
        CoachGame game = game(number, "2026.03.29", white, result, "e2e4 e7e5 g1f3");
        game.end = end;
        game.opening = opening;
        return game;
    }

    private static void habits() {
        TimeZone berlin = TimeZone.getTimeZone("Europe/Berlin");
        // 29 March 2026: at 1:00 UTC the clock in Berlin jumps from 2 to 3.
        long jump = 1774746000L;
        List<CoachGame> games = Arrays.asList(ended(1, true, "1-0", jump - 1, null), ended(2, true, "0-1", jump + 3 * 3600 - 1, null),
            ended(3, true, "1/2-1/2", jump + 3 * 3600, null), ended(4, true, "*", jump, null), ended(5, true, "0-1", 0, null));
        Habits habits = Habits.of(games, "Ich", berlin);
        check("the time of day with the clocks changed", habits.times.size() == 2 && habits.times.get(0).name.startsWith("Nachts")
            && habits.times.get(0).games == 2 && habits.times.get(0).wins == 1 && habits.times.get(0).losses == 1
            && habits.times.get(1).name.startsWith("Vormittags") && habits.times.get(1).draws == 1 && habits.untimed == 1);
        check("the opening by its moves", habits.openings.size() == 1 && habits.openings.get(0).games == 4
            && habits.openings.get(0).name.equals("Mit Weiß: Bauer e4, Bauer e5, Springer f3") && habits.openings.get(0).score() == 38);
        games = new ArrayList<>();
        for (int i = 0; i < 24; i++) games.add(ended(i, false, "0-1", 12 * 3600, "Sicilian Defense Open Variation"));
        for (int i = 0; i < 24; i++) games.add(ended(30 + i, false, i < 6 ? "0-1" : "1-0", 20 * 3600, "Queens Gambit Declined"));
        for (int i = 0; i < 3; i++) games.add(ended(60 + i, false, "1-0", 3600, "Caro Kann Defense Main Line"));
        habits = Habits.of(games, "Ich", TimeZone.getTimeZone("UTC"));
        check("the worst opening first", habits.openings.size() == 2 && habits.openings.get(0).name.equals("Mit Schwarz: Queens Gambit")
            && habits.openings.get(1).name.equals("Mit Schwarz: Sicilian Defense") && habits.openings.get(0).score() == 25
            && habits.openings.get(0).describe().equals("25 % der Punkte · 24 Partien (6 Siege, 0 Remis, 18 Niederlagen)"));
        check("the time of day that stands out", "Abends holst du am wenigsten Punkte (25 %), nachmittags am meisten (100 %)."
            .equals(habits.advice()));
        check("no advice from a few games", Habits.of(games.subList(0, 24), "Ich", berlin).advice() == null
            && Habits.of(games.subList(14, 38), "Ich", TimeZone.getTimeZone("UTC")).advice() == null);
    }

    private static void won() {
        List<CoachGame> games = new ArrayList<>();
        String[] results = {"0-1", "1/2-1/2", "1-0", "*", null};
        for (int i = 0; i < results.length; i++) {
            CoachGame game = game(i, "2026.12.05", true, results[i], "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5");
            game.plies.get(2).scoreBefore = 3f;
            game.plies.get(3).scoreBefore = 9f;
            game.plies.get(4).scoreBefore = 2.9f;
            games.add(game);
        }
        List<WonGames.Chance> chances = WonGames.of(games, "Ich");
        check("won games that were not won", chances.size() == 2 && chances.get(0).game == games.get(1)
            && chances.get(1).game == games.get(0) && chances.get(0).moveNumber == 2 && chances.get(0).ahead == 3f
            && chances.get(0).before.equals("e7e5") && chances.get(0).white && chances.get(0).advantage().equals("3 Bauern vorne"));
        CoachGame black = game(9, "2026.12.06", false, "1-0", "e2e4 e7e5");
        black.plies.get(1).scoreBefore = -98f;
        check("with Black", WonGames.of(Collections.singletonList(black), "Ich").get(0).advantage().equals("Matt war möglich"));
    }

    private static void progress() {
        long today = 20797;
        List<CoachGame> games = new ArrayList<>();
        // Three mistakes in the first game six weeks ago, one in each of this week's two.
        games.add(game(1, "2026.10.30", true, "1-0", "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5", "0 mistake 2", "2 mistake 2", "4 mistake 2"));
        games.add(game(2, "2026.12.10", true, "1-0", "e2e4 e7e5 g1f3", "0 mistake 2"));
        games.add(game(3, "2026.12.11", true, "1-0", "e2e4 e7e5 g1f3", "0 mistake 2"));
        games.add(game(4, "2026.09.17", true, "1-0", "e2e4"));
        games.add(game(5, "2026.12.12", true, "1-0", "e2e4"));
        Progress progress = Progress.of(games, "Ich", today);
        check("weeks from the first with games", progress.points.size() == 6 && progress.weeks() == 2
            && progress.points.get(5).span.games == 2 && progress.points.get(0).span.games == 1
            && progress.points.get(5).start == today - 6 && progress.points.get(5).label().equals("04.12."));
        check("the values", progress.points.get(0).mistakes() == 3f && progress.points.get(5).mistakes() == 1f
            && Float.isNaN(progress.points.get(2).mistakes()) && Float.isNaN(progress.points.get(2).accuracy()));
        check("three games prove nothing", progress.describe().equals("Noch kein klarer Unterschied: zuletzt 1,0 Fehler pro Partie, davor waren es 3,0."));
        Week.Span old = progress.points.get(0).span, now = progress.points.get(5).span;
        old.games = now.games = 20;
        old.moves = now.moves = 600;
        old.mistakes = 60;
        now.mistakes = 20;
        check("better", progress.describe().equals("Du machst weniger Fehler: zuletzt 1,0 Fehler pro Partie, davor waren es 3,0."));
        progress.points.get(0).span.mistakes = 2;
        check("worse", progress.describe().startsWith("Zuletzt waren es mehr Fehler"));
        progress.points.get(0).span.mistakes = 21;
        check("the same", progress.describe().startsWith("Noch kein klarer Unterschied"));
        check("one week is no curve", Progress.of(games.subList(1, 3), "Ich", today).describe().startsWith("Für eine Kurve"));
        check("twelve weeks are the most", Progress.of(Collections.singletonList(game(4, "2026.09.18", true, "1-0", "e2e4")), "Ich", today)
            .points.size() == 12 && Progress.of(games.subList(3, 4), "Ich", today).points.isEmpty());
    }

    private static void clocks() {
        check("time trouble", TimeStats.group(600, 60, 5) == TimeStats.TROUBLE && TimeStats.group(600, 61, 5) == TimeStats.CALM
            && TimeStats.group(60, 10, 5) == TimeStats.TROUBLE && TimeStats.group(60, 11, 5) == TimeStats.CALM);
        check("moves at once", TimeStats.group(600, 300, 3) == TimeStats.FAST && TimeStats.group(600, 300, 3.1f) == TimeStats.CALM
            && TimeStats.group(60, 50, 1.5f) == TimeStats.FAST && TimeStats.group(60, 50, 1.6f) == TimeStats.CALM);
        TimeStats stats = new TimeStats();
        check("no clock at all", stats.empty() && stats.rate(0) == 0f && stats.describe().equals("Für ein Fazit fehlen noch Partien."));
        stats.moves[TimeStats.CALM] = 100;
        stats.mistakes[TimeStats.CALM] = 10;
        stats.moves[TimeStats.TROUBLE] = stats.moves[TimeStats.FAST] = 20;
        stats.mistakes[TimeStats.TROUBLE] = 3;
        stats.mistakes[TimeStats.FAST] = 2;
        check("the clock costs you", stats.describe().contains("In Zeitnot: 3 Fehler in 20 Zügen (15 %)")
            && stats.describe().contains("Die Zeitnot kostet dich"));
        stats.mistakes[TimeStats.FAST] = 3;
        check("both do", stats.describe().contains("durch beides"));
        stats.mistakes[TimeStats.TROUBLE] = 2;
        check("too fast", stats.describe().contains("zu schnell"));
        stats.mistakes[TimeStats.FAST] = 2;
        check("neither does", stats.describe().contains("nicht dein Hauptproblem"));
        CoachGame game = game(1, null, true, "1-0", "g1f3 g8f6 f3g1 f6g8 g1f3 g8f6 f3g1 f6g8 g1f3 g8f6 b1c3 b8c6 c3b1",
            "10 blunder 3", "12 inaccuracy 1");
        game.baseSeconds = 600;
        game.incrementSeconds = 5;
        for (CoachPly ply : game.plies) ply.clock = 600 - ply.index;
        stats = new TimeStats();
        stats.add(game, true);
        check("the increment is time you had", stats.games == 1 && stats.moves[TimeStats.CALM] == 2 && stats.mistakes[TimeStats.CALM] == 1
            && stats.moves[TimeStats.FAST] == 0);
        game.plies.get(8).clock = -1;
        stats.add(game, true);
        check("a missing clock leaves its moves out", stats.games == 2 && stats.moves[TimeStats.CALM] == 3);
    }

    private static void badges() {
        check("the order of games", Badges.order(game(9, "2026.01.01", true, "1-0", "e2e4"))
            .compareTo(Badges.order(game(10, "2026.01.01", true, "1-0", "e2e4"))) < 0
            && Badges.order(game(9, "2026.01.02", true, "1-0", "e2e4"))
                .compareTo(Badges.order(game(10, "2026.01.01", true, "1-0", "e2e4"))) > 0
            && Badges.order(new CoachGame()).startsWith("|"));
        Badges.Badge badge = new Badges.Badge("x", "X", "# Dinge", 7, 3, 7, 30);
        check("steps", badge.level() == 2 && badge.need() == 30 && !badge.complete() && badge.describe().equals("30 Dinge")
            && badge.key(2).equals("x:2"));
        badge = new Badges.Badge("x", "X", "# Dinge", 30, 3, 7, 30);
        check("all steps", badge.level() == 3 && badge.need() == 30 && badge.complete());
        Map<String, Integer> have = new HashMap<>();
        for (Badges.Badge b : Badges.of(new ArrayList<>(), "Ich", 3, 4, 5).all) have.put(b.id, b.have);
        check("what you practised", have.get("streak") == 3 && have.get("solved") == 4 && have.get("guess") == 5);
    }

    private static void repertoire() {
        List<CoachGame> games = Arrays.asList(
            game(1, "2026.01.01", true, "1-0", "e2e4 e7e5 g1f3 b8c6 f1c4"),
            game(2, "2026.01.02", true, "1-0", "e2e4 c7c5 g1f3 d7d6 a2a3", "4 mistake 2 d2d4"),
            game(3, "2026.01.03", true, "1-0", "e2e4 e7e5 g1f3 b8c6 f1b5"),
            game(4, "2026.01.04", false, "1-0", "d2d4 d7d5"));
        Repertoire own = Repertoire.of(games, "Ich", true);
        check("your openings with White", own.games == 3 && !own.empty() && Repertoire.of(games, "Ich", false).games == 1
            && Repertoire.of(games, "Niemand", true).empty());
        String fen = Repertoire.after(FenReplay.START, "e2e4");
        check("your usual move", own.at(FenReplay.START).answer().equals("e2e4") && own.at(FenReplay.START).moves.get("e2e4") == 3);
        check("the answer that leads to a mistake comes first", "c7c5".equals(own.reply(fen)));
        own.at(Repertoire.after(fen, "c7c5")).visits++;
        check("then the other one", "e7e5".equals(own.reply(fen)));
        String wrong = Repertoire.after(Repertoire.after(Repertoire.after(fen, "c7c5"), "g1f3"), "d7d6");
        check("where it went wrong", own.at(wrong).wrong == 1 && own.at(wrong).answer().equals("d2d4") && own.at(wrong).fine("d2d4")
            && !own.at(wrong).fine("a2a3") && own.at(wrong).mistakes.containsKey("a2a3"));
        check("no answer in a position nobody had", own.reply("8/8/8/8/8/8/8/K6k b - - 0 1") == null);
        check("the counters do not make another position", Repertoire.key("8/8 w - - 0 1").equals(Repertoire.key("8/8 w - e3 7 40")));
    }

    private static void mates() {
        check("mate in one", Mates.inOne("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1").equals(Collections.singletonList("a1a8"))
            && Mates.inOne(FenReplay.START).isEmpty());
        String two = "7k/8/R7/1R6/8/8/8/K7 w - - 0 1";
        check("mate in two", Mates.inTwo(two, "b5b7") && !Mates.inTwo(two, "a1a2"));
        String after = Repertoire.after(two, "b5b7");
        String defence = Mates.defence(after);
        check("the defence is a move, and mate follows", San.legal(after).contains(defence.substring(0, 4))
            && !Mates.inOne(Repertoire.after(after, defence)).isEmpty());
    }

    private static void loose() {
        char[] board = BoardUtil.parseBoard("4k3/8/8/8/3N4/8/3R4/4K3 w - - 0 1");
        check("nothing can be taken", Loose.squares(board).isEmpty());
        // The pawn on d5 is worth less than the rook that could take it and is guarded; the one on a7 stands alone.
        board = BoardUtil.parseBoard("4k3/p7/4p3/3p4/8/3R4/8/R3K3 w - - 0 1");
        check("pawns count too, guarded ones do not", Loose.squares(board).equals(Collections.singletonList(BoardUtil.square("a7", 0))));
        board = BoardUtil.parseBoard("4k3/8/4p3/3Q4/4P3/8/8/4K3 b - - 0 1");
        check("a queen a pawn can take is in danger though guarded", Loose.squares(board).equals(
            Arrays.asList(BoardUtil.square("e6", 0), BoardUtil.square("d5", 0))));
    }

    private static final String QUIET = "g1f3 g8f6 b1c3 b8c6 e2e3 e7e6 f1e2 f8e7 e1h1 e8h8 d2d3 d7d6 c1d2 c8d7 a2a3 a7a6 h2h3 h7h6 a1b1 a8b8 b1a1";
    private static final String MATE = "e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7";

    private static void recaps() {
        CoachGame game = game(1, "2026.01.01", false, "0-1", "e2e4 e7e5 d1h5 b8c6 a2a3 g8f6 h5e5 c6e5", "0 mistake 2", "1 blunder 4", "6 blunder 9");
        game.plies.get(7).bestMove = "c6e5";
        game.plies.get(1).bestMove = "c7c5";
        Recap recap = Recap.of(game, "Ich");
        check("a recap with Black", recap.result.equals("Gewonnen") && recap.opponent.equals("Gegner1") && !recap.white
            && recap.good.equals("Bei Zug 4 hast du einen Fehler deines Gegners bestraft: Springer schlägt e5 war der beste Zug.")
            && recap.mistake().startsWith("Zug 1: Bauer e5 war ein Patzer. ") && recap.worst.index == 1);
        List<CoachPly> moments = Recap.moments(game, false);
        check("moments to guess", moments.size() == 2 && moments.get(0).index == 1 && moments.get(1).index == 7);
        game.plies.get(0).judgment = null;
        check("without a mistake", Recap.of(game(2, null, true, "*", QUIET), "Ich").result.equals("Beendet")
            && Recap.of(game(2, null, true, null, QUIET), "Ich").result.equals("Beendet")
            && Recap.of(game(2, null, true, "1/2-1/2", QUIET), "Ich").result.equals("Remis")
            && Recap.of(game(2, null, true, "0-1", QUIET), "Ich").result.equals("Verloren")
            && Recap.of(game(2, null, true, "1-0", QUIET), "Ich").good.equals("Du hast die ganze Partie ohne Fehler gespielt.")
            && Recap.of(game(2, null, true, "1-0", QUIET), "Ich").mistake().equals("Keiner. Stark!"));
        check("a late first mistake", Recap.of(game(2, null, true, "1-0", QUIET, "20 mistake 2"), "Ich").good
            .equals("Deine ersten 10 Züge waren ohne Fehler."));
        check("won by mate", Recap.of(game(2, null, true, "1-0", MATE, "0 mistake 2"), "Ich").good.equals("Du hast mit Matt gewonnen."));
        CoachGame reviewed = game(3, null, true, "1-0", "e2e4 e7e5", "0 mistake 2");
        reviewed.chesscomWhite = 80;
        check("half a review is none", !reviewed.chesscomReviewed());
        reviewed.chesscomBlack = 40;
        check("chess.com's accuracy is your side's", reviewed.chesscomReviewed() && Recap.of(reviewed, "Ich").accuracy == 80f
            && Recap.of(reviewed, "Ich").good.equals("Deine Genauigkeit war mit 80 % gut.") && Recap.accuracy(reviewed, false) == 40f);
        reviewed.chesscomWhite = 50;
        check("nothing else to praise", Recap.of(reviewed, "Ich").good.startsWith("Du hast dir die Partie"));
        reviewed.plies.get(0).bestMove = "e2e4";
        check("best moves counted", Recap.of(reviewed, "Ich").good.equals("1 von 1 Zügen waren genau der beste Zug."));
    }

    private static void goals() {
        List<CoachGame> games = new ArrayList<>();
        for (int i = 0; i < 3; i++) games.add(game(i, "2026.01.01", true, "1-0", QUIET));
        games.add(game(3, "2026.01.02", true, "0-1", QUIET, "2 blunder 5"));
        games.add(game(4, "2026.01.03", true, "1-0", MATE));
        games.add(game(5, "2026.01.04", false, "1-0", MATE));
        games.add(game(6, "2026.01.05", true, "1-0", QUIET));
        // Behind with White; the opponent's own trouble does not count.
        games.get(0).plies.get(6).scoreBefore = -3f;
        games.get(1).plies.get(6).scoreBefore = 3f;
        // The queen is lost by a move of yours, but not when queens are traded.
        CoachPly slip = games.get(3).plies.get(2);
        slip.lineAfter.add("e7e6");
        for (CoachGame game : games) {
            game.chesscomWhite = 85;
            game.chesscomBlack = 10;
        }
        Map<String, Integer> have = new HashMap<>();
        for (Badges.Badge badge : Badges.of(games, "Ich", 0, 0, 0).all) have.put(badge.id, badge.have);
        check("goals count your games", have.get("clean") == 3 && have.get("queen") == 5 && have.get("mate") == 1
            && have.get("comeback") == 1 && have.get("sharp") == 5);
        CoachGame lost = game(7, "2026.01.06", true, "0-1", "e2e4 e7e5 d1h5 b8c6 h5e5 c6e5 a2a3 a7a6 a3a4 a6a5 b2b3 b7b6 c2c3 c7c6 d2d3 d7d6 "
            + "f2f3 f7f6 g2g3 g7g6 h2h3 h7h6", "4 blunder 9");
        lost.plies.get(4).lineAfter.add("c6e5");
        games.add(lost);
        games.add(game(8, "2026.01.07", true, "1-0", QUIET));
        for (Badges.Badge badge : Badges.of(games, "Ich", 0, 0, 0).all) have.put(badge.id, badge.have);
        check("a lost queen ends the row", have.get("queen") == 5 && have.get("clean") == 3);
    }

    private static void threats() {
        CoachGame game = game(1, "2026.01.01", false, "1-0", "e2e4 b7b6 b1c3 b6b5", "3 mistake 2 c8b7");
        game.plies.get(3).lineAfter.addAll(Arrays.asList("f1b5", "c8b7"));
        List<Puzzle> threats = Threats.of(Collections.singletonList(game), "Ich");
        Puzzle threat = threats.get(0);
        check("a threat to see", threats.size() == 1 && threat.whiteToMove && !threat.yourWhite() && threat.opponent.equals("Gegner1")
            && threat.alternatives.equals(Collections.singletonList("c3b5")) && threat.key.equals("live/1#3!")
            && threat.explanation.startsWith("Dein Gegner spielt Läufer schlägt b5 und gewinnt den Bauern auf b5.")
            && threat.explanation.endsWith(" Mit Läufer b7 hättest du besser gestanden."));
        game.plies.get(3).bestMove = null;
        check("without a better move", !Threats.of(Collections.singletonList(game), "Ich").get(0).explanation.contains("hättest"));
        game.plies.get(3).lineAfter.set(0, "a1a8");
        check("an answer that cannot be played is no puzzle", Threats.of(Collections.singletonList(game), "Ich").isEmpty());
        game.plies.get(3).lineAfter.set(0, "x");
        check("nor a damaged one", Threats.of(Collections.singletonList(game), "Ich").isEmpty());
        game = game(1, "2026.01.01", true, "0-1", "f2f3 e7e5 g2g4 d8h4", "2 blunder 98");
        game.plies.get(2).lineAfter.add("d8h4");
        check("a mate against you", Threats.of(Collections.singletonList(game), "Ich").get(0).explanation
            .startsWith("Dein Gegner spielt Dame h4, und du bist matt."));

        game = game(1, "2026.01.01", true, "1-0", MATE);
        game.plies.get(6).scoreBefore = 98;
        game.plies.get(6).bestMove = "h5f7";
        check("a mate you found is no puzzle", Mates.of(Collections.singletonList(game), "Ich").isEmpty());
        game = game(1, "2026.01.01", true, "1-0", MATE.replace("h5f7", "a2a3"), "6 blunder 0 h5f7");
        game.plies.get(6).scoreBefore = 98;
        List<Puzzle> mates = Mates.of(Collections.singletonList(game), "Ich");
        check("a mate you missed", mates.size() == 1 && mates.get(0).mate == 1 && mates.get(0).judgment.equals("blunder")
            && mates.get(0).opponent.equals("Gegner1") && mates.get(0).setupUci.equals("g8f6")
            && mates.get(0).explanation.startsWith("Dame schlägt f7 ist matt."));
        CoachGame same = game(2, "2026.01.02", true, "1-0", MATE.replace("h5f7", "a2a3"), "6 blunder 0 h5f7");
        same.plies.get(6).scoreBefore = 98;
        check("the same mate once", Mates.of(Arrays.asList(game, same), "Ich").size() == 1);
        game.plies.get(6).bestMove = null;
        check("a mate in one needs no engine move", Mates.of(Collections.singletonList(game), "Ich").get(0).solutionUci.equals("h5f7"));
    }

    private static void openings() {
        List<CoachGame> games = Arrays.asList(game(1, "2026.01.01", true, "1-0", QUIET, "0 mistake 2 d2d4", "20 mistake 5"),
            game(2, "2026.01.02", true, "0-1", QUIET.replace("a1b1", "f3h2"), "4 mistake 4 d2d4"),
            game(3, "2026.01.03", true, "1-0", MATE), game(4, "2026.01.03", true, "1-0", MATE), game(5, "2026.01.03", true, "1-0", MATE));
        List<PatternMiner.OpeningStat> found = PatternMiner.mine(games, "Ich").openings;
        check("openings by eight half-moves, the worst first", found.size() == 2 && found.get(0).games == 2 && found.get(0).mistakes == 2
            && found.get(0).averageLoss == 3f && found.get(0).moves.equals("1. Nf3 Nf6 2. Nc3 Nc6 3. e3 e6 4. Be2 Be7")
            && found.get(1).games == 3 && found.get(1).averageLoss == 0f);
        check("the time control", timeClass(120, 1) == Repeated.BULLET && timeClass(120, 2) == Repeated.BLITZ
            && timeClass(599, 0) == Repeated.BLITZ && timeClass(600, 0) == Repeated.RAPID && timeClass(0, 0) == 0);
    }

    private static int timeClass(int base, int increment) {
        CoachGame game = new CoachGame();
        game.baseSeconds = base;
        game.incrementSeconds = increment;
        return Repeated.timeClass(game);
    }

    private static void loosePieces() {
        // The knight on b5 stands alone and the pawn on c6 takes it.
        CoachGame game = game(1, "2026.01.01", true, "1-0", "b1c3 c7c6 c3b5 c6b5", "2 blunder 3");
        game.plies.get(2).lineAfter.addAll(Arrays.asList("c6b5", "a2a3"));
        List<Loose.Task> tasks = Loose.of(Collections.singletonList(game), "Ich", 5, new Random(1));
        check("a slip comes as its own position", tasks.size() == 1 && tasks.get(0).opponent.equals("Gegner1") && tasks.get(0).white
            && tasks.get(0).squares.contains(BoardUtil.square("b5", 0)) && Loose.danger(tasks.get(0)).contains("Deine Figur in Gefahr: Springer b5"));
        CoachGame quiet = game(2, "2026.01.01", false, "1-0", QUIET.substring(0, 59) + " d7d5");
        tasks = Loose.of(Arrays.asList(quiet, game(3, "2026.01.01", false, "1-0", QUIET)), "Ich", 1, new Random(1));
        check("a quiet game gives a position with nothing to take", tasks.size() == 1 && tasks.get(0).squares.isEmpty()
            && !tasks.get(0).white && Loose.danger(tasks.get(0)).startsWith("Hier kann keiner"));
        Loose.Task task = new Loose.Task();
        task.white = true;
        task.fen = "4k3/3b4/8/1N6/8/6r1/7P/R3K3 w - - 0 1";
        task.squares = Loose.squares(BoardUtil.parseBoard(task.fen));
        check("yours and the other's", task.squares.size() == 2 && Loose.danger(task).equals("Deine Figur in Gefahr: Springer b5, "
            + "geschlagen von Läufer d7 (ungedeckt). Das kannst du holen: Turm g3, geschlagen von Bauer h2 (ungedeckt)."));
    }

    private static void endgames() {
        boolean fits = true;
        Random random = new Random(3);
        for (int i = 0; i < 400; i++) {
            Endgames kind = Endgames.values()[i % Endgames.values().length];
            WonGames.Chance chance = kind.chance(random);
            char[] board = BoardUtil.parseBoard(chance.fen);
            fits &= chance.white && chance.endgame == kind && !Exchange.check(board, false) && !San.legal(chance.fen).isEmpty();
            int king = Exchange.king(board, false), pieces = 0;
            for (int square = 0; square < 64; square++) {
                if (board[square] == '.' || square == king) continue;
                pieces++;
                boolean near = Math.abs(square / 8 - king / 8) < 2 && Math.abs(square % 8 - king % 8) < 2;
                fits &= !near || Character.toLowerCase(board[square]) == 'p';
            }
            if (kind.ordinal() < 3) fits &= king / 8 >= 2 && king / 8 <= 5 && king % 8 >= 2 && king % 8 <= 5 && pieces == (kind.ordinal() == 0 ? 3 : 2);
        }
        check("endgames begin fairly", fits);
    }

    private static void limits() {
        Kept kept = new Kept();
        kept.put(new Kept.Position("a#1", "", "A", ""));
        kept.put(new Kept.Position("a#1", "", "B", ""));
        Kept other = new Kept();
        other.put(new Kept.Position("a#1", "", "C", ""));
        kept.add(other);
        check("the first mark is one like the others", kept.positions.size() == 1 && kept.get("a#1").title.equals("B")
            && kept.remove("a#1") && kept.positions.isEmpty());
        check("a black pawn that takes on the last row", wins("K7/8/8/8/8/8/2p5/3R3k b - - 0 1", "d1") == 13);
        check("a taker of the same value", wins("4k3/8/8/3q4/8/8/8/3QK3 w - - 0 1", "d5") == 9
            && wins("8/8/8/8/8/8/3r4/k2K4 w - - 0 1", "d2") == 5);
        check("a king on a8 is found", Exchange.check(BoardUtil.parseBoard("k7/8/8/8/8/8/8/R3K3 b - - 0 1"), false));
        check("a short position", FenReplay.fens("8/8/8/8/8/8/8/K6k", Arrays.asList("a1a2")).get(0).equals("8/8/8/8/8/8/8/K6k w - - 0 1")
            && FenReplay.fens("8/8/8/8/8/8/8/K6k b - - 9 40", Arrays.asList("h1h2", "a1a2")).get(1).equals("8/8/8/8/8/8/7k/K7 w - - 10 41"));
        check("castling rights go with their rooks", FenReplay.fens("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1", Arrays.asList("a1a8", "h8h1", "e1e2"))
            .get(2).contains(" w - - "));
        check("a pawn or a capture starts the count again", FenReplay.fens("4k3/8/8/8/8/8/P7/K7 w - - 7 9", Arrays.asList("a2a3", "e8e7"))
            .get(1).endsWith(" 0 9"));
        check("a move that is not there ends it", FenReplay.fens(null, Arrays.asList("e2e4", null, "g1f3")).size() == 2
            && FenReplay.fens(null, Arrays.asList("e2", "g1f3")).size() == 1 && FenReplay.fens(null, Arrays.asList("z2z4", "g1f3")).size() == 1);
        check("a base time alone", Arrays.equals(PgnMoves.timeControl("600"), new int[]{600, 0})
            && Arrays.equals(PgnMoves.timeControl("x"), new int[2]) && Arrays.equals(PgnMoves.timeControl(null), new int[2]));
        check("numbers in words", Texts.number(3).equals("drei") && Texts.number(99).equals("99"));
        check("threefold is told from stalemate", threefold().contains("zum dritten Mal"));
    }

    private static String threefold() {
        CoachGame game = game(1, null, true, "1/2-1/2", "g1f3 g8f6 f3g1 f6g8 g1f3 g8f6 f3g1 f6g8");
        for (CoachPly ply : game.plies) ply.scoreBefore = ply.scoreAfter = -5;
        CoachPly last = game.plies.get(7);
        last.scoreAfter = 0;
        last.judgment = "blunder";
        last.bestMove = "e7e5";
        return Explainer.explain(last);
    }

    /** Games of random legal moves with made-up verdicts: nothing may throw, and no text may have a hole in it. */
    private static void games() {
        Random random = new Random(20261223);
        List<CoachGame> games = new ArrayList<>();
        int texts = 0;
        StringBuilder bad = new StringBuilder();
        for (int number = 0; number < 16; number++) {
            StringBuilder moves = new StringBuilder();
            String fen = FenReplay.START;
            int length = number < 5 ? number + 1 : 10 + random.nextInt(60);
            for (int i = 0; i < length; i++) {
                String move = move(fen, random);
                if (move == null) break;
                moves.append(i == 0 ? "" : " ").append(move);
                fen = Repertoire.after(fen, move);
            }
            CoachGame game = game(number, number % 7 == 0 ? null : "2026.12." + (10 + number % 20), number % 2 == 0,
                new String[]{"1-0", "0-1", "1/2-1/2", "*", null}[number % 5], moves.toString());
            if (number % 9 == 0) game.white = game.black = "Ich";
            if (number % 11 == 0) game.black = null;
            if (number % 13 == 0) game.link = null;
            float score = 0.2f;
            for (CoachPly ply : game.plies) {
                ply.scoreBefore = score;
                int kind = random.nextInt(12);
                score = kind == 0 ? 98 - random.nextInt(5) : kind == 1 ? random.nextInt(5) - 98 : (float) random.nextGaussian() * 4;
                ply.scoreAfter = score;
                ply.judgment = ply.loss() >= 3 ? "blunder" : ply.loss() >= 2 ? "mistake" : ply.loss() >= 1 ? "inaccuracy" : null;
                ply.bestMove = random.nextInt(9) == 0 ? null : move(ply.fenBefore, random);
                String next = Repertoire.after(ply.fenBefore, ply.uci);
                for (int i = random.nextInt(8); i > 0; i--) {
                    String move = move(next, random);
                    if (move == null) break;
                    ply.lineAfter.add(move);
                    next = Repertoire.after(next, move);
                }
            }
            games.add(game);
            for (CoachPly ply : game.plies) {
                List<String> said = new ArrayList<>(Arrays.asList(Explainer.comment(ply, true), Explainer.comment(ply, false),
                    Explainer.bubble(ply, true), Explainer.bubble(ply, false), Explainer.brief(Explainer.explain(ply)),
                    Texts.move(ply.fenBefore, ply.uci)));
                if (ply.bestMove != null) for (int step = 1; step <= Hints.STEPS; step++) said.add(Hints.of(ply.fenBefore, ply.bestMove, step, step == 1));
                for (String text : said) {
                    texts++;
                    if (text != null && (text.trim().isEmpty() || text.contains("null") || text.contains("  ") || text.contains(" ."))) {
                        bad.append(text).append(" at ").append(ply.fenBefore).append(' ').append(ply.uci).append('\n');
                    }
                }
            }
            if (!moves.toString().equals(String.join(" ", San.uci(FenReplay.START, PgnMoves.sans(Pgn.of(game)))))) bad.append(moves).append('\n');
        }
        System.out.print(bad);
        check("random games are explained without a hole", texts > 3000 && bad.length() == 0);
        for (int level = Choice.EASY; level <= Choice.HARD; level++) {
            PatternMiner.Options options = new PatternMiner.Options();
            options.level = level;
            Set<String> positions = new HashSet<>();
            List<Puzzle> puzzles = PatternMiner.mine(games, "Ich", options).puzzles;
            for (Puzzle puzzle : puzzles) positions.add(Repertoire.key(puzzle.fen));
            check("no position twice", puzzles.size() > 20 && positions.size() == puzzles.size());
        }
        for (Puzzle threat : Threats.of(games, "Ich")) {
            if (!San.legal(threat.fen).contains(threat.solutionUci.substring(0, 4))) bad.append(threat.fen);
        }
        for (String user : new String[]{"Ich", "niemand", ""}) {
            Mates.of(games, user);
            Badges.of(games, user, 0, 0, 0);
            Loose.of(games, user, 10, random);
            for (CoachGame game : games) Recap.of(game, user);
        }
        check("threats can be played", bad.length() == 0);
    }

    private static String move(String fen, Random random) {
        List<String> moves = San.legal(fen);
        if (moves.isEmpty()) return null;
        String move = moves.get(random.nextInt(moves.size()));
        int from = BoardUtil.square(move, 0), to = BoardUtil.square(move, 2);
        return Character.toLowerCase(BoardUtil.parseBoard(fen)[from]) == 'p' && (to < 8 || to > 55) ? move + "qrbn".charAt(random.nextInt(4)) : move;
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok    " : "FAIL  ") + name);
        if (!ok) failures++;
    }

    private static void rates() {
        check("a big change counts", Rates.change(60, 500, 80, 1000, Rates.ONE) == 1 && Rates.change(20, 500, 80, 1000, Rates.ONE) == -1);
        check("a small one is luck", Rates.change(5, 100, 80, 1000, Rates.ONE) == 0 && Rates.change(2, 100, 80, 1000, Rates.MANY) == 0);
        check("nothing to compare", Rates.change(1, 0, 5, 100, 2) == 0 && Rates.change(0, 100, 0, 100, 2) == 0);
        // The old trend compared bare counts: 10 of the last 10 games against 200 of all the others said "falling".
        check("the trend is per move", Texts.trend(30, 300, 200, 6000).equals("wird öfter") && Texts.trend(10, 300, 200, 6000).isEmpty()
            && Texts.trend(5, 1000, 200, 6000).equals("wird seltener") && Texts.trend(0, 0, 0, 0).isEmpty());
        check("points per game", Rates.points(0.8, 50, 0.3, 50, Rates.MANY) == 1 && Rates.points(0.55, 50, 0.5, 50, Rates.ONE) == 0);
    }

    private static void families() {
        for (Motif motif : Motif.values()) if (Family.of(motif) == null) check("a family for " + motif, false);
        PatternMiner.Report report = new PatternMiner.Report();
        Motif[] motifs = {Motif.POSITIONAL, Motif.HANGING_PIECE, Motif.ALLOWED_FORK, Motif.ALLOWED_PIN};
        int[] counts = {50, 4, 3, 2};
        for (int i = 0; i < motifs.length; i++) {
            PatternMiner.Pattern pattern = new PatternMiner.Pattern();
            pattern.motif = motifs[i];
            pattern.count = counts[i];
            report.patterns.add(pattern);
        }
        List<Family.Group> groups = Family.of(report);
        check("four kinds, the rest last", groups.size() == 3 && groups.get(0).family == Family.THREAT && groups.get(0).count == 5
            && groups.get(1).family == Family.LOST && groups.get(2).family == Family.OTHER);
    }

    private static Puzzle position(String fen, String solution) {
        Puzzle puzzle = new Puzzle();
        puzzle.fen = fen;
        puzzle.solutionUci = solution;
        return puzzle;
    }

    private static void thinking() {
        check("something to win", Think.of(position("4k3/8/8/3r4/8/8/8/3RK3 w - - 0 1", "d1d5")).contains(Think.Kind.WIN));
        // The knight on f3 is attacked by the pawn, and nothing can be won.
        java.util.Set<Think.Kind> save = Think.of(position("4k3/pp6/8/8/6p1/5N2/PP6/4K3 w - - 0 1", "f3d4"));
        check("something to save", save.contains(Think.Kind.SAVE) && !save.contains(Think.Kind.WIN));
        java.util.Set<Think.Kind> calm = Think.of(position("4k3/pp6/8/8/8/5N2/PP6/4K3 w - - 0 1", "f3e5"));
        check("nothing going on", calm.equals(java.util.EnumSet.of(Think.Kind.CALM)));
        check("the answer", Think.reply(calm, Think.Kind.CALM).startsWith("Gut erkannt") && Think.reply(calm, Think.Kind.WIN)
            .equals(Think.Kind.CALM.told));
        check("a safe move", Think.safe("4k3/pp6/8/8/6p1/5N2/PP6/4K3 w - - 0 1", "f3d4") && !Think.safe("4k3/pp6/8/8/6p1/5N2/PP6/4K3 w - - 0 1", "a2a3"));
    }

    private static void calm() {
        CoachGame game = game(1, "2026.01.01", true, "1-0", QUIET);
        for (CoachPly ply : game.plies) ply.bestMove = ply.uci;
        List<Puzzle> calm = Calm.of(Arrays.asList(game, game(2, "2026.01.02", true, "1-0", "e2e4 e7e5")), "Ich", new Random(1));
        check("a quiet position", calm.size() == 1 && calm.get(0).calm && calm.get(0).key.endsWith("~") && calm.get(0).playedUci == null
            && calm.get(0).explanation.startsWith("Hier war nichts") && Think.of(calm.get(0)).contains(Think.Kind.CALM));
        List<Puzzle> puzzles = new ArrayList<>();
        for (int i = 0; i < 7; i++) puzzles.add(puzzle("p" + i, null, 1, 0, 1, null));
        check("one after three", Calm.mix(puzzles, Arrays.asList(calm.get(0), calm.get(0), calm.get(0)), new Random(1)).size() == 9
            && Calm.mix(puzzles.subList(0, 2), calm, new Random(1)).size() == 2 && Calm.mix(puzzles, new ArrayList<>(), new Random(1)).size() == 7);
        CoachPly ply = game.plies.get(12);
        ply.scoreBefore = 6;
        check("not when it is decided", !Calm.quiet(game, ply));
        ply.scoreBefore = 0;
        game.plies.get(11).judgment = "blunder";
        check("nor right after a slip", !Calm.quiet(game, ply));
    }

    private static void easy() {
        List<Puzzle> puzzles = Easy.of(Arrays.asList(
            new String[]{"1", "6k1/5ppp/8/8/8/8/5PPP/R5K1 b - - 0 1", "h7h5 a1a8", "500"},
            new String[]{"2", "4k3/p7/8/3r4/8/8/8/3RK3 b - - 0 1", "a7a6 d1d5", "600"},
            new String[]{"3", "4k3/p7/8/8/8/8/8/3RK3 b - - 0 1", "a7a6 d1d5", "600"},
            new String[]{"4", "4k3/p7/8/8/8/8/8/3RK3 b - - 0 1", "a7a6 d1h5", "600"},
            new String[]{"5", "4k3/p7/8/8/8/8/8/3RK3 b - - 0 1", "a7a6", "600"}));
        check("what the coach can explain", puzzles.size() >= 1 && puzzles.get(puzzles.size() - 1).key.equals("lichess#2")
            && puzzles.get(puzzles.size() - 1).motif == Motif.MISSED_CAPTURE && LearnPlan.Stage.TAKE.trains(puzzles.get(puzzles.size() - 1)));
        puzzles = Easy.of(Collections.singletonList(new String[]{"9", "6k1/p4ppp/8/8/8/8/5PPP/R5K1 b - - 0 1", "a7a6 a1a6", "500"}));
        check("a pawn alone is too little", puzzles.isEmpty());
        puzzles = Easy.of(Collections.singletonList(new String[]{"9", "7k/p4ppp/8/8/8/8/5PPP/3R2K1 b - - 0 1", "a7a6 d1d8", "500"}));
        check("a mate in one", puzzles.size() == 1 && puzzles.get(0).mate == 1 && puzzles.get(0).extra && LearnPlan.Stage.MATE.trains(puzzles.get(0))
            && puzzles.get(0).explanation.contains("matt"));
    }

    private static void playing() {
        List<CoachGame> games = new ArrayList<>();
        long now = 1767000000L;
        for (int i = 0; i < 3; i++) games.add(ended(i, true, "0-1", now - 600 * (3 - i), null));
        check("a break after a bad run", PlayAdvice.of(games, "Ich", now).startsWith("Drei Niederlagen") && PlayAdvice.of(games, "Ich", now + 20000) == null
            && PlayAdvice.of(games.subList(0, 2), "Ich", now) == null && PlayAdvice.of(new ArrayList<>(), "Ich", now) == null);
        games.add(ended(9, true, "1-0", now - 60, null));
        check("a win ends it", PlayAdvice.of(games, "Ich", now) == null);
    }
}
