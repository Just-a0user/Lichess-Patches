package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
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

    /** A sentence or two on any move, good ones and the opponent's too; {@code mine} says who the text speaks to. */
    public static String comment(CoachPly ply, boolean mine) {
        return ply.tricky ? tricky(ply, mine) : plain(ply, mine);
    }

    /** chess.com's Tricky: what the trap is, the one reply that answers it, and the better move. */
    private static String tricky(CoachPly ply, boolean mine) {
        StringBuilder out = new StringBuilder(mine ? "Ein trickreicher Zug! Er ist nicht der beste, aber dein Gegner findet nur schwer die richtige Antwort."
            : "Vorsicht, ein trickreicher Zug! Er ist nicht der beste, aber du hast nur eine gute Antwort.");
        String after = Repertoire.after(ply.fenBefore, ply.uci);
        if (!ply.lineAfter.isEmpty() && after != null) {
            String answer = ply.lineAfter.get(0), idea = Strategy.idea(after, answer, Motifs.owed(ply, after, answer));
            sentence(out, "Richtig " + (mine ? "für ihn " : "") + "ist nur " + Texts.move(after, answer) + ".");
            if (!idea.isEmpty()) sentence(out, "Der Zug " + idea + ".");
        }
        if (ply.bestMove != null && !ply.bestMove.equals(ply.uci)) {
            sentence(out, (mine ? "Sicherer" : "Besser für ihn") + " war " + Texts.move(ply.fenBefore, ply.bestMove) + ".");
        }
        return out.toString();
    }

    private static String plain(CoachPly ply, boolean mine) {
        if (mine && ply.isMistake()) return explain(ply);
        StringBuilder out = new StringBuilder();
        if (ply.isMistake()) {
            out.append("Hier macht dein Gegner ").append(CoachSpeech.kind(ply.judgment).replace("ein ", "einen ")).append('.');
            sentence(out, Texts.theirs(Motifs.classify(ply)));
            String after = Repertoire.after(ply.fenBefore, ply.uci);
            if (!ply.lineAfter.isEmpty() && after != null) {
                String answer = ply.lineAfter.get(0), idea = Strategy.idea(after, answer, Motifs.owed(ply, after, answer));
                sentence(out, "Deine beste Antwort ist " + Texts.move(after, answer) + ".");
                if (!idea.isEmpty()) sentence(out, "Der Zug " + idea + ".");
            }
            if (ply.bestMove != null && !ply.bestMove.equals(ply.uci)) {
                sentence(out, "Besser für ihn war " + Texts.move(ply.fenBefore, ply.bestMove) + ".");
            }
            return out.toString();
        }
        boolean best = ply.uci.equals(ply.bestMove);
        out.append(CoachPly.BRILLIANT.equals(ply.mark) ? mine ? "Brillant! Du bietest eine Figur an, und das ist richtig stark."
                : "Ein brillanter Zug: Dein Gegner bietet eine Figur an, und das ist richtig stark."
            : CoachPly.GREAT.equals(ply.mark) ? mine ? "Großartig! Das war der einzige gute Zug." : "Ein großartiger Zug, der einzige gute."
            : best && mine && Recap.punishes(ply.before, ply) ? "Stark! Du hast den Fehler deines Gegners sofort bestraft."
            : best ? "Das war der beste Zug." : "Ein guter Zug.");
        String idea = Strategy.idea(ply.fenBefore, ply.uci, Motifs.owed(ply.before, ply.fenBefore, ply.uci));
        if (!idea.isEmpty()) sentence(out, "Er " + idea + ".");
        String mate = best ? Strategy.prevents(ply.fenBefore, ply.uci) : "";
        if (!mate.isEmpty()) sentence(out, "Er verhindert " + mate + " mit Matt.");
        if (!best && ply.bestMove != null && ply.loss() >= 0.3f && ply.loss() < 15f) {
            sentence(out, "Etwas genauer war " + Texts.move(ply.fenBefore, ply.bestMove) + ".");
        }
        return out.toString();
    }

    /** The point of an explanation: its first sentence. The rest is there for who wants to know more. */
    static String brief(String text) {
        return text == null ? "" : text.trim().split("(?<=[.!?])\\s+(?=\\p{Lu})", 2)[0];
    }

    /** For chess.com's speech bubble, which is small: the point, and the better move or the answer to it. */
    public static String bubble(CoachPly ply, boolean mine) {
        String full = comment(ply, mine).trim();
        if (!ply.isMistake() && !ply.tricky) return full;
        String[] sentences = full.split("(?<=[.!?])\\s+(?=\\p{Lu})");
        StringBuilder out = new StringBuilder(sentences[0]);
        for (int i = 1; i < sentences.length; i++) {
            if (!sentences[i].startsWith(ply.tricky ? "Richtig " : mine ? "Besser war " : "Deine beste Antwort ")) continue;
            out.append(' ').append(sentences[i]);
            break;
        }
        return out.toString();
    }

    static String explain(CoachPly ply, Motifs.Result why) {
        String played = Texts.move(ply.fenBefore, ply.uci);
        StringBuilder out = new StringBuilder();
        List<String> reasons = new ArrayList<>();
        if (why.how == Motifs.How.LATER) {
            // Too far off to have been the lesson: the principle comes first, if there is one.
            reasons = Strategy.reasons(ply);
            if (!reasons.isEmpty()) out.append(reasons.get(0));
            sentence(out, Texts.what(why, played));
        } else if (why.named()) {
            out.append(Texts.what(why, played));
            // A pawn is rarely the whole story.
            if (Character.toLowerCase(why.piece) == 'p' && !why.missed) {
                reasons = Strategy.reasons(ply);
                if (!reasons.isEmpty()) sentence(out, reasons.get(0));
            }
        } else {
            reasons = Strategy.reasons(ply);
            for (int i = 0; i < reasons.size() && i < 2; i++) sentence(out, reasons.get(i));
            String reply = reply(ply);
            if (reasons.isEmpty() && reply.isEmpty()) sentence(out, Texts.nothingSharp(why, played, ply.loss()));
            sentence(out, reply);
        }

        // A chance you missed names the better move already.
        boolean said = why.missed || why.motif == Motif.MISSED_CAPTURE || why.motif == Motif.MISSED_TACTIC
            || why.motif == Motif.MISSED_MATE && why.moves == 1;
        if (ply.bestMove != null && !ply.bestMove.equals(ply.uci) && !said) {
            sentence(out, "Besser war " + Texts.move(ply.fenBefore, ply.bestMove) + ".");
            String idea = why.motif == Motif.MISSED_MATE ? "" : Strategy.idea(ply.fenBefore, ply.bestMove, Motifs.owed(ply.before, ply.fenBefore, ply.bestMove));
            if (idea.contains("Turm ins Spiel") && String.join(" ", reasons).contains("Rochade bringt")) idea = "";
            if (!idea.isEmpty()) sentence(out, "Der Zug " + idea + ".");
            String mate = why.motif == Motif.ALLOWED_MATE ? Strategy.prevents(ply.fenBefore, ply.bestMove) : "";
            if (!mate.isEmpty()) sentence(out, "So bist du gegen " + mate + " mit Matt gewappnet.");
        }
        sentence(out, Texts.cost(ply.loss()));
        return out.toString();
    }

    /** The opponent's best answer, when it does something you can see on the board. */
    private static String reply(CoachPly ply) {
        String after = Repertoire.after(ply.fenBefore, ply.uci);
        if (ply.lineAfter.isEmpty() || after == null) return "";
        String answer = ply.lineAfter.get(0), idea = Strategy.idea(after, answer, Motifs.owed(ply, after, answer));
        if (!Strategy.forcing(idea)) return "";
        return "Der Gegner antwortet am besten mit " + Texts.dative(Texts.move(after, answer)) + ": Das " + idea + ".";
    }

    private static void sentence(StringBuilder out, String text) {
        if (text.isEmpty()) return;
        if (out.length() > 0) out.append(' ');
        out.append(text);
    }
}
