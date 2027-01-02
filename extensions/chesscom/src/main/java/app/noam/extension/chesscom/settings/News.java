package app.noam.extension.chesscom.settings;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Features;

/** What the latest version brought, in a few lines for the settings. Raise {@link #ID} with the next news. */
final class News {
    private static final int ID = 6;
    private static final String SEEN = "news_seen";

    private News() {}

    static List<String> lines() {
        List<String> lines = new ArrayList<>();
        boolean coach = Features.patternMemoryPatched();
        if (coach) lines.add(SettingsViews.t("The coach opens at once. New games wait for your tap on Analyse.",
            "Der Coach öffnet sofort. Neue Partien warten, bis du auf Analysieren tippst."));
        if (coach) lines.add(SettingsViews.t("Games the coach knows are not analysed again, not even for Game Review.",
            "Was der Coach schon kennt, wird nicht noch mal analysiert, auch nicht in der Partieanalyse."));
        if (coach) lines.add(SettingsViews.t("All your Brilliant, Great and Tricky moves in one list, under Games.",
            "Alle brillanten, großartigen und trickreichen Züge in einer Liste, unter Partien."));
        lines.add(SettingsViews.t("Brilliant is back for real sacrifices.", "Echte Opfer sind wieder brillant."));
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
