package app.noam.extension.chesscom.settings;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Features;

/** What the latest version brought, in a few lines for the settings. Raise {@link #ID} with the next news. */
final class News {
    private static final int ID = 2;
    private static final String SEEN = "news_seen";

    private News() {}

    static List<String> lines() {
        List<String> lines = new ArrayList<>();
        boolean coach = Features.patternMemoryPatched();
        if (Features.gameReviewPatched()) lines.add(SettingsViews.t("Game Review asks before every game again. Stockfish and Chess.com can "
            + "always be picked, and changed in the open review.", "Die Partieanalyse fragt wieder vor jeder Partie. Stockfish und Chess.com "
            + "sind immer wählbar, auch noch in der offenen Analyse."));
        if (coach) lines.add(SettingsViews.t("When the coach explains, the board plays the moves it talks about.",
            "Wenn der Coach erklärt, spielt das Brett die Züge mit, über die er gerade spricht."));
        if (coach) lines.add(SettingsViews.t("The coach uses Chess.com's own board. Where that does not work, it takes its own.",
            "Der Coach nutzt das echte Brett von Chess.com. Klappt das nicht, nimmt er sein eigenes."));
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
