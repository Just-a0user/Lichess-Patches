package app.morphe.extension.chess.coach

import android.app.Application
import android.content.Context
import android.content.Intent

/** Entry point called from the patched game-over handler. Post-game only. */
object CoachExtension {

    @JvmStatic
    fun onGameEnd(game: Any?) {
        val context = appContext() ?: return
        val pgn = extractPgn(game) ?: return
        Thread {
            // TODO: StockfishAnalyzer.analyzeGame(pgn) -> PatternMemoryDb
        }.start()
    }

    @JvmStatic
    fun openCoachTab(context: Context) {
        context.startActivity(
            Intent(context, CoachReportActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    // The extension has no Context of its own.
    private fun appContext(): Application? = try {
        Class.forName("android.app.ActivityThread")
            .getMethod("currentApplication")
            .invoke(null) as? Application
    } catch (e: Exception) {
        null
    }

    // FILL: PGN field name in Chess.com's game object (found via smali)
    private fun extractPgn(game: Any?): String? = null
}
