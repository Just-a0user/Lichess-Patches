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
    ALLOWED_SKEWER("Spieß zugelassen"),
    OPENING_MISTAKE("Eröffnungsfehler"),
    ENDGAME_MISTAKE("Endspielfehler"),
    POSITIONAL("Stellungsfehler"),
    BAD_TRADE("Schlechter Tausch"),
    ALLOWED_ATTACK("Angriff übersehen"),
    MISSED_TACTIC("Taktik verpasst"),
    STALEMATE("Sieg verschenkt");

    public final String label;

    Motif(String label) {
        this.label = label;
    }
}
