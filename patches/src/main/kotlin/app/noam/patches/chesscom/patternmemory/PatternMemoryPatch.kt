package app.noam.patches.chesscom.patternmemory

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import app.noam.patches.chesscom.lichesspuzzle.lichessPuzzlesPatch
import app.noam.patches.chesscom.misc.settings.settingsPatch
import app.noam.patches.chesscom.shared.Constants
import app.noam.patches.chesscom.shared.markFeaturePatched
import app.noam.patches.chesscom.stockfish.stockfishPatch
import org.w3c.dom.Element

private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

/** Runs the overnight analysis in the background; the class is in the extension. */
private const val OVERNIGHT_SERVICE = "app.noam.extension.chesscom.patternmemory.OvernightService"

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
            document.documentElement.appendChild(
                document.createElement("string").apply {
                    setAttribute("name", "morphe_coach_puzzles")
                    textContent = "Meine Fehler-Puzzles"
                },
            )
        }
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

/**
 * The coach hooks nothing in a running game. It loads your finished games from chess.com's public
 * API, analyses the new ones with Stockfish, shows what keeps going wrong, and puts your worst
 * mistakes into the Puzzles tab as a tile that plays on chess.com's own board. This patch switches
 * it on and brings what it needs: the engine, the Puzzles tab's hooks and the voice's permission.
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
        "temperature and runs in the background. Settings: More → Quwi's Patches → Pattern Memory Coach. " +
        "Finished games only: nothing runs during a game, and a game against a person on screen stops it. Needs the Stockfish analysis and " +
        "Lichess Puzzles patches, which come with it.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(settingsPatch, stockfishPatch, lichessPuzzlesPatch, patternMemoryResourcePatch)

    execute {
        markFeaturePatched("patternMemoryPatched")
    }
}
