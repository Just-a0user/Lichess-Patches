package app.noam.extension.chesscom.patternmemory;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import app.noam.extension.chesscom.Utils;

/** Keeps the overnight analysis alive in the background and shows how far it is. Added by the patch. */
public final class OvernightService extends Service {
    private static final String CHANNEL = "coach_overnight", CHANNEL_DONE = "coach_overnight_done";
    private static final int ID = 0x4E41, ID_DONE = 0x4E42;
    private static final String STOP = "app.noam.extension.chesscom.OVERNIGHT_STOP";
    private static final long REFRESH_MS = 5_000;

    /** Whether it runs in the background; otherwise only while the app is open. */
    static volatile boolean active;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private String shown = "";

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            if (!Overnight.isRunning()) {
                end();
                return;
            }
            String now = title() + text() + (int) (Overnight.fraction() * 100);
            if (!now.equals(shown)) {
                shown = now;
                manager(OvernightService.this).notify(ID, progress());
            }
            handler.postDelayed(this, REFRESH_MS);
        }
    };

    static void start(Context context) {
        active = false;
        // Without its permission Android would end the whole app, so then it stays a foreground-only run.
        if (Build.VERSION.SDK_INT >= 34 && context.checkSelfPermission(
                "android.permission.FOREGROUND_SERVICE_SPECIAL_USE") != PackageManager.PERMISSION_GRANTED) {
            Utils.log("Overnight analysis: no background permission in this install");
            return;
        }
        try {
            Intent intent = new Intent(context, OvernightService.class);
            if (Build.VERSION.SDK_INT >= 26) active = context.startForegroundService(intent) != null;
            else active = context.startService(intent) != null;
        } catch (RuntimeException e) {
            Utils.logError("The overnight service did not start", e);
        }
    }

    /** The result, as a notification that stays until it is read. */
    static void finished(Context context, String result) {
        try {
            channels(context);
            manager(context).notify(ID_DONE, builder(context, CHANNEL_DONE).setContentTitle("Nacht-Analyse fertig")
                .setContentText(result).setStyle(new Notification.BigTextStyle().bigText(result))
                .setSmallIcon(android.R.drawable.stat_sys_download_done).setAutoCancel(true).build());
        } catch (RuntimeException e) {
            Utils.logError("The overnight result could not be shown", e);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && STOP.equals(intent.getAction())) Overnight.stop();
        channels(this);
        try {
            // Always first: Android ends an app whose service does not go to the foreground.
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ID, progress(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(ID, progress());
            }
        } catch (RuntimeException e) {
            Utils.logError("The overnight service could not go to the foreground", e);
            active = false;
            stopSelf();
            return START_NOT_STICKY;
        }
        handler.removeCallbacks(refresh);
        handler.post(refresh);
        return START_NOT_STICKY;
    }

    private void end() {
        active = false;
        handler.removeCallbacks(refresh);
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        else stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        active = false;
        handler.removeCallbacks(refresh);
        super.onDestroy();
    }

    private Notification progress() {
        Notification.Builder builder = builder(this, CHANNEL).setContentTitle(title()).setContentText(text())
            .setSmallIcon(android.R.drawable.stat_notify_sync).setOngoing(true).setOnlyAlertOnce(true)
            .setProgress(100, (int) (Overnight.fraction() * 100), Overnight.games == 0);
        Intent stop = new Intent(this, OvernightService.class).setAction(STOP);
        builder.addAction(new Notification.Action.Builder(null, "Beenden",
            PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_IMMUTABLE)).build());
        return builder.build();
    }

    private static String title() {
        String position = Overnight.position();
        return position.isEmpty() ? "Nacht-Analyse" : "Nacht-Analyse: " + position;
    }

    private static String text() {
        StringBuilder out = new StringBuilder(Overnight.status);
        for (String part : new String[]{Overnight.temperature(), Overnight.timeLeft()}) {
            if (!part.isEmpty()) out.append(" · ").append(part);
        }
        return out.toString();
    }

    private static NotificationManager manager(Context context) {
        return (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private static void channels(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        manager(context).createNotificationChannel(new NotificationChannel(CHANNEL, "Nacht-Analyse läuft",
            NotificationManager.IMPORTANCE_LOW));
        NotificationChannel done = new NotificationChannel(CHANNEL_DONE, "Nacht-Analyse fertig",
            NotificationManager.IMPORTANCE_LOW);
        done.setDescription("Kommt ohne Ton, damit sie dich nicht weckt.");
        manager(context).createNotificationChannel(done);
    }

    private static Notification.Builder builder(Context context, String channel) {
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(context, channel)
            : new Notification.Builder(context);
        Intent open = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (open != null) {
            builder.setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE));
        }
        return builder;
    }
}
