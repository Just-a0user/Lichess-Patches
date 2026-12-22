package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

import app.noam.extension.chesscom.Utils;

/**
 * The coach's voice: the Piper voice when the "Coach voice" patch is in, otherwise (or when it fails) the
 * phone's own speech engine, in German. The phone's engine needs the main thread, so calls hop there.
 */
public final class CoachVoice {
    private static TextToSpeech engine;
    private static boolean ready;
    private static boolean warned;
    private static String pending;

    private CoachVoice() {}

    public static void say(Context context, String text) {
        if (context == null || text == null || text.trim().isEmpty()) return;
        Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        if (CoachSettings.voiceEngine() == 0 && PiperVoice.usable(app)) {
            PiperVoice.say(app, text, CoachSettings.voiceSpeed(),
                () -> new Handler(Looper.getMainLooper()).post(() -> speak(app, text)));
            return;
        }
        new Handler(Looper.getMainLooper()).post(() -> speak(app, text));
    }

    public static void stop() {
        PiperVoice.stop();
        new Handler(Looper.getMainLooper()).post(() -> {
            // Also drop a text still waiting for the engine to start.
            pending = null;
            if (engine != null) engine.stop();
        });
    }

    private static void speak(Context app, String text) {
        try {
            if (engine == null) {
                pending = text;
                engine = new TextToSpeech(app, status -> {
                    if (status != TextToSpeech.SUCCESS) {
                        discard();
                        problem("Die Sprachausgabe deines Handys startet nicht.");
                        return;
                    }
                    int language = engine.setLanguage(Locale.GERMAN);
                    ready = language != TextToSpeech.LANG_MISSING_DATA && language != TextToSpeech.LANG_NOT_SUPPORTED;
                    if (!ready) {
                        // Start afresh next time, so a voice installed meanwhile is picked up.
                        discard();
                        problem("Deutsche Sprachausgabe fehlt. Installier sie in den Handy-Einstellungen unter Sprachausgabe.");
                        return;
                    }
                    if (pending != null) engine.speak(pending, TextToSpeech.QUEUE_FLUSH, null, "coach");
                    pending = null;
                });
                return;
            }
            if (ready) engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "coach");
            else pending = text;
        } catch (RuntimeException e) {
            Utils.logError("The coach voice failed", e);
        }
    }

    private static void discard() {
        if (engine != null) engine.shutdown();
        engine = null;
        ready = false;
        pending = null;
    }

    private static void problem(String message) {
        if (warned) return;
        warned = true;
        Utils.toast(message);
    }
}
