package app.noam.extension.chesscom.settings;

import android.app.Activity;
import android.content.SharedPreferences;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.patternmemory.CoachStyle;
import app.noam.extension.chesscom.patternmemory.PatternMemoryScreen;

/** The setup opens once, the first time chess.com's Home shows after patching. */
public final class Welcome {
    private static final String HOME_SCREEN = "com.chess.home.HomeActivity";
    private static final String SHOWN = "welcome_shown";
    /** The setup ended with "Analyse my games now", but the app had to restart first. */
    private static final String ANALYSE = "setup_analyse";

    private static boolean analyse;

    private Welcome() {}

    /** Every screen of the app, each time it comes to the front. Never throws into it. */
    public static void onScreenShown(Activity activity) {
        if (activity == null) return;
        try {
            CoachStyle.notice(activity);
            SettingsDialog.onScreenShown(activity);
            boolean home = activity.getClass().getName().equals(HOME_SCREEN);
            SharedPreferences preferences = Features.preferences();
            if (preferences == null) return;
            if (home && preferences.getBoolean(ANALYSE, false)) {
                preferences.edit().remove(ANALYSE).apply();
                analyse = true;
            }
            if (home || activity instanceof MorpheSettingsActivity && !((MorpheSettingsActivity) activity).settingUp()) {
                analyse(activity);
            }
            if (!home || preferences.getBoolean(SHOWN, false)) return;
            // Marked only once it really shows, so a screen that could not open yet comes back later.
            if (MorpheSettingsActivity.show(activity, Features.PAGE_WELCOME)) {
                // Someone new sees the news in the setup itself.
                News.seen();
                preferences.edit().putBoolean(SHOWN, true).apply();
            }
        } catch (Throwable t) {
            Utils.logError("The setup could not open", t);
        }
    }

    /** The coach should analyse as soon as the setup is off the screen. */
    static void analyseNext(boolean afterRestart) {
        SharedPreferences preferences = Features.preferences();
        if (!afterRestart || preferences == null) analyse = true;
        else preferences.edit().putBoolean(ANALYSE, true).apply();
    }

    /** For the setup in a dialog, under which no activity comes back to the front. */
    static void analyseNow() {
        Activity activity = Utils.resumedActivity();
        if (activity != null && !activity.isFinishing() && !(activity instanceof MorpheSettingsActivity)) analyse(activity);
    }

    private static void analyse(Activity activity) {
        if (!analyse) return;
        analyse = false;
        if (Features.patternMemoryPatched() && !GameReview.isLiveMatch(activity)) PatternMemoryScreen.analyse(activity);
    }
}
