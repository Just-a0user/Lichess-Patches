package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.widget.RemoteViews;

import java.util.List;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.settings.MorpheSettingsActivity;

/**
 * The home screen's puzzle of the day from your own games, with your streak; a tap opens it. The patch adds it to the
 * manifest together with its layout. It only shows what the coach put aside when it was last open ({@link Daily}).
 */
public final class CoachWidget extends AppWidgetProvider {
    private static final int SIDE = 480, LIGHT = 0xFFEBECD0, DARK = 0xFF739552;

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        draw(context, manager, ids);
    }

    /** Draws every widget again. Never throws: it runs at the start of the app and after each puzzle. */
    public static void refresh(Context context) {
        if (context == null || !Features.patternMemoryPatched()) return;
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            if (manager == null) return;
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, CoachWidget.class));
            if (ids != null && ids.length > 0) draw(context, manager, ids);
        } catch (Throwable t) {
            Utils.logError("The widget could not be refreshed", t);
        }
    }

    private static void draw(Context context, AppWidgetManager manager, int[] ids) {
        try {
            int layout = context.getResources().getIdentifier("morphe_coach_widget", "layout", Utils.resourcePackage(context));
            if (layout == 0) return;
            RemoteViews views = new RemoteViews(context.getPackageName(), layout);
            Daily daily = CoachSettings.daily();
            Daily.Entry entry = daily.today(CoachSettings.today());
            views.setImageViewBitmap(android.R.id.icon, picture(entry == null ? FenReplay.START : entry.fen, entry == null || entry.white));
            views.setTextViewText(android.R.id.text1, title(entry, daily.solved(CoachSettings.today())));
            int streak = Practice.today().streak();
            views.setTextViewText(android.R.id.text2, entry == null ? "Öffne den Coach" : streak == 0 ? "Aus deiner Partie"
                : streak + (streak == 1 ? " Tag dabei" : " Tage in Folge"));
            Intent open = new Intent(context, MorpheSettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(MorpheSettingsActivity.EXTRA_PAGE, Features.PAGE_PATTERN_MEMORY)
                .putExtra(MorpheSettingsActivity.EXTRA_DAILY, true);
            views.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(context, 0x4E44, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            manager.updateAppWidget(ids, views);
        } catch (Throwable t) {
            Utils.logError("The widget could not be drawn", t);
        }
    }

    static String title(Daily.Entry entry, boolean solved) {
        return entry == null ? "Noch kein Puzzle" : solved ? "Heute gelöst ✓" : entry.white ? "Weiß am Zug" : "Schwarz am Zug";
    }

    static Bitmap picture(String fen, boolean white) {
        Bitmap bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        char[] board = BoardUtil.parseBoard(fen);
        float cell = SIDE / 8f;
        for (int square = 0; square < 64; square++) {
            int at = white ? square : 63 - square;
            float left = square % 8 * cell, top = square / 8 * cell;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((square / 8 + square % 8) % 2 == 0 ? LIGHT : DARK);
            canvas.drawRect(left, top, left + cell, top + cell, paint);
            if (board[at] != '.') BoardView.drawPiece(canvas, paint, board[at], left, top, cell);
        }
        return bitmap;
    }

    /** Keeps puzzles for the next days once the coach has worked them out. */
    static void keep(Context context, List<Puzzle> puzzles) {
        long today = CoachSettings.today();
        Daily daily = CoachSettings.daily();
        daily.fill(CoachSettings.repetition().today(puzzles, CoachSettings.donePuzzles(), today, Daily.DAYS), today);
        CoachSettings.setDaily(daily);
        refresh(context);
    }

    static boolean canAdd(Context context) {
        if (Build.VERSION.SDK_INT < 26) return false;
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        return manager != null && manager.isRequestPinAppWidgetSupported();
    }

    /** Lets the home screen ask where to put it. */
    static void add(Activity activity) {
        boolean asked = false;
        try {
            asked = canAdd(activity) && AppWidgetManager.getInstance(activity).requestPinAppWidget(
                new ComponentName(activity, CoachWidget.class), null, null);
        } catch (RuntimeException e) {
            Utils.logError("The widget could not be offered", e);
        }
        if (!asked) Utils.toast("Halte eine freie Stelle auf dem Startbildschirm gedrückt und such unter Widgets nach Chess.com.");
    }
}
