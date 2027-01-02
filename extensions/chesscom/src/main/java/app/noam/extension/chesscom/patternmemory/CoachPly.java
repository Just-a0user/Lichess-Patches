package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

/** One played move with the engine's verdict. Plain data, no Android types. */
public final class CoachPly {
    /** Move in UCI, e.g. "e2e4". */
    public String uci;
    /** Half-move number in the game, 0-based. */
    public int index;
    /** True when White made the move. */
    public boolean white;
    /** Full FEN of the position before the move. */
    public String fenBefore;
    /** White-POV evaluation in pawns before and after; a forced mate is +/-(99 - n). */
    public float scoreBefore, scoreAfter;
    /** "inaccuracy", "mistake", "blunder" or null. */
    public String judgment;
    /** The engine's better move in UCI, or null. */
    public String bestMove;
    /** Other moves in UCI that were as good as the engine's; only looked up where a mistake was made. */
    public List<String> alternatives = new ArrayList<>();
    /** Seconds left on the mover's clock after the move, or -1 when unknown. */
    public float clock = -1f;
    /** How the game goes on after the move (engine line, UCI); first entry is the opponent's reply. */
    public List<String> lineAfter = new ArrayList<>();
    /** The review marked it Tricky: fine, and only one reply is good. Not stored. */
    public boolean tricky;
    /** The special marks, named as chess.com does. */
    public static final String BRILLIANT = "brilliant", GREAT = "greatFind", TRICKY = "tricky";

    /** One of the special marks, or null. Not stored with the game, see Marks. */
    public String mark;
    /** The move played before this one, or null; see {@link CoachGame#connect()}. Not stored. */
    public CoachPly before;

    /** What the mover lost with this move, in pawns, never below zero. */
    public float loss() {
        float swing = white ? scoreBefore - scoreAfter : scoreAfter - scoreBefore;
        return Math.max(0f, swing);
    }

    public boolean isMistake() {
        return judgment != null && !judgment.isEmpty();
    }
}
