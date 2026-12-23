#!/usr/bin/env python3
"""Builds coach-voice-2.zip: sherpa-onnx's Android libraries plus the Supertonic 3 voices, in the layout the
"Coach voice" patch copies into the APK. Stored without compression and with fixed timestamps,
so the same inputs always give the same file and its SHA-256 can be pinned in the patch.

usage: build_voice_zip.py OUT.zip [CACHE_DIR]
"""
import hashlib
import os
import sys
import tarfile
import urllib.request
import zipfile

SHERPA_VERSION = "v2.0.4"
SOURCES = {
    "android": (
        f"https://github.com/k2-fsa/sherpa-onnx/releases/download/{SHERPA_VERSION}/sherpa-onnx-{SHERPA_VERSION}-android.tar.bz2",
        "f173fd0253aba5a2258816a72dc2789e34f9a7ac27d29994e347adb9bdfe7305",
    ),
    "voice": (
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2",
        "82fa96f91c4ef8abaae3a14a3f4153facf88bed821d1f7331cec2700f432c427",
    ),
}
ABIS = ["arm64-v8a", "armeabi-v7a"]
LIBS = ["libonnxruntime.so", "libsherpa-onnx-jni.so"]
VOICE_DIR = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11"
DATE = (2026, 1, 1, 0, 0, 0)


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def fetch(name, cache):
    url, expected = SOURCES[name]
    path = os.path.join(cache, os.path.basename(url))
    if not os.path.isfile(path):
        print("downloading", url)
        urllib.request.urlretrieve(url, path)
    actual = sha256(path)
    if actual != expected:
        sys.exit(f"{path}: SHA-256 is {actual}, expected {expected}")
    return path


def main():
    out = sys.argv[1]
    cache = sys.argv[2] if len(sys.argv) > 2 else os.path.dirname(os.path.abspath(out))
    os.makedirs(cache, exist_ok=True)
    entries = {}
    with tarfile.open(fetch("android", cache), "r:bz2") as tar:
        for abi in ABIS:
            for lib in LIBS:
                member = tar.extractfile(f"./jniLibs/{abi}/{lib}")
                entries[f"lib/{abi}/{lib}"] = member.read()
    with tarfile.open(fetch("voice", cache), "r:bz2") as tar:
        for member in tar.getmembers():
            if not member.isfile() or not member.name.startswith(VOICE_DIR + "/"):
                continue
            relative = member.name[len(VOICE_DIR) + 1:]
            entries[f"assets/coach_supertonic/{relative}"] = tar.extractfile(member).read()
    required = ["assets/coach_supertonic/" + name for name in (
        "duration_predictor.int8.onnx", "text_encoder.int8.onnx", "vector_estimator.int8.onnx",
        "vocoder.int8.onnx", "tts.json", "unicode_indexer.bin", "voice.bin", "LICENSE")]
    for name in required:
        if name not in entries:
            sys.exit("missing in the voice archive: " + name)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_STORED) as zf:
        for name in sorted(entries):
            info = zipfile.ZipInfo(name, DATE)
            info.compress_type = zipfile.ZIP_STORED
            info.external_attr = 0o644 << 16
            zf.writestr(info, entries[name])
    print(f"{out}: {os.path.getsize(out)} bytes, {len(entries)} files, sha256 {sha256(out)}")


if __name__ == "__main__":
    main()
