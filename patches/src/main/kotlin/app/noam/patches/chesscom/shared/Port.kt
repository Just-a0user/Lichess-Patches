package app.noam.patches.chesscom.shared

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstructions
import app.morphe.patcher.patch.BytecodePatchBuilder
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.packageMetadata
import java.util.logging.Logger

private val logger = Logger.getLogger("SigmaPatches")

/** What did not fit the build being patched, by patch, for the coach's self-test. */
private val leftOut = linkedMapOf<String, String>()

/** Whether the patches were made and checked against this very build of chess.com. */
internal val checkedVersion: Boolean
    get() = packageMetadata.versionName in Constants.CHECKED_VERSIONS

/** Forgets the build patched before; the first patch of every run calls it. */
internal fun startPort() = leftOut.clear()

/**
 * `execute` for a patch the app can do without. On a checked build a hook that does not fit is a bug and stops
 * the patching as ever. On a newer one it only costs its own feature: [marker] is taken back, and since every
 * hook asks the extension first, those already in do nothing. With [keep] the feature works without its hooks.
 */
internal fun BytecodePatchBuilder.hooks(
    title: String,
    marker: String? = null,
    keep: Boolean = false,
    block: BytecodePatchContext.() -> Unit,
) = execute {
    try {
        block(this)
    } catch (e: Exception) {
        if (checkedVersion) throw e
        leaveOut(title, marker.takeUnless { keep }, e)
    }
}

context(context: BytecodePatchContext)
private fun leaveOut(title: String, marker: String?, e: Exception) {
    val reason = (e.message ?: e.javaClass.simpleName).lineSequence().first()
        .replace(Regex("[^A-Za-z0-9 .,:;()/_$<>\\[\\]-]"), " ").take(200)
    logger.warning("$title does not fit chess.com ${packageMetadata.versionName} yet and is left out: $reason")
    leftOut[title] = reason
    val features = context.mutableClassDefBy(Constants.FEATURES).methods
    if (marker != null) features.first { it.name == marker }.replaceInstructions(0, "const/4 v0, 0x0\nreturn v0")
    features.first { it.name == "leftOut" }
        .returnString(leftOut.entries.joinToString("|") { "${it.key}: ${it.value}" })
}
