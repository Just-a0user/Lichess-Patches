package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.board.AppBoard;
import app.noam.extension.chesscom.gamereview.AppPositions;

/** Plays an explanation on one of the coach's boards: bad moves with a red arrow, good ones green, the rest blue. */
final class BoardStage implements Narrator.Stage {
    private final BoardView board;
    /** The board as it looks between explanations. */
    private final Runnable still;
    private CoachPly ply;

    BoardStage(BoardView board, Runnable still) {
        this.board = board;
        this.still = still;
    }

    BoardStage of(CoachPly ply) {
        this.ply = ply;
        return this;
    }

    @Override
    public boolean start() {
        board.position(ply.fenBefore);
        return true;
    }

    @Override
    public boolean play(List<String> moves, int number) {
        String move = moves.get(number);
        board.play(move, null);
        board.lastMove(move);
        board.arrow(move, number > 0 ? BoardView.BLUE : move.equals(ply.bestMove) || move.equals(ply.uci) && !ply.isMistake()
            ? BoardView.GREEN : BoardView.RED);
        return true;
    }

    @Override
    public void rest() {
        still.run();
    }

    /** Lets the app's own board know the positions of a game, where its parser takes no position by itself. */
    static void know(CoachGame game, String fen) {
        if (game == null || !AppBoard.wanted() || AppPositions.of(fen) != null) return;
        List<String> moves = new ArrayList<>(), fens = new ArrayList<>();
        for (CoachPly ply : game.plies) {
            moves.add(ply.uci);
            fens.add(ply.fenBefore);
        }
        AppPositions.learn(moves, fens);
    }

    /** A move that is itself the solution, with what follows, for texts that are only about it. */
    static CoachPly solution(String fen, String move, List<String> after) {
        CoachPly ply = new CoachPly();
        ply.fenBefore = fen;
        ply.white = fen.contains(" w ");
        ply.uci = ply.bestMove = move;
        ply.lineAfter.addAll(after);
        return ply;
    }
}
