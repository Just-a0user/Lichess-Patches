package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.diagnostics.Diagnostics;

/**
 * Notes when a part that hangs on chess.com's own code has really worked on this phone, so the self-test can say so.
 * Kept until the app is installed anew; only what and when, never whose.
 */
public final class Proof {
    public static final String NAME = "name", BUBBLE = "bubble", WHY = "why", HISTORY = "history", RECAP = "recap", POST = "post", BOARD = "board",
        WALK = "walk", REVIEW = "review";

    /** Already written since the app started: the hooks run often. */
    private static final Set<String> WRITTEN = ConcurrentHashMap.newKeySet();

    private Proof() {}

    /** Never throws: it is called from inside chess.com's code. */
    public static void seen(String what) {
        try {
            SharedPreferences preferences = Features.preferences();
            if (preferences == null || !WRITTEN.add(what)) return;
            preferences.edit().putLong("proof_" + what, System.currentTimeMillis()).apply();
        } catch (Throwable ignored) {
            // Only the self-test would have liked to know.
        }
    }

    /** Notes why it did not work, for the self-test; never throws. */
    public static void failed(String what, Throwable t) {
        try {
            StringBuilder text = new StringBuilder(t.getClass().getSimpleName()).append(": ").append(t.getMessage());
            int lines = 0;
            for (StackTraceElement at : t.getStackTrace()) {
                if (lines++ == 4) break;
                text.append(" < ").append(at.getClassName().replace("app.noam.extension.chesscom.", "")).append('.').append(at.getMethodName())
                    .append(':').append(at.getLineNumber());
            }
            Diagnostics.note(what + " fehlgeschlagen: " + text);
            SharedPreferences preferences = Features.preferences();
            if (preferences == null) return;
            WRITTEN.remove(what);
            preferences.edit().putLong("problem_at_" + what, System.currentTimeMillis()).putString("problem_" + what, text.toString()).apply();
        } catch (Throwable ignored) {
            // Only the self-test would have liked to know.
        }
    }

    /** Why it did not work the last time; null when it has worked since or was never tried. */
    static String problem(Context context, String what) {
        SharedPreferences preferences = Features.preferences();
        if (preferences == null) return null;
        long at = preferences.getLong("problem_at_" + what, 0);
        return at == 0 || at < when(context, what) || at < installed(context) ? null : preferences.getString("problem_" + what, null);
    }

    private static long installed(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).lastUpdateTime;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    /** When it last worked since this version of the app was installed, in milliseconds; 0 when it has not yet. */
    static long when(Context context, String what) {
        SharedPreferences preferences = Features.preferences();
        long at = preferences == null ? 0 : preferences.getLong("proof_" + what, 0);
        return at >= installed(context) ? at : 0;
    }
}
