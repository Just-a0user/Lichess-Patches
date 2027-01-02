package app.noam.extension.chesscom.misc;

import android.content.Context;
import android.content.pm.PackageManager;

/** The clone's file providers have other names than the ones written in chess.com's code. */
public final class CloneProvider {
    private static final String ORIGINAL = "com.chess";

    private CloneProvider() {}

    /** The name the provider really has; the one asked for when there is no better one. */
    public static String authority(Context context, String asked) {
        try {
            String own = context.getPackageName();
            if (asked == null || ORIGINAL.equals(own) || has(context, asked)) return asked;
            // As ClonePatch.kt renames them.
            String[] names = {own + "_" + asked, asked.startsWith(ORIGINAL + ".") ? own + asked.substring(ORIGINAL.length()) : asked};
            for (String name : names) if (has(context, name)) return name;
        } catch (RuntimeException e) {
            // Without an answer the app asks as it always did.
        }
        return asked;
    }

    /** Only this app's own provider counts: the real chess.com may be installed beside it. */
    private static boolean has(Context context, String authority) {
        android.content.pm.ProviderInfo info = context.getPackageManager()
            .resolveContentProvider(authority, PackageManager.MATCH_DISABLED_COMPONENTS);
        return info != null && context.getPackageName().equals(info.packageName);
    }
}
