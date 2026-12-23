package app.noam.patches.chesscom.patternmemory

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.noam.patches.chesscom.shared.Constants
import app.noam.patches.chesscom.shared.markFeaturePatched
import app.noam.patches.chesscom.stockfish.open
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.logging.Logger
import java.util.zip.ZipInputStream

private val logger = Logger.getLogger("Coach voice")

/**
 * The voice package: sherpa-onnx v2.0.4's Android libraries (Apache-2.0, with ONNX Runtime, MIT) and
 * the ten voices of Supertonic 3 (Supertone, OpenRAIL-M). tools/build_voice_zip.py builds it
 * from the projects' own releases, byte for byte the same every time, which is why its SHA-256 can
 * be pinned here. The workflow "Voice package" publishes it as the release "voice-assets".
 */
private const val VOICE_SIZE = 194_851_212L
private const val VOICE_SHA256 = "8f9f739fd03d8af3a49d340a98c1f577205409ca9f3c37d71cc8b84c63f50d26"
private const val VOICE_PATH = "Just-a0user/Lichess-Patches/releases/download/voice-assets/coach-voice-2.zip"
private val VOICE_URLS = listOf(
    "https://github.com/$VOICE_PATH",
    "https://ghproxy.net/https://github.com/$VOICE_PATH",
    "https://ghfast.top/https://github.com/$VOICE_PATH",
)
private const val CACHE_FOLDER = ".morphe"
private const val BUFFER = 1 shl 16

private val coachVoiceResourcePatch = patch(
    description = "Adds sherpa-onnx and the Supertonic 3 voices (195 MB) to the app, downloaded while patching " +
        "from this bundle's GitHub release. The libraries go into the ABI folders the app already has.",
) {
    execute {
        val zip = cachedOrDownloaded()
        // Only into folders the app's own libraries are in: adding another ABI would change which one
        // Android picks for the whole app.
        val abis = listApkEntries("lib/")
            .mapNotNull { entry -> entry.split('/').getOrNull(1)?.takeIf { it.isNotEmpty() } }
            .toSet()
        var written = 0
        ZipInputStream(zip.inputStream().buffered(BUFFER)).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = entry.name
                val abi = name.removePrefix("lib/").substringBefore('/')
                if (name.startsWith("lib/") && abi !in abis) continue
                val target = resourceFile(name, false)
                target.parentFile.mkdirs()
                target.outputStream().use { out -> input.copyTo(out, BUFFER) }
                written++
            }
        }
        logger.info("The coach voice is in the app ($written files, ABIs: ${abis.joinToString()})")
    }
}

/**
 * Switches the coach's own voices on. It needs the Pattern Memory Coach, which speaks; the voice itself is
 * the libraries and model above. If anything about it fails on the phone, the coach talks with the
 * phone's own speech engine instead.
 */
@Suppress("unused")
val coachVoicePatch = bytecodePatch(
    name = "Coach voice",
    description = "Gives the Pattern Memory Coach ten German voices that work offline, with sherpa-onnx " +
        "and Supertonic 3. Adds about 175 MB to the app and downloads 195 MB while patching. " +
        "Without it the coach uses your phone's speech engine.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(patternMemoryPatch, coachVoiceResourcePatch)

    execute {
        markFeaturePatched("coachVoicePatched")
    }
}

private fun cacheDirectory(): File {
    val temp = File(System.getProperty("java.io.tmpdir"))
    val candidates = ArrayList<File>()
    val home = System.getProperty("user.home")
    if (!home.isNullOrBlank() && home != "/") candidates.add(File(File(home, CACHE_FOLDER), "coach-voice"))
    // On Android the temp folder is the app's cache folder; its parent is the app's data folder.
    temp.parentFile?.let { candidates.add(File(File(it, CACHE_FOLDER), "coach-voice")) }
    candidates.add(temp)
    return candidates.firstOrNull { (it.isDirectory || it.mkdirs()) && it.canWrite() } ?: temp
}

/** The voice package, from the cache when it still checks out, else downloaded and checked. */
private fun cachedOrDownloaded(): File {
    val directory = cacheDirectory()
    val file = File(directory, "coach-voice-${VOICE_SHA256.take(16)}.zip")
    if (file.isFile && file.length() == VOICE_SIZE && sha256(file) == VOICE_SHA256) {
        logger.info("The voice package is already downloaded at ${file.path}")
        return file
    }
    file.delete()
    // Packages of earlier versions only take up space.
    directory.listFiles { old -> old.name.startsWith("coach-voice-") && !old.name.startsWith(file.name) }
        ?.forEach { it.delete() }
    // Kept after a failure, so the next try or the next patch run continues where this one stopped.
    val partial = File(directory, file.name + ".part")
    val problems = ArrayList<String>()
    for (url in VOICE_URLS) {
        try {
            logger.info("Downloading the voice package (195 MB) from $url")
            if (partial.length() > VOICE_SIZE) partial.delete()
            if (partial.length() < VOICE_SIZE) download(url, partial)
            if (partial.length() != VOICE_SIZE) throw IOException("stopped at ${partial.length()} of $VOICE_SIZE bytes")
            val digest = sha256(partial)
            if (digest != VOICE_SHA256) {
                partial.delete()
                throw IOException("SHA-256 $digest, expected $VOICE_SHA256")
            }
            if (!partial.renameTo(file)) partial.copyTo(file, overwrite = true)
            return file
        } catch (e: IOException) {
            problems.add("$url: ${e.message}")
        }
    }
    throw app.morphe.patcher.patch.PatchException(
        "The voice package could not be downloaded:\n" + problems.joinToString("\n") +
            "\nPatch again to continue the download, or turn off the patch \"Coach voice\".",
    )
}

/** Appends what [target] is still missing, with the Stockfish patch's redirects and DNS fallback. */
private fun download(address: String, target: File) {
    val answer = open(target.length(), address)
    try {
        FileOutputStream(target, answer.offset > 0L).use { out -> answer.body.copyTo(out, BUFFER) }
    } finally {
        answer.close()
    }
}

private fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(BUFFER)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
