package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.EditText;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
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

    private static final Pattern PRINTED_ID = Pattern.compile("(?i)\\w*id\\w*=(?:\\w+\\([^=()]*=?)?(\\d{6,})");

    /** The last game history the app drew, as names without values. */
    private static volatile String drawn = "nie gezeichnet";
    private static boolean building, logged;
    /** The classes with an accuracy that have come by, for the log. */
    private static final Set<String> SEEN = Collections.synchronizedSet(new HashSet<>());

    /** Which field is which in the app's classes with a game's accuracy; set by the patch, see {@link Printed}. */
    private static String layouts() { return ""; }

    static {
        Printed.layouts(layouts());
    }

    /** Games the app has shown without an accuracy, for when the coach gets to know them later. */
    private static final int MOST_WAITING = 400;
    private static final java.util.ArrayDeque<WeakReference<Object>> WAITING = new java.util.ArrayDeque<>();
    private static WeakReference<Object> section = new WeakReference<>(null);
    private static volatile boolean news;
    /** Home was not built anew although the list has new values, because something was being typed. */
    private static boolean skipped;
    /** The Home screen that is about to be built anew. */
    private static WeakReference<Activity> waiting = new WeakReference<>(null);
    private static final String HOME = "com.chess.home.HomeActivity";

    private Accuracies() {}

    /**
     * Called for every screen that comes to the front. Back on Home after a game was analysed, the value goes
     * into the list that is already there, and Home is built anew to show it. True when it is. Never throws.
     */
    public static boolean refresh(Activity activity) {
        try {
            if (!news && !skipped || !HOME.equals(activity.getClass().getName())) return false;
            news = false;
            int filled = 0;
            List<WeakReference<Object>> waiting;
            synchronized (WAITING) {
                waiting = new ArrayList<>(WAITING);
                WAITING.clear();
            }
            for (WeakReference<Object> reference : waiting) {
                Object game = reference.get();
                if (game != null && entered(game)) filled++;
            }
            Object list = section.get();
            if (list != null) filled += historyFilled(list);
            if (filled == 0 && !skipped) return false;
            skipped = false;
            Utils.log("Accuracy: " + filled + " games in the list were filled in later");
            if (Accuracies.waiting.get() != activity) {
                Accuracies.waiting = new WeakReference<>(activity);
                MAIN.post(() -> showAgain(activity));
            }
            return true;
        } catch (Throwable t) {
            Utils.logError("The game history could not be refreshed", t);
            return false;
        }
    }

    /**
     * Builds Home anew once nothing is in front of it: that would close a dialog, a menu or one of the coach's own
     * screens in the middle of it, and take away what is being typed.
     */
    private static void showAgain(Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        View window = activity.getWindow().getDecorView();
        if (window.hasWindowFocus()) {
            waiting = new WeakReference<>(null);
            // The next time Home comes to the front, then.
            skipped = window.findFocus() instanceof EditText;
            if (!skipped) activity.recreate();
            return;
        }
        window.getViewTreeObserver().addOnWindowFocusChangeListener(new ViewTreeObserver.OnWindowFocusChangeListener() {
            @Override
            public void onWindowFocusChanged(boolean focused) {
                if (!focused) return;
                window.getViewTreeObserver().removeOnWindowFocusChangeListener(this);
                MAIN.post(() -> showAgain(activity));
            }
        });
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** For a game that became known while Home may already be on screen. */
    public static void recorded() {
        MAIN.post(() -> {
            Activity top = Utils.resumedActivity();
            if (top != null) refresh(top);
        });
    }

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
        news = true;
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
        entered(game);
    }

    /** Whether the coach's value went in; a game it does not know yet is kept in mind. */
    private static boolean entered(Object game) {
        try {
            if (game == null || !Features.patternMemoryPatched() || !Features.isEnabled(Features.PATTERN_MEMORY)
                || !CoachSettings.historyAccuracy()) return false;
            SharedPreferences store = store();
            if (store == null) return false;
            build(store);
            Map<String, Field> fields = Printed.fields(game);
            if (fields == null) return false;
            String name = game.getClass().getName();
            if (SEEN.add(name)) Utils.log("Accuracy model: " + name + " " + fields.keySet());
            Local local = null;
            for (Map.Entry<String, Field> field : fields.entrySet()) {
                if (!GAME_ID_NAME.matcher(field.getKey()).matches()) continue;
                Matcher number = NUMBER.matcher(String.valueOf(field.getValue().get(game)));
                if (number.find()) local = local(store, number.group());
                if (local != null) break;
            }
            // No field of its own for the number: a part of it may print one, "game=Game(id=123456789".
            if (local == null) {
                Matcher printed = PRINTED_ID.matcher(String.valueOf(game));
                while (local == null && printed.find()) local = local(store, printed.group(1));
            }
            if (local == null) {
                synchronized (WAITING) {
                    if (WAITING.size() >= MOST_WAITING) WAITING.removeFirst();
                    WAITING.addLast(new WeakReference<>(game));
                }
                return false;
            }
            boolean filled = fill(game, local, 1);
            if (filled) Proof.seen(Proof.HISTORY);
            if (filled && SEEN.add(name + "+")) Utils.log("Accuracy model: the coach's value went into " + name);
            return filled;
        } catch (Throwable t) {
            if (SEEN.add("failed")) Utils.logError("A game's accuracy could not be filled in", t);
            return false;
        }
    }

    /** Called by the patch with the Home screen's game history before it is drawn. Never throws. */
    public static void history(Object section) {
        if (section != null) Accuracies.section = new WeakReference<>(section);
        historyFilled(section);
    }

    private static int historyFilled(Object section) {
        if (section == null || !Features.patternMemoryPatched() || !Features.isEnabled(Features.PATTERN_MEMORY)
            || !CoachSettings.historyAccuracy()) return 0;
        try {
            SharedPreferences store = store();
            if (store == null) return 0;
            build(store);
            int[] count = new int[2];
            List<List<?>> lists = new ArrayList<>();
            lists(section, 3, lists);
            Object example = null;
            for (List<?> items : lists) {
                for (Object item : items) {
                    if (item == null) continue;
                    if (example == null) example = item;
                    count[0]++;
                    if (fill(item, store)) count[1]++;
                }
                if (count[1] > 0) Proof.seen(Proof.HISTORY);
                if (!logged && !items.isEmpty()) describe(items.get(0));
            }
            drawn = count[0] + " Partien, " + count[1] + " gefüllt\n"
                + (example == null ? shape(section, 3) : shape(example, 3));
            if (!logged && count[0] > 0) {
                logged = true;
                Utils.log("Game history: " + count[0] + " games, accuracy added to " + count[1]);
            }
            return count[1];
        } catch (Throwable t) {
            Utils.logError("The game history's accuracy failed", t);
            return 0;
        }
    }

    /** Every list in the object or in a part of it. */
    private static void lists(Object owner, int depth, List<List<?>> out) throws IllegalAccessException {
        for (Field field : parts(owner)) {
            Object value = field.get(owner);
            if (value instanceof List) out.add((List<?>) value);
            else if (depth > 1 && isPart(value)) lists(value, depth - 1, out);
        }
    }

    private static List<Field> parts(Object owner) {
        List<Field> fields = new ArrayList<>();
        for (Field field : owner.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
            try {
                field.setAccessible(true);
                fields.add(field);
            } catch (RuntimeException e) {
                // The system keeps this one to itself.
            }
        }
        return fields;
    }

    /** An object of the app's own that can hold more, not a value, a list or something of the system. */
    private static boolean isPart(Object value) {
        if (value == null || value instanceof Enum || value instanceof Iterable || value instanceof Map
            || value.getClass().isArray()) return false;
        String name = value.getClass().getName();
        return !name.startsWith("java.") && !name.startsWith("android.") && !name.startsWith("androidx.")
            && !name.startsWith("kotlin.") && !name.startsWith("kotlinx.");
    }

    /** What kind of object it is and what is in it: names, types and whether something is there, never a value. */
    private static String shape(Object object, int depth) {
        StringBuilder out = new StringBuilder(object.getClass().getName()).append(" {");
        Matcher names = Pattern.compile("(\\w+)(=null\\b|[=(])").matcher(String.valueOf(object));
        StringBuilder printed = new StringBuilder();
        while (names.find() && printed.length() < 1500) {
            printed.append(names.group(1)).append(names.group(2).equals("=null") ? "=null " : " ");
        }
        out.append(printed).append('}');
        for (Field field : parts(object)) {
            try {
                Object value = field.get(object);
                out.append("\n  ").append(field.getName()).append(": ").append(field.getType().getName())
                    .append(value == null ? " = null" : " = " + value.getClass().getName());
                if (depth > 1 && isPart(value) && out.length() < 6000) {
                    out.append("\n  -> ").append(shape(value, depth - 1).replace("\n", "\n  "));
                }
            } catch (IllegalAccessException e) {
                // Not readable.
            }
        }
        return out.toString();
    }

    /** What the patch and the app gave the coach to work with, to send when the accuracy does not show. */
    public static String diagnosis() {
        SharedPreferences store = store();
        StringBuilder out = new StringBuilder("Genauigkeit im Spielverlauf\n");
        out.append("an: ").append(CoachSettings.historyAccuracy()).append(", bekannt: ")
            .append(store == null ? 0 : store.getAll().size()).append('\n');
        out.append("Klassen: ").append(layouts().isEmpty() ? "keine" : layouts().replace("|", "\n  ")).append('\n');
        synchronized (SEEN) {
            out.append("gesehen: ").append(SEEN).append('\n');
        }
        return out.append("Spielverlauf: ").append(drawn).toString();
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
        // Without names nothing here is touched, but a part of it may still have them.
        if (fields == null) fields = Collections.emptyMap();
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
        for (Field field : parts(object)) {
            Object value = field.get(object);
            if (!isPart(value)) continue;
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
