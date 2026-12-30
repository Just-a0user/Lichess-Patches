package app.noam.extension.chesscom.patternmemory;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import app.noam.extension.chesscom.lichesspuzzle.San;

/** The logic behind lessons, film, replays, rivals, the weak opponent and the squares. Run like {@link PatternMemoryCheck}. */
public final class NewPagesCheck {
    private static int failures;

    public static void main(String[] args) {
        lessons(args.length > 0);
        weak();
        film();
        replays();
        rivals();
        squares();
        daily();
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static void check(String what, boolean ok) {
        if (ok) return;
        failures++;
        System.out.println("FAILED " + what);
    }

    /** With an argument it prints every position, for Stockfish to look at. */
    private static void lessons(boolean print) {
        for (LearnPlan.Stage stage : LearnPlan.Stage.values()) {
            List<Lessons.Example> examples = Lessons.of(stage);
            check(stage + " has three examples", examples != null && examples.size() == 3);
            for (int e = 0; e < examples.size(); e++) {
                Lessons.Example example = examples.get(e);
                String name = stage + " " + (e + 1), fen = example.fen;
                check(name + " ends with your move", example.steps.size() % 2 == 1);
                check(name + " asks", e == 0 ? example.yours > example.steps.size() - 1 : example.asks(example.steps.size() - 1));
                for (int s = 0; s < example.steps.size(); s++) {
                    Lessons.Step step = example.steps.get(s);
                    List<String> legal = San.legal(fen);
                    check(name + ": " + step.uci + " is legal in " + fen, legal.contains(step.uci) || legal.contains(step.uci.substring(0, 4)));
                    for (String move : step.also) check(name + ": " + move + " is legal in " + fen, legal.contains(move));
                    if (print) System.out.println("L|" + name + "|" + s + "|" + fen + "|" + step.uci + "|" + String.join(",", step.also));
                    fen = Repertoire.after(fen, step.uci);
                    if (fen == null) break;
                    if (step.text.startsWith("Matt")) check(name + " is mate", San.checkmate(fen));
                }
            }
        }
    }

    private static void weak() {
        Random random = new Random(1);
        int[] white = new int[4], black = new int[4];
        for (int i = 0; i < 6000; i++) {
            white[WeakPlay.pick(new float[]{1, 0.5f, -0.5f, -8}, 4, true, random)]++;
            black[WeakPlay.pick(new float[]{-1, -0.5f, 0.5f, 8}, 4, false, random)]++;
        }
        for (int[] counts : Arrays.asList(white, black)) {
            check("the best move most often, " + Arrays.toString(counts), counts[0] > counts[1] && counts[1] > counts[2] && counts[2] > 300);
            check("a queen is hardly ever given away, " + Arrays.toString(counts), counts[3] < 30);
        }
        check("one line", WeakPlay.pick(new float[]{3}, 1, true, random) == 0);
        check("no lines", WeakPlay.pick(null, 0, true, random) == 0);
        for (int i = 0; i < 200; i++) check("no value, no move", WeakPlay.pick(new float[]{1, Float.NaN}, 2, true, random) == 0);
    }

    /** A game of 20 half-moves; White hangs something at move 5 and at move 9. */
    private static CoachGame game(int n, String opponent, String result) {
        CoachGame game = new CoachGame();
        game.white = "Me";
        game.black = opponent;
        game.result = result;
        game.date = "2026.12." + (10 + n);
        game.link = "https://www.chess.com/game/live/" + (7000 + n);
        List<String> moves = Arrays.asList(("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 b1c3 f8c5 f3e5 c6e5 d2d4 c5d4 d1d4 d7d6 c4b3 e8g8 d4d6 c7d6 c1g5 h7h6").split(" "));
        List<String> fens = FenReplay.fens(null, moves);
        for (int i = 0; i < moves.size(); i++) {
            CoachPly ply = new CoachPly();
            ply.index = i;
            ply.uci = moves.get(i);
            ply.white = i % 2 == 0;
            ply.fenBefore = fens.get(i);
            ply.scoreBefore = i <= 8 ? 0.3f : i <= 16 ? 0.2f : -8f;
            ply.scoreAfter = i < 8 ? 0.3f : i < 16 ? 0.2f : -8f;
            ply.bestMove = ply.uci;
            game.plies.add(ply);
        }
        CoachPly small = game.plies.get(8), big = game.plies.get(16);
        small.judgment = "inaccuracy";
        small.bestMove = "e1g1";
        small.scoreAfter = -0.8f;
        small.lineAfter.addAll(Arrays.asList("c6e5"));
        big.judgment = "blunder";
        big.bestMove = "d4d1";
        big.lineAfter.addAll(Arrays.asList("c7d6"));
        return game.connect();
    }

    private static void film() {
        CoachGame game = game(1, "Anna", "0-1");
        List<Film.Scene> scenes = Film.of(game, true);
        check("scenes, " + scenes.size(), scenes.size() >= 3);
        int at = 0;
        for (Film.Scene scene : scenes) {
            check("no gap at " + scene.from, scene.from == at);
            check("words", !scene.text.trim().isEmpty() && !scene.text.contains("null"));
            if (scene.stop != null) check("stops before the move", scene.stop.index == scene.to && scene.stop.white);
            long pace = Film.pace(scene, 1f);
            check("pace " + pace, scene.from == scene.to || pace >= 320 && pace <= 900);
            at = scene.stop == null ? scene.to : scene.to + 1;
        }
        check("to the end", at == game.plies.size());
        check("starts with the opponent: " + scenes.get(0).text, scenes.get(0).text.startsWith("Deine Partie gegen Anna. Du hast Weiß."));
        Film.Scene last = scenes.get(scenes.size() - 1);
        check("the result: " + last.text, last.text.contains("Nach 10 Zügen ist Schluss. Diesmal hast du verloren. Nimm das mit: ") && last.stop == null);
        CoachGame quiet = game(2, "Ben", "1-0");
        for (CoachPly ply : quiet.plies) ply.judgment = null;
        scenes = Film.of(quiet, true);
        check("a game without mistakes", scenes.get(scenes.size() - 1).text.contains("Du hast gewonnen."));
    }

    private static void replays() {
        CoachGame game = game(1, "Anna", "0-1"), newer = game(2, "Ben", "0-1");
        List<WonGames.Chance> found = Replays.of(Arrays.asList(game, newer), "me");
        check("one per game, the newest first", found.size() == 2 && found.get(0).game == newer);
        check("the costliest", found.get(0).played.index == 16 && found.get(0).fen.equals(newer.plies.get(16).fenBefore));
        check("with the move before", "e8g8".equals(found.get(0).before) && found.get(0).again && found.get(0).white);
        game.plies.get(16).scoreBefore = -5;
        check("not from a lost position", Replays.turning(game, true).index == 8);
        check("nothing of Black's", Replays.turning(game, false) == null);
        check("better", Replays.verdict(0, -6).contains("etwa gleich. Das ist besser"));
        check("worse", Replays.verdict(-9, -6).contains("auf Verlust. In der Partie"));
        check("held", Replays.verdict(0, 0.5f).endsWith("etwa gleich. Du hast die Stellung gehalten."));
        check("the same", Replays.verdict(-6, -6).contains("etwa wie in der Partie"));
    }

    private static void rivals() {
        List<Rivals.Rival> found = Rivals.of(Arrays.asList(game(1, "Anna", "0-1"), game(2, "anna", "1-0"), game(3, "Ben", "0-1")), "me");
        check("only who came back", found.size() == 1);
        Rivals.Rival anna = found.get(0);
        check("the results: " + anna.results(), anna.results().equals("2 Partien: 1 Sieg, 0 Remis, 1 Niederlage"));
        check("the newest first", anna.games.get(0).date.endsWith("12"));
        check("what cost most: " + anna.advice(), anna.worst() != null && anna.advice().contains("nur ein Hinweis"));
        check("puzzles", !Rivals.puzzles(anna, "me").isEmpty());
        check("nobody", Rivals.of(Arrays.asList(game(1, "Anna", "0-1"), game(2, "Anna", "0-1")), "someone").isEmpty());
    }

    private static void squares() {
        SquareDrill drill = new SquareDrill(new Random(3));
        int old = -1;
        for (int i = 0; i < SquareDrill.ROUND; i++) {
            int square = drill.next(i * 2000L);
            check("another square", square != old && square >= 0 && square < 64);
            old = square;
            if (i == 0) check("missed", !drill.tap((square + 1) % 64, 500));
            check("found", drill.tap(square, i * 2000L + 1500));
        }
        check("over", drill.next(0) == -1);
        check("the result: " + drill.result(), drill.result().equals("19 von 20 auf Anhieb, 1,5 Sekunden pro Feld"));
        check("a first best", drill.beats(0) && drill.beats(2) && !drill.beats(1));
    }

    private static Puzzle puzzle(String key) {
        Puzzle puzzle = new Puzzle();
        puzzle.key = key;
        puzzle.fen = FenReplay.START;
        puzzle.whiteToMove = true;
        return puzzle;
    }

    private static void daily() {
        Daily daily = Daily.decode("");
        check("nothing yet", daily.today(100) == null && !daily.answered("a", 100));
        daily.fill(Arrays.asList(puzzle("a"), puzzle("b"), puzzle("c")), 100);
        daily = Daily.decode(daily.encode());
        check("one a day", daily.today(100).key.equals("a") && daily.today(101).key.equals("b") && daily.today(103).key.equals("a"));
        check("the position", daily.today(100).fen.equals(FenReplay.START) && daily.today(100).white);
        check("another puzzle", !daily.answered("b", 100) && !daily.solved(100));
        check("solved", daily.answered("a", 100) && daily.solved(100) && !daily.solved(101));
        daily.fill(Arrays.asList(puzzle("c"), puzzle("b"), puzzle("d")), 101);
        check("today's stays", daily.today(101).key.equals("b") && daily.today(102).key.equals("c") && daily.today(103).key.equals("d"));
        check("broken text", Daily.decode("x\ty").today(1) == null);
    }
}
