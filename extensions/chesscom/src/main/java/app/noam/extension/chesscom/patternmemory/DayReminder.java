package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.Calendar;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;

/**
 * One notification a day at the hour you chose, only while the day's plan is not done. Added by the patch; set
 * again whenever the app starts, because Android forgets it at a restart of the phone.
 */
public final class DayReminder extends BroadcastReceiver {
    private static final String CHANNEL = "coach_day";
    private static final int ID = 0x4E43;

    /** Sets the next reminder, or takes it back when it is off. Never throws: it runs at the start of the app. */
    public static void schedule(Context context) {
        try {
            if (!Features.patternMemoryPatched()) return;
            AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            PendingIntent intent = PendingIntent.getBroadcast(context, ID, new Intent(context, DayReminder.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            int hour = CoachSettings.reminderHour();
            if (hour == 0 || !Features.isEnabled(Features.PATTERN_MEMORY)) {
                alarms.cancel(intent);
                return;
            }
            Calendar next = Calendar.getInstance();
            next.set(Calendar.HOUR_OF_DAY, hour);
            next.set(Calendar.MINUTE, 0);
            next.set(Calendar.SECOND, 0);
            if (next.getTimeInMillis() <= System.currentTimeMillis()) next.add(Calendar.DAY_OF_YEAR, 1);
            // Not to the minute, so it needs no permission.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), intent);
        } catch (Throwable t) {
            Utils.logError("The daily reminder could not be set", t);
        }
    }

    /** Asks for notifications where Android wants that, then sets the reminder. */
    public static void changed(Activity activity) {
        if (activity == null) return;
        if (CoachSettings.reminderHour() != 0 && Build.VERSION.SDK_INT >= 33
            && activity.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 0);
        }
        schedule(activity.getApplicationContext());
    }

    @Override
    public void onReceive(Context context, Intent received) {
        schedule(context);
        try {
            DayPlan plan = Practice.today();
            if (CoachSettings.reminderHour() == 0 || plan.finishedToday()) return;
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Tagesplan des Coaches",
                    NotificationManager.IMPORTANCE_DEFAULT));
                builder = new Notification.Builder(context, CHANNEL);
            } else {
                builder = new Notification.Builder(context);
            }
            Intent open = new Intent(context, app.noam.extension.chesscom.settings.MorpheSettingsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(app.noam.extension.chesscom.settings.MorpheSettingsActivity.EXTRA_PAGE, Features.PAGE_PATTERN_MEMORY)
                .putExtra(app.noam.extension.chesscom.settings.MorpheSettingsActivity.EXTRA_DAY, true);
            builder.setContentIntent(PendingIntent.getActivity(context, ID, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            int streak = plan.streak();
            manager.notify(ID, builder.setContentTitle("Dein Tagesplan wartet")
                .setContentText(streak > 1 ? "Etwa 10 Minuten, dann sind es " + (streak + 1) + " Tage in Folge."
                    : "Etwa 10 Minuten mit deinen eigenen Partien.")
                .setSmallIcon(android.R.drawable.ic_popup_reminder).setAutoCancel(true).build());
        } catch (Throwable t) {
            Utils.logError("The daily reminder could not be shown", t);
        }
    }
}
