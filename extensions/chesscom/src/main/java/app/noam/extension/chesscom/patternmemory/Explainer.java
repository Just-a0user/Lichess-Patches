package app.noam.extension.chesscom.patternmemory;

import java.util.Arrays;
import java.util.List;

/**
 * Why a move was bad, in plain German: what happens on the board, the principle behind it, how the opponent
 * uses it, and what the better move does. Put together from {@link Motifs} and {@link Strategy}. Plain Java.
 */
public final class Explainer {
    private Explainer() {}

    public static String explain(CoachPly ply) {
        return explain(ply, Motifs.classify(ply));
    }

    static String explain(CoachPly ply, Motifs.Result why) {
        String played = Texts.san(PatternMiner.san(ply.fenBefore, ply.uci));
        boolean general = why.motif == Motif.OPENING_MISTAKE || why.motif == Motif.ENDGAME_MISTAKE
            || why.motif == Motif.POSITIONAL;
        StringBuilder out = new StringBuilder();
        if (!general) out.append(Texts.what(why.motif, why.detail, played));

        List<String> reasons = Strategy.reasons(ply);
        // A tactic is the main thing; one principle next to it is enough.
        for (int i = 0; i < reasons.size() && i < (general ? 2 : 1); i++) sentence(out, reasons.get(i));

        boolean answered = false;
        if (general || why.motif == Motif.ALLOWED_MATE) {
            String reply = reply(ply, reasons.isEmpty());
            answered = !reply.isEmpty();
            sentence(out, reply);
        }
        if (general && reasons.isEmpty() && !answered) sentence(out, Texts.nothingSharp(why.motif, played, ply.loss()));

        if (ply.bestMove != null && !ply.bestMove.equals(ply.uci)) {
            sentence(out, "Besser war " + Texts.san(PatternMiner.san(ply.fenBefore, ply.bestMove)) + ".");
            String idea = why.motif == Motif.MISSED_CAPTURE || why.motif == Motif.MISSED_MATE ? ""
                : Strategy.idea(ply.fenBefore, ply.bestMove);
            if (idea.contains("Turm ins Spiel") && String.join(" ", reasons).contains("Rochade bringt")) idea = "";
            if (!idea.isEmpty()) sentence(out, "Der Zug " + idea + ".");
        }
        sentence(out, Texts.cost(ply.loss()));
        return out.toString();
    }

    /** The opponent's best answer and what it does; a quiet one only when there is nothing else to say. */
    private static String reply(CoachPly ply, boolean quiet) {
        if (ply.lineAfter.isEmpty()) return "";
        List<String> fens = FenReplay.fens(ply.fenBefore, Arrays.asList(ply.uci, null));
        if (fens.size() < 2) return "";
        String idea = Strategy.idea(fens.get(1), ply.lineAfter.get(0));
        if (idea.isEmpty() || !quiet && !Strategy.forcing(idea)) return "";
        return "Der Gegner antwortet am besten mit " + Texts.san(PatternMiner.san(fens.get(1), ply.lineAfter.get(0)))
            + ". Das " + idea + ".";
    }

    private static void sentence(StringBuilder out, String text) {
        if (text.isEmpty()) return;
        if (out.length() > 0) out.append(' ');
        out.append(text);
    }
}
