package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Which of your games the list shows. Plain Java. */
final class GameFilter {
    static final int ALL = 0, WON = 1, LOST = 2, DRAWN = 3;
    static final int WHITE = 1, BLACK = 2;

    /** One of {@link #ALL}, {@link #WON}, {@link #LOST}, {@link #DRAWN}. */
    int result;
    /** One of {@link #ALL}, {@link #WHITE}, {@link #BLACK}. */
    int colour;
    /** One time control as in {@link Repeated#timeClass}, or 0 for all. */
    int time;
    /** Only games in which you blundered. */
    boolean blunders;
    /** Words that all have to be in the opponent's name, the opening, the date or your note. */
    String words = "";

    /** The choices without the words, which are for the moment. */
    static GameFilter decode(String text) {
        GameFilter filter = new GameFilter();
        if (text != null && text.matches("[0-3]:[0-2]:[01248]:[01]")) {
            String[] f = text.split(":");
            filter.result = Integer.parseInt(f[0]);
            filter.colour = Integer.parseInt(f[1]);
            filter.time = Integer.parseInt(f[2]);
            filter.blunders = f[3].equals("1");
        }
        return filter;
    }

    String encode() {
        return result + ":" + colour + ":" + time + ":" + (blunders ? 1 : 0);
    }

    boolean empty() {
        return result == ALL && colour == ALL && time == 0 && !blunders && words.trim().isEmpty();
    }

    /** @param notes your notes by {@link CoachGame#key} */
    List<CoachGame> of(List<CoachGame> games, String user, Map<String, String> notes) {
        List<CoachGame> shown = new ArrayList<>();
        for (CoachGame game : games) if (fits(game, user, notes)) shown.add(game);
        return shown;
    }

    boolean fits(CoachGame game, String user, Map<String, String> notes) {
        Boolean white = PatternMiner.sideOf(game, user);
        // A game between others was neither won nor lost by you.
        if (white == null && (result != ALL || colour != ALL || blunders)) return false;
        if (colour != ALL && white != (colour == WHITE)) return false;
        if (result != ALL && result(game, white) != result) return false;
        if (time != 0 && Repeated.timeClass(game) != time) return false;
        if (blunders && !blundered(game, white)) return false;
        StringBuilder text = new StringBuilder();
        // Your own name is in every game.
        String[] parts = {Boolean.TRUE.equals(white) ? null : game.white, Boolean.FALSE.equals(white) ? null : game.black,
            game.opening, Texts.date(game.date), notes == null ? null : notes.get(CoachGame.key(game))};
        for (String part : parts) if (part != null) text.append(part.toLowerCase(Locale.GERMAN)).append('\n');
        for (String word : words.trim().toLowerCase(Locale.GERMAN).split("\\s+")) if (text.indexOf(word) < 0) return false;
        return true;
    }

    /** {@link #ALL} for a game without a result. */
    static int result(CoachGame game, boolean white) {
        if (game.result == null) return ALL;
        if (game.result.startsWith("1/2")) return DRAWN;
        if (!game.result.equals("1-0") && !game.result.equals("0-1")) return ALL;
        return game.result.equals("1-0") == white ? WON : LOST;
    }

    private static boolean blundered(CoachGame game, boolean white) {
        for (CoachPly ply : game.plies) if (ply.white == white && "blunder".equals(ply.judgment)) return true;
        return false;
    }

    /** The time controls that are there, for the choices; empty when there is only one. */
    static List<Integer> times(List<CoachGame> games) {
        List<Integer> times = new ArrayList<>();
        for (CoachGame game : games) {
            int time = Repeated.timeClass(game);
            if (time != 0 && !times.contains(time)) times.add(time);
        }
        Collections.sort(times);
        return times.size() < 2 ? new ArrayList<>() : times;
    }

    static String time(int time) {
        return time == Repeated.BULLET ? "Bullet" : time == Repeated.BLITZ ? "Blitz" : time == Repeated.RAPID ? "Rapid" : "Täglich";
    }
}
