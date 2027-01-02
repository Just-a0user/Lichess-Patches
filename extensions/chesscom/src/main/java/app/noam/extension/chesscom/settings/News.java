package app.noam.extension.chesscom.settings;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Features;

/** What the latest version brought, in a few lines for the settings. Raise {@link #ID} with the next news. */
final class News {
    private static final int ID = 5;
    private static final String SEEN = "news_seen";

    private News() {}

    static List<String> lines() {
        List<String> lines = new ArrayList<>();
        boolean coach = Features.patternMemoryPatched();
        if (coach) lines.add(SettingsViews.t("The coach opens at once. New games wait for your tap on Analyse.",
            "Der Coach öffnet sofort. Neue Partien warten, bis du auf Analysieren tippst."));
        if (coach) lines.add(SettingsViews.t("A tidier Practise tab, rounds of 10 puzzles and a quick one of 3.",
            "Üben ist aufgeräumt, Runden haben 10 Puzzles, und es gibt eine kurze mit 3."));
        lines.add(SettingsViews.t("Stockfish marks Tricky moves, and Brilliant only for real sacrifices.",
            "Stockfish zeigt trickreiche Züge, und Brillant gibt es nur noch für echte Opfer."));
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
