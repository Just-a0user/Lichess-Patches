package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import app.noam.extension.chesscom.gamereview.CoachBridge;

/** Every analysed game with its accuracy, newest first; a tap goes through its mistakes. */
final class GamesScreen extends CoachUi {
    private static final int PAGE = 40;

    private final List<CoachGame> games;
    private int shown = PAGE;

    private GamesScreen(Activity activity, List<CoachGame> games) {
        super(activity);
        this.games = games;
    }

    static void show(Activity activity, List<CoachGame> all) {
        List<CoachGame> games = new ArrayList<>(all);
        Collections.sort(games, (a, b) -> number(b).compareTo(number(a)));
        GamesScreen screen = new GamesScreen(activity, games);
        LinearLayout root = screen.page("Deine Partien");
        screen.fill();
        screen.showFullScreen(root);
    }

    /** Dates sort as text ("2026.12.20"); within a day the higher game number is the newer one. */
    private static String number(CoachGame game) {
        String link = CoachGame.key(game.link, "");
        String id = link.substring(link.indexOf('/') + 1);
        StringBuilder key = new StringBuilder(game.date == null ? "" : game.date).append('|');
        for (int i = id.length(); i < 20; i++) key.append('0');
        return key.append(id).toString();
    }

    private void fill() {
        column.removeAllViews();
        header("Partien", games.size());
        LinearLayout list = card();
        for (int i = 0; i < Math.min(shown, games.size()); i++) {
            if (i > 0) divider(list);
            add(list, games.get(i));
        }
        if (games.size() > shown) {
            addButton(button("Mehr anzeigen", false, () -> {
                shown += PAGE;
                fill();
            }));
        }
        note("Die Genauigkeit kommt von Stockfish auf deinem Handy oder Computer. Hat Chess.com die Partie selbst "
            + "analysiert, steht der Wert von Chess.com da.");
    }

    private void add(LinearLayout into, CoachGame game) {
        Boolean side = Explained.side(game);
        String title = side == null ? game.white + " gegen " + game.black : side ? game.black : game.white;
        int mistakes = Explained.mistakes(game).size();
        String detail = result(game, side) + (game.date == null ? "" : " · " + game.date)
            + " · " + (mistakes == 1 ? "1 Fehler" : mistakes + " Fehler");
        LinearLayout row = row(into, title, detail, () -> ExplainScreen.show(activity, game, 0));

        float[] local = game.chesscomReviewed() ? new float[]{game.chesscomWhite, game.chesscomBlack} : CoachBridge.accuracy(game);
        if (local == null) return;
        LinearLayout value = new LinearLayout(getContext());
        value.setOrientation(LinearLayout.VERTICAL);
        value.setGravity(Gravity.END);
        TextView number = text(side == null ? percent(local[0]) + " / " + percent(local[1]) : percent(local[side ? 0 : 1]), 17, TEXT);
        number.setTypeface(Typeface.DEFAULT_BOLD);
        number.setGravity(Gravity.END);
        value.addView(number);
        TextView source = text(game.chesscomReviewed() ? "Chess.com" : "Stockfish", 11.5f, SOFT);
        source.setGravity(Gravity.END);
        value.addView(source);
        // Before the chevron, which the row adds last.
        row.addView(value, row.getChildCount() - 1);
    }

    private static String percent(float value) {
        return value == Math.round(value) ? String.valueOf(Math.round(value)) : String.format(Locale.GERMAN, "%.1f", value);
    }

    private static String result(CoachGame game, Boolean side) {
        if (game.result == null) return "Beendet";
        if (game.result.startsWith("1/2")) return "Remis";
        if (side == null) return game.result;
        return game.result.startsWith("1") == side ? "Sieg" : "Niederlage";
    }
}
