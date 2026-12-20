package app.noam.extension.chesscom.patternmemory;

/** Why a move was bad. Detected with plain board geometry and the engine's line, never by guessing. */
public enum Motif {
    MISSED_MATE("Matt verpasst"),
    ALLOWED_MATE("Matt zugelassen"),
    HANGING_PIECE("Figur eingestellt"),
    IGNORED_THREAT("Drohung ignoriert"),
    MISSED_CAPTURE("Gewinn verpasst"),
    ALLOWED_FORK("Gabel zugelassen"),
    ALLOWED_PIN("Fesselung zugelassen"),
    ALLOWED_SKEWER("Spiess zugelassen"),
    OPENING_MISTAKE("Eroeffnungsfehler"),
    ENDGAME_MISTAKE("Endspielfehler"),
    POSITIONAL("Stellungsfehler");

    public final String label;

    Motif(String label) {
        this.label = label;
    }
}
