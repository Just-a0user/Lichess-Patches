package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import app.noam.extension.chesscom.Utils;

/** Hands a game or a position over as text: to the clipboard, or to another app you pick. */
final class Sharing {
    private Sharing() {}

    /**
     * @param fen  the position on screen, or null for the game alone
     * @param game its game, or null when only the position is known
     */
    static void show(Activity context, String title, String fen, CoachGame game) {
        CoachDialog dialog = CoachDialog.of(context, "Teilen");
        if (dialog == null) return;
        if (fen != null) dialog.choice("board", "Stellung kopieren", "Als FEN, zum Beispiel für ein Analysebrett", null, () -> copy(context, fen));
        if (game != null) dialog.choice("list", "Partie kopieren", "Als PGN mit allen Zügen", null, () -> copy(context, Pgn.of(game)));
        dialog.choice("open", fen != null ? "Stellung teilen" : "Partie teilen", "An eine andere App", null,
            () -> send(context, fen != null ? Pgn.position(fen, title) : Pgn.of(game)));
        dialog.other("Abbrechen", null).open();
    }

    private static void copy(Context context, String text) {
        try {
            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("Schach", text));
            // Newer phones show what was copied themselves.
            if (Build.VERSION.SDK_INT < 33) Utils.toast("Kopiert");
        } catch (RuntimeException e) {
            Utils.logError("The text could not be copied", e);
            Utils.toast("Kopieren ging nicht.");
        }
    }

    private static void send(Context context, String text) {
        try {
            context.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text), null));
        } catch (RuntimeException e) {
            Utils.logError("The text could not be shared", e);
            Utils.toast("Teilen ging nicht.");
        }
    }
}
