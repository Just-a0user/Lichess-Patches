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
    private BoardView board;
    private TextView verdict, explanation, back, next;
    private int index;

    private ExplainScreen(Activity activity, CoachGame game, List<CoachPly> mistakes, int index) {
        super(activity);
        this.game = game;
        this.mistakes = mistakes;
        this.index = index;
    }

    /** Opens at the mistake played as half-move {@code ply}, or the first one after it. */
    static void show(Activity activity, CoachGame game, int ply) {
        List<CoachPly> mistakes = Explained.mistakes(game);
        if (activity == null) return;
        if (mistakes.isEmpty()) {
            Utils.toast("Keine Fehler in dieser Partie. Stark!");
            return;
        }
        int start = 0;
        while (start < mistakes.size() - 1 && mistakes.get(start).index < ply) start++;
        new ExplainScreen(activity, game, mistakes, start).build();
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

        LinearLayout tools = new LinearLayout(getContext());
        tool(tools, "Vorlesen", this::speak);
        tool(tools, "Drehen", board::flip);
        LinearLayout.LayoutParams toolParams = wide();
        toolParams.setMargins(dp(12), dp(4), dp(12), dp(8));
        column.addView(tools, toolParams);
        LinearLayout steps = new LinearLayout(getContext());
        back = tool(steps, "Zurück", () -> go(index - 1));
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
        CoachVoice.stop();
        if (to >= mistakes.size()) {
            dismiss();
            return;
        }
        index = Math.max(0, to);
        CoachPly ply = mistakes.get(index);
        title("Fehler " + (index + 1) + " von " + mistakes.size());
        Boolean side = Explained.side(game);
        board.show(ply.fenBefore, side == null ? ply.white : side, null);
        board.arrow(ply.uci, BoardView.RED);
        if (ply.bestMove != null) board.arrow(ply.bestMove, BoardView.GREEN);
        verdict.setText(heading(ply));
        verdict.setTextColor(judgmentColor(ply.judgment));
        explanation.setText(Explainer.explain(ply));
        back.setEnabled(index > 0);
        back.setAlpha(index > 0 ? 1f : 0.4f);
        next.setText(index + 1 < mistakes.size() ? "Nächster Fehler" : "Fertig");
        if (CoachSettings.voice() && CoachSettings.voiceExplains(ply.judgment)) speak();
    }

    private String heading(CoachPly ply) {
        String move = ply.index / 2 + 1 + (ply.white ? ". " : "... ")
            + Texts.san(PatternMiner.san(ply.fenBefore, ply.uci));
        // The texts speak to the player, so say whose move it is when that is not you.
        String who = Explained.side(game) != null ? "" : " (" + name(ply.white ? game.white : game.black) + ")";
        return move + " ist " + CoachSpeech.kind(ply.judgment) + who;
    }

    private void speak() {
        CoachPly ply = mistakes.get(index);
        CoachVoice.say(getContext(), spoken(ply));
    }

    static String spoken(CoachPly ply) {
        return CoachSpeech.spoken(Texts.san(PatternMiner.san(ply.fenBefore, ply.uci)) + " ist "
            + CoachSpeech.kind(ply.judgment) + ". " + Explainer.explain(ply));
    }

    private static String name(String name) {
        return name == null || name.isEmpty() ? "?" : name;
    }

    @Override
    protected void onDismissed() {
        CoachVoice.stop();
    }
}
