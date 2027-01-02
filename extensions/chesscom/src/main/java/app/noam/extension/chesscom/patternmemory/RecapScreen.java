package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.List;
import java.util.Locale;

import app.noam.extension.chesscom.gamereview.CoachBridge;

/** One finished game at a glance, with what to do about it. */
final class RecapScreen extends CoachUi {
    private Recap recap;
    private final List<CoachGame> list = new ArrayList<>();
    private Runnable closed;
    /** The learning plan with all your games, once it is worked out. */
    private LearnPlan plan;
    private boolean more;

    private RecapScreen(Activity activity, Recap recap) {
        super(activity);
        this.recap = recap;
    }

    /** The recap, or for a game between others its mistakes. */
    static void show(Activity activity, CoachGame game) {
        show(activity, game, Collections.singletonList(game), null);
    }

    /** @param list the games to step through from here, the newest first */
    static void show(Activity activity, CoachGame game, List<CoachGame> list, Runnable closed) {
        if (activity == null) return;
        Recap recap = Recap.of(game, CoachSettings.username());
        if (recap == null) {
            ExplainScreen.show(activity, game, 0);
            return;
        }
        RecapScreen screen = new RecapScreen(activity, recap);
        screen.closed = closed;
        for (CoachGame other : list) if (other == game || Recap.of(other, CoachSettings.username()) != null) screen.list.add(other);
        LinearLayout root = screen.page("Dein Fazit");
        screen.fill();
        screen.showFullScreen(root);
        screen.newBadges();
    }

    private void fill() {
        column.removeAllViews();
        CoachGame game = recap.game;
        row(card(), recap.result + " gegen " + recap.opponent, Texts.date(game.date)
            + (Float.isNaN(recap.accuracy) ? "" : String.format(Locale.GERMAN, "%s%.0f %% Genauigkeit",
                game.date == null ? "" : " · ", recap.accuracy)), null);

        LinearLayout points = card();
        row(points, "Das war gut", recap.good, null);
        divider(points);
        row(points, "Dein teuerster Fehler", recap.mistake(), recap.worst == null ? null
            : () -> ExplainScreen.show(activity, game, recap.worst.index));
        for (Marks.Found one : Marks.of(Collections.singletonList(game), CoachSettings.username(), null)) {
            divider(points);
            row(points, Marks.name(one.ply.mark) + " " + Marks.sign(one.ply.mark), "Zug " + (one.ply.index / 2 + 1) + ": "
                + Texts.move(one.ply.fenBefore, one.ply.uci), () -> ExplainScreen.showMove(activity, game, one.ply.index));
        }
        divider(points);
        row(points, "Nimm das mit", recap.lesson, null);
        LearnPlan.Step step = plan == null ? null : plan.current();
        if (step != null) {
            divider(points);
            row(points, "Lernplan: " + step.stage.title, step.after(game, recap.white), null);
        }
        divider(points);
        String key = CoachGame.key(game), note = CoachSettings.notes().get(key);
        row(points, "Deine Notiz", note == null ? "Tippe hier, um dir etwas zu merken" : note, () -> KeptScreen.note(this,
            "Notiz zur Partie", note == null ? "" : note, text -> {
                CoachSettings.setNote(key, text);
                fill();
            }));

        Puzzle puzzle = puzzle();
        if (puzzle != null) {
            addButton(button("Fehler üben", true, () -> PuzzleScreen.show(activity, Collections.singletonList(puzzle), this::newBadges)));
        }
        addButton(button("Film ansehen", puzzle == null, () -> FilmScreen.show(activity, game, this::newBadges)));
        LinearLayout all = card();
        row(all, more ? "Weniger anzeigen" : "Mehr", more ? null : "Züge raten, weiterspielen, vorlesen, teilen", () -> {
            more = !more;
            fill();
        });
        if (more) {
            int moments = Recap.questions(game, recap.white).size();
            if (moments > 0) {
                divider(all);
                row(all, "question", "Rate den Zug", moments == 1 ? "Eine wichtige Stelle" : moments + " wichtige Stellen",
                    () -> GuessScreen.show(activity, game, this::newBadges));
            }
            CoachPly turning = Replays.turning(game, recap.white);
            if (turning != null) {
                divider(all);
                row(all, "history", "Ab dem Fehler weiterspielen", "Gegen Stockfish, diesmal besser",
                    () -> PlayOnScreen.show(activity, Replays.from(game, turning, recap.white)));
            }
            if (recap.worst != null) {
                divider(all);
                row(all, "eye", "Alle Fehler erklärt", "Einer nach dem anderen", () -> ExplainScreen.show(activity, game, 0));
            }
            divider(all);
            row(all, "voice", "Vorlesen", "Dein Fazit zum Anhören", () -> CoachVoice.read(getContext(), recap.spoken()));
            divider(all);
            row(all, "save", "Teilen", "Die Partie oder ihre Züge weitergeben", () -> Sharing.show(activity, recap.result + " gegen " + recap.opponent, null, game));
        }
        LinearLayout steps = tools();
        int at = list.indexOf(game);
        // The list has the newest game first.
        if (at + 1 < list.size()) tool(steps, "‹ Ältere", () -> open(list.get(at + 1)));
        if (at > 0) tool(steps, "Neuere ›", () -> open(list.get(at - 1)));
    }

    private void open(CoachGame game) {
        CoachVoice.stop();
        recap = Recap.of(game, CoachSettings.username());
        fill();
    }

    /** The costliest mistake as a puzzle, whatever the settings leave out of the big list. */
    private Puzzle puzzle() {
        if (recap.worst == null) return null;
        PatternMiner.Options options = new PatternMiner.Options();
        options.inaccuracyPuzzles = true;
        options.level = Choice.HARD;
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
                LearnPlan now = LearnPlan.of(games, CoachSettings.username(), CoachSettings.stagesPassed());
                owner.runOnUiThread(() -> {
                    boolean first = plan == null;
                    plan = now;
                    if (first && isShowing()) fill();
                });
            } catch (Throwable t) {
                app.noam.extension.chesscom.Utils.logError("The badges could not be counted", t);
            }
        }, "coach-badges").start();
    }

    @Override
    protected void onDismissed() {
        CoachVoice.stop();
        Runnable run = closed;
        closed = null;
        if (run != null) run.run();
    }
}
