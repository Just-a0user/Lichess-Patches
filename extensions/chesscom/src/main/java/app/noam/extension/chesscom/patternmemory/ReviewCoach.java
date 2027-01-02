package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.board.AppBoard;
import app.noam.extension.chesscom.board.BoardViews;
import app.noam.extension.chesscom.gamereview.AppPositions;
import app.noam.extension.chesscom.gamereview.CoachAnalyzer;
import app.noam.extension.chesscom.gamereview.CoachBridge;
import app.noam.extension.chesscom.gamereview.GameReview;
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
        return reviewOnTop();
    }

    /** Whether Game Review is the open screen; its bar is shared with others, whose game is not known. */
    public static boolean reviewOnTop() {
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
            // While the coach shows a line, the board is not at the move it talks about.
            if (narrator != null && narrator.active() && stage != null && stage.standing()) ply = stage.ply;
            if (ply != null) tell(activity, game, ply);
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
            CoachDialog dialog = CoachDialog.of(activity, "Mit Stockfish neu analysieren?");
            if (dialog == null) return;
            dialog.message("Diese Analyse ist von Chess.com, dort kann der Coach nichts erklären. Stockfish analysiert die Partie hier neu, "
                + "danach steht die Erklärung in der Sprechblase.")
                .main("Analysieren", () -> app.noam.extension.chesscom.gamereview.ReviewChooser.again(activity))
                .other("Abbrechen", null).open();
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
        CoachDialog loading = CoachDialog.loading(activity, "Coach", "Ich schaue mir die Partie einmal an …", "Abbrechen",
            () -> cancel.set(true));
        if (loading == null) return;
        loading.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            String problem = null;
            CoachGame game = null;
            try {
                CoachAnalyzer.Outcome outcome = CoachAnalyzer.analyse(activity.getApplicationContext(),
                    Collections.singletonList(raw), new CoachAnalyzer.Listener() {
                        @Override
                        public void progress(int number, int numbers, int ply, int plies) {
                            activity.runOnUiThread(() -> loading.fraction((ply - 1f) / plies));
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

    private static String shownPosition(View view) {
        View board = board(view);
        return board == null ? null : AppBoard.shown(board);
    }

    /** The review's board: the first one on screen whose position can be read. */
    private static View board(View view) {
        if (view.getVisibility() != View.VISIBLE) return null;
        for (Class<?> type = view.getClass(); type != null && type != View.class; type = type.getSuperclass()) {
            if (!BoardViews.CHESS_BOARD_VIEW.equals(type.getName()) && !BoardViews.V2_BOARD.equals(type.getName())) continue;
            return AppBoard.shown(view) == null ? null : view;
        }
        if (!(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View board = board(group.getChildAt(i));
            if (board != null) return board;
        }
        return null;
    }

    // The moves of an explanation on the review's own board.

    private static Narrator narrator;
    private static ReviewStage stage;

    private static void tell(Activity activity, CoachGame game, CoachPly ply) {
        View board = board(activity.getWindow().getDecorView());
        String text = ExplainScreen.spoken(game, ply);
        // A second tap while it speaks ends it.
        if (narrator != null && stage != null && stage.board.get() == board && CoachVoice.reads(text)) {
            narrator.read(ply, null, text);
            return;
        }
        untell();
        if (board == null) {
            CoachVoice.read(activity, text);
            return;
        }
        BoardStage.know(game, ply.fenBefore);
        stage = new ReviewStage(board, ply);
        narrator = new Narrator(activity, stage);
        narrator.read(ply, null, text);
    }

    /** Ends the moves, and the board is the review's again. */
    private static void untell() {
        if (narrator != null && narrator.active()) {
            narrator.stop();
            stage.rest();
        }
        narrator = null;
        stage = null;
    }

    /** A finger on one of the app's boards: what it is meant for is the position that stood there before. */
    public static void touched(View board) {
        if (stage != null && stage.board.get() == board) untell();
    }

    private static final class ReviewStage implements Narrator.Stage {
        final WeakReference<View> board;
        private final CoachPly ply;
        /** What the review had on its board, and what stands there because of the coach. */
        private final Object original;
        private String mine;

        ReviewStage(View board, CoachPly ply) {
            this.board = new WeakReference<>(board);
            this.ply = ply;
            original = AppBoard.position(board);
            mine = AppBoard.shown(board);
        }

        @Override
        public boolean start() {
            return put(AppPositions.of(ply.fenBefore));
        }

        @Override
        public boolean play(List<String> moves, int number) {
            List<String> fens = FenReplay.fens(ply.fenBefore, with(moves.subList(0, number + 1)));
            return fens.size() == number + 2 && put(AppPositions.after(fens.get(number), moves.get(number), fens.get(number + 1)));
        }

        @Override
        public void rest() {
            put(original);
        }

        /** False once you have gone on to another move: the board is not the coach's to change then. */
        private boolean put(Object position) {
            View view = board.get();
            if (view == null || !view.isAttachedToWindow() || position == null || original == null || !ours(view)) return false;
            try {
                if (AppBoard.put(view, position)) {
                    mine = AppPositions.fen(position);
                    if (position != original) Proof.seen(Proof.WALK);
                    return true;
                }
            } catch (Throwable t) {
                Utils.logError("The review's board did not take a position", t);
            }
            try {
                AppBoard.put(view, original);
            } catch (Throwable ignored) {
                // It is the review's again at your next step.
            }
            return false;
        }

        boolean standing() {
            View view = board.get();
            return view != null && ours(view);
        }

        private boolean ours(View view) {
            String now = AppBoard.shown(view);
            return now != null && mine != null && key(now).equals(key(mine));
        }

        private static List<String> with(List<String> moves) {
            List<String> out = new java.util.ArrayList<>(moves);
            out.add(null);
            return out;
        }
    }
}
