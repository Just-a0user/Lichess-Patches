package app.noam.patches.chesscom.patternmemory

import app.morphe.patcher.patch.bytecodePatch
import app.noam.patches.chesscom.misc.settings.settingsPatch
import app.noam.patches.chesscom.shared.Constants
import app.noam.patches.chesscom.shared.markFeaturePatched
import app.noam.patches.chesscom.stockfish.stockfishPatch

/**
 * The coach lives entirely in the extension and hooks nothing in chess.com: it loads your finished
 * games from chess.com's public API, analyses the new ones with Stockfish and shows what keeps going
 * wrong. This patch only switches it on and brings the engine it analyses with.
 */
@Suppress("unused")
val patternMemoryPatch = bytecodePatch(
    name = "Pattern Memory Coach",
    description = "Finds the mistakes you keep making. After a game is over it loads your recent games from " +
        "chess.com's public data, analyses the ones chess.com has no review for with Stockfish on your phone " +
        "(or on your computer), sorts every mistake into a motif (hanging piece, fork, pin, skewer, missed " +
        "mate ...), counts them over many games with their trend, and turns your worst mistakes into puzzles. " +
        "Settings: More → Quwi's Patches → Pattern Memory Coach. Finished games only: nothing runs during a " +
        "game, and a game against a person on screen stops it. Needs the Stockfish analysis patch, which comes " +
        "with it.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(settingsPatch, stockfishPatch)

    execute {
        markFeaturePatched("patternMemoryPatched")
    }
}
