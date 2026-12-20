package app.noam.extension.chesscom.patternmemory;

/** A position from one of your own games where you went wrong. */
public final class Puzzle {
    public String fen;
    public boolean whiteToMove;
    /** The engine's move in UCI (the solution) and in SAN. */
    public String solutionUci, solutionSan;
    /** What you played instead, in SAN. */
    public String playedSan;
    public Motif motif;
    public String explanation;
    public float loss;
    public String gameLink, gameDate, opponent;
    /** "inaccuracy", "mistake" or "blunder": what the move you played was. */
    public String judgment;
    /**
     * The position one move earlier and the opponent's move from it, which chess.com's puzzle screen
     * plays first; null for the first move of a game, which has nothing before it.
     */
    public String setupFen, setupUci;
    /** The same puzzle under the same key across analyses: the game and the move. */
    public String key;
    /** Half-move number (0-based) in the game. */
    public int ply;
}
