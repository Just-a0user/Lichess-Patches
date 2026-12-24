package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Collections;
import java.util.List;

/** Reads an explanation out and plays its moves on a board at the words that name them; without a voice at reading pace. */
final class Narrator {
    /** A board an explanation can be played on. */
    interface Stage {
        /** Puts the position before the move on the board; false when the board cannot be used any more. */
        boolean start();

        /** Plays the move; {@code number} counts from 0, and {@code moves} are all from the start up to it. */
        boolean play(List<String> moves, int number);

        /** The explanation is over: back to how the board was. */
        void rest();
    }

    /** The position stands for a moment before the first move, and each move before the next one. */
    static final long LOOK_MS = 450, MOVE_MS = 750, REST_MS = 1_600;
    /** How long a letter takes to say, or to read. */
    private static final int LETTER_MS = 62;

    /** Loading the voice takes a few seconds the first time. */
    private static final long WAIT_MS = 9_000;
    /** What the handler has waiting: the moves of a sentence, and the sentences without a voice. */
    private static final Object MOVES = new Object(), PACE = new Object();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Context context;
    private final Stage stage;
    private List<String> parts = Collections.emptyList();
    /** The moves the words are about, and the ones that stand on the board already. */
    private List<String> shown, placed;
    private List<List<Walk.Step>> steps = Collections.emptyList();
    private int run;
    private boolean active;

    Narrator(Context context, Stage stage) {
        this.context = context;
        this.stage = stage;
    }

    /** Reads out loud for a button; a second tap on the same text stops it. */
    void read(CoachPly ply, String tried, String text) {
        boolean again = CoachVoice.reads(text);
        stop();
        if (again) {
            stage.rest();
            return;
        }
        begin(ply, tried, text);
        CoachVoice.read(context, text, following());
        spokenOrSilent();
    }

    /** What the coach says by itself; the moves are played with the voice switched off, too. */
    void explain(CoachPly ply, String tried, String text, boolean aloud) {
        stop();
        begin(ply, tried, text);
        if (aloud) CoachVoice.say(context, text, following());
        if (aloud) spokenOrSilent(); else silent(0);
    }

    /** Ends the voice and the moves and leaves the board alone. */
    void stop() {
        run++;
        active = false;
        handler.removeCallbacksAndMessages(null);
        CoachVoice.stop();
    }

    boolean active() {
        return active;
    }

    private void begin(CoachPly ply, String tried, String text) {
        parts = CoachSpeech.sentences(text);
        steps = Walk.of(ply, tried, parts);
        shown = null;
        active = true;
    }

    private void spokenOrSilent() {
        if (!CoachVoice.speaking()) silent(0);
        // A voice that says nothing about where it is: the moves go at reading pace until it does.
        else handler.postAtTime(() -> silent(0), PACE, SystemClock.uptimeMillis() + WAIT_MS);
    }

    private CoachVoice.Following following() {
        int mine = run;
        int[] heard = {-1};
        return new CoachVoice.Following() {
            @Override
            public void sentence(int index) {
                if (mine != run) return;
                heard[0] = index;
                handler.removeCallbacksAndMessages(PACE);
                scene(index);
            }

            @Override
            public void over(boolean said) {
                if (mine != run) return;
                // The voice failed: the moves go on at the pace of reading.
                if (!said && CoachVoice.speaking()) return;
                handler.removeCallbacksAndMessages(PACE);
                if (!said) silent(heard[0] + 1); else finish();
            }
        };
    }

    private void silent(int from) {
        if (from >= parts.size()) {
            finish();
            return;
        }
        scene(from);
        long time = Math.max(1_500, parts.get(from).length() * LETTER_MS);
        int most = 0;
        for (Walk.Step step : steps.get(from)) most = Math.max(most, step.moves.size());
        handler.postAtTime(() -> silent(from + 1), PACE, SystemClock.uptimeMillis() + Math.max(time, LOOK_MS + most * MOVE_MS));
    }

    private void scene(int index) {
        if (index < 0 || index >= steps.size()) return;
        for (Walk.Step step : steps.get(index)) {
            if (step.at == 0) show(step.moves);
            else handler.postDelayed(() -> show(step.moves), (long) (step.at * LETTER_MS / CoachSettings.voiceSpeed()));
        }
    }

    /** From what stands on the board: the moves that are missing, or all of them from the start. */
    private void show(List<String> moves) {
        if (!active || moves.equals(shown)) return;
        boolean on = shown != null && placed != null && moves.size() >= placed.size()
            && moves.subList(0, placed.size()).equals(placed);
        int from = on ? placed.size() : 0;
        shown = moves;
        handler.removeCallbacksAndMessages(MOVES);
        if (!on) {
            placed = Collections.emptyList();
            if (!stage.start()) {
                active = false;
                return;
            }
        }
        for (int i = from; i < moves.size(); i++) {
            int number = i;
            handler.postAtTime(() -> {
                if (!active) return;
                placed = moves.subList(0, number + 1);
                if (!stage.play(moves, number)) active = false;
            }, MOVES, SystemClock.uptimeMillis() + (on ? 0 : LOOK_MS) + (number - from) * MOVE_MS);
        }
    }

    private void finish() {
        long busy = shown == null ? 0 : shown.size() * MOVE_MS;
        handler.postDelayed(() -> {
            if (active) stage.rest();
            active = false;
        }, Math.min(3_000, Math.max(REST_MS, busy)));
    }
}
