package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import app.noam.extension.chesscom.gamereview.CoachBridge;

/** Every analysed game with its accuracy, newest first; a tap opens its recap. */
final class GamesScreen extends CoachUi {
    private static final int PAGE = 40;

    private final List<CoachGame> games;
    private final List<Integer> times;
    private final GameFilter filter = CoachSettings.gameFilter();
    private Map<String, String> notes;
    private LinearLayout choices, results;
    private int shown = PAGE;

    private GamesScreen(Activity activity, List<CoachGame> games) {
        super(activity);
        this.games = games;
        times = GameFilter.times(games);
        // A time control chosen before may not be there any more, and then could not be taken back.
        if (!times.contains(filter.time)) filter.time = 0;
    }

    static void show(Activity activity, List<CoachGame> all) {
        List<CoachGame> games = new ArrayList<>(all);
        Collections.sort(games, (a, b) -> Badges.order(b).compareTo(Badges.order(a)));
        GamesScreen screen = new GamesScreen(activity, games);
        LinearLayout root = screen.page("Deine Partien");
        screen.build();
        screen.showFullScreen(root);
    }

    /** The search and the choices stay while the list under them changes, or typing would lose its place. */
    private void build() {
        // The page takes the first focus, or the search would open the keyboard.
        column.setFocusableInTouchMode(true);
        LinearLayout box = card();
        EditText search = new EditText(getContext());
        search.setHint("Gegner, Eröffnung oder Notiz suchen");
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setTextColor(TEXT);
        search.setHintTextColor(SOFT);
        search.setBackground(null);
        search.setPadding(dp(16), dp(14), dp(16), dp(14));
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                filter.words = text.toString();
                shown = PAGE;
                fill();
            }
        });
        box.addView(search);
        choices = part();
        results = part();
        choices();
        fill();
    }

    /** A place in the page that is filled again on its own. */
    private LinearLayout part() {
        LinearLayout part = new LinearLayout(getContext());
        part.setOrientation(LinearLayout.VERTICAL);
        column.addView(part, wide());
        return part;
    }

    private void into(LinearLayout part, Runnable fill) {
        LinearLayout page = column;
        part.removeAllViews();
        column = part;
        fill.run();
        column = page;
    }

    private void choices() {
        into(choices, () -> {
            LinearLayout row = Chips.row(this);
            String[] results = {"Alle", "Siege", "Niederlagen", "Remis"};
            for (int i = 0; i < results.length; i++) {
                int result = i;
                Chips.add(this, row, results[i], filter.result == i, () -> pick(() -> filter.result = result));
            }
            LinearLayout more = Chips.row(this);
            String[] colours = {"", "Weiß", "Schwarz"};
            for (int i = GameFilter.WHITE; i <= GameFilter.BLACK; i++) {
                int colour = i;
                Chips.add(this, more, colours[i], filter.colour == i,
                    () -> pick(() -> filter.colour = filter.colour == colour ? GameFilter.ALL : colour));
            }
            Chips.add(this, more, "Mit Patzer", filter.blunders, () -> pick(() -> filter.blunders = !filter.blunders));
            for (int time : times) {
                Chips.add(this, more, GameFilter.time(time), filter.time == time,
                    () -> pick(() -> filter.time = filter.time == time ? 0 : time));
            }
        });
    }

    private void pick(Runnable change) {
        change.run();
        CoachSettings.setGameFilter(filter);
        shown = PAGE;
        choices();
        fill();
    }

    private void fill() {
        notes = CoachSettings.notes();
        List<CoachGame> found = filter.empty() ? games : filter.of(games, CoachSettings.username(), notes);
        into(results, () -> {
            header(filter.empty() ? "Partien" : "Gefunden", found.size());
            if (found.isEmpty()) {
                row(card(), "Keine Partie passt", "Nimm eine Auswahl weg oder such etwas anderes.", null);
                return;
            }
            LinearLayout list = card();
            for (int i = 0; i < Math.min(shown, found.size()); i++) {
                if (i > 0) divider(list);
                add(list, found.get(i), found);
            }
            if (found.size() > shown) {
                addButton(button("Mehr anzeigen", false, () -> {
                    shown += PAGE;
                    fill();
                }));
            }
            note("Die Genauigkeit kommt von Stockfish auf deinem Handy oder Computer. Hat Chess.com die Partie selbst "
                + "analysiert, steht der Wert von Chess.com da.");
        });
    }

    private void add(LinearLayout into, CoachGame game, List<CoachGame> found) {
        Boolean side = Explained.side(game);
        String title = side == null ? game.white + " gegen " + game.black : side ? game.black : game.white;
        int mistakes = Explained.mistakes(game).size();
        String detail = result(game, side) + (game.date == null ? "" : " · " + Texts.date(game.date))
            + " · " + (mistakes == 1 ? "1 Fehler" : mistakes + " Fehler")
            + (notes.containsKey(CoachGame.key(game)) ? " · Notiz" : "");
        LinearLayout row = row(into, title, detail, () -> RecapScreen.show(activity, game, found, this::fill));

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
        // Between two others the result is read from White's side.
        int result = GameFilter.result(game, side == null || side);
        if (result == GameFilter.ALL) return "Beendet";
        if (result == GameFilter.DRAWN) return "Remis";
        return side == null ? game.result : result == GameFilter.WON ? "Sieg" : "Niederlage";
    }
}
