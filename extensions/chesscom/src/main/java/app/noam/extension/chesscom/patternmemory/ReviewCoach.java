package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.board.BoardViews;
import app.noam.extension.chesscom.gamereview.CoachAnalyzer;
import app.noam.extension.chesscom.gamereview.CoachBridge;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.stockfish.Analysis;
import kotlin.jvm.functions.Function0;

/**
 * The coach in Game Review: its words are in the review's own speech bubble and Explain panel, and its button in
 * the bottom bar reads them out in full. Finished games only, like the review itself.
 */
public final class ReviewCoach {
    private static final String REVIEW = "com.chess.gamereview.v2.GameReviewActivity";
    private static final Function0<Object> WHY = () -> {
        try {
            why();
        } catch (Throwable t) {
            Utils.logError("The coach's explanation did not open", t);
        }
        return null;
    };

    private ReviewCoach() {}

    public static boolean enabled() {
        if (!Features.patternMemoryPatched() || !Features.isEnabled(Features.PATTERN_MEMORY)
            || !CoachSettings.reviewButton()) return false;
        // The bar is shared with other review screens; the coach only knows this one's game.
        Activity activity = Utils.topActivity();
        return activity != null && REVIEW.equals(activity.getClass().getName());
    }

    public static String label() {
        return Utils.appString("morphe_coach_why", "Warum?");
    }

    public static int icon() {
        for (String name : new String[]{"glyph_message_bubble_fill_pair", "glyph_game_lesson_student", "glyph_board_analysis"}) {
            int id = Utils.resourceId(name, "drawable");
            if (id != 0) return id;
        }
        return android.R.drawable.ic_menu_help;
    }

    public static Function0<Object> onWhy() {
        Proof.seen(Proof.WHY);
        return WHY;
    }

    /** The app's own Explain button: its label in the languages the coach's voice makes sense in. */
    public static boolean isExplain(String label) {
        if (label == null) return false;
        String text = label.toLowerCase(Locale.ROOT);
        return text.startsWith("explain") || text.startsWith("erklär");
    }

    /** The app's action first, then the coach's voice. */
    public static final class Speaking implements Function0<Object> {
        private final Function0<?> original;

        public Speaking(Function0<?> original) {
            this.original = original;
        }

        @Override
        public Object invoke() {
            Object result = original.invoke();
            try {
                CoachGame game = CoachSettings.voice() ? CoachBridge.openGame() : null;
                CoachPly ply = current(game);
                Activity activity = Utils.topActivity();
                if (ply != null && activity != null && CoachSettings.voiceExplains(ply.judgment)) {
                    CoachVoice.say(activity, ExplainScreen.brief(game, ply));
                }
            } catch (Throwable t) {
                Utils.logError("The coach could not read the explanation", t);
            }
            return result;
        }
    }

    /** Called when a review begins to load: by the time it shows, the voice is ready. */
    public static void reviewStarts() {
        if (!Features.patternMemoryPatched() || !Features.isEnabled(Features.PATTERN_MEMORY)
            || !CoachSettings.voice() && !CoachSettings.reviewButton()) return;
        CoachVoice.prepare(Utils.context());
    }

    private static void why() {
        Activity activity = Utils.topActivity();
        CoachGame game = CoachBridge.openGame();
        if (activity == null) return;
        CoachPly ply = current(game);
        // The words are on the review's own screen already: in the bubble, and in full behind Explain.
        if (game != null && CoachBridge.wordsShown()) {
            if (ply != null) CoachVoice.read(activity, ExplainScreen.spoken(game, ply));
            else Utils.toast("Geh zu einem Zug der Partie, dann erklärt ihn der Coach.");
            return;
        }
        if (ply != null) {
            ExplainScreen.showMove(activity, game, ply.index);
            return;
        }
        // The review is made on this phone and not ready: starting it again would only throw the work away.
        if (game == null && GameReview.local()) {
            Utils.toast(CoachBridge.reviewOpen() ? "Diese Partie kann der Coach nicht lesen. Er kann nur normales Schach."
                : "Sobald die Analyse fertig ist, erklärt dir der Coach die Züge.");
            return;
        }
        // chess.com's own review cannot take the coach's words. One by Stockfish can, on the same screen.
        if (game == null && Utils.german() && CoachBridge.requestedGame() != null && GameReview.reviewLocally()) {
            Utils.toast("Der Coach analysiert die Partie. Danach steht seine Erklärung hier in der Sprechblase.");
            android.content.Intent again = new android.content.Intent(activity.getIntent());
            activity.finish();
            activity.startActivity(again);
            return;
        }
        // A review chess.com made itself: the coach may have analysed the game on its own, else it does so now.
        String shown = shownPosition(activity.getWindow().getDecorView());
        new Thread(() -> {
            try {
                GameFetcher.Raw raw = CoachBridge.requestedGame();
                List<CoachGame> games = CoachBridge.allGames(activity);
                CoachGame known = raw != null ? same(games, raw) : shown == null ? null : stored(games, shown);
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    if (known != null) open(activity, known, shown);
                    else if (raw != null) analyse(activity, raw, shown);
                    else Utils.toast("Diese Partie kann der Coach nicht lesen. Er kann nur normales Schach.");
                });
            } catch (Throwable t) {
                Utils.logError("The coach's games could not be searched", t);
            }
        }, "coach-why").start();
    }

    /** At the move on the board; at the start, in a side line or without a board at the game's first mistake. */
    private static void open(Activity activity, CoachGame game, String shown) {
        CoachPly ply = shown == null ? null : after(game, shown);
        if (ply != null) {
            ExplainScreen.showMove(activity, game, ply.index);
            return;
        }
        List<CoachPly> mistakes = Explained.mistakes(game);
        ExplainScreen.showMove(activity, game, mistakes.isEmpty() ? 0 : mistakes.get(0).index);
    }

    /** The same game among the coach's, by chess.com's number or by its moves. */
    public static CoachGame same(List<CoachGame> games, GameFetcher.Raw raw) {
        String key = CoachGame.key(raw.link, String.join(" ", raw.uci));
        for (CoachGame game : games) if (CoachGame.key(game).equals(key)) return game;
        // One side may lack the address.
        for (CoachGame game : games) {
            if (game.plies.size() != raw.uci.size()) continue;
            boolean equal = true;
            for (int i = 0; equal && i < raw.uci.size(); i++) equal = raw.uci.get(i).equals(game.plies.get(i).uci);
            if (equal && (raw.white == null || raw.white.equalsIgnoreCase(game.white))) return game;
        }
        return null;
    }

    private static void analyse(Activity activity, GameFetcher.Raw raw, String shown) {
        if (!CoachAnalyzer.engineAvailable()) {
            Utils.toast("Dafür brauchst du den Patch \"Stockfish analysis\".");
            return;
        }
        AtomicBoolean cancel = new AtomicBoolean();
        AlertDialog loading = new AlertDialog.Builder(activity).setTitle("Coach")
            .setMessage("Ich schaue mir die Partie einmal an …").setCancelable(false)
            .setNegativeButton("Abbrechen", (d, w) -> cancel.set(true)).show();
        loading.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            String problem = null;
            CoachGame game = null;
            try {
                CoachAnalyzer.Outcome outcome = CoachAnalyzer.analyse(activity.getApplicationContext(),
                    Collections.singletonList(raw), new CoachAnalyzer.Listener() {
                        @Override
                        public void progress(int number, int numbers, int ply, int plies) {
                            activity.runOnUiThread(() -> loading.setMessage("Ich schaue mir die Partie einmal an … "
                                + 100 * (ply - 1) / plies + " %"));
                        }

                        @Override
                        public boolean cancelled() {
                            return cancel.get() || activity.isDestroyed();
                        }
                    });
                problem = outcome.problem;
                if (outcome.analysed > 0) game = same(CoachStore.load(activity), raw);
            } catch (Throwable t) {
                Utils.logError("The game could not be analysed for the coach", t);
            }
            CoachGame done = game;
            String text = problem != null ? problem : "Die Partie ließ sich nicht analysieren.";
            activity.runOnUiThread(() -> {
                try {
                    loading.dismiss();
                } catch (RuntimeException ignored) {
                    // The screen is gone already.
                }
                if (cancel.get() || activity.isFinishing() || activity.isDestroyed()) return;
                if (done != null) open(activity, done, shown); else Utils.toast(text);
            });
        }, "coach-why-analysis").start();
    }

    /** The only one of your games with this position; null when several have it, as early in an opening. */
    static CoachGame stored(List<CoachGame> games, String fen) {
        CoachGame found = null;
        for (CoachGame game : games) {
            if (Explained.side(game) == null || after(game, fen) == null) continue;
            if (found != null) return null;
            found = game;
        }
        return found;
    }

    /** The move that led to the position on the review's board; null at the start and when it is another game. */
    private static CoachPly current(CoachGame game) {
        Activity activity = Utils.topActivity();
        if (game == null || activity == null) return null;
        String shown = shownPosition(activity.getWindow().getDecorView());
        return shown == null ? null : after(game, shown);
    }

    /** The last move of the game after which this position (pieces and side to move) stood. */
    static CoachPly after(CoachGame game, String fen) {
        String wanted = key(fen);
        for (int i = game.plies.size() - 1; i >= 0; i--) {
            CoachPly ply = game.plies.get(i);
            String after;
            if (i + 1 < game.plies.size()) {
                after = game.plies.get(i + 1).fenBefore;
            } else {
                List<String> fens = FenReplay.fens(ply.fenBefore, Arrays.asList(ply.uci, null));
                if (fens.size() < 2) continue;
                after = fens.get(1);
            }
            if (key(after).equals(wanted)) return ply;
        }
        return null;
    }

    private static String key(String fen) {
        String[] fields = fen.trim().split(" +");
        return fields.length < 2 ? fen : fields[0] + ' ' + fields[1];
    }

    /** Looks for the position in the board's own fields, for a board whose getter was renamed. */
    private static String fenIn(Object owner, Class<?> from, int depth) {
        for (Class<?> type = from; type != null && !type.getName().startsWith("android.") && !type.getName().startsWith("java.");
             type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
                try {
                    field.setAccessible(true);
                    Object value = field.get(owner);
                    if (value == null || value instanceof View || value instanceof CharSequence || value instanceof Number
                        || value instanceof Iterable || value.getClass().isArray()) continue;
                    String fen = Analysis.fen(value);
                    if (fen == null && depth > 1) fen = fenIn(value, value.getClass(), depth - 1);
                    if (fen != null) return fen;
                } catch (IllegalAccessException | RuntimeException e) {
                    // Not readable: the next one.
                }
            }
        }
        return null;
    }

    private static String shownPosition(View view) {
        if (view.getVisibility() != View.VISIBLE) return null;
        for (Class<?> type = view.getClass(); type != null && type != View.class; type = type.getSuperclass()) {
            if (!BoardViews.CHESS_BOARD_VIEW.equals(type.getName()) && !BoardViews.V2_BOARD.equals(type.getName())) continue;
            Object position = BoardViews.position(view);
            String fen = position == null ? null : Analysis.fen(position);
            return fen != null ? fen : fenIn(view, type, 3);
        }
        if (!(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            String fen = shownPosition(group.getChildAt(i));
            if (fen != null) return fen;
        }
        return null;
    }
}
