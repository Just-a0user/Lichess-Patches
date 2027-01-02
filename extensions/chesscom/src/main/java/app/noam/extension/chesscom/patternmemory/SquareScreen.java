package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;
import java.util.Random;

import app.noam.extension.chesscom.gamereview.BoardUtil;

/** "F sechs": hear a square and tap it, so that you can follow the coach by ear. */
final class SquareScreen extends CoachUi {
    private static final String EMPTY = "8/8/8/8/8/8/8/8 w - - 0 1";
    private static final long NEXT_MS = 350;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SquareDrill drill;
    private BoardView board;
    private TextView name, info, start, listen, again;
    private boolean white = true;
    /** A square is asked for right now. */
    private boolean open;
    private int square;

    private SquareScreen(Activity activity) {
        super(activity);
    }

    static void show(Activity activity) {
        SquareScreen screen = new SquareScreen(activity);
        LinearLayout root = screen.page("Felder finden");
        screen.build();
        screen.showFullScreen(root);
    }

    private void build() {
        name = line(34, TEXT, true);
        name.setGravity(Gravity.CENTER);
        board = addBoard();
        board.plain();
        info = line(16, TEXT, false);
        LinearLayout tools = tools();
        again = tool(tools, "Feld wiederholen", () -> {
            if (open) say();
        });
        listen = tool(tools, "", () -> {
            CoachSettings.setOnlyListen(!CoachSettings.onlyListen());
            label();
        });
        tool(tools, "Drehen", () -> {
            white = !white;
            board.flip();
        });
        start = button("Los", true, this::start);
        addButton(start);
        empty();
        label();
        float best = CoachSettings.squaresBest();
        info.setText("Der Coach nennt " + SquareDrill.ROUND + " Felder, du tippst sie an." + (best <= 0 ? ""
            : String.format(Locale.GERMAN, " Dein Rekord: %.1f Sekunden pro Feld.", best)));
        name.setText("Bereit?");
    }

    private void empty() {
        board.show(EMPTY, white, null);
        board.tappable(this::tapped);
    }

    private void label() {
        listen.setText(CoachSettings.onlyListen() ? "Feld anzeigen" : "Feld verstecken");
        again.setVisibility(open ? android.view.View.VISIBLE : android.view.View.GONE);
        if (open) name.setText(CoachSettings.onlyListen() ? "?" : BoardUtil.squareName(square));
    }

    private void start() {
        handler.removeCallbacksAndMessages(null);
        drill = new SquareDrill(new Random());
        start.setText("Neu starten");
        next();
    }

    private void next() {
        empty();
        square = drill.next(SystemClock.elapsedRealtime());
        open = square >= 0;
        if (!open) {
            label();
            finish();
            return;
        }
        label();
        info.setText("Feld " + drill.number() + " von " + SquareDrill.ROUND);
        say();
    }

    private void say() {
        // With the words hidden there is nothing without the voice, whatever is set for the rest of the coach.
        if (CoachSettings.voice() || CoachSettings.onlyListen()) {
            CoachVoice.say(getContext(), CoachSpeech.squares(BoardUtil.squareName(square)));
        }
    }

    private void tapped(int at) {
        if (!open) return;
        if (!drill.tap(at, SystemClock.elapsedRealtime())) {
            board.mark(at, BoardView.RED);
            info.setText("Das ist " + BoardUtil.squareName(at) + ". Such weiter.");
            return;
        }
        open = false;
        board.mark(at, BoardView.GREEN);
        handler.postDelayed(this::next, NEXT_MS);
    }

    private void finish() {
        boolean record = drill.beats(CoachSettings.squaresBest());
        if (record) CoachSettings.setSquaresBest(drill.seconds());
        name.setText(record ? "Neuer Rekord!" : "Geschafft");
        info.setText(drill.result() + ".");
        start.setText("Noch eine Runde");
    }

    @Override
    protected void onDismissed() {
        handler.removeCallbacksAndMessages(null);
        CoachVoice.stop();
    }
}
