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
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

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

    private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "coach-piper-player");
        t.setDaemon(true);
        return t;
    });

    private static volatile OfflineTts tts;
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

    /** Whether the voice is in memory, so it can start at once. */
    static boolean loaded() {
        return tts != null;
    }

    interface Failure {
        /** What has not been said yet. */
        void onFailure(String rest);
    }

    /** One sentence's sound on its way to the player: the samples, a failure with the text left, or the end. */
    private static final class Part {
        final short[] samples;
        final int rate;
        final String rest;

        Part(short[] samples, int rate, String rest) {
            this.samples = samples;
            this.rate = rate;
            this.rest = rest;
        }
    }

    /**
     * Speaks in the background, sentence by sentence: the first one is heard while the next is still worked out,
     * and a long explanation never has to fit into one piece of audio memory.
     */
    static void say(Context context, String text, float speed, Failure failure) {
        final int mine = ++generation;
        stopPlayback();
        BlockingQueue<Part> parts = new LinkedBlockingQueue<>();
        WORKER.execute(() -> {
            List<String> sentences = CoachSpeech.sentences(text);
            int at = 0;
            try {
                for (; at < sentences.size() && mine == generation; at++) {
                    GeneratedAudio audio = engine(context).generate(sentences.get(at), 0, speed);
                    float[] samples = audio.getSamples();
                    if (samples == null || samples.length == 0) throw new IOException("no sound for a sentence");
                    parts.add(new Part(pcm(samples), audio.getSampleRate(), null));
                }
                parts.add(new Part(null, 0, null));
            } catch (Throwable t) {
                broken = true;
                Utils.logError("The Piper voice failed; using the phone's voice from now on", t);
                parts.add(new Part(null, 0, String.join(" ", sentences.subList(at, sentences.size()))));
            }
        });
        PLAYER.execute(() -> {
            String rest = null;
            try {
                rest = play(parts, mine);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Throwable t) {
                broken = true;
                Utils.logError("The Piper voice could not be played; using the phone's voice from now on", t);
                rest = text;
            }
            if (rest != null && mine == generation) failure.onFailure(rest);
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
            track.pause();
            track.flush();
        } catch (IllegalStateException ignored) {
            // Already stopped.
        }
    }

    private static short[] pcm(float[] samples) {
        short[] out = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            out[i] = (short) Math.round(Math.max(-1f, Math.min(1f, samples[i])) * 32767f);
        }
        return out;
    }

    /** Plays the parts as they come in; returns the text left over when the voice failed on the way. */
    private static String play(BlockingQueue<Part> parts, int mine) throws InterruptedException, IOException {
        AudioTrack track = null;
        int written = 0, rate = 0;
        String rest = null;
        try {
            while (mine == generation) {
                Part part = parts.poll(200, TimeUnit.MILLISECONDS);
                if (part == null) continue;
                if (part.samples == null) {
                    rest = part.rest;
                    break;
                }
                if (track == null) {
                    rate = part.rate;
                    track = track(rate);
                    playing = track;
                    track.play();
                }
                // In short pieces, so a stop is heard at once.
                for (int at = 0; at < part.samples.length && mine == generation; ) {
                    int count = track.write(part.samples, at, Math.min(rate / 5, part.samples.length - at));
                    if (count < 0) throw new IOException("AudioTrack write: " + count);
                    at += count;
                    written += count;
                }
            }
            if (track != null && mine == generation) {
                // Plays what is still in the buffer; the head is only watched so it is not cut off.
                track.stop();
                long deadline = System.currentTimeMillis() + 3_000;
                while (mine == generation && track.getPlaybackHeadPosition() < written
                    && track.getPlaybackHeadPosition() > 0 && System.currentTimeMillis() < deadline) {
                    Thread.sleep(40);
                }
            }
        } finally {
            if (playing == track) playing = null;
            if (track != null) track.release();
        }
        return rest;
    }

    private static AudioTrack track(int rate) throws IOException {
        int smallest = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack track = new AudioTrack.Builder()
            .setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build())
            .setAudioFormat(new AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(rate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build())
            // Half a second: short enough that every sentence starts the sound.
            .setBufferSizeInBytes(Math.max(smallest, rate))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build();
        if (track.getState() != AudioTrack.STATE_INITIALIZED) {
            track.release();
            throw new IOException("AudioTrack did not start");
        }
        return track;
    }

    private static synchronized OfflineTts engine(Context context) throws IOException {
        if (tts != null) return tts;
        File directory = new File(context.getFilesDir(), ASSETS);
        copyAssets(context.getAssets(), ASSETS, directory);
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

    /** Copies the voice out of the APK once; the marker file says the copy is complete. */
    private static void copyAssets(AssetManager assets, String from, File to) throws IOException {
        File marker = new File(to, ".complete");
        if (marker.isFile()) return;
        copyTree(assets, from, to);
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
