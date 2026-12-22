package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.content.SharedPreferences;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachBridge;

/**
 * The accuracy of games analysed on this phone, shown in the Home screen's game history where chess.com has
 * none of its own. chess.com's value always stays. The history's classes have no names to go by, so they are
 * read by what they print; when that does not fit exactly, the list is left as it is.
 */
public final class Accuracies {
    private static final String FILE = "morphe_coach_accuracy", COMPLETE = "complete";
    private static final Pattern NUMBER = Pattern.compile("\\d{6,}");
    /** How deep the history's objects are looked through. */
    private static final int DEPTH = 4;

    private static final Pattern GAME_ID_NAME = Pattern.compile("(?i)id|.*game_?id|.*id_?game|.*legacy.*id");

    private static boolean building, logged;
    /** The classes with an accuracy that have come by, for the log. */
    private static final Set<String> SEEN = Collections.synchronizedSet(new HashSet<>());

    /** Which field is which in the app's classes with a game's accuracy; set by the patch, see {@link Printed}. */
    private static String layouts() { return ""; }

    static {
        Printed.layouts(layouts());
    }

    private Accuracies() {}

    /** A game's accuracy on this phone, for the two colours in percent. */
    static final class Local {
        final float white, black;
        final String whiteName;

        Local(float white, float black, String whiteName) {
            this.white = white;
            this.black = black;
            this.whiteName = whiteName;
        }
    }

    private static SharedPreferences store() {
        Context context = Utils.context();
        return context == null ? null : context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** Keeps the accuracy of a game the coach has just analysed. */
    public static void record(CoachGame game) {
        float[] accuracy = CoachBridge.accuracy(game);
        if (accuracy != null) record(game.link, accuracy[0], accuracy[1], game.white);
    }

    public static void record(String link, float white, float black, String whiteName) {
        SharedPreferences store = store();
        String key = CoachGame.key(link, "");
        int slash = key.indexOf('/');
        if (store == null || slash < 0) return;
        store.edit().putString(key.substring(slash + 1), white + "|" + black + "|" + (whiteName == null ? "" : whiteName)).apply();
    }

    private static Local local(SharedPreferences store, String number) {
        String text = store.getString(number, null);
        if (text == null) return null;
        String[] parts = text.split("\\|", -1);
        try {
            return new Local(Float.parseFloat(parts[0]), Float.parseFloat(parts[1]), parts[2]);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Works out the games that were analysed before this existed, once, off the main thread. */
    private static synchronized void build(SharedPreferences store) {
        if (building || store.getBoolean(COMPLETE, false)) return;
        building = true;
        new Thread(() -> {
            try {
                for (CoachGame game : CoachBridge.allGames(Utils.context())) record(game);
                store.edit().putBoolean(COMPLETE, true).apply();
            } catch (Throwable t) {
                Utils.logError("The accuracies could not be worked out", t);
            }
        }, "coach-accuracy").start();
    }

    /**
     * Called by the patch whenever the app makes one of its objects with a game's number and accuracy: where the
     * accuracy is empty and the coach knows the game, its value goes in, and the app shows it as it shows its
     * own. Never throws.
     */
    public static void entry(Object game) {
        try {
            if (game == null || !Features.patternMemoryPatched() || !Features.isEnabled(Features.PATTERN_MEMORY)
                || !CoachSettings.historyAccuracy()) return;
            SharedPreferences store = store();
            if (store == null) return;
            build(store);
            Map<String, Field> fields = Printed.fields(game);
            if (fields == null) return;
            Local local = null;
            for (Map.Entry<String, Field> field : fields.entrySet()) {
                if (!GAME_ID_NAME.matcher(field.getKey()).matches()) continue;
                Matcher number = NUMBER.matcher(String.valueOf(field.getValue().get(game)));
                if (number.find()) local = local(store, number.group());
                if (local != null) break;
            }
            boolean filled = local != null && fill(game, local, 1);
            String name = game.getClass().getName();
            if (SEEN.add(name)) Utils.log("Accuracy model: " + name + " " + fields.keySet());
            if (filled && SEEN.add(name + "+")) Utils.log("Accuracy model: the coach's value went into " + name);
        } catch (Throwable t) {
            if (SEEN.add("failed")) Utils.logError("A game's accuracy could not be filled in", t);
        }
    }

    /** Called by the patch with the Home screen's game history before it is drawn. Never throws. */
    public static void history(Object section) {
        if (section == null || !Features.patternMemoryPatched() || !Features.isEnabled(Features.PATTERN_MEMORY)
            || !CoachSettings.historyAccuracy()) return;
        try {
            SharedPreferences store = store();
            if (store == null) return;
            build(store);
            int[] count = new int[2];
            for (Field field : section.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || !List.class.isAssignableFrom(field.getType())) continue;
                field.setAccessible(true);
                List<?> items = (List<?>) field.get(section);
                if (items == null) continue;
                for (Object item : items) {
                    if (item == null) continue;
                    count[0]++;
                    if (fill(item, store)) count[1]++;
                }
                if (!logged && !items.isEmpty()) describe(items.get(0));
            }
            if (!logged && count[0] > 0) {
                logged = true;
                Utils.log("Game history: " + count[0] + " games, accuracy added to " + count[1]);
            }
        } catch (Throwable t) {
            Utils.logError("The game history's accuracy failed", t);
        }
    }

    /** The names a history entry prints, without its values, for a bug report. */
    private static void describe(Object item) {
        String text = String.valueOf(item);
        StringBuilder names = new StringBuilder();
        Matcher matcher = Pattern.compile("(\\w+)[=(]").matcher(text);
        while (matcher.find() && names.length() < 600) names.append(matcher.group(1)).append(' ');
        Utils.log("Game history entry: " + names);
    }

    private static boolean fill(Object item, SharedPreferences store) throws Exception {
        Matcher numbers = NUMBER.matcher(String.valueOf(item));
        Local local = null;
        while (local == null && numbers.find()) local = local(store, numbers.group());
        return local != null && fill(item, local, DEPTH);
    }

    private static boolean fill(Object object, Local local, int depth) throws Exception {
        Map<String, Field> fields = Printed.fields(object);
        if (fields == null) return false;
        Field white = null, black = null, both = null;
        boolean userWhite = CoachSettings.username().equalsIgnoreCase(local.whiteName);
        for (Map.Entry<String, Field> entry : fields.entrySet()) {
            String name = entry.getKey().toLowerCase(Locale.ROOT);
            if (!name.contains("accurac") && !name.contains("caps")) continue;
            // chess.com's own value stays, whichever side it is for.
            if (known(entry.getValue().get(object))) return false;
            if (name.contains("white")) white = entry.getValue();
            else if (name.contains("black")) black = entry.getValue();
            else if (name.contains("opponent")) {
                if (userWhite) black = entry.getValue(); else white = entry.getValue();
            } else if (name.contains("user") || name.contains("player") || name.contains("my")) {
                if (userWhite) white = entry.getValue(); else black = entry.getValue();
            } else {
                both = entry.getValue();
            }
        }
        if (white != null && black != null) {
            Object w = number(white.getType(), local.white), b = number(black.getType(), local.black);
            if (w == null || b == null) return false;
            white.set(object, w);
            black.set(object, b);
            return true;
        }
        if (both != null) {
            Object single = number(both.getType(), userWhite ? local.white : local.black);
            if (single == null) single = pair(both.getType(), local);
            if (single == null) return false;
            both.set(object, single);
            return true;
        }
        if (depth <= 1) return false;
        for (Field field : fields.values()) {
            Object value = field.get(object);
            if (value == null || value instanceof CharSequence || value instanceof Number || value instanceof Enum
                || value instanceof Boolean || value instanceof Iterable || value instanceof Map) continue;
            if (fill(value, local, depth - 1)) return true;
        }
        return false;
    }

    private static boolean known(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() > 0
            : value != null && !String.valueOf(value).isEmpty();
    }

    private static Object number(Class<?> type, float value) {
        if (type == Float.class || type == float.class) return value;
        if (type == Double.class || type == double.class) return (double) value;
        if (type == Integer.class || type == int.class) return Math.round(value);
        return null;
    }

    /** An object of the app's own for both sides; what it prints says which of its two numbers is White's. */
    private static Object pair(Class<?> type, Local local) throws Exception {
        for (Constructor<?> constructor : type.getConstructors()) {
            Class<?>[] parameters = constructor.getParameterTypes();
            if (parameters.length != 2) continue;
            Object first = number(parameters[0], local.white), second = number(parameters[1], local.black);
            if (first == null || second == null) continue;
            String names = String.join(" ", Printed.parts(String.valueOf(constructor.newInstance(first, second))).keySet())
                .toLowerCase(Locale.ROOT);
            int white = names.indexOf("white"), black = names.indexOf("black");
            if (white < 0 || black < 0) return null;
            return white < black ? constructor.newInstance(first, second)
                : constructor.newInstance(number(parameters[0], local.black), number(parameters[1], local.white));
        }
        return null;
    }
}
