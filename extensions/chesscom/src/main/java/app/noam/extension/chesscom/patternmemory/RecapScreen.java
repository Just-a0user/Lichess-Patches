package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import app.noam.extension.chesscom.gamereview.CoachBridge;

/** One finished game at a glance, with what to do about it. */
final class RecapScreen extends CoachUi {
    private final Recap recap;

    private RecapScreen(Activity activity, Recap recap) {
        super(activity);
        this.recap = recap;
    }

    /** The recap, or for a game between others its mistakes. */
    static void show(Activity activity, CoachGame game) {
        if (activity == null) return;
        Recap recap = Recap.of(game, CoachSettings.username());
        if (recap == null) {
            ExplainScreen.show(activity, game, 0);
            return;
        }
        RecapScreen screen = new RecapScreen(activity, recap);
        LinearLayout root = screen.page("Dein Fazit");
        screen.fill();
        screen.showFullScreen(root);
        screen.newBadges();
    }

    private void fill() {
        column.removeAllViews();
        CoachGame game = recap.game;
        row(card(), recap.result + " gegen " + recap.opponent, (game.date == null ? "" : game.date)
            + (Float.isNaN(recap.accuracy) ? "" : String.format(Locale.GERMAN, "%s%.0f %% Genauigkeit",
                game.date == null ? "" : " · ", recap.accuracy)), null);

        LinearLayout points = card();
        row(points, "Das war gut", recap.good, null);
        divider(points);
        row(points, "Dein teuerster Fehler", recap.mistake(), recap.worst == null ? null
            : () -> ExplainScreen.show(activity, game, recap.worst.index));
        divider(points);
        row(points, "Nimm das mit", recap.lesson, null);

        int moments = Recap.moments(game, recap.white).size();
        if (moments > 0) {
            addButton(button("Rate den Zug (" + moments + ")", true, () -> GuessScreen.show(activity, game, this::newBadges)));
        }
        LinearLayout tools = tools();
        Puzzle puzzle = puzzle();
        if (puzzle != null) {
            tool(tools, "Fehler üben", () -> PuzzleScreen.show(activity, Collections.singletonList(puzzle), this::newBadges));
        }
        if (recap.worst != null) tool(tools, "Alle Fehler", () -> ExplainScreen.show(activity, game, 0));
        tool(tools, "Vorlesen", () -> CoachVoice.read(getContext(), recap.spoken()));
    }

    /** The costliest mistake as a puzzle, whatever the settings leave out of the big list. */
    private Puzzle puzzle() {
        if (recap.worst == null) return null;
        PatternMiner.Options options = new PatternMiner.Options();
        options.inaccuracyPuzzles = true;
        Puzzle worst = null;
        for (Puzzle puzzle : PatternMiner.mine(Collections.singletonList(recap.game), CoachSettings.username(), options).puzzles) {
            if (worst == null || puzzle.loss > worst.loss) worst = puzzle;
        }
        return worst;
    }

    private void newBadges() {
        Activity owner = activity;
        new Thread(() -> {
            try {
                List<CoachGame> games = CoachBridge.allGames(owner);
                BadgesScreen.announce(games);
                LearnScreen.announce(games, CoachSettings.username());
            } catch (Throwable t) {
                app.noam.extension.chesscom.Utils.logError("The badges could not be counted", t);
            }
        }, "coach-badges").start();
    }

    @Override
    protected void onDismissed() {
        CoachVoice.stop();
    }
}
