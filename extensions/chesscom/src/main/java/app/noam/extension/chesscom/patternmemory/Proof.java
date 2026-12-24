package app.noam.extension.chesscom.patternmemory;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import app.noam.extension.chesscom.Features;

/**
 * Notes when a part that hangs on chess.com's own code has really worked on this phone, so the self-test can say so.
 * Kept until the app is installed anew; only what and when, never whose.
 */
public final class Proof {
    public static final String NAME = "name", BUBBLE = "bubble", WHY = "why", HISTORY = "history", RECAP = "recap", POST = "post", BOARD = "board",
        WALK = "walk";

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

    /** When it last worked since this version of the app was installed, in milliseconds; 0 when it has not yet. */
    static long when(Context context, String what) {
        SharedPreferences preferences = Features.preferences();
        long at = preferences == null ? 0 : preferences.getLong("proof_" + what, 0);
        try {
            long installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).lastUpdateTime;
            return at >= installed ? at : 0;
        } catch (PackageManager.NameNotFoundException e) {
            return at;
        }
    }
}
