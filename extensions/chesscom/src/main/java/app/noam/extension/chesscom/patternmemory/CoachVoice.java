package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

import app.noam.extension.chesscom.Utils;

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

    private CoachVoice() {}

    /** Reads out loud because a button asked for it: whatever keeps it silent is said on screen. */
    public static void read(Context context, String text) {
        if (context == null) return;
        warned = false;
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audio != null && audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            Utils.toast("Die Medienlautstärke steht auf null.");
        } else if (CoachSettings.voiceEngine() == 0 && !OwnVoice.loaded() && OwnVoice.usable(context)) {
            Utils.toast("Die Stimme wird geladen …");
        }
        say(context, text);
    }

    public static void say(Context context, String text) {
        if (context == null || text == null || text.trim().isEmpty()) return;
        Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        if (CoachSettings.voiceEngine() == 0 && OwnVoice.usable(app)) {
            // What it has not said yet goes to the phone's voice.
            OwnVoice.say(app, text, CoachSettings.voicePerson(), CoachSettings.voiceSpeed(), rest -> MAIN.post(() -> {
                Utils.toast("Die Coach-Stimme startet nicht, jetzt spricht dein Handy. Grund: " + OwnVoice.problem());
                speak(app, rest);
            }));
            return;
        }
        MAIN.post(() -> speak(app, text));
    }

    /** A sentence to hear the chosen voice with. */
    public static void sample(Context context) {
        OwnVoice.retry();
        read(context, "Hallo, ich bin dein Coach. Besser war Springer f3. Der Zug bringt den Springer ins Spiel.");
    }

    /** Why the coach's own voice does not speak; null when nothing is wrong. */
    public static String ownProblem() {
        return OwnVoice.problem();
    }

    public static void stop() {
        OwnVoice.stop();
        MAIN.post(() -> {
            pending = null;
            if (engine != null) engine.stop();
        });
    }

    private static void speak(Context app, String text) {
        try {
            if (engine == null) {
                pending = text;
                ready = false;
                // The answer always comes later, on this thread, after "engine" is set.
                engine = new TextToSpeech(app, status -> MAIN.post(() -> started(status)));
                return;
            }
            if (!ready) {
                pending = text;
                return;
            }
            engine.setSpeechRate(CoachSettings.voiceSpeed());
            if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "coach") != TextToSpeech.SUCCESS) {
                // Its service was ended by Android; the next try starts it again.
                shutdown();
                problem("Die Sprachausgabe deines Handys antwortet nicht. Tipp noch mal auf Vorlesen.");
            }
        } catch (RuntimeException e) {
            Utils.logError("The coach voice failed", e);
            problem("Die Sprachausgabe deines Handys ist fehlgeschlagen.");
        }
    }

    private static void started(int status) {
        if (engine == null) return;
        if (status != TextToSpeech.SUCCESS) {
            shutdown();
            problem("Die Sprachausgabe deines Handys startet nicht.");
            return;
        }
        int language = engine.setLanguage(Locale.GERMAN);
        if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
            shutdown();
            problem("Deutsche Sprachausgabe fehlt. Installier sie in den Handy-Einstellungen unter Sprachausgabe.");
            return;
        }
        ready = true;
        String text = pending;
        pending = null;
        if (text != null) {
            engine.setSpeechRate(CoachSettings.voiceSpeed());
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "coach");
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
        if (warned) return;
        warned = true;
        Utils.toast(message);
    }
}
