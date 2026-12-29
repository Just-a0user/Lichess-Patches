package app.noam.extension.chesscom.patternmemory;

import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.lichesspuzzle.San;

import java.util.ArrayList;
import java.util.List;

/** Easy puzzles from Lichess in the coach's own form: a mate in one, or something to win with one move. Plain Java. */
final class Easy {
    private Easy() {}

    /** How hard they may be, by how well your puzzles go. */
    static int rating(int level) {
        return level == Choice.EASY ? 900 : level == Choice.MIDDLE ? 1100 : 1300;
    }

    /** From number, position, moves and rating; those the coach cannot explain in a sentence are left out. */
    static List<Puzzle> of(List<String[]> rows) {
        List<Puzzle> puzzles = new ArrayList<>();
        for (String[] row : rows) {
            Puzzle puzzle = puzzle(row);
            if (puzzle != null) puzzles.add(puzzle);
        }
        return puzzles;
    }

    private static Puzzle puzzle(String[] row) {
        String[] moves = row[2].trim().split(" ");
        String fen = moves.length == 2 ? Repertoire.after(row[1], moves[0]) : null;
        if (fen == null || moves[1].length() < 4 || !San.legal(fen).contains(moves[1].substring(0, 4))) return null;
        Puzzle puzzle = new Puzzle();
        List<String> mates = Mates.inOne(fen);
        if (mates.contains(moves[1])) {
            puzzle.mate = 1;
            puzzle.motif = Motif.MISSED_MATE;
            puzzle.alternatives.addAll(mates);
        } else {
            char[] board = BoardUtil.parseBoard(fen);
            int to = BoardUtil.square(moves[1], 2);
            if (board[to] == '.' || Exchange.wins(board, to, fen.contains(" w ")) < 2) return null;
            puzzle.motif = Motif.MISSED_CAPTURE;
        }
        puzzle.extra = true;
        puzzle.key = "lichess#" + row[0];
        puzzle.fen = fen;
        puzzle.whiteToMove = fen.contains(" w ");
        puzzle.setupFen = row[1];
        puzzle.setupUci = moves[0];
        puzzle.solutionUci = moves[1];
        puzzle.solutionSan = PatternMiner.san(fen, moves[1]);
        puzzle.solutionText = Texts.move(fen, moves[1]);
        puzzle.playedText = "";
        puzzle.judgment = "mistake";
        String idea = Strategy.idea(fen, moves[1]);
        puzzle.explanation = Texts.upper(puzzle.solutionText) + " " + (idea.isEmpty() ? "gewinnt Material" : idea) + ". "
            + (puzzle.mate > 0 ? "Schau bei jedem Zug zuerst alle deine Schachs an." : "Geh vor jedem Zug alle Schlagzüge durch.");
        return puzzle;
    }
}
