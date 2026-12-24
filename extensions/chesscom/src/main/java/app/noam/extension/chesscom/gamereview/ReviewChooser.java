package app.noam.extension.chesscom.gamereview;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.patternmemory.CoachDialog;
import app.noam.extension.chesscom.patternmemory.ReviewCoach;
import app.noam.extension.chesscom.settings.MorpheSettingsActivity;
import app.noam.extension.chesscom.stockfish.BridgeSettings;
import kotlin.jvm.functions.Function0;

/**
 * Game Review asks who reviews the game: chess.com's servers, Stockfish on the phone, Stockfish on
 * the user's own computer (over the local network, sf-bridge), or Lichess's servers (every one of ours
 * marks moves the Lichess way). The app's navigation call is held back while the chooser is open
 * and replayed once a reviewer is picked. It asks each time, so that every reviewer can always be had; the
 * favourite is only on top. In an open review the same question changes the reviewer.
 */
public final class ReviewChooser {
    /** One of the reviewers on offer. */
    public static final class Option {
        /** The name to keep it by. */
        public final String id;
        public final String icon, title, detail;
        public final boolean recommended;

        Option(String id, String icon, String title, String detail, boolean recommended) {
            this.id = id;
            this.icon = icon;
            this.title = title;
            this.detail = detail;
            this.recommended = recommended;
        }
    }

    /** The favourite. Until 1.26 it took every game without a question, hence the name. */
    private static final String FAVOURITE = "review_always";

    /**
     * The reviewers on offer: Local Stockfish only when the app was patched with Stockfish analysis
     * (its engine), Stockfish on the computer only with the Game Review on your computer patch.
     */
    public static List<Option> options() {
        List<Option> options = new ArrayList<>();
        boolean phone = Features.stockfishPatched();
        if (phone) {
            options.add(new Option(GameReview.Mode.STOCKFISH.name(), "chip", t("Stockfish on this phone", "Stockfish auf dem Handy"),
                t("Offline and as often as you like. Marks moves as Lichess does.",
                    "Ohne Internet und so oft du willst. Bewertet wie Lichess."), true));
        }
        if (GameReview.computerReview()) {
            options.add(new Option(GameReview.Mode.LAPTOP.name(), "computer",
                t("Stockfish on your computer", "Stockfish auf deinem Computer"), BridgeSettings.configured()
                    ? t("The quickest, over your Wi-Fi.", "Am schnellsten, übers WLAN.")
                    : t("Not set up yet.", "Noch nicht eingerichtet."), false));
        }
        String method = GameReview.lichessMethod();
        options.add(new Option(GameReview.Mode.LICHESS.name(), "online", "Lichess", method == null
            ? t("Online, on Lichess's servers or its analysis board.", "Online, auf den Servern oder dem Analysebrett von Lichess.")
            : GameReview.LICHESS_BOARD.equals(method)
                ? t("Opens the game on Lichess's analysis board.", "Öffnet die Partie auf dem Analysebrett von Lichess.")
                : t("Online, on Lichess's servers with your account.", "Online, auf den Servern von Lichess mit deinem Konto."),
            !phone));
        options.add(new Option(GameReview.Mode.CHESSCOM.name(), "pawn", "Chess.com",
            t("Online, chess.com's own review.", "Online, die eigene Analyse von Chess.com."), false));
        return options;
    }

    /** The reviewer on top of the question, or an empty text; one no longer on offer does not count. */
    public static String favourite() {
        SharedPreferences preferences = Features.preferences();
        String id = preferences == null ? null : preferences.getString(FAVOURITE, "");
        if (id != null) for (Option option : options()) if (option.id.equals(id)) return id;
        return "";
    }

    public static void setFavourite(String id) {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putString(FAVOURITE, id == null ? "" : id).apply();
    }

    private static String t(String english, String german) {
        return Utils.german() ? german : english;
    }

    /** Opening a review can take two navigations (a dialog, then the screen); one choice covers both. */
    private static final long CHOICE_MS = 5_000;

    private static boolean replaying;
    private static long chosenAt;
    /** The question on screen, so a second tap does not ask twice. */
    private static WeakReference<CoachDialog> asking = new WeakReference<>(null);

    private ReviewChooser() {}

    /**
     * Called first thing by navigate(activity, directions) and show(router, direction,
     * fragmentManager), with their first three registers. True when the call was held back.
     */
    public static boolean intercept(Object first, Object second, Object third) {
        if (replaying || !GameReview.enabled()) return false;
        if (!isReview(second) && !isReview(third)) return false;
        if (System.currentTimeMillis() - chosenAt < CHOICE_MS) return false;
        Activity activity = Utils.topActivity();
        StackTraceElement caller = new Throwable().getStackTrace()[1];
        Method method = callerMethod(caller, first, second, third);
        if (activity == null || method == null) return false;

        CoachDialog open = asking.get();
        if (open != null && open.isShowing()) return true;
        CoachDialog dialog = question(activity, t("Who reviews this game?", "Wer analysiert die Partie?"), null, () -> {
            chosenAt = System.currentTimeMillis();
            replay(method, first, second, third);
        }, pgn(isReview(second) ? second : third));
        if (dialog == null) return false;
        asking = new WeakReference<>(dialog.open());
        return true;
    }

    /** All reviewers, your favourite on top. {@code now} is the one at work already, or null. */
    private static CoachDialog question(Activity activity, String title, GameReview.Mode now, Runnable review, String pgn) {
        CoachDialog dialog = CoachDialog.of(activity, title);
        if (dialog == null) return null;
        String favourite = favourite();
        List<Option> options = options();
        for (int i = 1; i < options.size(); i++) if (options.get(i).id.equals(favourite)) options.add(0, options.remove(i));
        for (Option option : options) {
            GameReview.Mode mode = GameReview.Mode.valueOf(option.id);
            String badge = mode == now ? t("Now", "Jetzt") : option.id.equals(favourite) ? t("Your favourite", "Dein Favorit")
                : option.recommended && favourite.isEmpty() ? t("Recommended", "Empfohlen") : null;
            dialog.choice(option.icon, option.title, option.detail, badge, () -> pick(activity, mode, review, pgn));
        }
        return dialog;
    }

    // Changing the reviewer of the game that is open.

    /** Whether the open screen is a review whose reviewer can be changed. */
    public static boolean canChange() {
        return GameReview.enabled() && ReviewCoach.reviewOnTop();
    }

    public static String changeLabel() {
        return t("Reviewer", "Wechseln");
    }

    public static int changeIcon() {
        for (String name : new String[]{"glyph_arrow_spin_redo", "glyph_arrow_spin_reset", "glyph_board_analysis"}) {
            int id = Utils.resourceId(name, "drawable");
            if (id != 0) return id;
        }
        return android.R.drawable.ic_menu_rotate;
    }

    public static final Function0<Object> CHANGE = () -> {
        try {
            change();
        } catch (Throwable t) {
            Utils.logError("The reviewer could not be changed", t);
        }
        return null;
    };

    private static void change() {
        Activity activity = Utils.topActivity();
        CoachDialog open = asking.get();
        if (activity == null || !canChange() || open != null && open.isShowing()) return;
        CoachDialog dialog = question(activity, t("Who should review this game?", "Wer soll die Partie analysieren?"), GameReview.mode(),
            () -> again(activity), CoachBridge.requestedPgn());
        if (dialog != null) asking = new WeakReference<>(dialog.open());
    }

    /** Opens the same review once more, with the reviewer that is set now. */
    public static void again(Activity activity) {
        chosenAt = System.currentTimeMillis();
        Intent again = new Intent(activity.getIntent());
        activity.finish();
        activity.startActivity(again);
    }

    /** Sets the reviewer and starts {@code review}, unless something is missing for it. */
    private static void pick(Activity activity, GameReview.Mode mode, Runnable review, String pgn) {
        if (mode == GameReview.Mode.LICHESS) {
            if (GameReview.lichessMethod() == null) askLichess(activity, () -> lichess(activity, review, pgn));
            else lichess(activity, review, pgn);
        } else if (mode == GameReview.Mode.LAPTOP && !BridgeSettings.configured()) {
            askComputer(activity);
        } else {
            GameReview.setMode(mode);
            review.run();
        }
    }

    /** How Lichess should review, asked once; the settings can change it. */
    private static void askLichess(Activity activity, Runnable next) {
        CoachDialog dialog = CoachDialog.of(activity, t("Analyze with Lichess", "Mit Lichess analysieren"));
        if (dialog == null) return;
        asking = new WeakReference<>(dialog
            .choice("network", t("Lichess's servers", "Server von Lichess"), t("Shows in Game Review. Log in to Lichess once.",
                "Zeigt sich in der Partieanalyse. Du meldest dich einmal bei Lichess an."), null, () -> {
                    GameReview.setLichessMethod(GameReview.LICHESS_SERVERS);
                    next.run();
                })
            .choice("board", t("Analysis board", "Analysebrett"), t("Opens the game on lichess.org, no login needed.",
                "Öffnet die Partie auf lichess.org, ohne Anmeldung."), null, () -> {
                    GameReview.setLichessMethod(GameReview.LICHESS_BOARD);
                    next.run();
                })
            .open());
    }

    /**
     * Stockfish on the computer needs the computer: without an address and a token there is nothing to
     * connect to, so the chooser sends the user to where both are set instead of reviewing nothing.
     */
    private static void askComputer(Activity activity) {
        CoachDialog dialog = CoachDialog.of(activity, t("Your computer is not set up", "Dein Computer fehlt noch"));
        if (dialog == null) return;
        asking = new WeakReference<>(dialog.message(t("Enter your computer's address and the token sf-bridge shows, then review the game again.",
                "Trag die Adresse deines Computers und den Code ein, den sf-bridge anzeigt. Dann tipp noch mal auf Analyse."))
            .main(t("Set up", "Einrichten"), () -> MorpheSettingsActivity.show(activity, Features.PAGE_COMPUTER_REVIEW))
            .other(t("Cancel", "Abbrechen"), null).open());
    }

    /** Lichess's servers review it in chess.com's screen, or it opens on Lichess's analysis board. */
    private static void lichess(Activity activity, Runnable review, String pgn) {
        if (GameReview.LICHESS_SERVERS.equals(GameReview.lichessMethod())) {
            GameReview.setMode(GameReview.Mode.LICHESS);
            review.run();
        } else if (pgn == null) {
            Utils.toast(t("Couldn't read this game", "Diese Partie lässt sich nicht lesen"));
        } else {
            LichessActivity.open(activity, pgn);
        }
    }

    /** The game's PGN from the review direction, with clock times when chess.com has them. */
    private static String pgn(Object direction) {
        Object config = fieldOfType(direction, "com.chess.entities.ComputerAnalysisConfiguration");
        if (config == null) return null;
        Object withClock = field(config, "pgnWithClock");
        if (withClock instanceof String && !((String) withClock).trim().isEmpty()) return (String) withClock;
        Object plain = field(config, "pgn");
        return plain instanceof String && !((String) plain).trim().isEmpty() ? (String) plain : null;
    }

    private static Object fieldOfType(Object owner, String typeName) {
        if (owner == null) return null;
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!field.getType().getName().equals(typeName)) continue;
                try {
                    field.setAccessible(true);
                    return field.get(owner);
                } catch (Throwable ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private static Object field(Object owner, String name) {
        try {
            Field field = owner.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isReview(Object direction) {
        return direction != null && String.valueOf(direction).startsWith("GameReview(");
    }

    /** The hooked method itself: navigate is an instance method, show a static one. */
    private static Method callerMethod(StackTraceElement caller, Object first, Object second, Object third) {
        try {
            Class<?> owner = Class.forName(caller.getClassName(), false, ReviewChooser.class.getClassLoader());
            for (Method method : owner.getDeclaredMethods()) {
                if (!method.getName().equals(caller.getMethodName())) continue;
                boolean isStatic = Modifier.isStatic(method.getModifiers());
                Object[] args = isStatic ? new Object[]{first, second, third} : new Object[]{second, third};
                if (accepts(method.getParameterTypes(), args)) {
                    method.setAccessible(true);
                    return method;
                }
            }
        } catch (Throwable throwable) {
            Utils.logError("Review chooser: navigation not found", throwable);
        }
        return null;
    }

    private static boolean accepts(Class<?>[] types, Object[] args) {
        if (types.length != args.length) return false;
        for (int i = 0; i < types.length; i++) {
            if (types[i].isPrimitive() || (args[i] != null && !types[i].isInstance(args[i]))) return false;
        }
        return true;
    }

    private static void replay(Method method, Object first, Object second, Object third) {
        replaying = true;
        try {
            if (Modifier.isStatic(method.getModifiers())) method.invoke(null, first, second, third);
            else method.invoke(first, second, third);
        } catch (Throwable throwable) {
            Utils.logError("Review chooser: replay failed", throwable);
        } finally {
            replaying = false;
        }
    }
}
