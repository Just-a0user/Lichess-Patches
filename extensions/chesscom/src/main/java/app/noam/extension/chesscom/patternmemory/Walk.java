package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.lichesspuzzle.San;

/**
 * What the board shows while an explanation is read out: for each sentence the moves that lead there from the
 * position it is about. Read from the sentences themselves, so the board never runs ahead of the words. Plain Java.
 */
final class Walk {
    private static final Pattern PIECE = Pattern.compile("(König|Dame|Turm|Läufer|Springer|Bauern?) auf ([a-h][1-8])");
    /** How far into the engine's line a sentence such as "zwei Züge später fällt der Turm" may reach. */
    private static final int AHEAD = 6;

    private final CoachPly ply;
    private final String tried;
    /** The engine's lines from the position before the move: with the move played, and with the better one. */
    private final List<String> played, best;

    private Walk(CoachPly ply, String tried) {
        this.ply = ply;
        this.tried = tried;
        played = line(ply.uci, ply.lineAfter);
        List<String> known = ply.before == null ? Collections.emptyList() : ply.before.lineAfter;
        best = line(ply.bestMove, !known.isEmpty() && known.get(0).equals(ply.bestMove) ? known.subList(1, known.size())
            : Collections.emptyList());
    }

    /** The moves on the board, counted from the position before the move, from a place in the sentence on. */
    static final class Step {
        final int at;
        final List<String> moves;

        Step(int at, List<String> moves) {
            this.at = at;
            this.moves = moves;
        }
    }

    /**
     * For each part of a text on {@code ply}, as the voice says them, what the board shows: more than one step when
     * short sentences are said in one go. The same moves twice in a row mean that nothing moves. {@code tried} is a
     * move you guessed instead, or null.
     */
    static List<List<Step>> of(CoachPly ply, String tried, List<String> parts) {
        Walk walk = new Walk(ply, tried);
        List<List<Step>> out = new ArrayList<>();
        List<String> now = Collections.emptyList();
        for (String part : parts) {
            List<Step> steps = new ArrayList<>();
            int at = 0;
            for (String sentence : part.split("(?<=[.!?:])\\s+(?=\\p{Lu})")) {
                now = walk.next(sentence, now);
                steps.add(new Step(at, now));
                at += sentence.length() + 1;
            }
            out.add(steps);
        }
        return out;
    }

    private List<String> next(String sentence, List<String> now) {
        boolean game = names(sentence, ply.fenBefore, ply.uci);
        String answer = played.size() > 1 ? played.get(1) : null, after = Repertoire.after(ply.fenBefore, ply.uci);
        boolean reply = answer != null && after != null && names(sentence, after, answer);
        boolean better = !best.isEmpty() && !best.get(0).equals(ply.uci) && names(sentence, ply.fenBefore, best.get(0));
        // Taking back on the same square can have the very same name as the move.
        if (reply && game && Texts.move(after, answer).equals(Texts.move(ply.fenBefore, ply.uci))) {
            if (sentence.contains("beginnt mit") || sentence.contains("ntwort") || sentence.contains(" kommt ")) game = false;
            else reply = false;
        }
        // The same words can name the answer and the better move.
        if (reply && better) {
            if (game || sentence.contains("antwortet") || sentence.contains("Antwort")) better = false; else reply = false;
        }
        if (reply) return falls(sentence, played, played.subList(0, 2));
        if (better) return falls(sentence, best, best.subList(0, 1));
        if (tried != null && !tried.equals(ply.uci) && !sentence.contains("Partie")
            && names(sentence, ply.fenBefore, tried)) return Collections.singletonList(tried);
        if (game && !played.isEmpty()) now = played.subList(0, 1);
        else if (now.isEmpty() && sentence.startsWith("Hier macht dein Gegner") && !played.isEmpty()) now = played.subList(0, 1);

        if (now.isEmpty()) return now;
        List<String> line = now.get(0).equals(ply.uci) ? played : best;
        if (line.size() < now.size() || !line.subList(0, now.size()).equals(now)) return now;
        if (line == played && now.size() == 1 && answer != null && takes(sentence, after, answer)) return played.subList(0, 2);
        if (line == played && now.size() >= 2 && back(sentence)) return exchange(now, sentence.contains("Am Ende"));
        return falls(sentence, line, now);
    }

    /** "der Springer auf f3 schlägt ...": the opponent's answer, told by who takes. */
    private static boolean takes(String sentence, String fen, String answer) {
        if (!sentence.contains("schlägt") || !capture(fen, answer)) return false;
        char piece = BoardUtil.parseBoard(fen)[BoardUtil.square(answer, 0)];
        Matcher matcher = PIECE.matcher(sentence);
        while (matcher.find()) {
            if (matcher.group(2).equals(answer.substring(0, 2)) && matcher.group(1).startsWith(Texts.name(piece))) return true;
        }
        return false;
    }

    private static boolean back(String sentence) {
        return sentence.contains("Zurückschlagen hilft") || sentence.contains("kannst zurückschlagen, aber")
            || sentence.contains("greift das Feld öfter an") || sentence.contains("Am Ende");
    }

    /** Taking back on the same square, as far as the engine does it: one capture, or all of them. */
    private List<String> exchange(List<String> now, boolean all) {
        int count = now.size();
        String square = played.get(1).substring(2, 4);
        while (count < played.size() && played.get(count).startsWith(square, 2)) {
            count++;
            if (!all) break;
        }
        return played.subList(0, count);
    }

    /** "Im Zug danach fällt der Turm auf g8": goes on until that piece is taken; stays when the line does not show it. */
    private List<String> falls(String sentence, List<String> line, List<String> now) {
        if (!sentence.contains(" fällt") && !sentence.contains("verloren")) return now;
        Matcher matcher = PIECE.matcher(sentence);
        int victim = -1;
        while (matcher.find()) victim = BoardUtil.square(matcher.group(2), 0);
        if (victim < 0) return now;
        List<String> fens = FenReplay.fens(ply.fenBefore, line);
        for (int i = now.size(); i < line.size() && i < fens.size() && i < now.size() + AHEAD; i++) {
            String move = line.get(i);
            int from = BoardUtil.square(move, 0), to = BoardUtil.square(move, 2);
            if (to == victim) return line.subList(0, i + 1);
            if (from == victim) victim = to;
        }
        return now;
    }

    private static boolean capture(String fen, String uci) {
        char[] board = BoardUtil.parseBoard(fen);
        return BoardUtil.square(uci, 0) >= 0 && BoardUtil.square(uci, 2) >= 0 && board[BoardUtil.square(uci, 2)] != '.';
    }

    /** The first move and what follows, as far as every move is legal. */
    private List<String> line(String first, List<String> rest) {
        List<String> all = new ArrayList<>(), out = new ArrayList<>();
        if (first == null) return out;
        all.add(first);
        if (rest != null) all.addAll(rest);
        String fen = ply.fenBefore;
        for (String move : all) {
            if (fen == null || move == null || move.length() < 4 || !San.legal(fen).contains(move.substring(0, 4))) break;
            out.add(move);
            fen = Repertoire.after(fen, move);
        }
        return out;
    }

    /** Whether a sentence names this move the way {@link Texts#move} does. */
    private static boolean names(String sentence, String fen, String uci) {
        if (uci == null) return false;
        String name = Texts.move(fen, uci);
        if (name.endsWith("Rochade")) {
            return Pattern.compile((name.contains("lange") ? "lange" : "kurze") + "n? Rochade").matcher(sentence).find();
        }
        // "Turm g8" is not "Turm g8 nach c8".
        return Pattern.compile("(?<![\\p{L}-])" + Pattern.quote(name) + "(?! nach| schlägt [a-h][1-8])(?![\\p{L}\\d])").matcher(sentence).find();
    }
}
