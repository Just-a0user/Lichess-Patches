package app.noam.extension.chesscom.board;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.AppPositions;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.patternmemory.Proof;

/**
 * Chess.com's own board view, used by the coach on its pages: the app's class, dressed with the settings its last
 * board on screen got (theme, pieces, coordinates). The app's code is obfuscated and not made for this, so nothing
 * is taken for granted: the board is only shown once it took a position and drew pieces where they belong, and the
 * coach's own board stays otherwise. {@link #report()} says how far it got.
 */
public final class AppBoard {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String OFF = "app_board_off", TRYING = "app_board_trying", USE = "coach_app_board";
    /** How often a new board is looked at before it counts as empty: pieces may still load. */
    private static final int LOOKS = 8;
    private static final long LOOK_MS = 150, SAFE_MS = 4_000;

    /** What the app's boards were last given through their setters, by board class and setter. */
    private static final Map<String, Map<String, Object>> GIVEN = new LinkedHashMap<>();
    /** The board class that worked, and what went wrong in the others. */
    private static String works;
    private static final Map<String, String> PROBLEMS = new LinkedHashMap<>();

    private final FrameLayout parent;
    private final Runnable changed;
    private View view;
    private String type, fen;
    private boolean flipped, visible, blank, gone;

    private AppBoard(FrameLayout parent, Runnable changed) {
        this.parent = parent;
        this.changed = changed;
    }

    // What the app gives its boards.

    /** First thing in every setter of the app's boards, except during a game against a person. */
    public static void given(View board, Object value) {
        try {
            if (value == null || GameReview.isLiveMatch(Utils.topActivity())) return;
            // The position is the coach's to set, and listeners belong to the screen that set them.
            if (value instanceof kotlin.Function || value instanceof View || value instanceof Context
                || AppPositions.fen(value) != null) return;
            note(board, value);
        } catch (Throwable ignored) {
            // The app's board goes on without it.
        }
    }

    public static void given(View board, boolean value) {
        given(board, (Object) value);
    }

    public static void given(View board, int value) {
        given(board, (Object) value);
    }

    public static void given(View board, float value) {
        given(board, (Object) value);
    }

    private static void note(View board, Object value) {
        String name = board.getClass().getName(), setter = null;
        for (StackTraceElement element : new Throwable().getStackTrace()) {
            if (element.getClassName().equals(AppBoard.class.getName())) continue;
            setter = element.getMethodName();
            break;
        }
        if (setter == null || !setter.startsWith("set") || setter.matches(".*(Listener|Callback|Handler).*")
            || value.getClass().getName().matches(".*(ViewModel|Fragment|Activity|Listener|Presenter).*") || ofView(setter)) return;
        synchronized (GIVEN) {
            Map<String, Object> values = GIVEN.get(name);
            if (values == null) GIVEN.put(name, values = new LinkedHashMap<>());
            values.put(setter, value);
        }
    }

    /** Whether every view has this setter: size and visibility are the board's own business. */
    private static boolean ofView(String setter) {
        for (Method method : View.class.getMethods()) if (method.getName().equals(setter)) return true;
        return false;
    }

    // Using one.

    public static boolean wanted() {
        SharedPreferences preferences = Features.preferences();
        return preferences == null || preferences.getBoolean(USE, true);
    }

    public static void setWanted(boolean on) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putBoolean(USE, on).putInt(OFF, 0).putInt(TRYING, 0).apply();
        PROBLEMS.clear();
    }

    /** The app ended twice while such a board was being tried: it is left alone from then on. */
    private static boolean dangerous() {
        SharedPreferences preferences = Features.preferences();
        if (preferences == null) return false;
        if (preferences.getInt(OFF, 0) > 0) return true;
        if (tried || preferences.getInt(TRYING, 0) < 2) return false;
        preferences.edit().putInt(OFF, 1).putInt(TRYING, 0).apply();
        return true;
    }

    /** One was tried since the app started. */
    private static boolean tried;

    private static void trying() {
        if (tried) return;
        tried = true;
        SharedPreferences preferences = Features.preferences();
        if (preferences == null) return;
        // Written at once: the app may be gone a moment later.
        preferences.edit().putInt(TRYING, preferences.getInt(TRYING, 0) + 1).commit();
        MAIN.postDelayed(() -> preferences.edit().putInt(TRYING, 0).apply(), SAFE_MS);
    }

    /** Tries to put one below the coach's marks; null when that is not wanted or has failed before. */
    public static AppBoard under(FrameLayout parent, String fen, boolean whiteAtBottom, Runnable changed) {
        if (!Features.patternMemoryPatched() || !wanted() || dangerous()) return null;
        if (PROBLEMS.containsKey(BoardViews.V2_BOARD) && PROBLEMS.containsKey(BoardViews.CHESS_BOARD_VIEW)
            || AppPositions.of(fen) == null) return null;
        AppBoard board = new AppBoard(parent, changed);
        board.fen = fen;
        board.flipped = !whiteAtBottom;
        return board.next() ? board : null;
    }

    /** The next board class that has not failed; the one the app used last comes first. */
    private boolean next() {
        List<String> types = new ArrayList<>();
        if (works != null) types.add(works);
        synchronized (GIVEN) {
            types.addAll(GIVEN.keySet());
        }
        types.add(BoardViews.V2_BOARD);
        types.add(BoardViews.CHESS_BOARD_VIEW);
        for (String candidate : types) {
            if (PROBLEMS.containsKey(candidate)) continue;
            type = candidate;
            try {
                trying();
                build();
                return true;
            } catch (Throwable t) {
                problem(cause(t));
                remove();
            }
        }
        return false;
    }

    private void problem(String text) {
        PROBLEMS.put(type, text);
        if (type.equals(works)) works = null;
        Utils.log("Chess.com's board " + type + " is not used: " + text);
    }

    private void build() throws Exception {
        Object position = AppPositions.of(fen);
        if (position == null) throw new IllegalStateException("position: " + AppPositions.problem());
        Activity activity = Utils.topActivity();
        view = create(Class.forName(type), activity != null ? activity : parent.getContext());
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        view.setVisibility(View.INVISIBLE);
        if (activity != null) owners(activity.getWindow().getDecorView(), parent);
        Map<String, Object> values;
        synchronized (GIVEN) {
            values = GIVEN.containsKey(type) ? new LinkedHashMap<>(GIVEN.get(type)) : new LinkedHashMap<>();
        }
        for (Map.Entry<String, Object> value : values.entrySet()) {
            try {
                call(view, value.getKey(), value.getValue());
            } catch (Throwable t) {
                Utils.log("Chess.com's board did not take " + value.getKey() + ": " + cause(t));
            }
        }
        parent.addView(view, 0, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (!put(view, position)) throw new IllegalStateException("no setter takes the position, a " + position.getClass().getName() + ":" + refused);
        flip();
        // One that has drawn before is shown right away, and still looked at.
        if (type.equals(works)) shown();
        View mine = view;
        MAIN.postDelayed(() -> look(mine, 1), LOOK_MS);
    }

    private void look(View mine, int times) {
        if (gone || view != mine) return;
        if (blank) {
            MAIN.postDelayed(() -> look(mine, times), LOOK_MS * 4);
            return;
        }
        String empty;
        try {
            empty = drawn();
        } catch (Throwable t) {
            empty = "draw: " + cause(t);
        }
        if (empty == null) {
            works = type;
            Proof.seen(Proof.BOARD);
            if (!visible) shown();
        } else if (times < LOOKS) {
            MAIN.postDelayed(() -> look(mine, times + 1), LOOK_MS);
        } else {
            failed(empty, null);
        }
    }

    private void shown() {
        visible = true;
        if (!blank) view.setVisibility(View.VISIBLE);
        changed.run();
    }

    /** Null when the board draws a piece on each occupied square and none elsewhere, else what is missing. */
    private String drawn() {
        int size = view.getWidth();
        if (size == 0 || view.getHeight() == 0) return "no size";
        int cell = 24;
        Bitmap picture = Bitmap.createBitmap(cell * 8, cell * 8, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(picture);
            canvas.scale(cell * 8f / size, cell * 8f / view.getHeight());
            try {
                view.draw(canvas);
            } catch (IllegalArgumentException | IllegalStateException e) {
                // Pictures in the graphics chip's memory cannot be drawn into another one, so there are some.
                if (String.valueOf(e.getMessage()).contains("hardware")) return null;
                throw e;
            }
            char[] board = pieces(fen);
            int missing = 0, extra = 0, count = 0;
            for (int s = 0; s < 64; s++) {
                int row = flipped ? 7 - s / 8 : s / 8, column = flipped ? 7 - s % 8 : s % 8;
                boolean busy = busy(picture, column * cell, row * cell, cell);
                if (board[s] != '.') count++;
                if (board[s] != '.' && !busy) missing++;
                if (board[s] == '.' && busy) extra++;
            }
            if (missing > 0) return missing + " of " + count + " pieces missing";
            // A wooden board is never plain, so only the wrong way round counts.
            return extra > 0 && extra < 64 - count && extra >= count ? extra + " pieces too many" : null;
        } finally {
            picture.recycle();
        }
    }

    /** Whether something stands in the middle of a square; the corners hold the coordinates. */
    private static boolean busy(Bitmap picture, int left, int top, int cell) {
        int low = 255, high = 0;
        for (int y = cell / 4; y < cell * 3 / 4; y++) {
            for (int x = cell / 4; x < cell * 3 / 4; x++) {
                int c = picture.getPixel(left + x, top + y);
                int light = ((c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255)) / 10 * (c >>> 24) / 255;
                low = Math.min(low, light);
                high = Math.max(high, light);
            }
        }
        return high - low > 40;
    }

    private static char[] pieces(String fen) {
        return app.noam.extension.chesscom.gamereview.BoardUtil.parseBoard(fen);
    }

    public boolean visible() {
        return visible && !blank && !gone;
    }

    /** Shows another position. */
    public void show(String fen, boolean whiteAtBottom) {
        if (gone || view == null) return;
        this.fen = fen;
        flipped = !whiteAtBottom;
        Object position = AppPositions.of(fen);
        // Without the app's own object for it, this one position is drawn by the coach's board.
        blank = position == null;
        view.setVisibility(visible && !blank ? View.VISIBLE : View.INVISIBLE);
        if (blank) return;
        try {
            if (!put(view, position)) throw new IllegalStateException("no setter takes the position");
            flip();
        } catch (Throwable t) {
            failed("show", t);
        }
    }

    private void flip() throws Exception {
        for (String name : new String[]{"setBoardFlipped", "setFlipBoard"}) {
            Method method = setter(view.getClass(), name, flipped);
            if (method == null) continue;
            method.invoke(view, flipped);
            return;
        }
        if (flipped) throw new NoSuchMethodException("it cannot be turned");
    }

    /** It does not work after all: the coach's own board is back, or the app's other one gets its try. */
    public void failed(String what, Throwable t) {
        if (gone || view == null) return;
        problem(what + (t == null ? "" : ": " + cause(t)));
        View old = view;
        view = null;
        visible = false;
        old.setVisibility(View.GONE);
        // It may be drawing right now.
        MAIN.post(() -> {
            parent.removeView(old);
            changed.run();
            if (!gone && parent.isAttachedToWindow()) next();
        });
    }

    public void leave() {
        gone = true;
        visible = false;
        remove();
    }

    private void remove() {
        View old = view;
        view = null;
        if (old != null) {
            try {
                parent.removeView(old);
            } catch (RuntimeException e) {
                Utils.logError("Chess.com's board did not leave", e);
            }
        }
    }

    // The app's classes.

    private static View create(Class<?> type, Context context) throws Exception {
        Class<?>[][] shapes = {{Context.class, AttributeSet.class}, {Context.class}, {Context.class, AttributeSet.class, int.class},
            {Context.class, AttributeSet.class, int.class, int.class}};
        for (Class<?>[] shape : shapes) {
            Constructor<?> constructor;
            try {
                constructor = type.getDeclaredConstructor(shape);
            } catch (NoSuchMethodException e) {
                continue;
            }
            constructor.setAccessible(true);
            Object[] values = new Object[shape.length];
            values[0] = context;
            for (int i = 2; i < shape.length; i++) values[i] = 0;
            return (View) constructor.newInstance(values);
        }
        throw new NoSuchMethodException("no constructor for a view");
    }

    /** Hands a position to the board: by the setter that takes one. False when it still shows another one. */
    public static boolean put(View board, Object position) throws Exception {
        refused = "";
        String wanted = AppPositions.key(AppPositions.fen(position));
        Exception last = null;
        for (int round = 0; round < 2; round++) {
            for (Method method : board.getClass().getMethods()) {
                Class<?>[] parameters = method.getParameterTypes();
                if (Modifier.isStatic(method.getModifiers()) || parameters.length != 1 || parameters[0] == Object.class
                    || !method.getName().startsWith("set") || !parameters[0].isInstance(position)) continue;
                // The ones that sound like it first.
                boolean named = method.getName().contains("osition") || method.getName().equals("setBoard");
                if (named != (round == 0)) continue;
                try {
                    method.setAccessible(true);
                    method.invoke(board, position);
                    String now = shown(board);
                    if (now != null && AppPositions.key(now).equals(wanted)) return true;
                    // Its own getter hands the very same object back.
                    if (BoardViews.call(board, "getPosition") == position) return true;
                    refused += " " + method.getName() + "(" + brief(parameters[0]) + ") shows " + (now == null ? "nothing" : "another one");
                } catch (InvocationTargetException e) {
                    last = e;
                }
            }
        }
        if (last != null) throw last;
        return false;
    }

    /** What the setters made of the last position, for the report. */
    private static String refused = "";

    /** The FEN on one of the app's boards, or null. */
    public static String shown(View board) {
        Object position = position(board);
        return position == null ? null : AppPositions.fen(position);
    }

    /** The position object on one of the app's boards: from its getter, else from its fields. */
    public static Object position(View board) {
        // The newer board of 4.10.40 has no getBoard.
        for (String getter : new String[]{"getBoard", "getPosition"}) {
            Object position = BoardViews.call(board, getter);
            if (position != null && AppPositions.fen(position) != null) return position;
        }
        Object position;
        for (int depth = 1; depth <= 3; depth++) {
            position = inside(board, depth);
            if (position != null) return position;
        }
        return null;
    }

    /** Looks for the position in an object's own fields, for a board whose getter was renamed. */
    private static Object inside(Object owner, int depth) {
        for (Class<?> type = owner.getClass(); type != null && !type.getName().startsWith("android.") && !type.getName().startsWith("java.");
             type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
                try {
                    field.setAccessible(true);
                    Object value = field.get(owner);
                    if (value == null || value instanceof View || value instanceof CharSequence || value instanceof Number
                        || value instanceof Iterable || value.getClass().isArray()) continue;
                    if (depth > 1) value = inside(value, depth - 1);
                    if (value != null && (depth > 1 || AppPositions.fen(value) != null)) return value;
                } catch (IllegalAccessException | RuntimeException e) {
                    // Not readable: the next one.
                }
            }
        }
        return null;
    }

    private static Method setter(Class<?> type, String name, Object value) {
        for (Method method : type.getMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            if (method.getName().equals(name) && parameters.length == 1 && takes(parameters[0], value)) {
                method.setAccessible(true);
                return method;
            }
        }
        return null;
    }

    private static boolean takes(Class<?> type, Object value) {
        return type.isInstance(value) || type == boolean.class && value instanceof Boolean || type == int.class && value instanceof Integer
            || type == float.class && value instanceof Float;
    }

    private static void call(View board, String name, Object value) throws Exception {
        Method method = setter(board.getClass(), name, value);
        if (method != null) method.invoke(board, value);
    }

    /** The app's views look upwards for the screen they belong to; a dialog has none. */
    private static void owners(View screen, View board) {
        for (String name : new String[]{"view_tree_lifecycle_owner", "view_tree_saved_state_registry_owner", "view_tree_view_model_store_owner"}) {
            int id = Utils.resourceId(name, "id");
            Object owner = id == 0 ? null : screen.getTag(id);
            View content = screen.findViewById(android.R.id.content);
            if (id != 0 && owner == null && content != null) owner = content.getTag(id);
            if (owner != null) board.setTag(id, owner);
        }
    }

    private static String cause(Throwable t) {
        while (t.getCause() != null && t.getCause() != t) t = t.getCause();
        StackTraceElement[] trace = t.getStackTrace();
        return t.getClass().getSimpleName() + ": " + t.getMessage() + (trace.length == 0 ? "" : " @ " + trace[0].getClassName() + "."
            + trace[0].getMethodName());
    }

    // For the self-test.

    /** Whether one of the app's boards is in use since the app started. */
    public static boolean working() {
        return works != null;
    }

    /** Whether every board of the app was tried and none could be used. */
    public static boolean failed() {
        return works == null && (dangerous() || !AppPositions.working() && !AppPositions.problem().isEmpty() || PROBLEMS.containsKey(BoardViews.V2_BOARD) && PROBLEMS.containsKey(BoardViews.CHESS_BOARD_VIEW));
    }

    /** What is known about the app's boards, without anything about you: for finding out why one is not used. */
    public static String report() {
        StringBuilder out = new StringBuilder("--- Chess.com-Brett ---\nläuft: ").append(works).append(", gewünscht: ").append(wanted())
            .append(", abgeschaltet: ").append(dangerous()).append(", Position: ").append(AppPositions.problem());
        for (String name : new String[]{BoardViews.V2_BOARD, BoardViews.CHESS_BOARD_VIEW}) {
            out.append("\n\n").append(name).append("\nProblem: ").append(PROBLEMS.get(name));
            synchronized (GIVEN) {
                out.append("\ngesehen: ");
                if (GIVEN.get(name) == null) out.append("nie");
                else for (Map.Entry<String, Object> value : GIVEN.get(name).entrySet()) {
                    out.append(value.getKey()).append('=').append(value.getValue().getClass().getName()).append(' ');
                }
            }
            try {
                Class<?> type = Class.forName(name);
                for (Constructor<?> constructor : type.getDeclaredConstructors()) out.append("\nnew ").append(types(constructor.getParameterTypes()));
                for (Method method : type.getDeclaredMethods()) {
                    out.append('\n').append(method.getName()).append(types(method.getParameterTypes())).append(' ')
                        .append(brief(method.getReturnType()));
                }
                for (Field field : type.getDeclaredFields()) {
                    out.append("\n. ").append(field.getName()).append(' ').append(brief(field.getType()));
                }
            } catch (Throwable t) {
                out.append('\n').append(cause(t));
            }
        }
        return out.toString();
    }

    private static String types(Class<?>[] types) {
        StringBuilder out = new StringBuilder("(");
        for (Class<?> type : types) out.append(out.length() > 1 ? ", " : "").append(brief(type));
        return out.append(')').toString();
    }

    private static String brief(Class<?> type) {
        return type.getName().replace("com.chess.chessboard.", "~").replace("java.lang.", "");
    }
}
