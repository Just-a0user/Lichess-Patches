package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;

/**
 * The coach's own German voice: a Piper voice (Thorsten) run by sherpa-onnx on the phone. The libraries
 * and the voice are put into the app by the "Coach voice (Piper)" patch. Without that patch, or when
 * anything here fails, {@link CoachVoice} falls back to the phone's speech engine.
 */
final class PiperVoice {
    private static final String ASSETS = "coach_voice";
    private static final String MODEL = "de_DE-thorsten-medium.onnx";

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "coach-piper");
        t.setDaemon(true);
        return t;
    });

    private static OfflineTts tts;
    private static volatile boolean broken;
    private static volatile AudioTrack playing;
    private static volatile int generation;

    private PiperVoice() {}

    /** True when the patch is in, the voice is in the app and nothing has failed yet. */
    static boolean usable(Context context) {
        if (broken || !Features.coachVoicePatched()) return false;
        try {
            context.getAssets().open(ASSETS + "/tokens.txt").close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    interface Failure {
        void onFailure();
    }

    /** Speaks on a background thread; calls {@code failure} (on that thread) when the voice cannot. */
    static void say(Context context, String text, float speed, Failure failure) {
        final int mine = ++generation;
        stopPlayback();
        WORKER.execute(() -> {
            try {
                if (mine != generation) return;
                OfflineTts engine = engine(context);
                GeneratedAudio audio = engine.generate(text, 0, speed);
                float[] samples = audio.getSamples();
                if (samples == null || samples.length == 0 || mine != generation) return;
                play(samples, audio.getSampleRate(), mine);
            } catch (Throwable t) {
                broken = true;
                Utils.logError("The Piper voice failed; using the phone's voice from now on", t);
                // Not for a text that was stopped or replaced in the meantime.
                if (mine == generation) failure.onFailure();
            }
        });
    }

    static void stop() {
        generation++;
        stopPlayback();
    }

    private static void stopPlayback() {
        AudioTrack track = playing;
        if (track == null) return;
        try {
            track.stop();
        } catch (IllegalStateException ignored) {
            // Already stopped.
        }
    }

    private static void play(float[] samples, int sampleRate, int mine) {
        AudioTrack track = new AudioTrack.Builder()
            .setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build())
            .setAudioFormat(new AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build())
            .setBufferSizeInBytes(samples.length * 4)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build();
        try {
            track.write(samples, 0, samples.length, AudioTrack.WRITE_BLOCKING);
            playing = track;
            if (mine != generation) return;
            track.play();
            while (mine == generation && track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING
                && track.getPlaybackHeadPosition() < samples.length) {
                Thread.sleep(50);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (playing == track) playing = null;
            track.release();
        }
    }

    private static synchronized OfflineTts engine(Context context) throws IOException {
        if (tts != null) return tts;
        File directory = new File(context.getFilesDir(), ASSETS);
        copyAssets(context, directory);
        OfflineTtsVitsModelConfig vits = OfflineTtsVitsModelConfig.builder()
            .setModel(new File(directory, MODEL).getPath())
            .setTokens(new File(directory, "tokens.txt").getPath())
            .setDataDir(new File(directory, "espeak-ng-data").getPath())
            .build();
        OfflineTtsModelConfig model = OfflineTtsModelConfig.builder()
            .setVits(vits)
            .setNumThreads(2)
            .setDebug(false)
            .build();
        tts = new OfflineTts(OfflineTtsConfig.builder().setModel(model).build());
        return tts;
    }

    /**
     * Copies the voice out of the APK once per install; the marker file says the copy is complete.
     * The marker carries the install time, so an updated app brings its updated voice along.
     */
    private static void copyAssets(Context context, File to) throws IOException {
        File marker = new File(to, ".complete-" + new File(context.getPackageCodePath()).lastModified());
        if (marker.isFile()) return;
        File[] old = to.listFiles((dir, name) -> name.startsWith(".complete"));
        if (old != null) {
            for (File file : old) {
                if (!file.delete()) throw new IOException("could not delete " + file);
            }
        }
        copyTree(context.getAssets(), ASSETS, to);
        if (!marker.createNewFile() && !marker.isFile()) throw new IOException("could not mark the voice as copied");
    }

    private static void copyTree(AssetManager assets, String from, File to) throws IOException {
        String[] children = assets.list(from);
        if (children != null && children.length > 0) {
            if (!to.isDirectory() && !to.mkdirs()) throw new IOException("could not create " + to);
            for (String child : children) copyTree(assets, from + "/" + child, new File(to, child));
            return;
        }
        File parent = to.getParentFile();
        if (parent != null) parent.mkdirs();
        try (InputStream in = assets.open(from); OutputStream out = new FileOutputStream(to)) {
            byte[] buffer = new byte[1 << 16];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        }
    }
}
