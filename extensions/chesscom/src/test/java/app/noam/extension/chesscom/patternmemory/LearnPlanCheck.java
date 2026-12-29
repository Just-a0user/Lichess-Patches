package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

/** Checks the stages of the learning plan without a device. */
public final class LearnPlanCheck {
    private static boolean failed;

    public static void main(String[] args) {
        String italian = "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 e1g1 g8f6 d2d3 d7d6 c1g5 h7h6 g5h4 e8g8 b1c3 c8g4 h2h3 g4h5 a2a3 a7a6";
        String waiting = "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 h1g1 g8f6 d2d3 d7d6 c1g5 h7h6 g5h4 e8g8 b1c3 c8g4 h2h3 g4h5 a2a3 a7a6";

        CoachGame castled = game(1, true, "1-0", italian), stayed = game(2, true, "1-0", waiting);
        check("castled in time", good(LearnPlan.Stage.OPENING_PLAY, castled, true));
        check("the other side too", good(LearnPlan.Stage.OPENING_PLAY, castled, false));
        check("king left in the middle", !good(LearnPlan.Stage.OPENING_PLAY, stayed, true));
        castled.plies.get(2).judgment = castled.plies.get(4).judgment = "mistake";
        check("two early mistakes", !good(LearnPlan.Stage.OPENING_PLAY, castled, true));
        check("nine moves are no opening", LearnPlan.good(LearnPlan.Stage.OPENING_PLAY,
            game(3, true, "1-0", italian.substring(0, 18 * 5 - 1)), true) == null);

        // 7. Nd5 leaves the knight to Nxd5; an inaccuracy or the opponent's mistake does not count.
        CoachGame hung = game(4, true, "0-1", italian);
        CoachPly bad = hung.plies.get(14);
        bad.uci = "f3e5";
        bad.judgment = "blunder";
        bad.scoreAfter = -3f;
        bad.lineAfter.add("d6e5");
        check("a piece given for a pawn is seen", Motifs.classify(bad).motif == Motif.BAD_TRADE);
        check("one is allowed", good(LearnPlan.Stage.SAFE, hung, true));
        CoachPly again = hung.plies.get(16);
        again.fenBefore = bad.fenBefore;
        again.uci = "f3d4";
        again.judgment = "mistake";
        again.lineAfter.add("c5d4");
        check("two are not", !good(LearnPlan.Stage.SAFE, hung, true) && good(LearnPlan.Stage.SAFE, hung, false));
        again.judgment = "inaccuracy";
        check("an inaccuracy is none", good(LearnPlan.Stage.SAFE, hung, true));

        CoachGame ahead = game(5, false, "0-1", italian);
        check("never ahead", LearnPlan.good(LearnPlan.Stage.WIN, ahead, false) == null);
        ahead.plies.get(15).scoreBefore = -4f;
        check("ahead and won", good(LearnPlan.Stage.WIN, ahead, false));
        ahead.result = "1/2-1/2";
        check("ahead and drawn", !good(LearnPlan.Stage.WIN, ahead, false));
        check("no endgame", LearnPlan.good(LearnPlan.Stage.END, castled, true) == null);
        CoachGame ending = game(6, true, "1-0", italian);
        for (CoachPly ply : ending.plies) {
            ply.fenBefore = "4k3/4p3/8/8/8/8/4P3/4K3 " + (ply.white ? "w" : "b") + " - - 0 40";
            ply.uci = ply.white ? "e1d2" : "e8d7";
        }
        check("an endgame without a mistake", good(LearnPlan.Stage.END, ending, true));
        ending.plies.get(0).judgment = ending.plies.get(4).judgment = "blunder";
        check("and with two", !good(LearnPlan.Stage.END, ending, true));

        List<CoachGame> games = new ArrayList<>();
        for (int i = 0; i < 12; i++) games.add(game(20 + i, true, "1-0", italian));
        LearnPlan plan = LearnPlan.of(games, "me", new HashSet<>());
        check("stages done", plan.steps.get(0).passed && plan.steps.get(4).passed && !plan.steps.get(5).passed);
        check("the first open one is next", plan.current().stage == LearnPlan.Stage.WIN && plan.done() == 5);
        check("only the newest ten", plan.steps.get(0).samples.size() == 10
            && plan.steps.get(0).samples.get(0).game == games.get(11));
        for (int i = 6; i < 12; i++) hang(games.get(i));
        LearnPlan worse = LearnPlan.of(games, "me", plan.passed());
        check("done stays done", worse.steps.get(0).passed && worse.steps.get(0).slipping() && worse.steps.get(0).good() == 4);
        check("but it is the one to practise again", worse.current().stage == LearnPlan.Stage.SAFE);
        check("unless it never was", LearnPlan.of(games, "me", new HashSet<>()).current().stage == LearnPlan.Stage.SAFE);
        check("not your games", LearnPlan.of(games, "someone", new HashSet<>()).done() == 0);
        check("six games are too few", LearnPlan.of(games.subList(0, 6), "me", new HashSet<>()).current().stage == LearnPlan.Stage.SAFE);
        check("short games say nothing", LearnPlan.of(Collections.singletonList(game(50, true, "1-0", "e2e4 e7e5")), "me",
            new HashSet<>()).steps.get(0).samples.isEmpty());

        System.out.println(failed ? "FAILED" : "ALL OK");
        if (failed) System.exit(1);
    }

    private static void hang(CoachGame game) {
        for (int i : new int[]{14, 16}) {
            CoachPly ply = game.plies.get(i);
            ply.fenBefore = game.plies.get(14).fenBefore;
            ply.uci = i == 14 ? "f3e5" : "f3d4";
            ply.judgment = "blunder";
        }
    }

    private static boolean good(LearnPlan.Stage stage, CoachGame game, boolean white) {
        return Boolean.TRUE.equals(LearnPlan.good(stage, game, white));
    }

    private static CoachGame game(int n, boolean white, String result, String moves) {
        CoachGame game = new CoachGame();
        game.white = white ? "me" : "opp";
        game.black = white ? "opp" : "me";
        game.result = result;
        game.date = "2026.12.20";
        game.link = "https://www.chess.com/game/live/" + (1000 + n);
        List<String> uci = Arrays.asList(moves.split(" ")), fens = FenReplay.fens(null, uci);
        for (int i = 0; i < uci.size(); i++) {
            CoachPly ply = new CoachPly();
            ply.index = i;
            ply.uci = uci.get(i);
            ply.white = i % 2 == 0;
            ply.fenBefore = fens.get(i);
            game.plies.add(ply);
        }
        return game;
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) failed = true;
    }
}
