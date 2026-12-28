package app.noam.patches.chesscom.misc.links

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.noam.patches.chesscom.misc.diagnostics.asStatic
import app.noam.patches.chesscom.misc.diagnostics.signature
import app.noam.patches.chesscom.misc.extension.extensionHookPatch
import app.noam.patches.chesscom.shared.Constants
import app.noam.patches.chesscom.shared.hooks
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import java.util.logging.Logger

private const val POST_LINKS = "${Constants.EXTENSION_PACKAGE}/misc/PostLinks;"
private const val DIAGNOSTICS = "${Constants.EXTENSION_PACKAGE}/diagnostics/Diagnostics;"
private const val STRING = "Ljava/lang/String;"
private const val WEB_VIEW = "Landroid/webkit/WebView;"

private val logger = Logger.getLogger("PostLinks")

/**
 * NotificationsActivity hands a post's link on without its host, first to Uri.parse to pick a screen, then to
 * the web page screen. Both calls go through the extension, which adds the host and makes the same call. The
 * Diagnostics patch may have taken a call over already; the extension passes it on to it.
 */
@Suppress("unused")
val postLinksPatch = bytecodePatch(
    name = "Fix posts from notifications",
    description = "Opens a member's post from a notification instead of \"Webpage not available\". The app " +
        "leaves out https://www.chess.com in front of the link, and this adds it.",
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(extensionHookPatch)

    hooks("Fix posts from notifications") {
        var links = 0
        var pages = 0
        val found = mutableMapOf<String, MutableSet<String>>()
        classDefForEach { classDef ->
            classDef.methods.forEach { method ->
                if (method.implementation?.instructions?.any { target(it, classDef.type) != null } == true) {
                    found.getOrPut(classDef.type) { mutableSetOf() } += method.signature()
                }
            }
        }
        found.forEach { (type, signatures) ->
            mutableClassDefBy(type).methods.filter { it.signature() in signatures }.forEach { method ->
                method.implementation!!.instructions.toList().forEachIndexed { index, instruction ->
                    val target = target(instruction, type) ?: return@forEachIndexed
                    method.replaceInstruction(index, "${instruction.asStatic()}, $POST_LINKS->$target")
                    if (target.startsWith("parse")) links++ else pages++
                }
            }
        }
        // Another version may do it differently; that costs this fix, not the whole app.
        if (links == 0) logger.warning("Fix posts from notifications: the notification's link was not found")
        if (pages == 0) logger.warning("Fix posts from notifications: the web page screen was not found")
        logger.info("Fix posts from notifications: $links links, $pages pages")
    }
}

/** The extension's method for a call that may get a link without a host, or null. */
private fun target(instruction: Instruction, owner: String): String? {
    val notifications = owner.startsWith("Lcom/chess/notifications/")
    if (!notifications && !owner.startsWith("Lcom/chess/webview/")) return null
    val call = (instruction as? ReferenceInstruction)?.reference as? MethodReference ?: return null
    // Diagnostics' methods take the view as their first parameter, the app's calls do not name it.
    val watched = call.definingClass == DIAGNOSTICS
    val parameters = call.parameterTypes.joinToString("")
    return when {
        notifications -> "parse($STRING)Landroid/net/Uri;".takeIf {
            (watched || call.definingClass == "Landroid/net/Uri;") && call.name == "parse" && parameters == STRING
        }
        call.name != "loadUrl" || (!watched && call.definingClass != WEB_VIEW) -> null
        instruction.opcode.name.startsWith("invoke-super") -> null
        else -> (if (watched) parameters else WEB_VIEW + parameters)
            .takeIf { it == "$WEB_VIEW$STRING" || it == "$WEB_VIEW${STRING}Ljava/util/Map;" }
            ?.let { "loadUrl($it)V" }
    }
}
