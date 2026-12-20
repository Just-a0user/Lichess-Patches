package app.noam.extension.chesscom.patternmemory;

public enum Phase {
    OPENING("Eroeffnung"), MIDDLEGAME("Mittelspiel"), ENDGAME("Endspiel");

    public final String label;

    Phase(String label) {
        this.label = label;
    }
}
