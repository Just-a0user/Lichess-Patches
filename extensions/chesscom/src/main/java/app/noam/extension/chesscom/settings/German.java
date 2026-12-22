package app.noam.extension.chesscom.settings;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** The settings' main list in German, for a phone set to German; everything else stays English. */
final class German {
    private static final Map<String, String> TEXTS = new HashMap<>();

    private German() {}

    static boolean on() {
        return "de".equals(Locale.getDefault().getLanguage());
    }

    /** The German text, or the English one when the phone is not German or it has none. */
    static String text(String english) {
        String german = on() ? TEXTS.get(english) : null;
        return german == null ? english : german;
    }

    private static void add(String english, String german) {
        TEXTS.put(english, german);
    }

    static {
        add("Board", "Brett");
        add("Look", "Aussehen");
        add("Games", "Partien");
        add("Less clutter", "Aufgeräumt");
        add("Social", "Soziales");
        add("Help", "Hilfe");
        add("Arcade animations", "Arcade-Animationen");
        add("As on the chess.com website.", "Wie auf der Chess.com-Website.");
        add("Board colors", "Brettfarben");
        add("Your own squares or chess.com's.", "Eigene Farben oder die von Chess.com.");
        add("Arrows in games", "Pfeile in Partien");
        add("As on the website, in game bars.", "Wie auf der Website, in der Leiste unten.");
        add("Arrows in reviews", "Pfeile in der Analyse");
        add("In Game Review and analysis.", "In der Partieanalyse und auf dem Analysebrett.");
        add("AMOLED black", "AMOLED-Schwarz");
        add("Pure black instead of dark grey.", "Echtes Schwarz statt Dunkelgrau.");
        add("Accent color", "Akzentfarbe");
        add("In place of chess.com's green.", "Statt des Grüns von Chess.com.");
        add("Home screen", "Startseite");
        add("Tiles, sections and their order.", "Kacheln, Bereiche und ihre Reihenfolge.");
        add("Bottom bar", "Untere Leiste");
        add("Tabs between Home and More.", "Die Tabs zwischen Startseite und Mehr.");
        add("Time controls under a minute", "Bedenkzeit unter einer Minute");
        add("Down to 10 seconds.", "Bis hinunter zu 10 Sekunden.");
        add("Stockfish analysis", "Stockfish-Analyse");
        add("Offline Stockfish 19 on your phone.", "Stockfish 19 auf dem Handy, ohne Internet.");
        add("Lichess Puzzles", "Lichess-Puzzles");
        add("Rated here, solved offline.", "Eigene Wertung, ohne Internet.");
        add("Unlock all bots", "Alle Bots");
        add("Versus Bots, Premium-only too.", "Auch die aus Premium.");
        add("Unlimited Play Coach", "Spiel-Coach ohne Limit");
        add("No one-game-a-day limit.", "Mehr als eine Partie am Tag.");
        add("Unlock Premium content", "Premium-Inhalte");
        add("Premium checks always pass.", "Premium-Abfragen sind immer erfüllt.");
        add("Unlimited Game Review", "Partieanalyse ohne Limit");
        add("Game Review", "Partieanalyse");
        add("Lichess or Stockfish, no daily limit.", "Mit Lichess oder Stockfish, so oft du willst.");
        add("Game Review on your computer", "Analyse auf deinem Computer");
        add("Over Wi-Fi, instead of the phone.", "Übers WLAN statt auf dem Handy.");
        add("Find the computer on the network", "Computer im Netzwerk finden");
        add("Find the computer", "Computer finden");
        add("Finds sf-bridge on your Wi-Fi.", "Findet sf-bridge in deinem WLAN.");
        add("Great and Brilliant moves analysis", "Großartige und brillante Züge");
        add("Great and Brilliant moves", "Großartige Züge");
        add("Marks Great (!) and Brilliant (!!).", "Markiert ! und !!.");
        add("Pattern Memory Coach", "Coach");
        add("Your recurring mistakes, and puzzles from them.", "Deine häufigsten Fehler und Puzzles daraus.");
        add("Discord Rich Presence", "Discord-Status");
        add("What you are doing, on your Discord profile.", "Zeigt auf Discord, was du gerade machst.");
        add("App logs", "App-Protokoll");
        add("Recent logs from this phone, for a bug report.", "Letzte Einträge, für eine Fehlermeldung.");
        add("Limits as toasts", "Limits als kurzer Hinweis");
        add("A toast instead of a Premium offer.", "Statt eines Premium-Angebots.");
        add("Hide Premium-only content", "Premium-Werbung ausblenden");
        add("Bots and upgrade banners are hidden.", "Bots und Banner verschwinden.");
        add("No ads", "Keine Werbung");
        add("Banner and game-over ads are gone.", "Keine Banner, nichts nach der Partie.");
        add("No rating prompts", "Keine Bewertungsfragen");
        add("No Google Play rating prompts.", "Keine Bitte um Sterne bei Google Play.");
        add("Welcome", "Willkommen");
        add("Restart the app to apply your changes", "Starte die App neu, damit es gilt");
        add("Restart", "Neu starten");
        add("Only the features selected when the app was patched are listed.",
            "Hier steht nur, was du beim Patchen ausgewählt hast.");
    }
}
