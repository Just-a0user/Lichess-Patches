package app.noam.patches.chesscom.patternmemory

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

private val patternMemoryResourcePatch = patch(
    description = "Adds the Puzzles tab tile's text and lets the app find the phone's speech engine.",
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
        "out loud. Settings: More → Quwi's Patches → Pattern Memory Coach. Finished games only: nothing runs " +
        "during a game, and a game against a person on screen stops it. Needs the Stockfish analysis and " +
        "Lichess Puzzles patches, which come with it.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(settingsPatch, stockfishPatch, lichessPuzzlesPatch, patternMemoryResourcePatch)

    execute {
        markFeaturePatched("patternMemoryPatched")
    }
}
