package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.BoardUtil;

/** "Is everything protected?": tap every piece of yours that nothing protects, in positions from your games. */
final class LooseScreen extends CoachUi {
    private static final int GOOD = 0xFF81B64C, BAD = 0xFFFA6A5E, PICKED = 0xFFF7C631, ROUND = 5;

    private final List<Loose.Task> tasks;
    private final Set<Integer> picked = new HashSet<>();
    private BoardView board;
    private TextView task, verdict, explanation, next;
    private int index, right;
    private boolean checked;

    private LooseScreen(Activity activity, List<Loose.Task> tasks) {
        super(activity);
        this.tasks = tasks;
    }

    static void show(Activity activity, List<CoachGame> games, String user) {
        List<Loose.Task> tasks = Loose.of(games, user, ROUND, new Random());
        if (tasks.isEmpty()) {
            Utils.toast("Dafür braucht der Coach erst analysierte Partien.");
            return;
        }
        new LooseScreen(activity, tasks).build();
    }

    private void build() {
        LinearLayout root = page("");
        task = line(17, TEXT, false);
        board = addBoard();
        verdict = line(18, TEXT, true);
        explanation = line(16, TEXT, false);
        next = button("Prüfen", true, this::next);
        addButton(next);
        note("Gedeckt heißt: Eine eigene Figur könnte dort zurückschlagen. Bauern und König zählen hier nicht.");
        load();
        showFullScreen(root);
    }

    private void load() {
        Loose.Task now = tasks.get(index);
        title("Ist alles gedeckt? " + (index + 1) + "/" + tasks.size());
        task.setText("Du bist " + (now.white ? "Weiß" : "Schwarz") + ". Tipp alle deine Figuren an, die ungedeckt sind.");
        checked = false;
        picked.clear();
        verdict.setTextColor(TEXT);
        verdict.setText("Noch keine angetippt");
        explanation.setText(now.opponent == null ? "" : "Aus deiner Partie gegen " + now.opponent);
        next.setText("Prüfen");
        board.show(now.fen, now.white, null);
        board.tappable(this::tapped);
    }

    private void tapped(int square) {
        Loose.Task now = tasks.get(index);
        char[] position = BoardUtil.parseBoard(now.fen);
        char piece = Character.toLowerCase(position[square]);
        if (!Loose.yours(position, square, now.white) || piece == 'k' || piece == 'p') return;
        if (!picked.remove(square)) picked.add(square);
        board.mark(square, picked.contains(square) ? PICKED : 0);
        verdict.setText(picked.isEmpty() ? "Noch keine angetippt" : picked.size() + " angetippt");
    }

    private void next() {
        if (checked) {
            if (++index < tasks.size()) {
                load();
                return;
            }
            Utils.toast(right + " von " + tasks.size() + " ganz richtig");
            dismiss();
            return;
        }
        checked = true;
        Loose.Task now = tasks.get(index);
        char[] position = BoardUtil.parseBoard(now.fen);
        List<String> missed = new ArrayList<>(), wrong = new ArrayList<>();
        for (int s : now.squares) {
            board.mark(s, picked.contains(s) ? GOOD : BAD);
            if (!picked.contains(s)) missed.add(Loose.name(position, s));
        }
        for (int s : picked) {
            if (now.squares.contains(s)) continue;
            board.mark(s, 0);
            wrong.add(Loose.name(position, s));
        }
        board.tappable(null);
        boolean all = missed.isEmpty() && wrong.isEmpty();
        if (all) right++;
        verdict.setTextColor(all ? GOOD : BAD);
        verdict.setText(all ? "Richtig, alle gefunden!" : missed.isEmpty() ? "Doch gedeckt: " + String.join(", ", wrong)
            : "Übersehen: " + String.join(", ", missed));
        explanation.setText((!missed.isEmpty() && !wrong.isEmpty() ? "Doch gedeckt: " + String.join(", ", wrong) + ".\n" : "")
            + Loose.danger(now));
        next.setText(index + 1 < tasks.size() ? "Weiter" : "Fertig");
    }
}
