package com.k2fsa.sherpa.onnx;

/**
 * Android's copy of sherpa-onnx's loader. The original unpacks the native library from a jar; on
 * Android the libraries sit in the app's lib/ folder (put there by the "Coach voice" patch), so they
 * are loaded by name.
 */
public class LibraryLoader {
    private static volatile boolean isLoaded = false;

    static synchronized void loadLibrary() {
        if (!isLoaded) {
            System.loadLibrary("onnxruntime");
            System.loadLibrary("sherpa-onnx-jni");
            isLoaded = true;
        }
    }

    public static void setAutoLoadEnabled(boolean enabled) {
        // Always on: there is no other way to load the library here.
    }

    static void maybeLoad() {
        loadLibrary();
    }
}
