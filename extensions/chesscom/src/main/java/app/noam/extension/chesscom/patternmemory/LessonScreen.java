package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** {@link Lessons} on the board: watch one, finish one, find one alone. */
final class LessonScreen extends CoachUi {
    private static final int GOOD = 0xFF81B64C, BAD = 0xFFFA6A5E;
    private static final long REPLY_MS = 900;
    private static final String[] KIND = {"Schau zu", "Der letzte Zug ist deiner", "Jetzt du allein"};

    private final LearnPlan.Stage stage;
    private final List<Lessons.Example> examples;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable closed;
    private BoardView board;
    private TextView kind, words, verdict, hint, next;
    private MoveCheck check;
    /** The example, and the step that comes next in it. */
    private int index, step;
    private String fen;
    private int misses;

    private LessonScreen(Activity activity, LearnPlan.Stage stage, Runnable closed) {
        super(activity);
        this.stage = stage;
        this.closed = closed;
        examples = Lessons.of(stage);
    }

    static void show(Activity activity, LearnPlan.Stage stage, Runnable closed) {
        LessonScreen screen = new LessonScreen(activity, stage, closed);
        LinearLayout root = screen.page(stage.title);
        screen.build();
        screen.showFullScreen(root);
    }

    /** The lessons to choose from, in the order of the learning plan. */
    static void list(Activity activity, Runnable closed) {
        new LessonList(activity, closed).open();
    }

    private static final class LessonList extends CoachUi {
        private Runnable closed;

        LessonList(Activity activity, Runnable closed) {
            super(activity);
            this.closed = closed;
        }

        void open() {
            LinearLayout root = page("Lektionen");
            fill();
            showFullScreen(root);
        }

        void fill() {
            column.removeAllViews();
            java.util.Set<String> done = CoachSettings.lessons();
            LinearLayout card = card();
            for (LearnPlan.Stage stage : LearnPlan.Stage.values()) {
                if (stage.ordinal() > 0) divider(card);
                row(card, done.contains(stage.name()) ? "done" : "book", stage.title, done.contains(stage.name())
                    ? "Gemacht · noch mal ansehen" : "3 Beispiele, etwa 2 Minuten", () -> LessonScreen.show(activity, stage, this::fill));
            }
            note("Das erste Beispiel zeigt dir der Coach. Beim zweiten machst du den letzten Zug, das dritte löst du allein.");
        }

        @Override
        protected void onDismissed() {
            Runnable run = closed;
            closed = null;
            if (run != null) run.run();
        }
    }

    private void build() {
        check = new MoveCheck(activity);
        kind = line(17, TEXT, true);
        words = line(16, TEXT, false);
        board = addBoard();
        verdict = line(16, TEXT, false);
        LinearLayout tools = tools();
        tool(tools, "Vorlesen", () -> CoachVoice.read(getContext(), said()));
        hint = tool(tools, "Tipp", this::hint);
        tool(tools, "Drehen", board::flip);
        next = button("Weiter", true, this::next);
        addButton(next);
        load();
    }

    private Lessons.Example example() {
        return examples.get(index);
    }

    private String said() {
        return CoachSpeech.spoken(verdict.length() == 0 ? words.getText().toString() : verdict.getText().toString());
    }

    private void load() {
        step = 0;
        fen = example().fen;
        kind.setText("Beispiel " + (index + 1) + " von " + examples.size() + ": " + KIND[index]);
        words.setText(example().ask);
        verdict.setText("");
        board.show(fen, example().white(), null);
        turn();
        speak();
    }

    private void speak() {
        if (CoachSettings.voice()) CoachVoice.say(getContext(), said());
    }

    private boolean over() {
        return step >= example().steps.size();
    }

    /** Sets the page up for the step that comes next. */
    private void turn() {
        boolean yours = !over() && example().asks(step);
        misses = 0;
        hint.setEnabled(yours);
        hint.setAlpha(yours ? 1f : 0.4f);
        next.setEnabled(true);
        next.setText(over() ? index + 1 < examples.size() ? "Nächstes Beispiel" : "Fertig" : yours ? "Zeig es mir" : "Weiter");
        if (yours) allowMoves();
    }

    private void allowMoves() {
        String last = step == 0 ? null : example().steps.get(step - 1).uci;
        board.show(fen, example().white(), uci -> promote(board, uci, this::answer));
        if (last != null) board.lastMove(last);
    }

    private void next() {
        if (!over()) {
            boolean yours = example().asks(step);
            play(yours ? "Das war der Zug: " : "");
            return;
        }
        CoachVoice.stop();
        if (++index < examples.size()) {
            load();
            return;
        }
        index--;
        CoachSettings.addLesson(stage.name());
        dismiss();
    }

    private void hint() {
        if (over() || !example().asks(step)) return;
        allowMoves();
        board.hint(example().steps.get(step).uci);
        verdict.setTextColor(TEXT);
        verdict.setText("Diese Figur zieht.");
    }

    /** Plays the step on the board with its text, and the opponent's answer in an example you solve. */
    private void play(String before) {
        Lessons.Step now = example().steps.get(step);
        boolean asked = example().asks(step);
        String text = Texts.upper(Texts.move(fen, now.uci)) + ". " + now.text;
        next.setEnabled(false);
        hint.setEnabled(false);
        board.position(fen);
        fen = Repertoire.after(fen, now.uci);
        step++;
        verdict.setTextColor(before.startsWith("Richtig") ? GOOD : TEXT);
        verdict.setText(before + text);
        board.play(now.uci, () -> {
            if (!isShowing()) return;
            board.lastMove(now.uci);
            board.arrow(now.uci, step % 2 == 1 ? BoardView.GREEN : BoardView.BLUE);
            // Where you play yourself the opponent answers alone.
            if (asked && !over()) handler.postDelayed(this::reply, REPLY_MS);
            else turn();
        });
        speak();
    }

    private void reply() {
        Lessons.Step now = example().steps.get(step);
        board.position(fen);
        fen = Repertoire.after(fen, now.uci);
        step++;
        verdict.append("\n" + Texts.upper(Texts.move(board.fen(), now.uci)) + ". " + now.text);
        board.play(now.uci, () -> {
            if (isShowing()) turn();
        });
    }

    private void answer(String uci) {
        if (over() || !example().asks(step)) return;
        Lessons.Step now = example().steps.get(step);
        if (now.uci.equals(uci)) {
            play("Richtig! ");
            return;
        }
        if (now.right(uci)) {
            also(uci);
            return;
        }
        int asked = step, at = index;
        verdict.setTextColor(TEXT);
        verdict.setText("Der Coach prüft deinen Zug …");
        next.setEnabled(false);
        String before = fen;
        board.position(before);
        board.play(uci, null);
        check.ask(before, uci, seen -> {
            if (!isShowing() || asked != step || at != index) return;
            if (seen != null && !seen.isMistake()) also(uci);
            else wrong(uci, seen);
        });
    }

    /** Another good move: said so, and the example goes on with its own. */
    private void also(String uci) {
        boolean same = example().steps.get(step).right(uci);
        play("Richtig! " + Texts.upper(Texts.move(fen, uci)) + (same ? " ist genauso gut" : " geht auch") + ". Der Coach spielt hier: ");
    }

    private void wrong(String uci, CoachPly seen) {
        misses++;
        String why = seen == null ? "" : " " + MoveCheck.answer(seen);
        allowMoves();
        board.arrow(uci, BoardView.RED);
        if (misses > 1) board.hint(example().steps.get(step).uci);
        next.setEnabled(true);
        verdict.setTextColor(BAD);
        verdict.setText((Texts.upper(Texts.move(fen, uci)) + " ist es nicht." + why).trim() + " Versuch es noch mal.");
        speak();
    }

    @Override
    protected void onDismissed() {
        handler.removeCallbacksAndMessages(null);
        CoachVoice.stop();
        check.close();
        Runnable run = closed;
        closed = null;
        if (run != null) run.run();
    }
}
