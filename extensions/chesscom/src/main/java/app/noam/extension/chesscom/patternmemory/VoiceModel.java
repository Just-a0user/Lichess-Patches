package app.noam.extension.chesscom.patternmemory;

import com.k2fsa.sherpa.onnx.GenerationConfig;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig;
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig;

import java.io.File;
import java.util.Collections;

/** Supertonic 3 in sherpa-onnx: the model's files and how it is asked to speak German. Plain Java. */
final class VoiceModel {
    /** Steps of the model: more sounds cleaner, fewer is quicker. */
    static final int STEPS = 8, QUICK_STEPS = 5;

    private VoiceModel() {}

    static OfflineTts load(File directory, int threads) {
        OfflineTtsSupertonicModelConfig files = OfflineTtsSupertonicModelConfig.builder()
            .setDurationPredictor(path(directory, "duration_predictor.int8.onnx"))
            .setTextEncoder(path(directory, "text_encoder.int8.onnx"))
            .setVectorEstimator(path(directory, "vector_estimator.int8.onnx"))
            .setVocoder(path(directory, "vocoder.int8.onnx"))
            .setTtsJson(path(directory, "tts.json"))
            .setUnicodeIndexer(path(directory, "unicode_indexer.bin"))
            .setVoiceStyle(path(directory, "voice.bin"))
            .build();
        OfflineTtsModelConfig model = OfflineTtsModelConfig.builder()
            .setSupertonic(files)
            .setNumThreads(threads)
            .setDebug(false)
            .build();
        return new OfflineTts(OfflineTtsConfig.builder().setModel(model).build());
    }

    /** {@code voice} is 0 to 4 for the women and 5 to 9 for the men. */
    static GenerationConfig german(int voice, float speed, int steps) {
        GenerationConfig config = new GenerationConfig();
        config.setSid(voice);
        config.setSpeed(speed);
        config.setNumSteps(steps);
        config.setExtra(Collections.singletonMap("lang", "de"));
        return config;
    }

    private static String path(File directory, String name) {
        return new File(directory, name).getPath();
    }
}
