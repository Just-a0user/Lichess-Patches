package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.widget.LinearLayout;

import java.util.Collections;
import java.util.List;

import app.noam.extension.chesscom.Utils;

/** Looking back at the people you have played more than once; never during a game. */
final class RivalScreen extends CoachUi {
    private static final int LIMIT = 30, SHOWN = 15;

    private RivalScreen(Activity activity) {
        super(activity);
    }

    static void show(Activity activity, List<CoachGame> games, String user) {
        RivalScreen screen = new RivalScreen(activity);
        LinearLayout root = screen.page("Gegner-Rückblick");
        List<Rivals.Rival> rivals = Rivals.of(games, user);
        if (rivals.isEmpty()) {
            screen.empty("person", "Noch kein Gegner zweimal", "Sobald du gegen jemanden zum zweiten Mal gespielt hast, siehst du hier, "
                + "wie es zwischen euch lief und woran es lag.");
        } else {
            LinearLayout card = screen.card();
            for (Rivals.Rival rival : rivals.subList(0, Math.min(LIMIT, rivals.size()))) {
                if (card.getChildCount() > 0) screen.divider(card);
                screen.row(card, rival.name, rival.results(), () -> one(activity, rival, user));
            }
            screen.note("Nur Partien, die der Coach analysiert hat.");
        }
        screen.showFullScreen(root);
    }

    private static void one(Activity activity, Rivals.Rival rival, String user) {
        RivalScreen screen = new RivalScreen(activity);
        LinearLayout root = screen.page("Gegen " + rival.name);
        screen.row(screen.card(), rival.results(), rival.advice(), null);
        if (rival.worst() != null) {
            screen.addButton(screen.button("Diese Fehler üben", true, () -> {
                List<Puzzle> puzzles = Rivals.puzzles(rival, user);
                if (puzzles.isEmpty()) Utils.toast("Zu diesen Fehlern gibt es keine Puzzles.");
                else PuzzleScreen.show(activity, puzzles.subList(0, Math.min(CoachSettings.puzzleCount(), puzzles.size())), () -> { });
            }));
        }
        if (rival.mistakes.size() > 1) {
            screen.header("Deine Fehler");
            LinearLayout card = screen.card();
            List<Family> families = new java.util.ArrayList<>(rival.mistakes.keySet());
            Collections.sort(families, (a, b) -> Integer.compare(rival.mistakes.get(b), rival.mistakes.get(a)));
            for (Family family : families) {
                if (card.getChildCount() > 0) screen.divider(card);
                screen.row(card, family.label, rival.mistakes.get(family) + "×", null);
            }
        }
        screen.header("Eure Partien", rival.games.size());
        LinearLayout list = screen.card();
        for (CoachGame game : rival.games.subList(0, Math.min(SHOWN, rival.games.size()))) {
            Recap recap = Recap.of(game, user);
            if (recap == null) continue;
            if (list.getChildCount() > 0) screen.divider(list);
            screen.row(list, recap.result, (game.date == null ? "" : Texts.date(game.date) + " · ") + (recap.white ? "Weiß" : "Schwarz"),
                () -> RecapScreen.show(activity, game));
        }
        screen.showFullScreen(root);
    }
}
