package app.noam.extension.chesscom.lichesspuzzle;

import android.content.Context;
import android.database.Cursor;

import app.noam.extension.chesscom.Utils;

import java.util.ArrayList;
import java.util.List;

/** Easy one-move puzzles from the pack on the phone, for the coach. Never on the main thread. */
public final class EasyPuzzles {
    private EasyPuzzles() {}

    /** Number, position, moves (the opponent's first, then yours) and rating of some puzzles up to that rating. */
    public static List<String[]> some(Context context, int rating, int count) {
        List<String[]> found = new ArrayList<>();
        try (Cursor cursor = PuzzleStore.get(context).getReadableDatabase().rawQuery("SELECT number, fen, moves, rating FROM puzzles "
                + "WHERE rating <= ? AND LENGTH(moves) <= 11 ORDER BY RANDOM() LIMIT ?",
                new String[]{String.valueOf(rating), String.valueOf(count)})) {
            while (cursor.moveToNext()) {
                found.add(new String[]{cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3)});
            }
        } catch (RuntimeException e) {
            Utils.logError("The easy puzzles could not be read", e);
        }
        return found;
    }
}
