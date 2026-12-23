package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;

/**
 * The name you are signed in with on chess.com, read from the app itself so nobody has to type it: from the
 * running session, else from what the app keeps about it. It stays on the phone. A name typed in wins.
 */
public final class CoachUser {
    private static final String FOUND = "coach_user_found";
    private static final String LOGIN = "com.chess.net.model.LoginData";
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{2,24}");
    private static final Pattern JSON_NAME = Pattern.compile("\"username\"\\s*:\\s*\"([^\"]+)\"");

    private static volatile Object session;
    private static boolean logged, scanned;

    private CoachUser() {}

    /** The app's session store, handed over by the patch each time the app asks it for the membership. */
    public static void session(Object store) {
        if (store != session) session = store;
    }

    /** The name found last, or an empty text. */
    static String found() {
        SharedPreferences preferences = Features.preferences();
        String name = preferences == null ? null : preferences.getString(FOUND, "");
        return name == null ? "" : name;
    }

    /** Looks the name up again; call it before the coach opens. Keeps the last one when nothing is found. */
    public static void refresh(Context context) {
        String name = null, source = "session";
        try {
            name = fromSession(session);
            if (name == null && !scanned) {
                // Reads every settings file of the app, so once per start is enough.
                scanned = true;
                source = "preferences";
                name = fromPreferences(context);
            }
        } catch (Throwable t) {
            Utils.logError("The chess.com name could not be read", t);
        }
        if (!logged) {
            logged = true;
            Utils.log("Coach name: " + (name == null ? "not found" : "found in the " + source));
        }
        SharedPreferences preferences = Features.preferences();
        if (name != null && preferences != null) preferences.edit().putString(FOUND, name).apply();
    }

    private static String fromSession(Object store) throws Exception {
        if (store == null) return null;
        for (Method method : store.getClass().getMethods()) {
            if (method.getParameterCount() != 0 || !LOGIN.equals(method.getReturnType().getName())) continue;
            method.setAccessible(true);
            Object login = method.invoke(store);
            if (login == null) continue;
            Object name = login.getClass().getMethod("getUsername").invoke(login);
            if (name instanceof String && valid((String) name)) return (String) name;
        }
        return null;
    }

    private static String fromPreferences(Context context) {
        File[] files = new File(context.getApplicationInfo().dataDir, "shared_prefs").listFiles();
        if (files == null) return null;
        String best = null;
        int bestScore = 0;
        for (File file : files) {
            String title = file.getName();
            if (!title.endsWith(".xml") || title.startsWith("morphe")) continue;
            title = title.substring(0, title.length() - 4);
            Map<String, ?> values = context.getSharedPreferences(title, Context.MODE_PRIVATE).getAll();
            for (Map.Entry<String, ?> entry : values.entrySet()) {
                if (!(entry.getValue() instanceof String)) continue;
                String key = entry.getKey().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
                String value = ((String) entry.getValue()).trim();
                int score = score(key);
                if (score > 0 && value.startsWith("{")) {
                    Matcher matcher = JSON_NAME.matcher(value);
                    value = matcher.find() ? matcher.group(1) : "";
                }
                if (score == 0 || !valid(value)) continue;
                if (title.toLowerCase(Locale.ROOT).contains("session")) score += 2;
                if (score > bestScore) {
                    best = value;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    /** How sure a preference's name is to hold your own user name; 0 for no. */
    static int score(String key) {
        for (String other : new String[]{"opponent", "friend", "bot", "search", "recent", "guest", "discord", "coach", "lichess"}) {
            if (key.contains(other)) return 0;
        }
        if (key.equals("username")) return 5;
        if (key.endsWith("username")) return 4;
        if (key.equals("login") || key.equals("logindata") || key.equals("session") || key.equals("user")) return 3;
        return 0;
    }

    /** The name out of what people type or paste: "@Name", or the address of a profile; null when it is none. */
    public static String clean(String typed) {
        String name = typed == null ? "" : typed.trim();
        int member = name.toLowerCase(Locale.ROOT).indexOf("/member/");
        if (member >= 0) name = name.substring(member + 8);
        int end = 0;
        while (end < name.length() && "/?#".indexOf(name.charAt(end)) < 0) end++;
        name = name.substring(0, end);
        if (name.startsWith("@")) name = name.substring(1);
        return valid(name) ? name : null;
    }

    static boolean valid(String name) {
        return NAME.matcher(name).matches() && !name.equalsIgnoreCase("guest") && !name.equalsIgnoreCase("null");
    }
}
