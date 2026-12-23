package app.noam.extension.chesscom.settings;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Features;

/** What the latest version brought, in a few lines for the settings. Raise {@link #ID} with the next news. */
final class News {
    private static final int ID = 1;
    private static final String SEEN = "news_seen";

    private News() {}

    static List<String> lines() {
        List<String> lines = new ArrayList<>();
        boolean coach = Features.patternMemoryPatched();
        lines.add(SettingsViews.t("A new setup: name, games, voice, night and look in two minutes.",
            "Neue Einrichtung: Name, Partien, Stimme, Nacht und Aussehen in zwei Minuten."));
        lines.add(SettingsViews.t("You can search the settings, and each page can be reset.",
            "Du kannst die Einstellungen durchsuchen und jede Seite zurücksetzen."));
        if (Features.gameReviewPatched()) lines.add(SettingsViews.t("Pick one reviewer for every game, so Game Review no longer asks.",
            "Leg fest, wer deine Partien analysiert. Dann fragt die Partieanalyse nicht mehr."));
        if (coach) lines.add(SettingsViews.t("The coach explains more precisely what a mistake costs, and gives tips in three steps.",
            "Der Coach erklärt genauer, was ein Fehler kostet, und gibt Tipps in drei Stufen."));
        if (coach && Features.stockfishPatched()) lines.add(SettingsViews.t("Several Stockfishes analyse your games at the same time.",
            "Mehrere Stockfish analysieren deine Partien gleichzeitig."));
        if (coach) lines.add(SettingsViews.t("A learning plan in seven stages, and a self-test for this phone.",
            "Ein Lernplan in sieben Stufen und ein Selbsttest für dein Handy."));
        if (coach) lines.add(SettingsViews.t("The coach looks like the rest of Chess.com now, in the light theme too.",
            "Der Coach sieht jetzt aus wie der Rest von Chess.com, auch im hellen Design."));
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
