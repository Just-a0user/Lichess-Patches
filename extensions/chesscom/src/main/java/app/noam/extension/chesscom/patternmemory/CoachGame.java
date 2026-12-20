package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

/** A reviewed game. Plain data, no Android types. */
public final class CoachGame {
    public String id;
    public String white, black, date, result, link;
    public String startFen;
    public List<CoachPly> plies = new ArrayList<>();
}
