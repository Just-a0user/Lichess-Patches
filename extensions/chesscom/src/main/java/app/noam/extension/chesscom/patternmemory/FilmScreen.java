package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import app.noam.extension.chesscom.Utils;

/** {@link Film} on the board: it plays and talks by itself and waits for your move where it mattered. */
final class FilmScreen extends CoachUi {
    private static final int GOOD = 0xFF81B64C, BAD = 0xFFFA6A5E;
    /** So much longer than expected a text may take, with loading the voice, before the film goes on without it. */
    private static final long PATIENCE_MS = 9_000;

    private final CoachGame game;
    private final boolean white;
    private final List<Film.Scene> scenes;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable closed;
    private BoardView board;
    private BoardStage stage;
    private Narrator narrator;
    private MoveCheck check;
    private TextView words, verdict, more, ask, pause, next;
    private int index, right, asked;
    /** What is still open in the scene that runs, and which run it is: late answers of older ones are dropped. */
    private boolean moving, talking, playing, waiting;
    private int run;
    private String tried;
    private boolean hit;

    private FilmScreen(Activity activity, CoachGame game, boolean white, Runnable closed) {
        super(activity);
        this.game = game;
        this.white = white;
        this.closed = closed;
        scenes = Film.of(game, white);
    }

    static void show(Activity activity, CoachGame game, Runnable closed) {
        Boolean white = PatternMiner.sideOf(game, CoachSettings.username());
        if (white == null || game.plies.isEmpty()) {
            Utils.toast("Den Film gibt es nur für deine eigenen Partien.");
            return;
        }
        FilmScreen screen = new FilmScreen(activity, game, white, closed);
        LinearLayout root = screen.page("");
        screen.build();
        screen.showFullScreen(root);
        screen.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        screen.scene(0);
    }

    private void build() {
        check = new MoveCheck(activity);
        BoardStage.know(game, game.plies.get(0).fenBefore);
        board = addBoard();
        board.show(game.plies.get(0).fenBefore, white, null);
        stage = new BoardStage(board, this::arrows);
        narrator = new Narrator(getContext(), stage);
        verdict = line(18, TEXT, true);
        words = line(17, TEXT, false);
        more = more();
        LinearLayout.LayoutParams params = wide();
        params.setMargins(dp(16), 0, dp(16), dp(8));
        column.addView(more, params);
        LinearLayout tools = tools();
        tool(tools, "Vorige Szene", () -> scene(Math.max(0, waiting ? index : index - 1)));
        pause = tool(tools, "Pause", this::pause);
        ask = tool(tools, "Warum nicht …?", () -> {
            narrator.stop();
            AskScreen.show(activity, scenes.get(index).stop.fenBefore, white);
        });
        next = button("", true, this::next);
        addButton(next);
    }

    private String fen(int ply) {
        if (ply < game.plies.size()) return game.plies.get(ply).fenBefore;
        CoachPly last = game.plies.get(game.plies.size() - 1);
        return Repertoire.after(last.fenBefore, last.uci);
    }

    /** The next move of the scene, for going on after a pause. */
    private int at;

    private void halt() {
        run++;
        playing = false;
        handler.removeCallbacksAndMessages(null);
        narrator.stop();
    }

    private void scene(int to) {
        halt();
        index = to;
        Film.Scene scene = scenes.get(index);
        waiting = false;
        playing = true;
        title("Film " + (index + 1) + " von " + scenes.size());
        verdict.setText("");
        more.setVisibility(View.GONE);
        ask.setVisibility(View.GONE);
        pause.setVisibility(View.VISIBLE);
        pause.setText("Pause");
        next.setEnabled(true);
        next.setText("Überspringen");
        words.setText(scene.text);
        board.position(fen(scene.from));
        if (scene.from > 0) board.lastMove(game.plies.get(scene.from - 1).uci);
        int mine = run;
        at = scene.from;
        moving = scene.from < scene.to;
        if (moving) handler.postDelayed(() -> move(mine, scene.from), 600);
        talk(mine, scene.text);
    }

    private void move(int mine, int ply) {
        if (mine != run) return;
        Film.Scene scene = scenes.get(index);
        String uci = game.plies.get(ply).uci;
        board.play(uci, null);
        board.lastMove(uci);
        at = ply + 1;
        long pace = Film.pace(scene, CoachSettings.voiceSpeed());
        if (ply + 1 < scene.to) {
            handler.postDelayed(() -> move(mine, ply + 1), pace);
        } else {
            handler.postDelayed(() -> {
                moving = false;
                end(mine);
            }, pace);
        }
    }

    private void talk(int mine, String text) {
        talking = true;
        long reading = Math.max(1_500, text.length() * 62L);
        Runnable quiet = () -> {
            if (mine != run) return;
            talking = false;
            end(mine);
        };
        if (!CoachSettings.voice()) {
            handler.postDelayed(quiet, reading);
            return;
        }
        handler.postDelayed(quiet, PATIENCE_MS + reading * 2);
        CoachVoice.say(getContext(), CoachSpeech.spoken(text), new CoachVoice.Following() {
            @Override
            public void sentence(int at) {
            }

            @Override
            public void over(boolean said) {
                if (mine != run) return;
                // A voice that failed leaves time to read.
                if (said) quiet.run(); else handler.postDelayed(quiet, reading);
            }
        });
    }

    /** The scene is over once the moves and the words are. */
    private void end(int mine) {
        if (mine != run || moving || talking) return;
        halt();
        Film.Scene scene = scenes.get(index);
        if (scene.stop != null) {
            question(scene.stop);
            return;
        }
        Practice.wentThrough(game);
        pause.setVisibility(View.GONE);
        verdict.setTextColor(TEXT);
        verdict.setText(asked == 0 ? "Ende" : "Ende: " + right + " von " + asked + " Zügen gefunden");
        next.setText("Fertig");
    }

    private void question(CoachPly ply) {
        halt();
        waiting = true;
        tried = null;
        board.show(ply.fenBefore, white, uci -> promote(board, uci, this::guess));
        if (ply.index > 0) board.lastMove(game.plies.get(ply.index - 1).uci);
        pause.setVisibility(View.GONE);
        verdict.setTextColor(TEXT);
        verdict.setText("Stopp! Was spielst du hier?");
        words.setText("Zug " + (ply.index / 2 + 1) + ". Manchmal reicht ein ruhiger Zug.");
        next.setText("Lösung zeigen");
        if (CoachSettings.voice()) CoachVoice.say(getContext(), "Stopp! Was spielst du hier?");
    }

    private void guess(String uci) {
        CoachPly ply = scenes.get(index).stop;
        if (!waiting || ply == null) return;
        waiting = false;
        CoachVoice.stop();
        String text = Texts.upper(Texts.move(ply.fenBefore, uci));
        if (Recap.right(ply, uci)) {
            answered(uci, true, text + " ist richtig!");
            return;
        }
        String best = Texts.move(ply.fenBefore, ply.bestMove);
        if (ply.isMistake() && uci.equals(ply.uci)) {
            answered(uci, false, text + " hast du auch in der Partie gespielt. Besser war " + best + ".");
            return;
        }
        int mine = run;
        verdict.setText("Der Coach prüft deinen Zug …");
        next.setEnabled(false);
        board.position(ply.fenBefore);
        board.play(uci, null);
        check.ask(ply.fenBefore, uci, seen -> {
            if (!isShowing() || mine != run) return;
            boolean fine = seen == null ? !ply.isMistake() && Think.safe(ply.fenBefore, uci) : !seen.isMistake();
            answered(uci, fine, fine ? text + " geht auch!" : text + " ist nicht gut. Besser war " + best + ".");
        });
    }

    private void answered(String uci, boolean hit, String text) {
        asked++;
        if (hit) {
            right++;
            CoachSettings.addGuessed();
        }
        reveal(uci, hit, text);
    }

    private void reveal(String uci, boolean hit, String text) {
        CoachPly ply = scenes.get(index).stop;
        waiting = false;
        tried = uci;
        this.hit = hit;
        next.setEnabled(true);
        next.setText("Weiter im Film");
        ask.setVisibility(View.VISIBLE);
        verdict.setTextColor(hit ? GOOD : uci == null ? TEXT : BAD);
        verdict.setText(text);
        String why = "In der Partie: " + Texts.move(ply.fenBefore, ply.uci) + ". " + Explainer.comment(ply, true);
        String brief = "In der Partie: " + Texts.move(ply.fenBefore, ply.uci) + ". " + Explainer.brief(Explainer.comment(ply, true));
        words.setText(brief);
        more.setVisibility(brief.length() < why.trim().length() ? View.VISIBLE : View.GONE);
        more.setOnClickListener(v -> {
            words.setText(why.trim());
            more.setVisibility(View.GONE);
        });
        arrows();
        stage.of(ply);
        narrator.explain(ply, uci, CoachSpeech.spoken(text + " " + brief), CoachSettings.voice());
    }

    private void arrows() {
        CoachPly ply = scenes.get(index).stop;
        if (ply == null) return;
        board.position(ply.fenBefore);
        if (!hit) board.arrow(tried == null ? ply.uci : tried, ply.isMistake() || tried != null ? BoardView.RED : BoardView.GREEN);
        if (ply.bestMove != null) board.arrow(hit && tried != null ? tried : ply.bestMove, BoardView.GREEN);
    }

    private void pause() {
        if (playing) {
            halt();
            pause.setText("Weiter");
        } else {
            resume();
        }
    }

    /** On from the move it stopped at; words that were cut off are said again. */
    private void resume() {
        playing = true;
        pause.setText("Pause");
        int mine = run;
        Film.Scene scene = scenes.get(index);
        moving = at < scene.to;
        if (moving) handler.postDelayed(() -> move(mine, at), 300);
        if (talking) talk(mine, scene.text);
        end(mine);
    }

    private void next() {
        Film.Scene scene = scenes.get(index);
        if (waiting) {
            CoachVoice.stop();
            reveal(null, false, scene.stop.bestMove == null ? "So ging es weiter."
                : "Der beste Zug war " + Texts.move(scene.stop.fenBefore, scene.stop.bestMove) + ".");
            asked++;
            return;
        }
        boolean told = ask.getVisibility() == View.VISIBLE;
        if (scene.stop != null && !told) {
            question(scene.stop);
        } else if (index + 1 < scenes.size()) {
            CoachPly played = scene.stop;
            halt();
            board.position(played.fenBefore);
            int mine = run;
            ask.setVisibility(View.GONE);
            board.play(played.uci, () -> {
                if (mine == run && isShowing()) scene(index + 1);
            });
        } else if ("Fertig".contentEquals(next.getText())) {
            dismiss();
        } else {
            moving = talking = false;
            board.position(fen(scene.to));
            end(run);
        }
    }

    /** Not on while nobody sees it: another window is over it or the app is left. */
    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused && playing) pause();
    }

    @Override
    protected void onDismissed() {
        halt();
        check.close();
        Runnable then = closed;
        closed = null;
        if (then != null) then.run();
    }
}
