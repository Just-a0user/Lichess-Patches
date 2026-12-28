package app.noam.patches.chesscom.misc.diagnostics

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.noam.patches.chesscom.misc.extension.extensionHookPatch
import app.noam.patches.chesscom.shared.Constants
import app.noam.patches.chesscom.shared.hooks
import app.noam.patches.chesscom.shared.markFeaturePatched
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import java.util.logging.Logger
import org.w3c.dom.Element

private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
private const val DIAGNOSTICS = "${Constants.EXTENSION_PACKAGE}/diagnostics/Diagnostics;"
private const val SCREEN = "app.noam.extension.chesscom.diagnostics.DiagnosticsActivity"

private const val STRING = "Ljava/lang/String;"
private const val WEB_VIEW = "Landroid/webkit/WebView;"
private const val WEB_REQUEST = "Landroid/webkit/WebResourceRequest;"

private val logger = Logger.getLogger("Diagnostics")

/** A page the app opens: the extension's method of the same name takes the view as its first parameter. */
private val PAGE_CALLS = setOf(
    "loadUrl($STRING)V",
    "loadUrl(${STRING}Ljava/util/Map;)V",
    "loadDataWithBaseURL($STRING$STRING$STRING$STRING$STRING)V",
)

/** The web page callbacks to listen to, and the extension's method for each. */
private val CALLBACKS = mapOf(
    "onPageStarted($WEB_VIEW${STRING}Landroid/graphics/Bitmap;)V" to "pageStarted",
    "onPageFinished($WEB_VIEW$STRING)V" to "pageFinished",
    "onReceivedError($WEB_VIEW${WEB_REQUEST}Landroid/webkit/WebResourceError;)V" to "pageError",
    "onReceivedHttpError($WEB_VIEW${WEB_REQUEST}Landroid/webkit/WebResourceResponse;)V" to "httpError",
    "onConsoleMessage(Landroid/webkit/ConsoleMessage;)Z" to "console",
)

private val diagnosticsResourcePatch = patch(description = "Adds the report's screen with an app icon of its own.") {
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("The manifest has no application element")
            fun element(tag: String, name: String) = document.createElement(tag).apply {
                setAttributeNS(ANDROID_NAMESPACE, "android:name", name)
            }
            application.appendChild(
                element("activity", SCREEN).apply {
                    setAttributeNS(ANDROID_NAMESPACE, "android:exported", "true")
                    setAttributeNS(ANDROID_NAMESPACE, "android:label", "Sigma Diagnose")
                    // A window of its own, so that chess.com stays where the fault is.
                    setAttributeNS(ANDROID_NAMESPACE, "android:taskAffinity", "app.noam.diagnose")
                    setAttributeNS(ANDROID_NAMESPACE, "android:theme", "@android:style/Theme.Material.NoActionBar")
                    appendChild(
                        document.createElement("intent-filter").apply {
                            appendChild(element("action", "android.intent.action.MAIN"))
                            appendChild(element("category", "android.intent.category.LAUNCHER"))
                        },
                    )
                },
            )
        }
    }
}

/**
 * Lets the extension write down which screens and web pages the app opens. The app's calls are sent through
 * a method that takes the same registers and makes the same call, so nothing else in the code moves.
 */
@Suppress("unused")
val diagnosticsPatch = bytecodePatch(
    name = "Diagnostics",
    description = "For tracking down a fault: writes down which screens and web pages the app opens, with which " +
        "link, which errors they report and where in the app they come from. Adds a second app icon, " +
        "\"Sigma Diagnose\", that shows the report and works without signing in. Names, mail addresses and values in " +
        "links are left out, and nothing is sent by itself. Leave it off unless you are asked for a report.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(extensionHookPatch, diagnosticsResourcePatch)

    hooks("Diagnostics", "diagnosticsPatched") {
        markFeaturePatched("diagnosticsPatched")

        val calls = mutableMapOf<String, MutableSet<String>>()
        val callbacks = mutableMapOf<String, MutableSet<String>>()
        classDefForEach { classDef ->
            if (classDef.type.startsWith("Lapp/noam/")) return@classDefForEach
            classDef.methods.forEach { method ->
                val instructions = method.implementation?.instructions ?: return@forEach
                val signature = method.signature()
                if (signature in CALLBACKS) callbacks.getOrPut(classDef.type) { mutableSetOf() } += signature
                if (instructions.any { watched(it, classDef.type) != null }) {
                    calls.getOrPut(classDef.type) { mutableSetOf() } += signature
                }
            }
        }

        var replaced = 0
        calls.forEach { (type, signatures) ->
            mutableClassDefBy(type).methods.filter { it.signature() in signatures }.forEach { method ->
                method.implementation!!.instructions.toList().forEachIndexed { index, instruction ->
                    val target = watched(instruction, type) ?: return@forEachIndexed
                    method.replaceInstruction(index, "${instruction.asStatic()}, $DIAGNOSTICS->$target")
                    replaced++
                }
            }
        }
        callbacks.forEach { (type, signatures) ->
            mutableClassDefBy(type).methods.filter { it.signature() in signatures }.forEach { method ->
                val parameters = method.parameterTypes.joinToString("")
                method.addInstructions(
                    0,
                    "invoke-static/range { p1 .. p${method.parameterTypes.size} }, " +
                        "$DIAGNOSTICS->${CALLBACKS.getValue(method.signature())}($parameters)V",
                )
            }
        }
        logger.info("Diagnostics: watching $replaced calls and ${callbacks.values.sumOf { it.size }} web page callbacks")
        if (replaced == 0) throw PatchException("Diagnostics found no web page calls to watch")
    }
}

internal fun Method.signature() = "$name(${parameterTypes.joinToString("")})$returnType"

/** The extension's method for a call worth watching, or null. */
private fun BytecodePatchContext.watched(instruction: Instruction, owner: String): String? {
    val opcode = instruction.opcode
    val virtual = opcode == Opcode.INVOKE_VIRTUAL || opcode == Opcode.INVOKE_VIRTUAL_RANGE
    val static = opcode == Opcode.INVOKE_STATIC || opcode == Opcode.INVOKE_STATIC_RANGE
    if (!virtual && !static) return null
    val call = (instruction as? ReferenceInstruction)?.reference as? MethodReference ?: return null
    val parameters = call.parameterTypes.joinToString("")
    if (static) {
        val parse = owner.startsWith("Lcom/chess/") && call.definingClass == "Landroid/net/Uri;" &&
            call.name == "parse" && parameters == STRING
        return if (parse) "parse($STRING)Landroid/net/Uri;" else null
    }
    if ("${call.name}($parameters)${call.returnType}" !in PAGE_CALLS || !isWebView(call.definingClass)) return null
    return "${call.name}($WEB_VIEW$parameters)V"
}

private fun BytecodePatchContext.isWebView(type: String): Boolean {
    var current: String? = type
    repeat(8) {
        if (current == WEB_VIEW) return true
        val name = current ?: return false
        current = classDefByOrNull { it.type == name }?.superclass
    }
    return false
}

/** The same registers, handed to a static method. */
internal fun Instruction.asStatic() = when (this) {
    is RegisterRangeInstruction -> "invoke-static/range { v$startRegister .. v${startRegister + registerCount - 1} }"
    is FiveRegisterInstruction ->
        listOf(registerC, registerD, registerE, registerF, registerG).take(registerCount)
            .joinToString(prefix = "invoke-static { ", postfix = " }") { "v$it" }
    else -> throw PatchException("Unexpected call: $opcode")
}
