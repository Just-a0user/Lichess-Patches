package app.noam.extension.chesscom.patternmemory;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import app.noam.extension.chesscom.lichesspuzzle.San;

/**
 * Your finished games from chess.com's public data (api.chess.com): the same games chess.com's own
 * archive shows, newest first. Only a user name is sent; nothing about the phone or the account.
 */
public final class GameFetcher {
    private static final String API = "https://api.chess.com/pub/player/";
    private static final int CONNECT_MS = 10_000, READ_MS = 25_000;
    /** The most months looked at, newest first, before giving up on finding more games. */
    private static final int MAX_MONTHS = 60;
    /** A game this short was aborted or abandoned: nothing to learn from it. */
    private static final int MIN_PLIES = 8;

    private GameFetcher() {}

    /** One finished game, its moves already in UCI. */
    public static final class Raw {
        public String link, white, black, date, result, timeClass;
        public boolean rated;
        /** When it ended, in seconds since 1970, and the opening's name; 0 and null when unknown. */
        public long end;
        public String opening;
        public List<String> uci = new ArrayList<>();
        /** The mover's clock after every move, or empty; and the time control, 0 when unknown. */
        public List<Float> clocks = new ArrayList<>();
        public int baseSeconds, incrementSeconds;
        /** chess.com's own accuracy, NaN when it has not reviewed the game. */
        public float chesscomWhite = Float.NaN, chesscomBlack = Float.NaN;

        /** Any finished game's PGN; null when it cannot be replayed from the normal position. */
        public static Raw of(String pgn, String link) {
            List<String> sans = PgnMoves.sans(pgn);
            if (sans == null || sans.isEmpty()) return null;
            List<String> uci = San.uci(FenReplay.START, sans);
            if (uci.size() != sans.size()) return null;
            Raw raw = new Raw();
            raw.link = link != null ? link : PgnMoves.header(pgn, "Link");
            raw.white = PgnMoves.header(pgn, "White");
            raw.black = PgnMoves.header(pgn, "Black");
            raw.date = PgnMoves.header(pgn, "Date");
            raw.result = PgnMoves.header(pgn, "Result");
            raw.opening = PgnMoves.opening(PgnMoves.header(pgn, "ECOUrl"));
            raw.uci = uci;
            int[] control = PgnMoves.timeControl(PgnMoves.header(pgn, "TimeControl"));
            raw.clocks = PgnMoves.clocks(pgn, uci.size());
            if (!raw.clocks.isEmpty()) {
                raw.baseSeconds = control[0];
                raw.incrementSeconds = control[1];
            }
            return raw;
        }

        /** An analysed game as it came in, to analyse it again. */
        public static Raw of(CoachGame game) {
            Raw raw = new Raw();
            raw.link = game.link;
            raw.white = game.white;
            raw.black = game.black;
            raw.date = game.date;
            raw.result = game.result;
            raw.end = game.end;
            raw.opening = game.opening;
            raw.baseSeconds = game.baseSeconds;
            raw.incrementSeconds = game.incrementSeconds;
            raw.chesscomWhite = game.chesscomWhite;
            raw.chesscomBlack = game.chesscomBlack;
            for (CoachPly ply : game.plies) {
                raw.uci.add(ply.uci);
                if (game.baseSeconds > 0) raw.clocks.add(ply.clock);
            }
            return raw;
        }
    }

    public static final int ALL = Integer.MAX_VALUE;

    public interface Cancel {
        boolean cancelled();
    }

    /**
     * Up to {@code max} games the coach has not kept yet, newest first; {@link #ALL} looks at every month.
     *
     * @param classes  the time classes wanted, as CoachSettings bits
     * @param known    the keys (CoachStore.key) of games that need no analysis
     * @param seen     filled with the known games that came by, for their clocks and chess.com's accuracy
     */
    public static List<Raw> fetch(String user, int max, int classes, boolean ratedOnly, Set<String> known,
                                  Map<String, Raw> seen, Cancel cancel) throws IOException {
        return fetch(user, max, classes, ratedOnly, known, seen, 0, cancel);
    }

    /** As above, but only games that ended after {@code since} (seconds since 1970). */
    static List<Raw> fetch(String user, int max, int classes, boolean ratedOnly, Set<String> known,
                           Map<String, Raw> seen, long since, Cancel cancel) throws IOException {
        List<Raw> found = new ArrayList<>();
        String name = URLEncoder.encode(user.toLowerCase(Locale.ROOT), "UTF-8");
        JSONArray archives;
        try {
            archives = new JSONObject(get(API + name + "/games/archives")).getJSONArray("archives");
        } catch (JSONException e) {
            throw new IOException("Chess.com hat keine Partien für diesen Namen geliefert.", e);
        }
        SimpleDateFormat pgnDate = new SimpleDateFormat("yyyy.MM.dd", Locale.ROOT);
        pgnDate.setTimeZone(TimeZone.getTimeZone("UTC"));

        int monthLimit = max == ALL ? ALL : Math.min(MAX_MONTHS, Math.max(12, max / 8));
        boolean past = false;
        for (int a = archives.length() - 1, months = 0; !past && a >= 0 && months < monthLimit && found.size() < max; a--, months++) {
            if (cancel != null && cancel.cancelled()) break;
            JSONArray games;
            try {
                games = new JSONObject(get(archives.getString(a))).getJSONArray("games");
            } catch (JSONException e) {
                continue;
            }
            // A month lists its games oldest first.
            for (int g = games.length() - 1; g >= 0 && found.size() < max; g--) {
                try {
                    JSONObject game = games.getJSONObject(g);
                    if (since > 0 && game.optLong("end_time", Long.MAX_VALUE) <= since) {
                        past = true;
                        break;
                    }
                    Raw raw = convert(game, user, classes, ratedOnly, pgnDate);
                    if (raw == null) continue;
                    String key = CoachStore.key(raw.link, String.join(" ", raw.uci));
                    if (known.contains(key)) {
                        seen.put(key, raw);
                        continue;
                    }
                    found.add(raw);
                } catch (JSONException | RuntimeException ignored) {
                    // One odd game is no reason to lose the others.
                }
            }
        }
        return found;
    }

    /** When the newest of the games ended, 0 when no one knows. */
    static long newest(List<CoachGame> games) {
        long newest = 0;
        for (CoachGame game : games) newest = Math.max(newest, game.end);
        return newest;
    }

    /** The newest game that ended at or after {@code since} (seconds since 1970), from the latest month; or null. */
    static Raw latest(String user, int classes, boolean ratedOnly, long since) throws IOException {
        String name = URLEncoder.encode(user.toLowerCase(Locale.ROOT), "UTF-8");
        SimpleDateFormat pgnDate = new SimpleDateFormat("yyyy.MM.dd", Locale.ROOT);
        pgnDate.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            JSONArray archives = new JSONObject(get(API + name + "/games/archives")).getJSONArray("archives");
            if (archives.length() == 0) return null;
            JSONArray games = new JSONObject(get(archives.getString(archives.length() - 1))).getJSONArray("games");
            for (int g = games.length() - 1; g >= 0; g--) {
                JSONObject game = games.getJSONObject(g);
                if (game.optLong("end_time") < since) return null;
                Raw raw = convert(game, user, classes, ratedOnly, pgnDate);
                if (raw != null) return raw;
            }
            return null;
        } catch (JSONException e) {
            throw new IOException("The latest games could not be read", e);
        }
    }

    /** The address of a game known only by its moves, looked up in the month it was played; or null. */
    public static String link(Raw game) throws IOException {
        String user = CoachSettings.username();
        if (!user.equalsIgnoreCase(game.white) && !user.equalsIgnoreCase(game.black)) return null;
        if (game.date == null || !game.date.matches("\\d{4}\\.\\d{2}\\.\\d{2}")) return null;
        String month = game.date.substring(0, 4) + "/" + game.date.substring(5, 7);
        try {
            JSONArray games = new JSONObject(get(API + URLEncoder.encode(user.toLowerCase(Locale.ROOT), "UTF-8")
                + "/games/" + month)).getJSONArray("games");
            for (int g = games.length() - 1; g >= 0; g--) {
                JSONObject one = games.getJSONObject(g);
                List<String> sans = PgnMoves.sans(one.optString("pgn", ""));
                if (sans == null || sans.size() != game.uci.size()) continue;
                if (San.uci(FenReplay.START, sans).equals(game.uci)) return one.optString("url", null);
            }
            return null;
        } catch (JSONException e) {
            throw new IOException("The month's games could not be read", e);
        }
    }

    private static Raw convert(JSONObject game, String user, int classes, boolean ratedOnly, SimpleDateFormat pgnDate)
            throws JSONException {
        if (!"chess".equals(game.optString("rules", "chess"))) return null;
        String timeClass = game.optString("time_class", "");
        if ((classes & bit(timeClass)) == 0) return null;
        boolean rated = game.optBoolean("rated", true);
        if (ratedOnly && !rated) return null;
        JSONObject white = game.getJSONObject("white"), black = game.getJSONObject("black");
        String whiteName = white.getString("username"), blackName = black.getString("username");
        if (!whiteName.equalsIgnoreCase(user) && !blackName.equalsIgnoreCase(user)) return null;

        String pgn = game.optString("pgn", "");
        List<String> sans = PgnMoves.sans(pgn);
        if (sans == null || sans.size() < MIN_PLIES) return null;
        List<String> uci = San.uci(FenReplay.START, sans);
        if (uci.size() != sans.size()) return null;

        Raw raw = new Raw();
        raw.link = game.optString("url", null);
        raw.white = whiteName;
        raw.black = blackName;
        raw.timeClass = timeClass;
        raw.rated = rated;
        raw.uci = uci;
        int[] control = PgnMoves.timeControl(game.optString("time_control", ""));
        raw.clocks = PgnMoves.clocks(pgn, uci.size());
        if (!raw.clocks.isEmpty()) {
            raw.baseSeconds = control[0];
            raw.incrementSeconds = control[1];
        }
        JSONObject accuracies = game.optJSONObject("accuracies");
        if (accuracies != null) {
            raw.chesscomWhite = (float) accuracies.optDouble("white", Double.NaN);
            raw.chesscomBlack = (float) accuracies.optDouble("black", Double.NaN);
        }
        long end = game.optLong("end_time", 0);
        raw.end = end;
        raw.opening = PgnMoves.opening(PgnMoves.header(pgn, "ECOUrl"));
        raw.date = end > 0 ? pgnDate.format(new Date(end * 1000)) : PgnMoves.header(pgn, "Date");
        if ("win".equals(white.optString("result"))) raw.result = "1-0";
        else if ("win".equals(black.optString("result"))) raw.result = "0-1";
        else raw.result = "1/2-1/2";
        return raw;
    }

    private static int bit(String timeClass) {
        switch (timeClass) {
            case "bullet": return CoachSettings.BULLET;
            case "blitz": return CoachSettings.BLITZ;
            case "rapid": return CoachSettings.RAPID;
            case "daily": return CoachSettings.DAILY;
            default: return 0;
        }
    }

    private static String get(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setConnectTimeout(CONNECT_MS);
            connection.setReadTimeout(READ_MS);
            connection.setRequestProperty("User-Agent", "PatternMemoryCoach/1.0 (Android patch; post-game analysis only)");
            connection.setRequestProperty("Accept", "application/json");
            int code = connection.getResponseCode();
            if (code == 404) throw new IOException("Diesen Chess.com-Namen gibt es nicht. Prüf ihn in den Einstellungen.");
            if (code == 429) throw new IOException("Chess.com bremst gerade. Versuch es in ein paar Minuten noch mal.");
            if (code != 200) throw new IOException("Chess.com antwortet mit Fehler " + code + ".");
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[1 << 15];
                int read;
                while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            connection.disconnect();
        }
    }
}
