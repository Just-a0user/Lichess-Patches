package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.lichesspuzzle.San;

/** Mates in one and two that you had in your own games and did not play. Plain Java. */
final class Mates {
    private static final int LIMIT = 60;
    /** A forced mate in n scores 99 - n for the side that has it. */
    private static final float IN_TWO = 96.5f;
    /** Half-moves between two puzzles of one game, or the same mate would come up again and again. */
    private static final int APART = 6;

    private Mates() {}

    /** The newest games first. */
    static List<Puzzle> of(List<CoachGame> games, String user) {
        List<CoachGame> newest = new ArrayList<>(games);
        newest.sort((a, b) -> Badges.order(b).compareTo(Badges.order(a)));
        List<Puzzle> mates = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (CoachGame game : newest) {
            Boolean white = PatternMiner.sideOf(game, user);
            if (white == null) continue;
            int last = -APART;
            for (CoachPly ply : game.plies) {
                if (mates.size() >= LIMIT) return mates;
                float score = white ? ply.scoreBefore : -ply.scoreBefore;
                if (ply.white != white || score < IN_TWO || ply.index - last < APART) continue;
                Puzzle mate = missed(game, ply);
                if (mate == null || !seen.add(Repertoire.key(mate.fen))) continue;
                mates.add(mate);
                last = ply.index;
            }
        }
        return mates;
    }

    private static Puzzle missed(CoachGame game, CoachPly ply) {
        String fen = ply.fenBefore;
        List<String> now = inOne(fen);
        Puzzle puzzle = new Puzzle();
        puzzle.game = game;
        if (!now.isEmpty()) {
            if (now.contains(ply.uci)) return null;
            puzzle.mate = 1;
            puzzle.solutionUci = now.contains(ply.bestMove) ? ply.bestMove : now.get(0);
            puzzle.alternatives.addAll(now);
        } else {
            // The engine's move has to hold up: a score from elsewhere may count differently.
            if (ply.bestMove == null || !inTwo(fen, ply.bestMove) || inTwo(fen, ply.uci)) return null;
            puzzle.mate = 2;
            puzzle.hardness = Choice.MIDDLE;
            puzzle.solutionUci = ply.bestMove;
        }
        puzzle.fen = fen;
        puzzle.whiteToMove = ply.white;
        puzzle.solutionSan = PatternMiner.san(fen, puzzle.solutionUci);
        puzzle.solutionText = Texts.move(fen, puzzle.solutionUci);
        puzzle.playedUci = ply.uci;
        puzzle.playedSan = PatternMiner.san(fen, ply.uci);
        puzzle.playedText = Texts.move(fen, ply.uci);
        puzzle.motif = Motif.MISSED_MATE;
        // A slower win is no mistake for the engine, but it is what this practises.
        puzzle.judgment = ply.isMistake() ? ply.judgment : "mistake";
        puzzle.loss = ply.loss();
        puzzle.gameLink = game.link;
        puzzle.gameDate = game.date;
        puzzle.opponent = ply.white ? game.black : game.white;
        puzzle.ply = ply.index;
        puzzle.key = CoachGame.key(game) + "#" + ply.index + "^";
        if (ply.index > 0) {
            CoachPly before = game.plies.get(ply.index - 1);
            puzzle.setupFen = before.fenBefore;
            puzzle.setupUci = before.uci;
        }
        puzzle.explanation = (puzzle.mate == 1 ? Texts.upper(puzzle.solutionText) + " ist matt."
            : Texts.after(puzzle.solutionText) + " ist es im nächsten Zug matt, egal was der Gegner spielt.")
            + " In der Partie hast du " + puzzle.playedText + " gespielt. Schau bei jedem Zug zuerst alle deine Schachs an.";
        return puzzle;
    }

    /** Every move that mates at once, promotions with their piece. */
    static List<String> inOne(String fen) {
        List<String> mates = new ArrayList<>();
        for (String move : moves(fen)) {
            String after = Repertoire.after(fen, move);
            if (after != null && San.checkmate(after)) mates.add(move);
        }
        return mates;
    }

    /** Whether every answer to the move runs into mate at once. */
    static boolean inTwo(String fen, String move) {
        String after = Repertoire.after(fen, move);
        List<String> replies = after == null ? Collections.<String>emptyList() : moves(after);
        // No reply is mate already, or stalemate.
        if (replies.isEmpty()) return false;
        for (String reply : replies) {
            if (!matesAfter(after, reply)) return false;
        }
        return true;
    }

    private static boolean matesAfter(String fen, String reply) {
        String next = Repertoire.after(fen, reply);
        if (next == null) return false;
        for (String move : moves(next)) {
            String end = Repertoire.after(next, move);
            if (end != null && San.checkmate(end)) return true;
        }
        return false;
    }

    /** The defence that leaves the fewest ways to mate, so the second move has to be found too. */
    static String defence(String fen) {
        String best = null;
        int fewest = Integer.MAX_VALUE;
        for (String reply : moves(fen)) {
            int ways = inOne(Repertoire.after(fen, reply)).size();
            if (ways < fewest) {
                fewest = ways;
                best = reply;
            }
        }
        return best;
    }

    private static List<String> moves(String fen) {
        List<String> all = new ArrayList<>();
        char[] board = BoardUtil.parseBoard(fen);
        for (String move : San.legal(fen)) {
            int row = BoardUtil.square(move, 2) / 8;
            if (Character.toLowerCase(board[BoardUtil.square(move, 0)]) != 'p' || row != 0 && row != 7) all.add(move);
            else for (char piece : new char[]{'q', 'n', 'r', 'b'}) all.add(move + piece);
        }
        return all;
    }
}
