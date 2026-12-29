package app.noam.extension.chesscom.settings;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Features;

/** What the latest version brought, in a few lines for the settings. Raise {@link #ID} with the next news. */
final class News {
    private static final int ID = 3;
    private static final String SEEN = "news_seen";

    private News() {}

    static List<String> lines() {
        List<String> lines = new ArrayList<>();
        boolean coach = Features.patternMemoryPatched();
        if (coach) lines.add(SettingsViews.t("One plan for today: the coach picks what fits your stage, mixed so that nothing gives the answer away.",
            "Ein Plan für heute: Der Coach sucht aus, was zu deiner Stufe passt, gemischt und ohne die Lösung zu verraten."));
        if (coach) lines.add(SettingsViews.t("\"Why not …?\": play any move while the coach explains and see what comes of it.",
            "\"Warum nicht …?\": Spiel bei einer Erklärung einen eigenen Zug und sieh, was danach passiert."));
        if (coach) lines.add(SettingsViews.t("The report only speaks of better or worse when it cannot be luck.",
            "Der Bericht sagt nur noch besser oder schlechter, wenn es kein Zufall sein kann."));
        return lines;
    }

    /** For people who had set the app up before this version; the setup itself shows everything new. */
    static boolean unseen() {
        SharedPreferences preferences = Features.preferences();
        return preferences != null && preferences.getInt(SEEN, 0) < ID;
    }

    static void seen() {
        SharedPreferences preferences = Features.preferences();
        if (preferences != null) preferences.edit().putInt(SEEN, ID).apply();
    }
}
