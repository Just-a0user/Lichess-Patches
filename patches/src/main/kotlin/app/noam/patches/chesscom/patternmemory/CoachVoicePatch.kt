package app.noam.patches.chesscom.patternmemory

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.listApkEntries
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.noam.patches.chesscom.shared.Constants
import app.noam.patches.chesscom.shared.markFeaturePatched
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.logging.Logger
import java.util.zip.ZipInputStream

private val logger = Logger.getLogger("Coach voice")

/**
 * The voice package: sherpa-onnx v2.0.4's Android libraries (Apache-2.0, with ONNX Runtime, MIT) and
 * the German Piper voice Thorsten (medium) with espeak-ng's data. tools/build_voice_zip.py builds it
 * from the projects' own releases, byte for byte the same every time, which is why its SHA-256 can
 * be pinned here. The workflow "Voice package" publishes it as the release "voice-assets".
 */
private const val VOICE_SIZE = 130_740_234L
private const val VOICE_SHA256 = "952ca81299fd32ad4bf09e845a34772ea3202c08a62b7a3de3bd00aa567efa3a"
private const val VOICE_PATH = "Just-a0user/Lichess-Patches/releases/download/voice-assets/coach-voice.zip"
private val VOICE_URLS = listOf(
    "https://github.com/$VOICE_PATH",
    "https://ghproxy.net/https://github.com/$VOICE_PATH",
    "https://ghfast.top/https://github.com/$VOICE_PATH",
)
private const val CACHE_FOLDER = ".morphe"
private const val BUFFER = 1 shl 16

private val coachVoiceResourcePatch = patch(
    description = "Adds sherpa-onnx and a German Piper voice (130 MB) to the app, downloaded while patching " +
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
 * Switches the Piper voice on. It needs the Pattern Memory Coach, which speaks; the voice itself is
 * the libraries and model above. If anything about it fails on the phone, the coach talks with the
 * phone's own speech engine instead.
 */
@Suppress("unused")
val coachVoicePatch = bytecodePatch(
    name = "Coach voice (Piper)",
    description = "Gives the Pattern Memory Coach its own German voice that works offline, with sherpa-onnx " +
        "and the Piper voice Thorsten. Adds about 130 MB to the app and downloads that much while patching. " +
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
    val problems = ArrayList<String>()
    for (url in VOICE_URLS) {
        try {
            logger.info("Downloading the voice package (130 MB) from $url")
            download(url, file)
            if (file.length() != VOICE_SIZE) throw IOException("size ${file.length()}, expected $VOICE_SIZE")
            val digest = sha256(file)
            if (digest != VOICE_SHA256) throw IOException("SHA-256 $digest, expected $VOICE_SHA256")
            return file
        } catch (e: IOException) {
            problems.add("$url: ${e.message}")
            file.delete()
        }
    }
    throw app.morphe.patcher.patch.PatchException(
        "The voice package could not be downloaded:\n" + problems.joinToString("\n") +
            "\nIs the release \"voice-assets\" published? Run the workflow \"Voice package\" in the repository, " +
            "or turn off the patch \"Coach voice (Piper)\".",
    )
}

private fun download(address: String, target: File) {
    val connection = URL(address).openConnection() as HttpURLConnection
    connection.connectTimeout = 20_000
    connection.readTimeout = 60_000
    connection.instanceFollowRedirects = true
    try {
        if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
        connection.inputStream.use { input -> target.outputStream().use { out -> input.copyTo(out, BUFFER) } }
    } finally {
        connection.disconnect()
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
