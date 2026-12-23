package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A reviewed game. Plain data, no Android types. */
public final class CoachGame {
    private static final Pattern GAME_ID = Pattern.compile("(live|daily)/(\\d+)");

    public String id;
    public String white, black, date, result, link;
    public String startFen;
    /** When the game ended, in seconds since 1970; 0 when unknown. */
    public long end;
    /** The opening's name as chess.com gives it, or null. */
    public String opening;
    /** The time control; 0 when unknown or a daily game. */
    public int baseSeconds, incrementSeconds;
    /** The depth the coach searched at; 0 for games analysed before it was kept. */
    public int depth;
    /** chess.com's own accuracy in percent when it reviewed the game, else NaN. */
    public float chesscomWhite = Float.NaN, chesscomBlack = Float.NaN;
    public List<CoachPly> plies = new ArrayList<>();

    /** Lets every move know the one before it, which holds the engine's line for the better move. */
    public CoachGame connect() {
        for (int i = 1; i < plies.size(); i++) plies.get(i).before = plies.get(i - 1);
        return this;
    }

    public boolean chesscomReviewed() {
        return !Float.isNaN(chesscomWhite) && !Float.isNaN(chesscomBlack);
    }

    /** The same game under the same key whoever saved it: chess.com's own game number, else its moves. */
    public static String key(CoachGame game) {
        StringBuilder moves = new StringBuilder();
        for (CoachPly ply : game.plies) moves.append(ply.uci).append(' ');
        return key(game.link, moves.toString());
    }

    public static String key(String link, String moves) {
        if (link != null) {
            Matcher m = GAME_ID.matcher(link);
            if (m.find()) return m.group(1) + "/" + m.group(2);
        }
        return "moves:" + moves.trim();
    }
}
