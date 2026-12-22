package app.noam.extension.chesscom.patternmemory;

public enum Phase {
    OPENING("Eröffnung"), MIDDLEGAME("Mittelspiel"), ENDGAME("Endspiel");

    public final String label;

    Phase(String label) {
        this.label = label;
    }
}
