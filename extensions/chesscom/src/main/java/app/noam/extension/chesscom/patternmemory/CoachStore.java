package app.noam.extension.chesscom.patternmemory;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Utils;

/**
 * The games the coach analysed itself, kept on this phone so each one is analysed once. Positions
 * are not stored: they are replayed from the moves when the games are loaded.
 */
public final class CoachStore {
    private static final String FILE = "pattern_memory_games.json";
    /** The part of a line after a move that is worth keeping. */
    private static final int LINE_MOVES = 8;

    private CoachStore() {}

    public static String key(CoachGame game) {
        return CoachGame.key(game);
    }

    public static String key(String link, String moves) {
        return CoachGame.key(link, moves);
    }

    public static synchronized List<CoachGame> load(Context context) {
        List<CoachGame> games = new ArrayList<>();
        File file = new File(context.getFilesDir(), FILE);
        if (!file.exists()) return games;
        try (FileInputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[1 << 16];
            int read;
            while ((read = in.read(buffer)) > 0) bytes.write(buffer, 0, read);
            JSONArray array = new JSONArray(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            for (int i = 0; i < array.length(); i++) {
                CoachGame game = fromJson(array.getJSONObject(i));
                if (game != null) games.add(game);
            }
        } catch (IOException | JSONException | RuntimeException e) {
            Utils.logError("The Pattern Memory games could not be read", e);
        }
        return games;
    }

    /** Adds games to the ones already kept; a game analysed again replaces its older analysis. */
    public static synchronized void add(Context context, List<CoachGame> added) {
        List<CoachGame> all = load(context);
        for (CoachGame game : added) {
            String key = key(game);
            int at = -1;
            for (int i = 0; i < all.size() && at < 0; i++) if (key(all.get(i)).equals(key)) at = i;
            if (at < 0) all.add(game);
            else all.set(at, game);
        }
        write(context, all);
    }

    /** Fills in the clocks of games analysed before the coach kept them. */
    public static synchronized void addClocks(Context context, java.util.Map<String, GameFetcher.Raw> raws) {
        if (raws.isEmpty()) return;
        List<CoachGame> all = load(context);
        boolean changed = false;
        for (CoachGame game : all) {
            GameFetcher.Raw raw = game.baseSeconds > 0 ? null : raws.get(key(game));
            if (raw == null || raw.baseSeconds <= 0 || raw.clocks.size() != game.plies.size()) continue;
            game.baseSeconds = raw.baseSeconds;
            game.incrementSeconds = raw.incrementSeconds;
            for (int i = 0; i < raw.clocks.size(); i++) game.plies.get(i).clock = raw.clocks.get(i);
            changed = true;
        }
        if (changed) write(context, all);
    }

    public static synchronized void clear(Context context) {
        File file = new File(context.getFilesDir(), FILE);
        if (file.exists() && !file.delete()) Utils.log("The Pattern Memory games could not be deleted");
        CoachSettings.setStoredGames(0);
    }

    private static void write(Context context, List<CoachGame> games) {
        try {
            JSONArray array = new JSONArray();
            for (CoachGame game : games) array.put(toJson(game));
            File file = new File(context.getFilesDir(), FILE + ".tmp");
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(array.toString().getBytes(StandardCharsets.UTF_8));
            }
            File target = new File(context.getFilesDir(), FILE);
            if (!file.renameTo(target)) Utils.log("The Pattern Memory games could not be saved");
            CoachSettings.setStoredGames(games.size());
        } catch (IOException | JSONException e) {
            Utils.logError("The Pattern Memory games could not be saved", e);
        }
    }

    private static JSONObject toJson(CoachGame game) throws JSONException {
        JSONObject json = new JSONObject();
        json.putOpt("white", game.white);
        json.putOpt("black", game.black);
        json.putOpt("date", game.date);
        json.putOpt("result", game.result);
        json.putOpt("link", game.link);
        json.put("depth", game.depth);
        json.put("base", game.baseSeconds);
        json.put("inc", game.incrementSeconds);
        JSONArray plies = new JSONArray();
        for (CoachPly ply : game.plies) {
            JSONObject p = new JSONObject();
            p.put("m", ply.uci);
            p.put("b", (double) ply.scoreBefore);
            p.put("a", (double) ply.scoreAfter);
            p.putOpt("j", ply.judgment);
            p.putOpt("best", ply.bestMove);
            if (ply.clock >= 0) p.put("c", (double) ply.clock);
            if (!ply.alternatives.isEmpty()) p.put("alt", new JSONArray(ply.alternatives));
            JSONArray line = new JSONArray();
            for (int i = 0; i < ply.lineAfter.size() && i < LINE_MOVES; i++) line.put(ply.lineAfter.get(i));
            p.put("l", line);
            plies.put(p);
        }
        json.put("plies", plies);
        return json;
    }

    private static CoachGame fromJson(JSONObject json) throws JSONException {
        JSONArray plies = json.getJSONArray("plies");
        List<String> moves = new ArrayList<>();
        for (int i = 0; i < plies.length(); i++) moves.add(plies.getJSONObject(i).getString("m"));
        // The position after the last move is not needed, so the replay stops at the last one.
        List<String> fens = FenReplay.fens(null, moves);
        if (fens.size() != moves.size()) return null;
        CoachGame game = new CoachGame();
        game.white = json.has("white") ? json.getString("white") : null;
        game.black = json.has("black") ? json.getString("black") : null;
        game.date = json.has("date") ? json.getString("date") : null;
        game.result = json.has("result") ? json.getString("result") : null;
        game.link = json.has("link") ? json.getString("link") : null;
        game.startFen = FenReplay.START;
        game.depth = json.optInt("depth", 0);
        game.baseSeconds = json.optInt("base", 0);
        game.incrementSeconds = json.optInt("inc", 0);
        for (int i = 0; i < plies.length(); i++) {
            JSONObject p = plies.getJSONObject(i);
            CoachPly ply = new CoachPly();
            ply.index = i;
            ply.uci = moves.get(i);
            ply.white = i % 2 == 0;
            ply.fenBefore = fens.get(i);
            ply.scoreBefore = (float) p.getDouble("b");
            ply.scoreAfter = (float) p.getDouble("a");
            ply.judgment = p.has("j") ? p.getString("j") : null;
            ply.bestMove = p.has("best") ? p.getString("best") : null;
            ply.clock = (float) p.optDouble("c", -1);
            JSONArray alternatives = p.optJSONArray("alt");
            for (int k = 0; alternatives != null && k < alternatives.length(); k++) ply.alternatives.add(alternatives.getString(k));
            JSONArray line = p.getJSONArray("l");
            for (int k = 0; k < line.length(); k++) ply.lineAfter.add(line.getString(k));
            game.plies.add(ply);
        }
        game.id = key(game);
        return game;
    }
}
