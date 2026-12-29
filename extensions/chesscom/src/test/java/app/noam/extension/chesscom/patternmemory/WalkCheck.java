package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Whether the board shows what the coach is saying: the moves of a sentence stand on it when that sentence is read. */
public final class WalkCheck {
    private static int failures;

    public static void main(String[] args) {
        for (String[] game : ExplainerCheck.GAMES) {
            CoachPly ply = ExplainerCheck.ply(game);
            for (boolean mine : new boolean[]{true, false}) {
                String text = CoachSpeech.spoken(Texts.move(ply.fenBefore, ply.uci) + " ist " + CoachSpeech.kind(ply.judgment)
                    + ". " + Explainer.comment(ply, mine));
                List<String> sentences = new ArrayList<>();
                List<List<String>> walk = new ArrayList<>();
                List<String> parts = CoachSpeech.sentences(text);
                List<List<Walk.Step>> scenes = Walk.of(ply, null, parts);
                for (int i = 0; i < parts.size(); i++) {
                    List<Walk.Step> steps = scenes.get(i);
                    for (int k = 0; k < steps.size(); k++) {
                        int end = k + 1 < steps.size() ? steps.get(k + 1).at : parts.get(i).length();
                        sentences.add(parts.get(i).substring(steps.get(k).at, end).trim());
                        walk.add(steps.get(k).moves);
                    }
                }
                String name = ply.fenBefore + " " + ply.uci;
                check(name + ": every word belongs to a step", String.join(" ", sentences).equals(text));
                check(name + ": starts with the move", walk.get(0).equals(Collections.singletonList(ply.uci)));
                for (int i = 0; i < walk.size(); i++) {
                    String sentence = sentences.get(i);
                    List<String> moves = walk.get(i);
                    if (args.length > 0) System.out.println("      " + moves + "  " + sentence);
                    check(name + ": legal " + moves, legal(ply.fenBefore, moves));
                    if (sentence.startsWith("Besser war ") || sentence.startsWith("Besser für ihn war ")) {
                        check(name + ": the better move " + sentence, moves.equals(Collections.singletonList(ply.bestMove)));
                    }
                    if (sentence.startsWith("Deine beste Antwort") || sentence.startsWith("Der Gegner antwortet")) {
                        check(name + ": the answer " + sentence, moves.equals(Arrays.asList(ply.uci, ply.lineAfter.get(0))));
                    }
                    if (sentence.contains("etwa so viel aus")) check(name + ": nothing moves at the end", moves.equals(walk.get(i - 1)));
                }
            }
        }

        // The position of a real report: e5 loses a pawn, and Nc8 was better.
        CoachPly ply = new CoachPly();
        ply.fenBefore = "r2q1rk1/pppbn1bp/2n1p1p1/3p1p2/3P4/1PN1PNPP/PBP2PB1/R2Q1RK1 b - - 0 11";
        ply.uci = "e6e5";
        ply.bestMove = "e7c8";
        ply.judgment = "mistake";
        ply.lineAfter.addAll(Arrays.asList("f3e5", "c6e5", "d4e5", "g7e5", "c3d5"));
        List<String> said = Arrays.asList("Bauer b6 ist nicht der beste Zug.", "Besser war Springer c8.",
            "In der Partie: Bauer e5.", "Nach Bauer e5 schlägt der Springer auf f3 deinen Bauern.",
            "Zurückschlagen hilft hier nicht:", "Am Ende verlierst du mehr, als du bekommst.", "Besser war Springer c8.",
            " Das macht etwa so viel aus wie ein Springer oder Läufer.");
        check("guess, game, answer, taking back, better move", moves(Walk.of(ply, "b7b6", said)).equals(Arrays.asList(
            Arrays.asList("b7b6"), Arrays.asList("e7c8"), Arrays.asList("e7c8"), Arrays.asList("e6e5"), Arrays.asList("e6e5", "f3e5"),
            Arrays.asList("e6e5", "f3e5", "c6e5"), Arrays.asList("e6e5", "f3e5", "c6e5", "d4e5", "g7e5"),
            Arrays.asList("e7c8"), Arrays.asList("e7c8"))));
        ply.lineAfter.clear();
        ply.bestMove = null;
        check("without a line nothing is made up", moves(Walk.of(ply, null, said.subList(3, 6))).equals(
            Collections.nCopies(3, Collections.singletonList("e6e5"))));
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILED");
        if (failures > 0) System.exit(1);
    }

    private static List<List<String>> moves(List<List<Walk.Step>> scenes) {
        List<List<String>> out = new ArrayList<>();
        for (List<Walk.Step> scene : scenes) for (Walk.Step step : scene) out.add(step.moves);
        return out;
    }

    private static boolean legal(String fen, List<String> moves) {
        for (String move : moves) {
            if (!app.noam.extension.chesscom.lichesspuzzle.San.legal(fen).contains(move.substring(0, 4))) return false;
            fen = Repertoire.after(fen, move);
        }
        return true;
    }

    private static void check(String name, boolean ok) {
        if (!ok) failures++;
        if (!ok) System.out.println("FAIL  " + name);
    }
}
