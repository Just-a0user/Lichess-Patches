package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** How to play so that you learn from it: slower games, and a break after a bad run. Plain Java. */
final class PlayAdvice {
    private static final int LATEST = 20, FEW = 5, RUN = 3;
    /** Losses further apart than this are no run, in seconds. */
    private static final long APART = 3 * 3600;

    private PlayAdvice() {}

    /** One tip, or null when there is nothing to say. {@code now} is in seconds since 1970. */
    static String of(List<CoachGame> games, String user, long now) {
        List<CoachGame> newest = new ArrayList<>();
        for (CoachGame game : games) if (PatternMiner.sideOf(game, user) != null) newest.add(game);
        Collections.sort(newest, (a, b) -> Badges.order(b).compareTo(Badges.order(a)));
        int lost = 0;
        long last = now;
        for (CoachGame game : newest) {
            if (game.end == 0 || last - game.end > APART
                || GameFilter.result(game, PatternMiner.sideOf(game, user)) != GameFilter.LOST) break;
            last = game.end;
            lost++;
        }
        if (lost >= RUN) {
            return Texts.upper(Texts.number(lost)) + " Niederlagen nacheinander. Mach eine kurze Pause und schau dir eine davon in Ruhe an.";
        }
        int fast = 0, known = 0;
        for (CoachGame game : newest.subList(0, Math.min(LATEST, newest.size()))) {
            int time = Repeated.timeClass(game);
            if (time == 0) continue;
            known++;
            if (time == Repeated.BULLET || time == Repeated.BLITZ) fast++;
        }
        if (known < FEW || fast * 2 <= known) return null;
        return fast + " deiner letzten " + known + " Partien waren Bullet oder Blitz. Zum Lernen ist Rapid mit 10 oder 15 Minuten besser: "
            + "Da hast du Zeit für die drei Fragen vor jedem Zug.";
    }
}
