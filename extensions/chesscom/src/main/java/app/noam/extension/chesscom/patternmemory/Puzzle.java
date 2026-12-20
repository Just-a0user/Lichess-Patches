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
    /** Half-move number (0-based) in the game. */
    public int ply;
}
