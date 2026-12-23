package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.gamereview.BoardUtil;

/**
 * A line of moves on the board and what it wins for the side that begins: which capture or promotion decides, and
 * how the material stands once the exchanges are over. Plain Java.
 */
final class Line {
    static final class Step {
        /** Before and after the move. */
        char[] before, after;
        String uci;
        int from, to;
        /** Where the piece taken stood (beside {@link #to} for en passant), and which it was; '.' for no capture. */
        int square;
        char piece, taken;
        boolean promotes;
        /** Material the side that begins is ahead by, before and after the move. */
        int was, now;
    }

    final List<Step> steps = new ArrayList<>();
    final boolean white;
    /** What the side that begins has won when the line ends, a capture still to be answered counted in. */
    final int net;
    /** The material before the line, and the square the move before it took on; -1 when it took nothing. */
    private final int start, square;

    /**
     * @param last the position before the move that led here and that move, whose own capture then counts against
     *             the line; or null
     */
    Line(char[] board, List<String> moves, boolean white, char[] last, String move) {
        this.white = white;
        char[] now = board.clone();
        int balance = Exchange.balance(now, white);
        start = last == null ? balance : Exchange.balance(last, white);
        square = last == null || start == balance ? -1 : BoardUtil.square(move, 2);
        for (String uci : moves) {
            Step step = new Step();
            step.uci = uci;
            step.from = BoardUtil.square(uci, 0);
            step.to = BoardUtil.square(uci, 2);
            boolean side = steps.size() % 2 == 0 ? white : !white;
            // A line that does not fit the board says nothing.
            if (step.from < 0 || step.to < 0 || now[step.from] == '.' || Character.isUpperCase(now[step.from]) != side) break;
            step.piece = now[step.from];
            step.before = now;
            step.after = now.clone();
            step.square = step.to;
            step.taken = BoardUtil.apply(step.after, uci);
            // En passant is the only capture on an empty square.
            if (step.taken != '.' && now[step.to] == '.') step.square = step.from / 8 * 8 + step.to % 8;
            step.promotes = step.after[step.to] != step.piece && Character.toLowerCase(step.piece) == 'p';
            step.was = balance;
            step.now = balance = Exchange.balance(step.after, white);
            steps.add(step);
            now = step.after;
        }
        int open = 0;
        if (!steps.isEmpty()) {
            Step end = steps.get(steps.size() - 1);
            boolean next = steps.size() % 2 == 0 ? white : !white;
            if (end.taken != '.' || end.promotes) open = Exchange.wins(now, end.to, next) * (next == white ? 1 : -1);
        }
        net = balance + open - start;
    }

    /** The material a step has to be measured by: taking back only wins what is left over. */
    private int base(int index) {
        Step step = steps.get(index);
        if (index == 0) return step.to == square ? start : step.was;
        Step last = steps.get(index - 1);
        return last.taken != '.' && last.to == step.to ? last.was : step.was;
    }

    /** What a step wins for good: the least the side is ahead at any later point after the other one's answer. */
    private int won(int index) {
        int least = Math.min(steps.get(index).now, net + start);
        for (int i = index + 1; i < steps.size(); i += 2) {
            // In the middle of an exchange the material says nothing yet.
            boolean open = i + 1 == steps.size() || steps.get(i + 1).taken != '.' && steps.get(i + 1).to == steps.get(i).to;
            if (!open) least = Math.min(least, steps.get(i).now);
        }
        return least - base(index);
    }

    /**
     * The index of the move of the side that begins with which it wins most for good, or -1. A pawn that becomes a queen
     * counts like a capture.
     */
    int decisive() {
        int found = -1, most = 0;
        for (int i = 0; i < steps.size(); i += 2) {
            if (steps.get(i).now <= steps.get(i).was || won(i) <= most) continue;
            most = won(i);
            found = i;
        }
        return found;
    }
}
