package app.noam.extension.chesscom.patternmemory;

/** A position from one of your own games where you went wrong. */
public final class Puzzle {
    public String fen;
    public boolean whiteToMove;
    /** The engine's move in UCI (the solution) and in SAN. */
    public String solutionUci, solutionSan;
    /** Other moves in UCI that are as good as the solution. */
    public java.util.List<String> alternatives = new java.util.ArrayList<>();
    /** What you played instead, in UCI and in SAN. */
    public String playedUci, playedSan;
    /** Both moves in words, "Springer e5 nach f3". */
    public String solutionText, playedText;
    /** A threat to see: the opponent is to move, and the solution is what they do. */
    public boolean threat;
    /** A forced mate to find: in one move or in two; 0 for the other puzzles. */
    public int mate;
    /** Nothing to find: every safe move is right. */
    boolean calm;
    /** From Lichess, not from your games: practice that is not scheduled. */
    boolean extra;
    public Motif motif;
    /** In how many of your games this position went wrong. */
    int times = 1;
    /** How hard the solution is to see, from {@link Choice#EASY} to {@link Choice#HARD}. */
    int hardness;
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
    /** Whether a move in UCI solves the puzzle: the engine's own, or one just as good. */
    public boolean solvedBy(String uci) {
        return uci != null && (uci.equals(solutionUci) || alternatives.contains(uci));
    }

    /** Your colour, whoever is to move. */
    public boolean yourWhite() {
        return whiteToMove != threat;
    }

    /** The move the explanation is about, for playing it on the board; null when the explanation is only about the solution. */
    CoachPly source;

    /** The game it is from. */
    CoachGame game;

    /** Half-move number (0-based) in the game. */
    public int ply;
}
