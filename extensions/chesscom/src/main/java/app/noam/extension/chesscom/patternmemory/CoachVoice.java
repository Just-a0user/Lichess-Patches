package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.lang.ref.WeakReference;
import java.util.Locale;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.diagnostics.Diagnostics;
import app.noam.extension.chesscom.gamereview.GameReview;

/**
 * The coach's voice: its own voice when the "Coach voice" patch is in, otherwise (or when it fails) the
 * phone's own speech engine, in German. The phone's engine needs the main thread, so calls hop there.
 */
public final class CoachVoice {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static TextToSpeech engine;
    private static boolean ready;
    private static volatile boolean warned;
    private static String pending;
    /** Counts the texts and the stops, so that a late failure of a stopped text does not start speaking. */
    private static volatile int turn;
    /** Hears which part of a text is being said, on the main thread. */
    interface Following {
        /** One of {@link CoachSpeech#sentences} starts. */
        void sentence(int index);

        /** The text is over; not {@code said} when it was stopped or could not be spoken. */
        void over(boolean said);
    }

    private static volatile Following following;

    /** What is being read out, and the screen that asked for it. */
    private static volatile String reading;
    private static WeakReference<Activity> owner = new WeakReference<>(null);
    /** Android's speech engine can fail to answer at all; without this every later text would wait for it. */
    private static final long START_MS = 8_000;
    private static final Runnable SILENT = () -> {
        if (engine == null || ready) return;
        unavailable("Die Sprachausgabe deines Handys antwortet nicht. Tipp noch mal auf Vorlesen.");
    };

    private CoachVoice() {}

    /** Whether a text is being read out, or about to be. */
    public static boolean speaking() {
        return reading != null;
    }

    /**
     * Reads out loud because a button asked for it: whatever keeps it silent is said on screen. The same button
     * again, while it still reads, stops it.
     */
    public static void read(Context context, String text) {
        read(context, text, null);
    }

    static void read(Context context, String text, Following follower) {
        if (reads(text)) stop();
        else readNow(context, text, follower);
    }

    /** Whether it is this text that is being read out. */
    static boolean reads(String text) {
        return text != null && text.equals(reading);
    }

    private static void readNow(Context context, String text, Following follower) {
        if (context == null) return;
        if (GameReview.isLiveMatch(Utils.resumedActivity())) {
            Utils.toast("Während einer Partie bleibt der Coach still.");
            return;
        }
        warned = false;
        // A tap deserves a new try, whatever went wrong before.
        OwnVoice.retry();
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audio != null && audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            Utils.toast("Die Medienlautstärke steht auf null.");
        } else if (CoachSettings.voiceEngine() == 0 && !OwnVoice.loaded() && OwnVoice.usable(context)) {
            Utils.toast("Die Stimme wird geladen …");
        }
        say(context, text, follower);
    }

    public static void say(Context context, String text) {
        say(context, text, null);
    }

    static void say(Context context, String text, Following follower) {
        if (context == null || text == null || text.trim().isEmpty()) return;
        // The coach is silent during a game, whatever it was about to say.
        if (GameReview.isLiveMatch(Utils.resumedActivity())) return;
        int mine = ++turn;
        follow(follower);
        reading = text;
        owner = new WeakReference<>(activity(context));
        Diagnostics.note("Stimme: " + text.length() + " Zeichen, gewählt " + (CoachSettings.voiceEngine() == 0 ? "Coach" : "Handy")
            + ", Patch " + (Features.coachVoicePatched() ? "an" : "aus") + ", bereit " + OwnVoice.usable(context) + ", geladen "
            + OwnVoice.loaded() + (OwnVoice.problem() == null ? "" : ", zuletzt: " + OwnVoice.problem()));
        Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        if (CoachSettings.voiceEngine() == 0 && OwnVoice.usable(app)) {
            MAIN.post(CoachVoice::quiet);
            quieten(app);
            OwnVoice.say(app, text, CoachSettings.voicePerson(), CoachSettings.voiceSpeed(), new OwnVoice.Ending() {
                /** What it has not said yet goes to the phone's voice. */
                @Override
                public void onFailure(String rest) {
                    MAIN.post(() -> {
                        if (mine != turn) return;
                        Utils.toast("Die Coach-Stimme startet nicht, jetzt spricht dein Handy. Grund: " + OwnVoice.problem());
                        speak(app, rest, CoachSpeech.sentences(text).size() - CoachSpeech.sentences(rest).size());
                    });
                }

                @Override
                public void onSentence(int index, long delay) {
                    MAIN.postDelayed(() -> at(mine, index), delay);
                }

                @Override
                public void onEnd() {
                    MAIN.post(() -> ended(mine));
                }
            });
            return;
        }
        OwnVoice.stop();
        MAIN.post(() -> {
            if (mine != turn) return;
            quieten(app);
            speak(app, text, 0);
        });
    }

    /** From now on this one hears what is said; the one before hears that its text is over. */
    private static void follow(Following next) {
        Following last = following;
        following = next;
        if (last != null) MAIN.post(() -> last.over(false));
    }

    private static void at(int which, int sentence) {
        Following now = following;
        if (which == turn && now != null) now.sentence(sentence);
    }

    private static Activity activity(Context context) {
        while (context instanceof ContextWrapper && !(context instanceof Activity)) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        return context instanceof Activity ? (Activity) context : null;
    }

    /** Music gets quieter while the coach speaks; a call or another app that takes over ends the coach. */
    private static final AudioManager.OnAudioFocusChangeListener FOCUS = change -> {
        // A speech engine of the phone's may take it for its own sound.
        if (OwnVoice.speaking()
            && (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)) stop();
    };

    @SuppressWarnings("deprecation")
    private static void quieten(Context app) {
        AudioManager audio = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) return;
        audio.requestAudioFocus(FOCUS, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
    }

    private static boolean failed;

    /** A text is over, by itself or stopped: the music is back to what it was. */
    @SuppressWarnings("deprecation")
    private static void ended(int which) {
        if (which != turn) return;
        reading = null;
        Following last = following;
        following = null;
        if (last != null) last.over(!failed);
        failed = false;
        Context app = Utils.context();
        AudioManager audio = app == null ? null : (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        if (audio != null) audio.abandonAudioFocus(FOCUS);
    }

    /** Called when a screen is gone: only the one that spoke falls silent, or everything once the app is left. */
    public static void left(Activity activity, boolean app) {
        if (app || reading != null && owner.get() == activity) stop();
    }

    /** Called when a screen comes to the front. */
    public static void entered(Activity activity) {
        if (reading != null && GameReview.isLiveMatch(activity)) stop();
    }

    /** Gets the chosen voice ready without a sound. */
    public static void prepare(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        if (CoachSettings.voiceEngine() == 0 && OwnVoice.usable(app)) {
            OwnVoice.prepare(app);
            return;
        }
        MAIN.post(() -> {
            try {
                if (engine == null) start(app);
            } catch (RuntimeException e) {
                Utils.logError("The phone's voice could not be prepared", e);
            }
        });
    }

    /** A sentence to hear the chosen voice with. */
    public static void sample(Context context) {
        readNow(context, "Hallo, ich bin dein Coach. Besser war Springer f3. Der Zug bringt den Springer ins Spiel.", null);
    }

    /** Why the coach's own voice does not speak; null when nothing is wrong. */
    public static String ownProblem() {
        return OwnVoice.problem();
    }

    public static void stop() {
        int mine = ++turn;
        follow(null);
        reading = null;
        OwnVoice.stop();
        MAIN.post(() -> {
            if (mine != turn) return;
            quiet();
            ended(mine);
        });
    }

    private static void quiet() {
        pending = null;
        if (engine != null) engine.stop();
    }

    /** Sentence by sentence, so that it is known which one is heard; {@code first} is the number of the first one. */
    private static boolean queue(String text, int first) {
        java.util.List<String> sentences = CoachSpeech.sentences(text);
        for (int i = 0; i < sentences.size(); i++) {
            String id = turn + ":" + (first + i) + (i + 1 == sentences.size() ? ":end" : "");
            if (engine.speak(sentences.get(i), i == 0 ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, null, id)
                != TextToSpeech.SUCCESS) return false;
        }
        return true;
    }

    private static int pendingFirst;

    private static void speak(Context app, String text, int first) {
        try {
            if (engine == null) {
                start(app);
                pending = text;
                pendingFirst = first;
                return;
            }
            if (!ready) {
                pending = text;
                pendingFirst = first;
                return;
            }
            engine.setSpeechRate(CoachSettings.voiceSpeed());
            if (!queue(text, first)) {
                // Its service was ended by Android; a new one takes the text.
                shutdown();
                speak(app, text, first);
            }
        } catch (RuntimeException e) {
            Utils.logError("The coach voice failed", e);
            problem("Die Sprachausgabe deines Handys ist fehlgeschlagen.");
        }
    }

    private static void start(Context app) {
        ready = false;
        // The answer always comes later, on this thread, after "engine" is set.
        TextToSpeech[] started = new TextToSpeech[1];
        started[0] = new TextToSpeech(app, status -> MAIN.post(() -> {
            if (started[0] == engine) started(status);
        }));
        engine = started[0];
        MAIN.removeCallbacks(SILENT);
        MAIN.postDelayed(SILENT, START_MS);
    }

    /** Ends the phone's voice; says so only when somebody is waiting to hear something. */
    private static void unavailable(String message) {
        boolean waiting = pending != null;
        shutdown();
        if (waiting) problem(message);
    }

    private static void started(int status) {
        if (engine == null) return;
        if (status != TextToSpeech.SUCCESS) {
            unavailable("Die Sprachausgabe deines Handys startet nicht.");
            return;
        }
        int language = engine.setLanguage(Locale.GERMAN);
        if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
            unavailable("Deutsche Sprachausgabe fehlt. Installier sie in den Handy-Einstellungen unter Sprachausgabe.");
            return;
        }
        engine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {
                String[] parts = id.split(":");
                MAIN.post(() -> at(Integer.parseInt(parts[0]), Integer.parseInt(parts[1])));
            }
            @Override public void onDone(String id) {
                if (id.endsWith(":end")) MAIN.post(() -> ended(Integer.parseInt(id.substring(0, id.indexOf(':')))));
            }
            @Override public void onError(String id) { onDone(id); }
        });
        ready = true;
        String text = pending;
        pending = null;
        if (text != null) {
            engine.setSpeechRate(CoachSettings.voiceSpeed());
            if (!queue(text, pendingFirst)) ended(turn);
        }
    }

    private static void shutdown() {
        TextToSpeech old = engine;
        engine = null;
        ready = false;
        pending = null;
        if (old != null) old.shutdown();
    }

    private static void problem(String message) {
        Utils.log("Coach voice: " + message);
        Diagnostics.note("Stimme: " + message);
        failed = true;
        ended(turn);
        if (warned) return;
        warned = true;
        Utils.toast(message);
    }
}
