package app.noam.extension.chesscom.settings;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Features;

/** What the latest version brought, in a few lines for the settings. Raise {@link #ID} with the next news. */
final class News {
    private static final int ID = 4;
    private static final String SEEN = "news_seen";

    private News() {}

    static List<String> lines() {
        List<String> lines = new ArrayList<>();
        boolean coach = Features.patternMemoryPatched();
        if (coach) lines.add(SettingsViews.t("Lessons: three worked examples for each stage, the last one is yours alone.",
            "Lektionen: drei vorgemachte Beispiele zu jeder Stufe, das letzte löst du allein."));
        if (coach) lines.add(SettingsViews.t("Your game as a two-minute film, and playing on from your costliest mistake.",
            "Deine Partie als Film von zwei Minuten, und weiterspielen ab deinem teuersten Fehler."));
        if (coach) lines.add(SettingsViews.t("A puzzle of the day for the home screen, a look back at opponents and finding squares by ear.",
            "Ein Puzzle des Tages als Widget, ein Rückblick auf deine Gegner und Felder finden nach Gehör."));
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
