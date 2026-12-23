package app.noam.extension.chesscom.patternmemory;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Utils;

/** Hands a game or a position over as text: to the clipboard, or to another app you pick. */
final class Sharing {
    private Sharing() {}

    /**
     * @param fen  the position on screen, or null for the game alone
     * @param game its game, or null when only the position is known
     */
    static void show(Context context, String title, String fen, CoachGame game) {
        List<String> names = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (fen != null) {
            names.add("Stellung kopieren (FEN)");
            actions.add(() -> copy(context, fen));
        }
        if (game != null) {
            names.add("Partie kopieren (PGN)");
            actions.add(() -> copy(context, Pgn.of(game)));
        }
        names.add(fen != null ? "Stellung teilen" : "Partie teilen");
        actions.add(() -> send(context, fen != null ? Pgn.position(fen, title) : Pgn.of(game)));
        new AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle("Teilen")
            .setItems(names.toArray(new String[0]), (d, which) -> actions.get(which).run()).show();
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
