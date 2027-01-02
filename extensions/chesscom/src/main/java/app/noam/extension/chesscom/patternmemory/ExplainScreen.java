package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import app.noam.extension.chesscom.Utils;

/** Goes through the mistakes of a finished game: your move and the better one on a board, and why, out loud. */
final class ExplainScreen extends CoachUi {
    private final CoachGame game;
    private final List<CoachPly> mistakes;
    /** Every move of the game instead of only the mistakes. */
    private final boolean all;
    private BoardView board;
    private TextView verdict, explanation, more, back, next, keep;
    private Narrator narrator;
    private BoardStage stage;
    private int index;
    private Runnable closed;
    /** Going through all mistakes from the first one, not only looking at one. */
    private boolean whole;

    private ExplainScreen(Activity activity, CoachGame game, List<CoachPly> mistakes, int index, boolean all) {
        super(activity);
        this.all = all;
        this.game = game;
        this.mistakes = mistakes;
        this.index = index;
    }

    /** Opens at the mistake played as half-move {@code ply}, or the first one after it. */
    static void show(Activity activity, CoachGame game, int ply) {
        show(activity, game, ply, null);
    }

    static void show(Activity activity, CoachGame game, int ply, Runnable closed) {
        List<CoachPly> mistakes = Explained.mistakes(game);
        if (activity == null) return;
        if (mistakes.isEmpty()) {
            Utils.toast("Keine Fehler in dieser Partie. Stark!");
            return;
        }
        int start = 0;
        // Opened from the beginning, a game goes on where you stopped.
        boolean whole = ply == 0;
        if (whole) ply = CoachSettings.place(CoachGame.key(game));
        while (start < mistakes.size() - 1 && mistakes.get(start).index < ply) start++;
        ExplainScreen screen = new ExplainScreen(activity, game, mistakes, start, false);
        screen.closed = closed;
        screen.whole = whole;
        screen.build();
    }

    /** Opens at any move, good or bad, and steps through the whole game from there. */
    static void showMove(Activity activity, CoachGame game, int ply) {
        if (activity == null || ply < 0 || ply >= game.plies.size()) return;
        new ExplainScreen(activity, game, game.plies, ply, true).build();
    }

    private void build() {
        LinearLayout root = page("");
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView players = text(name(game.white) + " gegen " + name(game.black), 14, SOFT);
        players.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams playersParams = wide();
        playersParams.setMargins(dp(16), 0, dp(16), dp(10));
        column.addView(players, playersParams);
        board = new BoardView(getContext());
        stage = new BoardStage(board, this::still);
        narrator = new Narrator(getContext(), stage);
        Boolean side = Explained.side(game);
        board.show(mistakes.get(index).fenBefore, side == null ? mistakes.get(index).white : side, null);
        int width = getContext().getResources().getDisplayMetrics().widthPixels;
        int height = getContext().getResources().getDisplayMetrics().heightPixels;
        column.addView(board, new LinearLayout.LayoutParams(Math.min(width, height * 6 / 10),
            ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout words = card();
        ((LinearLayout.LayoutParams) words.getLayoutParams()).topMargin = dp(12);
        words.setPadding(dp(16), dp(14), dp(16), dp(16));
        verdict = text("", 18, TEXT);
        verdict.setTypeface(Typeface.DEFAULT_BOLD);
        words.addView(verdict);
        explanation = text("", 16, TEXT);
        explanation.setLineSpacing(0, 1.15f);
        explanation.setPadding(0, dp(6), 0, 0);
        words.addView(explanation);
        more = more();
        words.addView(more);

        LinearLayout tools = new LinearLayout(getContext());
        tool(tools, "Vorlesen", this::speak);
        tool(tools, "Drehen", board::flip);
        keep = tool(tools, "Merken", () -> {
            CoachPly ply = mistakes.get(index);
            KeptScreen.toggle(keep, Kept.key(CoachGame.key(game), ply.index), ply.fenBefore, title(ply));
        });
        tool(tools, "Teilen", () -> Sharing.show(activity, title(mistakes.get(index)), mistakes.get(index).fenBefore, game));
        LinearLayout.LayoutParams toolParams = wide();
        toolParams.setMargins(dp(12), dp(4), dp(12), dp(8));
        column.addView(tools, toolParams);
        addButton(button("Warum nicht …?", false, () -> {
            narrator.stop();
            CoachPly ply = mistakes.get(index);
            Boolean mine = Explained.side(game);
            AskScreen.show(activity, ply.fenBefore, mine == null ? ply.white : mine);
        }));
        LinearLayout steps = new LinearLayout(getContext());
        back = tool(steps, all ? "Voriger Zug" : "Voriger Fehler", () -> go(index - 1));
        next = button("Weiter", true, () -> go(index + 1));
        LinearLayout.LayoutParams nextParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f);
        nextParams.setMargins(dp(4), 0, dp(4), 0);
        steps.addView(next, nextParams);
        LinearLayout.LayoutParams stepParams = wide();
        stepParams.setMargins(dp(12), 0, dp(12), dp(8));
        column.addView(steps, stepParams);
        go(index);
        showFullScreen(root);
    }

    private void go(int to) {
        narrator.stop();
        if (to >= mistakes.size()) {
            if (!all) {
                CoachSettings.setPlace("", 0);
                Practice.wentThrough(game);
            }
            dismiss();
            return;
        }
        index = Math.max(0, to);
        CoachPly ply = mistakes.get(index);
        BoardStage.know(game, ply.fenBefore);
        if (whole) CoachSettings.setPlace(CoachGame.key(game), index == 0 ? 0 : ply.index);
        KeptScreen.label(keep, KeptScreen.kept(Kept.key(CoachGame.key(game), ply.index)));
        title((all ? "Zug " + (ply.index / 2 + 1) + " von " + (game.plies.size() + 1) / 2
            : "Fehler " + (index + 1) + " von " + mistakes.size()));
        if (Explained.side(game) == null) board.show(ply.fenBefore, ply.white, null);
        still();
        verdict.setText(heading(ply));
        verdict.setTextColor(ply.isMistake() ? judgmentColor(ply.judgment) : ply.mark != null ? Marks.color(ply.mark) : 0xFF81B64C);
        shorten(explanation, more, words(game, ply));
        back.setEnabled(index > 0);
        back.setAlpha(index > 0 ? 1f : 0.4f);
        next.setText(index + 1 < mistakes.size() ? all ? "Weiter" : "Nächster Fehler" : "Fertig");
        if (CoachSettings.voice() && CoachSettings.voiceExplains(ply.judgment)) {
            stage.of(ply);
            narrator.explain(ply, null, brief(game, ply), true);
        }
    }

    /** For a list of positions from many games: "Gegen Anna, Zug 12". */
    private String title(CoachPly ply) {
        Boolean side = Explained.side(game);
        return (side == null ? name(game.white) + " gegen " + name(game.black) : "Gegen " + name(side ? game.black : game.white))
            + ", Zug " + (ply.index / 2 + 1);
    }

    private String heading(CoachPly ply) {
        String move = ply.index / 2 + 1 + (ply.white ? ". " : "... ")
            + Texts.move(ply.fenBefore, ply.uci);
        // The texts speak to the player, so say whose move it is when that is not you.
        String who = Explained.side(game) != null ? "" : " (" + name(ply.white ? game.white : game.black) + ")";
        if (!ply.isMistake()) return ply.mark == null ? move : move + " " + Marks.sign(ply.mark) + " " + Marks.name(ply.mark);
        return move + " ist " + CoachSpeech.kind(ply.judgment) + who;
    }

    private void speak() {
        CoachPly ply = mistakes.get(index);
        stage.of(ply);
        narrator.read(ply, null, spoken(game, ply));
    }

    /** The position before the move, with the move and the better one. */
    private void still() {
        CoachPly ply = mistakes.get(index);
        board.position(ply.fenBefore);
        board.arrow(ply.uci, ply.isMistake() ? BoardView.RED : BoardView.GREEN);
        if (ply.isMistake() && ply.bestMove != null) board.arrow(ply.bestMove, BoardView.GREEN);
    }

    private static String words(CoachGame game, CoachPly ply) {
        // Without a side of your own every move is explained as its player's.
        Boolean side = Explained.side(game);
        return Explainer.comment(ply, side == null || side == ply.white);
    }

    /** Only the point, for the voice that speaks by itself. */
    static String brief(CoachGame game, CoachPly ply) {
        return spoken(ply, Explainer.brief(words(game, ply)));
    }

    static String spoken(CoachGame game, CoachPly ply) {
        return spoken(ply, words(game, ply));
    }

    private static String spoken(CoachPly ply, String words) {
        String move = Texts.move(ply.fenBefore, ply.uci);
        return CoachSpeech.spoken(move + (ply.isMistake() ? " ist " + CoachSpeech.kind(ply.judgment) : "") + ". "
            + words);
    }

    private static String name(String name) {
        return name == null || name.isEmpty() ? "?" : name;
    }

    @Override
    protected void onDismissed() {
        narrator.stop();
        Runnable run = closed;
        closed = null;
        if (run != null) run.run();
    }
}
