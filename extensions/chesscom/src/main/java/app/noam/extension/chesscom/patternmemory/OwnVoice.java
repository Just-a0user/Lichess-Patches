package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.OfflineTts;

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
import app.noam.extension.chesscom.diagnostics.Diagnostics;

/**
 * The coach's own German voices: the Supertonic 3 model run by sherpa-onnx on the phone. The libraries
 * and the model are put into the app by the "Coach voice" patch. Without that patch, or when
 * anything here fails, {@link CoachVoice} falls back to the phone's speech engine.
 */
final class OwnVoice {
    private static final String ASSETS = "coach_supertonic";
    /** Where earlier versions kept a voice that is no longer used. */
    private static final String OLD = "coach_voice";

    /** How long a sentence may take before the voice counts as stuck; loading the model comes on top. */
    private static final long STUCK_MS = 25_000, STUCK_LOADING_MS = 90_000;

    private static volatile ExecutorService worker = thread("coach-voice"), player = thread("coach-voice-player");

    private static ExecutorService thread(String name) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        });
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile OfflineTts tts;
    private static volatile boolean broken;
    /** Why the voice does not speak, for the settings; null while it does. */
    private static volatile String problem;
    private static volatile int steps = VoiceModel.STEPS;
    private static volatile AudioTrack playing;
    /** The text that may be heard now, and the last one that ended by itself. */
    private static volatile int generation, over;
    /** How long the model may stay in memory after the last text; it takes well over 100 MB. */
    private static final long IDLE_MS = 5 * 60_000;
    private static volatile long used;

    private OwnVoice() {}

    /** True when the patch is in, the voice is in the app and nothing has failed yet. */
    static boolean usable(Context context) {
        if (broken || !Features.coachVoicePatched()) return false;
        try {
            context.getAssets().open(ASSETS + "/tts.json").close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    static String problem() {
        return problem;
    }

    /** Gives a voice that failed another try. */
    static void retry() {
        broken = false;
    }

    private static void failed(String what, Throwable t) {
        broken = true;
        problem = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
        Utils.logError(what + "; using the phone's voice from now on", t);
        Diagnostics.note("Stimme: " + what + " " + t);
    }

    /** Whether the voice is in memory, so it can start at once. */
    static boolean loaded() {
        return tts != null;
    }

    /** Whether a text is being read out, or worked out to be. */
    static boolean speaking() {
        return over != generation;
    }

    /** Loads the voice ahead of its first text, so that one starts at once. */
    static void prepare(Context context) {
        used = SystemClock.elapsedRealtime();
        if (tts != null) return;
        worker.execute(() -> {
            try {
                engine(context);
            } catch (Throwable t) {
                failed("The coach's own voice could not be loaded", t);
            }
            freeLater();
        });
    }

    /** Loads the voice and waits for it, for the self-test; null when it is there, else what went wrong. Not on the main thread. */
    static String load(Context context) {
        used = SystemClock.elapsedRealtime();
        try {
            return worker.submit(() -> {
                try {
                    engine(context);
                    return null;
                } catch (Throwable t) {
                    failed("The coach's own voice could not be loaded", t);
                    return problem;
                } finally {
                    freeLater();
                }
            }).get(60, TimeUnit.SECONDS);
        } catch (Exception e) {
            return "Sie antwortet seit einer Minute nicht.";
        }
    }

    /** Gives the model's memory back once nobody has needed it for a while. Runs on the worker, as loading does. */
    private static void freeLater() {
        MAIN.removeCallbacks(FREE);
        MAIN.postDelayed(FREE, IDLE_MS);
    }

    private static final Runnable FREE = () -> worker.execute(() -> {
        OfflineTts old = tts;
        if (old == null || speaking() || SystemClock.elapsedRealtime() - used < IDLE_MS) return;
        tts = null;
        old.release();
    });

    /** How a text ended that nobody stopped. */
    interface Ending {
        /** What has not been said yet. */
        void onFailure(String rest);

        void onEnd();

        /** One of {@link CoachSpeech#sentences} is about to be heard, in this many milliseconds. */
        void onSentence(int index, long delay);
    }

    /** One sentence's sound on its way to the player: the samples, a failure with the text left, or the end. */
    private static final class Part {
        final short[] samples;
        final int rate;
        final String rest;
        int index;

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
    static synchronized void say(Context context, String text, int voice, float speed, Ending ending) {
        final int mine = ++generation;
        stopPlayback();
        BlockingQueue<Part> parts = new LinkedBlockingQueue<>();
        worker.execute(() -> {
            List<String> sentences = CoachSpeech.sentences(text);
            int at = 0;
            try {
                for (; at < sentences.size() && mine == generation; at++) {
                    OfflineTts ready = engine(context);
                    long start = System.nanoTime();
                    GeneratedAudio audio = ready.generateWithConfig(CoachSpeech.squares(sentences.get(at)),
                        VoiceModel.german(voice, speed, steps));
                    float[] samples = audio.getSamples();
                    if (samples == null || samples.length == 0) throw new IOException("no sound for a sentence");
                    // Slower than it speaks would leave gaps between the sentences.
                    double seconds = (System.nanoTime() - start) / 1e9;
                    if (seconds > 0.8 * samples.length / audio.getSampleRate()) steps = VoiceModel.QUICK_STEPS;
                    problem = null;
                    Part part = new Part(pcm(samples), audio.getSampleRate(), null);
                    part.index = at;
                    parts.add(part);
                }
                parts.add(new Part(null, 0, null));
            } catch (Throwable t) {
                failed("The coach's own voice failed", t);
                parts.add(new Part(null, 0, String.join(" ", sentences.subList(at, sentences.size()))));
            }
            used = SystemClock.elapsedRealtime();
            freeLater();
        });
        player.execute(() -> {
            String rest = null;
            try {
                rest = play(parts, mine, text, ending);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Throwable t) {
                failed("The coach's own voice could not be played", t);
                rest = text;
            }
            if (mine != generation) return;
            over = mine;
            if (rest != null) ending.onFailure(rest); else ending.onEnd();
        });
    }

    static synchronized void stop() {
        over = ++generation;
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
    private static String play(BlockingQueue<Part> parts, int mine, String text, Ending ending)
        throws InterruptedException, IOException {
        AudioTrack track = null;
        int written = 0, rate = 0;
        boolean loading = tts == null, heard = false;
        long waiting = SystemClock.elapsedRealtime();
        String rest = null;
        try {
            while (mine == generation) {
                Part part = parts.poll(200, TimeUnit.MILLISECONDS);
                if (part == null) {
                    if (SystemClock.elapsedRealtime() - waiting < (loading ? STUCK_LOADING_MS : STUCK_MS)) continue;
                    // The engine hangs: leave it its thread, so that the next try is not stuck behind it.
                    worker = thread("coach-voice");
                    tts = null;
                    failed("The coach's own voice hangs", new IOException("keine Antwort nach "
                        + (SystemClock.elapsedRealtime() - waiting) / 1000 + " s"));
                    return heard ? null : text;
                }
                loading = false;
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
                // What was written before this sentence is still to be heard first.
                ending.onSentence(part.index, Math.max(0, written - track.getPlaybackHeadPosition()) * 1000L / rate);
                // Never blocking: a write to a track that was paused meanwhile would wait forever, and with it
                // everything read out afterwards.
                long moved = SystemClock.elapsedRealtime();
                for (int at = 0; at < part.samples.length && mine == generation; ) {
                    int count = track.write(part.samples, at, Math.min(rate / 5, part.samples.length - at),
                        AudioTrack.WRITE_NON_BLOCKING);
                    if (count <= 0 && SystemClock.elapsedRealtime() - moved > 10_000) {
                        throw new IOException("the sound does not move");
                    }
                    if (count == AudioTrack.ERROR_DEAD_OBJECT) {
                        // Android moved the sound elsewhere, such as to headphones: go on with a new track.
                        track.release();
                        track = track(rate);
                        playing = track;
                        track.play();
                        written = 0;
                        Thread.sleep(40);
                        continue;
                    }
                    if (count < 0) throw new IOException("AudioTrack write: " + count);
                    if (count == 0) {
                        // Its half a second is full, or the system paused it.
                        if (track.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) track.play();
                        Thread.sleep(40);
                        continue;
                    }
                    moved = SystemClock.elapsedRealtime();
                    at += count;
                    written += count;
                }
                heard = true;
                waiting = SystemClock.elapsedRealtime();
            }
            if (track != null && mine == generation) {
                // A stopped track plays what is still in its buffer, but its head reads 0 from then on: how much is
                // left has to be known before, or releasing the track cuts off the last words.
                long end = SystemClock.elapsedRealtime() + CoachSpeech.leftMs(written, track.getPlaybackHeadPosition(), rate);
                track.stop();
                while (mine == generation && SystemClock.elapsedRealtime() < end) Thread.sleep(40);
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

    /** Only for the worker. Not synchronized: after a hang the next worker must not wait for the last one's lock. */
    private static OfflineTts engine(Context context) throws IOException {
        OfflineTts ready = tts;
        if (ready != null) return ready;
        File directory = new File(context.getFilesDir(), ASSETS), marker = new File(directory, COMPLETE);
        copyAssets(context.getAssets(), ASSETS, directory, marker);
        delete(new File(context.getFilesDir(), OLD));
        // Damaged files can end the whole app in native code: while they load they do not count as complete, so
        // that the next try copies them again.
        if (!marker.delete()) throw new IOException("could not unmark the voice");
        ready = VoiceModel.load(directory, Runtime.getRuntime().availableProcessors() >= 8 ? 4 : 2);
        marker.createNewFile();
        tts = ready;
        return ready;
    }

    private static final String COMPLETE = ".complete";

    private static void delete(File file) {
        File[] children = file.listFiles();
        if (children != null) for (File child : children) delete(child);
        file.delete();
    }

    /** Copies the voice out of the APK once; the marker file says the copy is complete. */
    private static void copyAssets(AssetManager assets, String from, File to, File marker) throws IOException {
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
        // Under another name first: a voice that hangs may still have the old file open.
        File part = new File(to.getPath() + ".part");
        try (InputStream in = assets.open(from); OutputStream out = new FileOutputStream(part)) {
            byte[] buffer = new byte[1 << 16];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        }
        if (!part.renameTo(to)) throw new IOException("could not keep " + to.getName());
    }
}
