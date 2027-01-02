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
import java.lang.ref.SoftReference;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import app.noam.extension.chesscom.Utils;

/**
 * The games the coach analysed itself, kept on this phone so each one is analysed once. One file per game, so
 * a night over a thousand games does not write all of them again after every one. Positions are not stored:
 * they are replayed from the moves when the games are loaded.
 */
public final class CoachStore {
    private static final String DIR = "pattern_memory_games";
    /** Where older versions kept every game in one file. */
    private static final String OLD_FILE = "pattern_memory_games.json";
    /** The part of a line after a move that is worth keeping. */
    private static final int LINE_MOVES = 8;

    /** The games by key, as long as memory allows. */
    private static SoftReference<Map<String, CoachGame>> cache = new SoftReference<>(null);
    /** The same few moves come up in every game: one text for each saves most of the memory. */
    private static final Map<String, String> MOVES = new HashMap<>();

    private CoachStore() {}

    public static String key(CoachGame game) {
        return CoachGame.key(game);
    }

    public static String key(String link, String moves) {
        return CoachGame.key(link, moves);
    }

    /** The keys these games may come by; one saved without its address is known by its moves as well. */
    static java.util.Set<String> keys(List<CoachGame> games) {
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (CoachGame game : games) keys.add(key(game));
        return keys;
    }

    /** The key a fetched game is known by, or null when it is new. */
    static String known(java.util.Set<String> keys, GameFetcher.Raw raw) {
        String moves = String.join(" ", raw.uci), key = key(raw.link, moves);
        if (keys.contains(key)) return key;
        key = key(null, moves);
        return keys.contains(key) ? key : null;
    }

    public static synchronized List<CoachGame> load(Context context) {
        return new ArrayList<>(games(context).values());
    }

    private static Map<String, CoachGame> games(Context context) {
        Map<String, CoachGame> games = cache.get();
        if (games != null) return games;
        games = new HashMap<>();
        split(context);
        File[] files = directory(context).listFiles((dir, name) -> name.endsWith(".json"));
        for (File file : files == null ? new File[0] : files) {
            try {
                CoachGame game = fromJson(new JSONObject(read(file)));
                if (game != null) games.put(game.id, game);
            } catch (IOException | JSONException | RuntimeException e) {
                Utils.logError("A Pattern Memory game could not be read", e);
            }
        }
        cache = new SoftReference<>(games);
        CoachSettings.setStoredGames(games.size());
        return games;
    }

    /** Takes the one big file of older versions apart; it goes only after every game has its own. */
    private static void split(Context context) {
        File old = new File(context.getFilesDir(), OLD_FILE);
        if (!old.exists()) return;
        try {
            JSONArray array = new JSONArray(read(old));
            for (int i = 0; i < array.length(); i++) {
                JSONObject json = array.getJSONObject(i);
                CoachGame game = fromJson(json);
                if (game != null) write(context, game.id, json);
            }
        } catch (IOException e) {
            Utils.logError("The Pattern Memory games could not be moved", e);
            return;
        } catch (JSONException | RuntimeException e) {
            // Damaged: it would fail the same way every time, so it is put aside instead of read again.
            Utils.logError("The old Pattern Memory games could not be read", e);
            if (!old.renameTo(new File(context.getFilesDir(), OLD_FILE + ".old"))) Utils.log("The old games file stays");
            return;
        }
        if (!old.delete()) Utils.log("The old games file stays");
    }

    /** Adds games to the ones already kept; a game analysed again replaces its older analysis. */
    public static synchronized void add(Context context, List<CoachGame> added) {
        Map<String, CoachGame> all = games(context);
        for (CoachGame game : added) {
            game.connect().id = key(game);
            all.put(game.id, game);
            save(context, game);
        }
        CoachSettings.setStoredGames(all.size());
    }

    /** Fills in what chess.com knows about games analysed before the coach kept it: the clocks and its own accuracy. */
    public static synchronized void update(Context context, Map<String, GameFetcher.Raw> raws) {
        if (raws.isEmpty()) return;
        for (CoachGame game : games(context).values()) {
            GameFetcher.Raw raw = raws.get(game.id);
            if (raw == null) continue;
            boolean changed = false;
            if (game.baseSeconds == 0 && raw.baseSeconds > 0 && raw.clocks.size() == game.plies.size()) {
                game.baseSeconds = raw.baseSeconds;
                game.incrementSeconds = raw.incrementSeconds;
                for (int i = 0; i < raw.clocks.size(); i++) game.plies.get(i).clock = raw.clocks.get(i);
                changed = true;
            }
            if (!game.chesscomReviewed() && !Float.isNaN(raw.chesscomWhite) && !Float.isNaN(raw.chesscomBlack)) {
                game.chesscomWhite = raw.chesscomWhite;
                game.chesscomBlack = raw.chesscomBlack;
                changed = true;
            }
            if (game.end == 0 && raw.end > 0) {
                game.end = raw.end;
                changed = true;
            }
            if (game.opening == null && raw.opening != null) {
                game.opening = raw.opening;
                changed = true;
            }
            if (changed) save(context, game);
        }
    }

    public static synchronized void clear(Context context) {
        File[] files = directory(context).listFiles();
        for (File file : files == null ? new File[0] : files) {
            if (!file.delete()) Utils.log("A Pattern Memory game could not be deleted");
        }
        for (String name : new String[]{OLD_FILE, OLD_FILE + ".old"}) {
            File old = new File(context.getFilesDir(), name);
            if (old.exists() && !old.delete()) Utils.log("The old games file could not be deleted");
        }
        cache = new SoftReference<>(null);
        Marks.clear(context);
        CoachSettings.setStoredGames(0);
    }

    private static void save(Context context, CoachGame game) {
        try {
            write(context, game.id, toJson(game));
        } catch (IOException | JSONException e) {
            Utils.logError("A Pattern Memory game could not be saved", e);
        }
    }

    private static void write(Context context, String key, JSONObject json) throws IOException {
        File directory = directory(context);
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("No folder for the games");
        String name = fileName(key);
        File temporary = new File(directory, name + ".tmp"), target = new File(directory, name + ".json");
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(json.toString().getBytes(StandardCharsets.UTF_8));
        }
        if (!temporary.renameTo(target)) throw new IOException("Could not rename " + temporary.getName());
    }

    private static String read(File file) throws IOException {
        try (FileInputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[1 << 15];
            int read;
            while ((read = in.read(buffer)) > 0) bytes.write(buffer, 0, read);
            return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static File directory(Context context) {
        return new File(context.getFilesDir(), DIR);
    }

    private static String fileName(String key) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-1").digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(Character.forDigit(b >> 4 & 15, 16)).append(Character.forDigit(b & 15, 16));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static JSONObject toJson(CoachGame game) throws JSONException {
        JSONObject json = new JSONObject();
        json.putOpt("white", game.white);
        json.putOpt("black", game.black);
        json.putOpt("date", game.date);
        json.putOpt("result", game.result);
        json.putOpt("link", game.link);
        if (game.end > 0) json.put("end", game.end);
        json.putOpt("eco", game.opening);
        json.put("depth", game.depth);
        json.put("base", game.baseSeconds);
        json.put("inc", game.incrementSeconds);
        if (game.chesscomReviewed()) {
            json.put("cw", (double) game.chesscomWhite);
            json.put("cb", (double) game.chesscomBlack);
        }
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

    static CoachGame fromJson(JSONObject json) throws JSONException {
        JSONArray plies = json.getJSONArray("plies");
        List<String> moves = new ArrayList<>();
        for (int i = 0; i < plies.length(); i++) moves.add(shared(plies.getJSONObject(i).getString("m")));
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
        game.end = json.optLong("end", 0);
        game.opening = json.has("eco") ? json.getString("eco") : null;
        game.depth = json.optInt("depth", 0);
        game.baseSeconds = json.optInt("base", 0);
        game.incrementSeconds = json.optInt("inc", 0);
        game.chesscomWhite = (float) json.optDouble("cw", Double.NaN);
        game.chesscomBlack = (float) json.optDouble("cb", Double.NaN);
        for (int i = 0; i < plies.length(); i++) {
            JSONObject p = plies.getJSONObject(i);
            CoachPly ply = new CoachPly();
            ply.index = i;
            ply.uci = moves.get(i);
            ply.white = i % 2 == 0;
            ply.fenBefore = fens.get(i);
            ply.scoreBefore = (float) p.getDouble("b");
            ply.scoreAfter = (float) p.getDouble("a");
            ply.judgment = p.has("j") ? shared(p.getString("j")) : null;
            ply.bestMove = p.has("best") ? shared(p.getString("best")) : null;
            ply.clock = (float) p.optDouble("c", -1);
            JSONArray alternatives = p.optJSONArray("alt");
            for (int k = 0; alternatives != null && k < alternatives.length(); k++) ply.alternatives.add(shared(alternatives.getString(k)));
            JSONArray line = p.getJSONArray("l");
            for (int k = 0; k < line.length(); k++) ply.lineAfter.add(shared(line.getString(k)));
            game.plies.add(ply);
        }
        game.connect().id = key(game);
        return game;
    }

    private static String shared(String text) {
        // Map.putIfAbsent is not there before Android 7.
        String known = MOVES.get(text);
        if (known == null) MOVES.put(text, text);
        return known == null ? text : known;
    }
}
