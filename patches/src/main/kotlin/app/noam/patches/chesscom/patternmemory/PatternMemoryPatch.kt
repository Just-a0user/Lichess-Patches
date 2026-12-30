package app.noam.patches.chesscom.patternmemory

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceFile
import app.noam.patches.chesscom.arrows.addString
import app.noam.patches.chesscom.arrows.arrowsReviewsPatch
import app.noam.patches.chesscom.home.HomeContentToStringFingerprint
import app.noam.patches.chesscom.lichesspuzzle.lichessPuzzlesPatch
import app.noam.patches.chesscom.misc.settings.settingsPatch
import app.noam.patches.chesscom.shared.Constants
import app.noam.patches.chesscom.shared.hooks
import app.noam.patches.chesscom.shared.markFeaturePatched
import app.noam.patches.chesscom.shared.returnString
import app.noam.patches.chesscom.stockfish.stockfishPatch
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import java.util.logging.Logger
import org.w3c.dom.Element

private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

/** Runs the overnight analysis in the background; the class is in the extension. */
private const val OVERNIGHT_SERVICE = "app.noam.extension.chesscom.patternmemory.OvernightService"

/** Shows the daily reminder; the class is in the extension. */
private const val DAY_REMINDER = "app.noam.extension.chesscom.patternmemory.DayReminder"

/** The puzzle of the day on the home screen; the class is in the extension. */
private const val COACH_WIDGET = "app.noam.extension.chesscom.patternmemory.CoachWidget"

private const val SESSION_STORE = "Lcom/chess/net/v1/users/SessionStore;"
private const val COACH_USER = "${Constants.EXTENSION_PACKAGE}/patternmemory/CoachUser;"
private const val ACCURACIES = "${Constants.EXTENSION_PACKAGE}/patternmemory/Accuracies;"

private val logger = Logger.getLogger("PatternMemoryCoach")

private val OVERNIGHT_PERMISSIONS = listOf(
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.WAKE_LOCK",
)

private val patternMemoryResourcePatch = patch(
    description = "Adds the Puzzles tab tile's text, lets the app find the phone's speech engine and declares " +
        "the overnight analysis.",
) {
    execute {
        document("res/values/strings.xml").use { document ->
            document.addString("morphe_coach_puzzles", "Meine Fehler-Puzzles")
            document.addString("morphe_coach_why", "Warum?")
            document.addString("morphe_coach_widget", "Coach: Puzzle des Tages")
        }
        resourceFile("res/layout/morphe_coach_widget.xml", false).apply { parentFile.mkdirs() }.writeText(WIDGET_LAYOUT)
        resourceFile("res/xml/morphe_coach_widget_info.xml", false).apply { parentFile.mkdirs() }.writeText(WIDGET_INFO)
        // Android 11+ hides other apps from an app unless it asks; the voice needs the speech engine.
        document("AndroidManifest.xml").use { document ->
            val manifest = document.documentElement
            val queries = (document.getElementsByTagName("queries").item(0) as? Element)
                ?: document.createElement("queries").also { manifest.appendChild(it) }
            queries.appendChild(
                document.createElement("intent").apply {
                    appendChild(
                        document.createElement("action").apply {
                            setAttributeNS(ANDROID_NAMESPACE, "android:name", "android.intent.action.TTS_SERVICE")
                        },
                    )
                },
            )

            val permissions = document.getElementsByTagName("uses-permission").let { nodes ->
                (0 until nodes.length).map { (nodes.item(it) as Element).getAttribute("android:name") }
            }
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("The manifest has no application element")
            (OVERNIGHT_PERMISSIONS - permissions.toSet()).forEach { permission ->
                manifest.insertBefore(
                    document.createElement("uses-permission").apply {
                        setAttributeNS(ANDROID_NAMESPACE, "android:name", permission)
                    },
                    application,
                )
            }
            application.appendChild(
                document.createElement("receiver").apply {
                    setAttributeNS(ANDROID_NAMESPACE, "android:name", DAY_REMINDER)
                    setAttributeNS(ANDROID_NAMESPACE, "android:exported", "false")
                },
            )
            application.appendChild(
                document.createElement("receiver").apply {
                    setAttributeNS(ANDROID_NAMESPACE, "android:name", COACH_WIDGET)
                    setAttributeNS(ANDROID_NAMESPACE, "android:exported", "false")
                    setAttributeNS(ANDROID_NAMESPACE, "android:label", "@string/morphe_coach_widget")
                    appendChild(
                        document.createElement("intent-filter").apply {
                            appendChild(
                                document.createElement("action").apply {
                                    setAttributeNS(
                                        ANDROID_NAMESPACE,
                                        "android:name",
                                        "android.appwidget.action.APPWIDGET_UPDATE",
                                    )
                                },
                            )
                        },
                    )
                    appendChild(
                        document.createElement("meta-data").apply {
                            setAttributeNS(ANDROID_NAMESPACE, "android:name", "android.appwidget.provider")
                            setAttributeNS(ANDROID_NAMESPACE, "android:resource", "@xml/morphe_coach_widget_info")
                        },
                    )
                },
            )
            application.appendChild(
                document.createElement("service").apply {
                    setAttributeNS(ANDROID_NAMESPACE, "android:name", OVERNIGHT_SERVICE)
                    setAttributeNS(ANDROID_NAMESPACE, "android:exported", "false")
                    // The other types either stop after six hours or stand for something else.
                    setAttributeNS(ANDROID_NAMESPACE, "android:foregroundServiceType", "specialUse")
                    appendChild(
                        document.createElement("property").apply {
                            setAttributeNS(
                                ANDROID_NAMESPACE,
                                "android:name",
                                "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE",
                            )
                            setAttributeNS(
                                ANDROID_NAMESPACE,
                                "android:value",
                                "Analyses finished chess games on the phone, started by hand",
                            )
                        },
                    )
                },
            )
        }
    }
}

/** The framework's own ids, so the app gets no new ones. */
private val WIDGET_LAYOUT = """
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@android:id/background"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="#FF262421"
    android:gravity="center"
    android:orientation="vertical"
    android:padding="8dp">
    <ImageView
        android:id="@android:id/icon"
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1"
        android:contentDescription="@string/morphe_coach_widget"
        android:scaleType="fitCenter" />
    <TextView
        android:id="@android:id/text1"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="4dp"
        android:ellipsize="end"
        android:maxLines="1"
        android:textColor="#FFFFFFFF"
        android:textSize="14sp"
        android:textStyle="bold" />
    <TextView
        android:id="@android:id/text2"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:ellipsize="end"
        android:maxLines="1"
        android:textColor="#FFC3C2C1"
        android:textSize="12sp" />
</LinearLayout>
""".trimIndent()

private val WIDGET_INFO = """
<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:initialLayout="@layout/morphe_coach_widget"
    android:minWidth="110dp"
    android:minHeight="140dp"
    android:minResizeWidth="110dp"
    android:minResizeHeight="110dp"
    android:resizeMode="horizontal|vertical"
    android:updatePeriodMillis="14400000"
    android:widgetCategory="home_screen" />
""".trimIndent()

/**
 * The coach hooks nothing in a running game. It loads your finished games from chess.com's public
 * API, analyses the new ones with Stockfish, shows what keeps going wrong, and puts your worst
 * mistakes into the Puzzles tab as a tile that plays on chess.com's own board. This patch switches
 * it on and brings what it needs: the engine, the Puzzles tab's hooks, Game Review's bottom bar for
 * the coach's button and the voice's permission. Two smaller hooks may miss on another version without
 * failing the patch: the signed-in name (else it is asked for) and the accuracy in the game history.
 */
@Suppress("unused")
val patternMemoryPatch = bytecodePatch(
    name = "Pattern Memory Coach",
    description = "Finds the mistakes you keep making. After a game is over it loads your recent games from " +
        "chess.com's public data, analyses the ones chess.com has no review for with Stockfish on your phone " +
        "(or on your computer), sorts every mistake into a motif (hanging piece, fork, pin, skewer, missed " +
        "mate ...), counts them over many games with their trend, and turns your worst mistakes into puzzles: " +
        "a tile in the Puzzles tab plays them on chess.com's own board, and the coach can explain each one " +
        "out loud. Mistakes you repeat come back after 1, 3 and 7 days, on a board of its own that takes every " +
        "equally good move. An overnight analysis goes deeper with all of the phone's power, watches the " +
        "temperature and runs in the background. A button in Game Review's bottom bar explains the move on " +
        "the board, and games without a review by chess.com show their accuracy from Stockfish. Settings: More → Sigma Patches → Pattern Memory Coach. " +
        "Finished games only: nothing runs during a game, and a game against a person on screen stops it. Needs the Stockfish analysis, " +
        "Lichess Puzzles and Arrows in reviews patches, which come with it.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(settingsPatch, stockfishPatch, lichessPuzzlesPatch, arrowsReviewsPatch, patternMemoryResourcePatch)

    hooks("Pattern Memory Coach", "patternMemoryPatched", keep = true) {
        markFeaturePatched("patternMemoryPatched")
        if (!hookSession()) logger.warning("Pattern Memory Coach: the session was not found, the name may have to be typed in")
        val models = hookAccuracyModels()
        if (models.isEmpty()) logger.warning("Pattern Memory Coach: no class with a game's accuracy was found")
        else logger.info("Pattern Memory Coach: the accuracy goes into ${models.joinToString("; ")}")
        if (!hookHistory()) logger.warning("Pattern Memory Coach: the game history was not found, it stays without local accuracy")
    }
}

/** Hands the app's session to the extension as it is created, right after its super constructor. */
context(context: BytecodePatchContext)
private fun hookSession(): Boolean {
    val stores = mutableListOf<String>()
    context.classDefForEach { classDef -> if (SESSION_STORE in classDef.interfaces) stores += classDef.type }
    var hooked = false
    stores.forEach { type ->
        val classDef = context.mutableClassDefBy(type)
        classDef.methods.filter { it.name == "<init>" }.forEach { constructor ->
            val instructions = constructor.implementation?.instructions?.toList() ?: return@forEach
            val index = instructions.indexOfFirst { instruction ->
                val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
                reference?.name == "<init>" && reference.definingClass == classDef.superclass
            }
            val register = when (val call = instructions.getOrNull(index)) {
                is RegisterRangeInstruction -> call.startRegister
                is FiveRegisterInstruction -> call.registerC
                else -> return@forEach
            }
            constructor.addInstructions(
                index + 1,
                "invoke-static/range { v$register .. v$register }, $COACH_USER->session(Ljava/lang/Object;)V",
            )
            hooked = true
        }
    }
    return hooked
}

/** The fields a data class prints, by the names it prints: what obfuscation left of a Kotlin toString(). */
private fun ClassDef.printedFields(): Map<String, String> {
    val code = methods.firstOrNull { it.name == "toString" && it.parameterTypes.isEmpty() }
        ?.implementation?.instructions ?: return emptyMap()
    val names = mutableMapOf<Int, String>()
    val fields = mutableMapOf<Int, String>()
    val printed = linkedMapOf<String, String>()
    var pending: String? = null
    var called: String? = null
    code.forEach { instruction ->
        val reference = (instruction as? ReferenceInstruction)?.reference
        val target = (instruction as? OneRegisterInstruction)?.registerA
        when {
            reference is StringReference && target != null -> {
                fields.remove(target)
                names[target] = reference.string
            }
            reference is FieldReference && instruction.opcode.name.startsWith("iget") && target != null -> {
                names.remove(target)
                if (reference.definingClass == type) fields[target] = reference.name else fields.remove(target)
            }
            reference is MethodReference -> {
                val registers = when (instruction) {
                    is FiveRegisterInstruction -> with(instruction) {
                        listOf(registerC, registerD, registerE, registerF, registerG).take(registerCount)
                    }
                    is RegisterRangeInstruction -> with(instruction) { (startRegister until startRegister + registerCount).toList() }
                    else -> emptyList()
                }
                // String.valueOf(field) and the like: the result stands for the field.
                called = if (reference.name == "valueOf" || reference.name == "toString") registers.firstNotNullOfOrNull(fields::get) else null
                if (called == null) {
                    registers.forEach { register ->
                        names[register]?.let { text -> LABEL.find(text)?.let { pending = it.groupValues[1] } }
                        val name = pending
                        val field = fields[register]
                        if (name != null && field != null) {
                            printed[name] = field
                            pending = null
                        }
                    }
                }
            }
            instruction.opcode.name.startsWith("move-result") && target != null -> {
                names.remove(target)
                val field = called
                if (field != null) fields[target] = field else fields.remove(target)
                called = null
            }
        }
    }
    return printed
}

private val LABEL = Regex("""(?:^|[ (])(\w+)=$""")
private val ACCURACY = Regex("(?i).*(accurac|caps).*")

/**
 * Shows the extension every object the app makes that holds an accuracy, right after its last field is set; the
 * extension only fills in a game it knows. The app then draws the coach's accuracy the way it draws its own. Returns what was hooked.
 */
context(context: BytecodePatchContext)
private fun hookAccuracyModels(): List<String> {
    val models = mutableMapOf<String, Map<String, String>>()
    context.classDefForEach { classDef ->
        // The review engine's own classes carry no game number and print whole analyses.
        if (classDef.type.startsWith("Lapp/noam/") || classDef.type.startsWith("Lcom/chess/compengine/")) return@classDefForEach
        val fields = classDef.printedFields()
        if (fields.keys.any(ACCURACY::matches)) models[classDef.type] = fields
    }
    val hooked = models.filter { (type, _) ->
        var found = false
        context.mutableClassDefBy(type).methods.filter { it.name == "<init>" }.forEach { constructor ->
            val instructions = constructor.implementation?.instructions?.toList() ?: return@forEach
            val index = instructions.indexOfLast { instruction ->
                instruction.opcode.name.startsWith("iput") &&
                    ((instruction as? ReferenceInstruction)?.reference as? FieldReference)?.definingClass == type
            }
            // The register that still holds the object, whatever happened to the others.
            val register = (instructions.getOrNull(index) as? TwoRegisterInstruction)?.registerB ?: return@forEach
            constructor.addInstructions(
                index + 1,
                "invoke-static/range { v$register .. v$register }, $ACCURACIES->entry(Ljava/lang/Object;)V",
            )
            found = true
        }
        found
    }
    val layouts = hooked.entries.joinToString("|") { (type, fields) ->
        type.substring(1, type.length - 1).replace('/', '.') + ":" + fields.entries.joinToString(",") { "${it.key}=${it.value}" }
    }
    context.mutableClassDefBy(ACCURACIES).methods.first { it.name == "layouts" }.returnString(layouts)
    return hooked.map { (type, fields) -> "$type (${fields.keys.filter(ACCURACY::matches).joinToString()})" }
}

/** Shows the extension the Home screen's game history before the redesigned Home draws it. */
context(context: BytecodePatchContext)
private fun hookHistory(): Boolean {
    val content = HomeContentToStringFingerprint.matchOrNull()?.originalClassDef ?: return false
    val constructor = context.mutableClassDefBy(content).methods.filter { it.name == "<init>" }
        .maxByOrNull { it.parameterTypes.size } ?: return false
    // long and double take two registers.
    var register = 1
    constructor.parameterTypes.map(CharSequence::toString).forEach { type ->
        if (context.prints(type, "GameHistorySection(")) {
            constructor.addInstructions(
                0,
                "invoke-static/range { p$register .. p$register }, $ACCURACIES->history(Ljava/lang/Object;)V",
            )
            return true
        }
        register += if (type == "J" || type == "D") 2 else 1
    }
    return false
}

/** Whether a class's toString() has a text that starts like this. */
private fun BytecodePatchContext.prints(type: String, prefix: String): Boolean =
    classDefByOrNull { it.type == type }?.methods?.firstOrNull { it.name == "toString" }
        ?.implementation?.instructions?.any {
            ((it as? ReferenceInstruction)?.reference as? StringReference)?.string?.startsWith(prefix) == true
        } == true
