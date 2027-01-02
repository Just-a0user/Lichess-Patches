package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachAnalyzer;
import app.noam.extension.chesscom.gamereview.Highlights;

/** Every Brilliant, Great and Tricky move you played, newest game first; a tap shows it on the board. */
final class SpecialScreen extends CoachUi {
    private static final int PAGE = 40, REDRAW_EVERY = 5;
    private static final String[] KINDS = {null, Marks.BRILLIANT, Marks.GREAT, Marks.TRICKY};
    private static final String[] NAMES = {"Alle", "!! Brillant", "! Großartig", "!? Trickreich"};

    private final List<CoachGame> games;
    private int kind, shown = PAGE;
    private TextView progress;
    private volatile boolean closed;
    /** How many games are left to look through, and whether that goes on right now. */
    private int left;
    private boolean searching;

    private SpecialScreen(Activity activity, List<CoachGame> games) {
        super(activity);
        this.games = games;
    }

    static void show(Activity activity, List<CoachGame> all) {
        List<CoachGame> games = new ArrayList<>(all);
        Collections.sort(games, (a, b) -> Badges.order(b).compareTo(Badges.order(a)));
        SpecialScreen screen = new SpecialScreen(activity, games);
        LinearLayout root = screen.page("Besondere Züge");
        Marks.apply(activity, games);
        screen.left = Highlights.waiting(activity, games).size();
        screen.searching = screen.left > 0 && CoachAnalyzer.engineAvailable() && !Overnight.isRunning() && !CoachAnalyzer.busy();
        screen.fill();
        screen.showFullScreen(root);
        if (screen.searching) screen.search();
    }

    @Override
    protected void onDismissed() {
        closed = true;
    }

    private void fill() {
        column.removeAllViews();
        LinearLayout kinds = Chips.row(this);
        for (int i = 0; i < KINDS.length; i++) {
            int picked = i;
            Chips.add(this, kinds, NAMES[i], kind == i, () -> {
                kind = picked;
                shown = PAGE;
                fill();
            });
        }
        progress = null;
        if (left > 0) {
            progress = text(waiting(), 14, SOFT);
            progress.setPadding(dp(16), dp(12), dp(16), dp(12));
            card().addView(progress);
        }
        List<Marks.Found> found = Marks.of(games, CoachSettings.username(), KINDS[kind]);
        header(kind == 0 ? "Deine besonderen Züge" : Marks.name(KINDS[kind]), found.size());
        if (found.isEmpty()) {
            row(card(), left > 0 ? "Noch keiner gefunden" : "Keiner dabei", "Brillant ist ein gutes Opfer, großartig der einzige gute Zug, "
                + "trickreich ein Zug, auf den es nur eine gute Antwort gibt.", null);
            return;
        }
        LinearLayout list = card();
        for (int i = 0; i < Math.min(shown, found.size()); i++) {
            if (i > 0) divider(list);
            add(list, found.get(i));
        }
        if (found.size() > shown) {
            addButton(button("Mehr anzeigen", false, () -> {
                shown += PAGE;
                fill();
            }));
        }
        note("Gefunden von Stockfish. Chess.com entscheidet manchmal anders, seine genaue Regel ist nicht bekannt.");
    }

    private void add(LinearLayout into, Marks.Found one) {
        Boolean side = Explained.side(one.game);
        String players = side == null ? one.game.white + " gegen " + one.game.black : "Gegen " + (side ? one.game.black : one.game.white);
        LinearLayout row = row(into, Texts.upper(Texts.move(one.ply.fenBefore, one.ply.uci)), Marks.name(one.ply.mark) + " · Zug "
            + (one.ply.index / 2 + 1) + " · " + players + (one.game.date == null ? "" : " · " + Texts.date(one.game.date)),
            () -> ExplainScreen.showMove(activity, one.game, one.ply.index));
        TextView sign = text(Marks.sign(one.ply.mark), 20, Marks.color(one.ply.mark));
        sign.setTypeface(Typeface.DEFAULT_BOLD);
        // Before the chevron, which the row adds last.
        row.addView(sign, row.getChildCount() - 1);
    }

    private String waiting() {
        String games = left == 1 ? "1 Partie" : left + " Partien";
        return searching ? "Suche in " + games + " weiter. Du kannst die Liste schon ansehen."
            : "In " + games + " ist noch nicht gesucht. Öffne die Liste noch mal, wenn keine Analyse läuft.";
    }

    private void search() {
        int all = left;
        new Thread(() -> {
            try {
                Highlights.find(activity.getApplicationContext(), games, false, new Highlights.Control() {
                    @Override
                    public void progress(int done, int count) {
                        activity.runOnUiThread(() -> found(all - done, done % REDRAW_EVERY == 0 || done == count));
                    }

                    @Override
                    public boolean cancelled() {
                        return closed || CoachAnalyzer.busy() || Overnight.isRunning();
                    }
                });
            } catch (Throwable t) {
                Utils.logError("The special moves were not found", t);
            }
            activity.runOnUiThread(() -> {
                searching = false;
                found(left, true);
            });
        }, "coach-special").start();
    }

    private void found(int left, boolean redraw) {
        if (closed) return;
        this.left = left;
        if (redraw) {
            int before = Marks.of(games, CoachSettings.username(), KINDS[kind]).size();
            Marks.apply(activity, games);
            // The list only moves when there is something new in it.
            if (left == 0 || !searching || Marks.of(games, CoachSettings.username(), KINDS[kind]).size() != before) {
                fill();
                return;
            }
        }
        if (progress != null) progress.setText(waiting());
    }
}
