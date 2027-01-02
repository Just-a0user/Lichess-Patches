package app.noam.extension.chesscom.patternmemory;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import app.noam.extension.chesscom.Utils;

/**
 * Which moves of a game are Brilliant, Great or Tricky, kept apart from the analysis itself: one small file for all
 * games, so that finding them never touches an analysis. A game that is not in it was not looked through yet.
 */
public final class Marks {
    public static final String BRILLIANT = CoachPly.BRILLIANT, GREAT = CoachPly.GREAT, TRICKY = CoachPly.TRICKY;
    private static final List<String> SPECIAL = Arrays.asList(BRILLIANT, GREAT, TRICKY);
    /** The number goes up when the rules for the marks change; everything is looked through again then. */
    private static final String FILE = "pattern_memory_marks_1.json";

    private static JSONObject known;

    private Marks() {}

    /** The games' special moves by game, as "12:brilliant 31:greatFind". */
    private static JSONObject known(Context context) {
        if (known != null) return known;
        File file = new File(context.getFilesDir(), FILE);
        known = new JSONObject();
        if (!file.isFile()) return known;
        try (FileInputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[1 << 15];
            int read;
            while ((read = in.read(buffer)) > 0) bytes.write(buffer, 0, read);
            known = new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            Utils.logError("The special moves could not be read", e);
        }
        return known;
    }

    public static synchronized boolean has(Context context, String game) {
        return known(context).has(game);
    }

    /** Remembers a game's marks, one per move; {@link #save} writes them down. */
    public static synchronized void put(Context context, String game, String[] marks) {
        try {
            known(context).put(game, text(marks));
        } catch (JSONException e) {
            Utils.logError("The special moves could not be kept", e);
        }
    }

    /** The mark when it is one of the three, else null. */
    public static String special(String mark) {
        return SPECIAL.contains(mark) ? mark : null;
    }

    static String text(String[] marks) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < marks.length; i++) {
            if (!SPECIAL.contains(marks[i])) continue;
            if (text.length() > 0) text.append(' ');
            text.append(i).append(':').append(marks[i]);
        }
        return text.toString();
    }

    public static synchronized void save(Context context) {
        File file = new File(context.getFilesDir(), FILE), temporary = new File(file.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(known(context).toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Utils.logError("The special moves could not be saved", e);
            return;
        }
        if (!temporary.renameTo(file)) Utils.log("The special moves could not be saved");
    }

    static synchronized void clear(Context context) {
        known = new JSONObject();
        if (!new File(context.getFilesDir(), FILE).delete()) Utils.log("There were no special moves to delete");
    }

    /** Writes the marks that are known onto the games' moves. */
    public static synchronized void apply(Context context, List<CoachGame> games) {
        JSONObject all = known(context);
        for (CoachGame game : games) {
            String text = all.optString(CoachGame.key(game), null);
            if (text != null) apply(game, text);
        }
    }

    static void apply(CoachGame game, String text) {
        for (CoachPly ply : game.plies) ply.mark = null;
        if (text.isEmpty()) return;
        for (String entry : text.split(" ")) {
            int colon = entry.indexOf(':');
            int index = Integer.parseInt(entry.substring(0, colon));
            if (index >= game.plies.size()) continue;
            CoachPly ply = game.plies.get(index);
            ply.mark = entry.substring(colon + 1);
            ply.tricky = TRICKY.equals(ply.mark);
        }
    }

    /** A special move with the game it was played in. */
    static final class Found {
        final CoachGame game;
        final CoachPly ply;

        Found(CoachGame game, CoachPly ply) {
            this.game = game;
            this.ply = ply;
        }
    }

    /** Your special moves in the games' order; {@code mark} null is every kind. */
    static List<Found> of(List<CoachGame> games, String user, String mark) {
        List<Found> found = new ArrayList<>();
        for (CoachGame game : games) {
            Boolean white = PatternMiner.sideOf(game, user);
            for (CoachPly ply : game.plies) {
                if (ply.mark == null || white != null && ply.white != white) continue;
                if (mark == null || mark.equals(ply.mark)) found.add(new Found(game, ply));
            }
        }
        return found;
    }

    static String sign(String mark) {
        return BRILLIANT.equals(mark) ? "!!" : GREAT.equals(mark) ? "!" : "!?";
    }

    static String name(String mark) {
        return BRILLIANT.equals(mark) ? "Brillant" : GREAT.equals(mark) ? "Großartig" : "Trickreich";
    }

    static int color(String mark) {
        return BRILLIANT.equals(mark) ? 0xFF26C2A3 : GREAT.equals(mark) ? 0xFF749BBF : 0xFFB58AD6;
    }

    /** "2 brillant, 11 großartig", or empty. */
    static String count(List<Found> found) {
        StringBuilder text = new StringBuilder();
        for (String mark : SPECIAL) {
            int count = 0;
            for (Found one : found) if (mark.equals(one.ply.mark)) count++;
            if (count == 0) continue;
            if (text.length() > 0) text.append(", ");
            text.append(count).append(' ').append(name(mark).toLowerCase(java.util.Locale.GERMAN));
        }
        return text.toString();
    }
}
