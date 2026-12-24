package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.lichesspuzzle.San;

/**
 * Positions from your own games in which you overlooked what the opponent could do: right after your mistake,
 * with the opponent to move. Seeing their move is the exercise. Plain Java.
 */
final class Threats {
    /** Enough for weeks; the newest games come first. */
    private static final int LIMIT = 60;

    private Threats() {}

    /** The newest games first; only answers that do something you can see (a capture, a check, an attack). */
    static List<Puzzle> of(List<CoachGame> games, String user) {
        return of(games, user, new Repeated(games, user, 0, 0));
    }

    static List<Puzzle> of(List<CoachGame> games, String user, Repeated repeated) {
        List<CoachGame> newest = new ArrayList<>(games);
        newest.sort((a, b) -> Badges.order(b).compareTo(Badges.order(a)));
        List<Puzzle> threats = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (CoachGame game : newest) {
            if (threats.size() >= LIMIT) break;
            Boolean white = PatternMiner.sideOf(game, user);
            if (white == null) continue;
            for (CoachPly ply : game.plies) {
                if (ply.white != white || !ply.isMistake() || ply.lineAfter.isEmpty()
                    || !repeated.counts(game, ply, Motifs.classify(ply))) continue;
                Puzzle threat = threat(game, ply);
                if (threat != null && seen.add(Repertoire.key(threat.fen))) threats.add(threat);
            }
        }
        return threats;
    }

    private static Puzzle threat(CoachGame game, CoachPly ply) {
        String reply = ply.lineAfter.get(0);
        List<String> fens = FenReplay.fens(ply.fenBefore, Arrays.asList(ply.uci, null));
        if (fens.size() < 2) return null;
        String fen = fens.get(1);
        List<String> legal = San.legal(fen);
        // Legal moves come without the promotion piece.
        if (reply.length() < 4 || !legal.contains(reply.substring(0, 4))) return null;
        String idea = Strategy.idea(fen, reply);
        if (!Strategy.forcing(idea)) return null;

        Puzzle puzzle = new Puzzle();
        puzzle.threat = true;
        puzzle.fen = fen;
        puzzle.whiteToMove = !ply.white;
        puzzle.solutionUci = reply;
        puzzle.solutionSan = PatternMiner.san(fen, reply);
        puzzle.solutionText = Texts.move(fen, reply);
        puzzle.playedSan = PatternMiner.san(ply.fenBefore, ply.uci);
        puzzle.playedText = Texts.move(ply.fenBefore, ply.uci);
        char[] board = BoardUtil.parseBoard(fen);
        for (String move : legal) {
            if (!move.equals(reply) && same(fen, board, reply, idea, move)) puzzle.alternatives.add(move);
        }
        puzzle.setupFen = ply.fenBefore;
        puzzle.setupUci = ply.uci;
        Motifs.Result why = Motifs.classify(ply);
        puzzle.motif = why.motif;
        puzzle.hardness = Choice.hardness(idea);
        puzzle.judgment = ply.judgment;
        puzzle.loss = ply.loss();
        puzzle.gameLink = game.link;
        puzzle.gameDate = game.date;
        puzzle.opponent = ply.white ? game.black : game.white;
        puzzle.ply = ply.index;
        puzzle.key = CoachGame.key(game) + "#" + ply.index + "!";
        StringBuilder text = new StringBuilder("Dein Gegner spielt ").append(puzzle.solutionText)
            .append(idea.equals("ist matt") ? ", und du bist matt" : " und " + idea).append('.');
        // What makes the answer strong, when the coach can name it.
        if (why.named() && fen.equals(why.fen) && reply.equals(why.move) && !idea.equals("ist matt")) {
            text.append(' ').append(Texts.what(why, puzzle.playedText));
        }
        if (ply.bestMove != null && !ply.bestMove.equals(ply.uci)) {
            text.append(" Mit ").append(Texts.dative(Texts.move(ply.fenBefore, ply.bestMove))).append(" hättest du besser gestanden.");
        }
        puzzle.explanation = text.toString();
        puzzle.source = ply;
        puzzle.game = game;
        return puzzle;
    }

    /** Another move that carries out the same threat: mate as well, or the same piece won with a cheaper one. */
    private static boolean same(String fen, char[] board, String reply, String idea, String move) {
        if (idea.equals("ist matt")) return Strategy.idea(fen, move).equals("ist matt");
        int target = BoardUtil.square(reply, 2);
        return idea.contains("gewinnt") && BoardUtil.square(move, 2) == target && board[target] != '.'
            && Character.toLowerCase(board[BoardUtil.square(move, 0)]) != 'k'
            && BoardUtil.pieceValue(board[BoardUtil.square(move, 0)])
                <= BoardUtil.pieceValue(board[BoardUtil.square(reply, 0)]);
    }
}
