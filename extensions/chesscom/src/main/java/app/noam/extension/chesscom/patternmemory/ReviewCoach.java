package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.board.BoardViews;
import app.noam.extension.chesscom.gamereview.CoachBridge;
import app.noam.extension.chesscom.stockfish.Analysis;
import kotlin.jvm.functions.Function0;

/**
 * The coach in Game Review: its own button in the bottom bar opens the explanation of the move on screen,
 * and the app's Explain button reads it out. Finished games only, like the review itself.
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
                    CoachVoice.say(activity, ExplainScreen.spoken(game, ply));
                }
            } catch (Throwable t) {
                Utils.logError("The coach could not read the explanation", t);
            }
            return result;
        }
    }

    private static void why() {
        Activity activity = Utils.topActivity();
        CoachGame game = CoachBridge.openGame();
        if (activity == null) return;
        CoachPly ply = current(game);
        if (ply != null) {
            ExplainScreen.showMove(activity, game, ply.index);
            return;
        }
        // A review chess.com made itself: the coach may still have analysed the same game on its own.
        String shown = shownPosition(activity.getWindow().getDecorView());
        new Thread(() -> {
            CoachGame stored = null;
            CoachPly found = null;
            try {
                if (shown != null) {
                    stored = stored(CoachBridge.allGames(activity), shown);
                    if (stored != null) found = after(stored, shown);
                }
            } catch (Throwable t) {
                Utils.logError("The coach's games could not be searched", t);
            }
            CoachGame open = stored;
            CoachPly move = found;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (move != null) ExplainScreen.showMove(activity, open, move.index);
                else Utils.toast("Diese Stellung kennt der Coach nicht. Geh ein paar Züge weiter oder analysier die Partie "
                    + "zuerst mit dem Coach.");
            });
        }, "coach-why").start();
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

    private static String shownPosition(View view) {
        if (view.getVisibility() != View.VISIBLE) return null;
        for (Class<?> type = view.getClass(); type != null && type != View.class; type = type.getSuperclass()) {
            if (!BoardViews.CHESS_BOARD_VIEW.equals(type.getName()) && !BoardViews.V2_BOARD.equals(type.getName())) continue;
            Object position = BoardViews.position(view);
            return position == null ? null : Analysis.fen(position);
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
