package app.noam.extension.chesscom.settings;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** The settings in German, for a phone set to German. A text with a value in it is written twice where it is used. */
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

    /** The English text a German one stands for, for the search; empty when there is none. */
    static String english(String german) {
        for (Map.Entry<String, String> entry : TEXTS.entrySet()) if (entry.getValue().equals(german)) return entry.getKey();
        return "";
    }

    /** What the bridge to the computer says went wrong, in German where it is known. */
    static String problem(String english) {
        if (!on()) return english;
        String known = TEXTS.get(english);
        if (known != null) return known;
        // What stands in brackets is Android's own English reason; what to do about it helps more.
        int reason = english.indexOf(" (");
        String where = reason < 0 ? english : english.substring(0, reason);
        for (String[] start : PROBLEMS) {
            if (where.startsWith(start[0])) {
                return start[1] + where.substring(start[0].length()) + ". Läuft sf-bridge auf dem Computer, und sind beide im gleichen WLAN?";
            }
        }
        return "Das hat nicht geklappt: " + english;
    }

    /** "12 KB of about 8 MB kept." */
    static String logs(String english) {
        if (!on() || TEXTS.containsKey(english)) return text(english);
        return english.replace(" KB of about ", " KB von etwa ").replace(" MB kept.", " MB");
    }

    private static final String[][] PROBLEMS = {
        {"The bridge said nothing at ", "Keine Antwort von "},
        {"No bridge at ", "Kein sf-bridge gefunden unter "},
    };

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
        add("Analysis", "Analyse");
        add("Playing", "Spielen");
        add("Everything is shown", "Alles ist sichtbar");
        add("Only Home and More", "Nur Startseite und Mehr");
        add("Not set up yet", "Noch nicht eingerichtet");
        add("No favourite", "Kein Favorit");
        add("Your own", "Eigene");
        add("Depth", "Tiefe");
        add("Tiles", "Kacheln");
        add("Sections", "Bereiche");
        add("Your changes show after a restart of the app.", "Deine Änderungen siehst du nach einem Neustart der App.");
        add("Between Home and More", "Zwischen Startseite und Mehr");
        add("Learn", "Lernen");
        add("Watch", "Zuschauen");
        add("Train", "Trainieren");
        add("Play Online", "Online spielen");
        add("Daily Puzzle", "Tägliches Puzzle");
        add("Play Bots", "Gegen Bots");
        add("Play Coach", "Spiel-Coach");
        add("Lessons", "Lektionen");
        add("Courses", "Kurse");
        add("Drills", "Übungen");
        add("Play a Friend", "Mit Freunden spielen");
        add("Find a Friend", "Freunde finden");
        add("Play in Person", "Zu zweit an einem Handy");
        add("Solo Chess", "Solo-Schach");
        add("Vision", "Felder-Training");
        add("Coach message and Chess TV", "Coach-Nachricht und Chess TV");
        add("Daily games", "Tägliche Partien");
        add("Challenges", "Herausforderungen");
        add("Suggested opponents", "Vorgeschlagene Gegner");
        add("Friends", "Freunde");
        add("Stats", "Statistik");
        add("Game history", "Spielverlauf");
        add("Activity feed", "Aktivitäten");
        add("Online now", "Gerade online");
        add("chess.com colors", "Farben von Chess.com");
        add("Light squares", "Helle Felder");
        add("Dark squares", "Dunkle Felder");
        add("Every board uses these colours while Board colors is on.",
            "Jedes Brett nimmt diese Farben, solange die Brettfarben an sind.");
        add("Green", "Grün");
        add("Brown", "Braun");
        add("Blue", "Blau");
        add("Purple", "Lila");
        add("Red", "Rot");
        add("Icy Sea", "Eismeer");
        add("Sky", "Himmel");
        add("Grey", "Grau");
        add("Pink", "Rosa");
        add("Walnut", "Walnuss");
        add("Chess.com green", "Chess.com-Grün");
        add("Ocean", "Ozean");
        add("Royal purple", "Königslila");
        add("Sunset", "Abendrot");
        add("Ruby", "Rubin");
        add("Rose", "Rosé");
        add("Teal", "Petrol");
        add("Ice", "Eis");
        add("Slate", "Schiefer");
        add("The effects are chess.com's own Arcade images from its website.",
            "Die Effekte sind die Arcade-Bilder von der Website von Chess.com.");
        add("Colors", "Farben");
        add("chess.com's green becomes this colour after a restart of the app.",
            "Das Grün von Chess.com wird nach einem Neustart der App zu dieser Farbe.");
        add("Accent color is switched off on the main page. Switch it on there to see this colour.",
            "Die Akzentfarbe ist auf der Hauptseite aus. Schalte sie dort an, um diese Farbe zu sehen.");
        add("Play", "Spielen");
        add("Best move", "Bester Zug");
        add("Show", "Anzeigen");
        add("Best-move arrows", "Pfeile für die besten Züge");
        add("Blue arrows for Stockfish's best lines.", "Blaue Pfeile für die besten Linien von Stockfish.");
        add("Eval bar", "Bewertungsleiste");
        add("Who's better, and by how much, on the board's left edge.",
            "Wer besser steht und wie viel, links am Brett.");
        add("Lines", "Linien");
        add("Quick", "Schnell");
        add("Deep", "Tief");
        add("Never during a game or in puzzles; deeper takes longer.",
            "Nie während einer Partie oder in Puzzles. Tiefer dauert länger.");
        add("Your favourite reviewer", "Dein Favorit für die Partieanalyse");
        add("The recommended one is on top.", "Der empfohlene steht oben.");
        add("Recommended", "Empfohlen");
        add("Engines at once", "Engines gleichzeitig");
        add("Saved reviews", "Gespeicherte Analysen");
        add("Delete saved reviews", "Gespeicherte Analysen löschen");
        add("Delete saved reviews?", "Gespeicherte Analysen löschen?");
        add("They are worked out again when you open the game.",
            "Sie werden neu berechnet, wenn du die Partie öffnest.");
        add("Delete", "Löschen");
        add("Cancel", "Abbrechen");
        add("Save", "Speichern");
        add("Reset", "Zurücksetzen");
        add("Reviews are saved on this phone and open straight away next time.",
            "Analysen bleiben auf dem Handy und gehen beim nächsten Mal sofort auf.");
        add("Analyze with Lichess", "Mit Lichess analysieren");
        add("Lichess's servers", "Server von Lichess");
        add("Analysis board", "Analysebrett");
        add("Opens on Lichess's analysis board; no account needed.",
            "Öffnet das Analysebrett von Lichess. Du brauchst kein Konto.");
        add("Lichess analyses for your account; 40 a day. Log in once.",
            "Lichess analysiert für dein Konto, 40 Partien am Tag. Du meldest dich einmal an.");
        add("How thorough on this phone", "Wie gründlich auf dem Handy");
        add("How thorough on the computer", "Wie gründlich auf dem Computer");
        add("Fast", "Schnell");
        add("The quickest: 100,000 positions a move.", "Am schnellsten: 100.000 Stellungen pro Zug.");
        add("300,000 positions a move, as Lichess's own automatic analysis.",
            "300.000 Stellungen pro Zug, wie die automatische Analyse von Lichess.");
        add("1,000,000 positions a move, what Lichess spends when you ask it to analyse. About three times as long as "
            + "Standard.",
            "1.000.000 Stellungen pro Zug, so viel wie Lichess, wenn du dort eine Analyse anforderst. Dauert etwa "
                + "dreimal so lange wie Standard.");
        add("5,000,000 positions a move, the most. About five times as long as Deep.",
            "5.000.000 Stellungen pro Zug, das meiste. Dauert etwa fünfmal so lange wie Tief.");
        add("Marks", "Markierungen");
        add("Great and Tricky moves", "Großartige und trickreiche Züge");
        add("\"!\" for the only good move, \"!?\" for one with a single good reply.",
            "\"!\" für den einzigen guten Zug, \"!?\" für einen, auf den es nur eine gute Antwort gibt.");
        add("Brilliant is marked either way; Great and Tricky need a second line.",
            "Brillante Züge werden immer markiert. Für großartige und trickreiche rechnet Stockfish eine zweite Linie.");
        add("Needs Local Stockfish or Stockfish on your computer.",
            "Dafür brauchst du Stockfish auf dem Handy oder auf dem Computer.");
        add("Brilliant moves", "Brillante Züge");
        add("Found by your reviews", "In deinen Analysen gefunden");
        add("Read from the reviews saved on this phone.", "Aus den Analysen, die auf dem Handy gespeichert sind.");
        add("None yet: a reviewed game can show one here.", "Noch keiner. Aus analysierten Partien landen sie hier.");
        add("Report a wrong mark", "Falsche Markierung melden");
        add("Opens a GitHub issue with the game and the move.", "Öffnet eine Meldung auf GitHub mit Partie und Zug.");
        add("Your computer", "Dein Computer");
        add("Connection", "Verbindung");
        add("Computer address", "Adresse des Computers");
        add("Not set", "Fehlt noch");
        add("Token", "Code (Token)");
        add("Looks for sf-bridge on your Wi-Fi.", "Sucht sf-bridge in deinem WLAN.");
        add("Test the connection", "Verbindung testen");
        add("Asks the computer's Stockfish to say hello.", "Fragt nach, ob Stockfish auf dem Computer antwortet.");
        add("Benchmark your computer", "Computer messen");
        add("Times the four depths on the computer.", "Misst, wie lange er für die vier Stufen braucht.");
        add("A phone budget is seconds here; Standard or Deep is enough.",
            "Der Computer ist viel schneller. Standard oder Tief reicht.");
        add("Auto uses every core the computer has, 32 MB of hash each.",
            "Auto nimmt alle Kerne des Computers, mit je 32 MB Hash.");
        add("This network", "Dieses Netzwerk");
        add("Find on the network", "Im Netzwerk suchen");
        add("Saved addresses", "Gespeicherte Adressen");
        add("None yet: saved after a review connects.", "Noch keine. Nach der ersten Analyse steht hier eine.");
        add("Find the computer automatically", "Computer automatisch finden");
        add("When no address answers, a review sweeps the Wi-Fi once.",
            "Antwortet keine Adresse, sucht die Analyse einmal im WLAN.");
        add("Your router can give the computer a new address. Searching again finds it.",
            "Dein Router kann dem Computer eine neue Adresse geben. Such dann einfach noch mal.");
        add("sf-bridge shows it when it starts on your computer.",
            "sf-bridge zeigt das an, wenn es auf dem Computer startet.");
        add("the token sf-bridge printed", "der Code von sf-bridge");
        add("An address is saved once a review has connected through it.",
            "Eine Adresse wird gespeichert, sobald eine Analyse darüber gelaufen ist.");
        add("Forget all", "Alle vergessen");
        add("This can take a moment.", "Das kann einen Moment dauern.");
        add("No sf-bridge found", "Kein sf-bridge gefunden");
        add("sf-bridge on this network", "sf-bridge in diesem Netzwerk");
        add("The computer answered: its Stockfish is ready.",
            "Der Computer hat geantwortet. Sein Stockfish ist bereit.");
        add("Set your computer's address first", "Trag zuerst die Adresse deines Computers ein.");
        add("Set the bridge token first", "Trag zuerst den Code von sf-bridge ein.");
        add("The bridge hung up", "sf-bridge hat die Verbindung beendet.");
        add("The bridge refused the token", "sf-bridge nimmt den Code nicht an.");
        add("The bridge hung up before Stockfish answered",
            "sf-bridge hat die Verbindung beendet, bevor Stockfish geantwortet hat.");
        add("Connected, but Stockfish did not answer", "Verbunden, aber Stockfish antwortet nicht.");
        add("Stockfish did not answer", "Stockfish antwortet nicht.");
        add("Stockfish did not get ready", "Stockfish wird nicht fertig.");
        add("The search did not finish", "Die Berechnung ist nicht fertig geworden.");
        add("Your rating", "Deine Wertung");
        add("Reset rating", "Wertung zurücksetzen");
        add("Start over from 1500; it settles again.", "Fängt wieder bei 1500 an und pendelt sich neu ein.");
        add("Reset rating?", "Wertung zurücksetzen?");
        add("Your puzzle rating and its history start over from 1500.",
            "Deine Puzzle-Wertung und ihr Verlauf fangen wieder bei 1500 an.");
        add("How hard", "Wie schwer");
        add("Match my rating", "Wie meine Wertung");
        add("Choose a rating", "Selbst wählen");
        add("Offline puzzles", "Puzzles auf dem Handy");
        add("Lichess's puzzles, solved offline and rated on this phone.",
            "Puzzles von Lichess. Du löst sie ohne Internet, die Wertung bleibt auf dem Handy.");
        add("Deleting…", "Wird gelöscht …");
        add("Downloading…", "Lädt …");
        add("Counting the puzzles on this phone…", "Zählt die Puzzles auf dem Handy …");
        add("None on this phone yet", "Noch keine auf dem Handy");
        add("Delete puzzles", "Puzzles löschen");
        add("Frees the space; your rating stays.", "Macht Platz frei. Deine Wertung bleibt.");
        add("Delete the puzzles?", "Puzzles löschen?");
        add("You can download them again at any time.", "Du kannst sie jederzeit wieder laden.");
        add("This build has no Discord application, so an account cannot be connected yet. Nothing is sent anywhere "
            + "while that is so.",
            "In dieser Version ist keine Discord-App hinterlegt, deshalb lässt sich noch kein Konto verbinden. Es "
                + "wird nichts gesendet.");
        add("Account", "Konto");
        add("Connect Discord", "Discord verbinden");
        add("Discord opens in your browser; no password is typed here.",
            "Discord öffnet sich im Browser. Hier tippst du kein Passwort ein.");
        add("Could not open Discord's login.", "Die Anmeldung bei Discord ging nicht auf.");
        add("Friends see your activity while this phone is connected. Discord shows it under this bundle's own "
            + "Discord application name, not chess.com.",
            "Freunde sehen, was du machst, solange dieses Handy verbunden ist. Discord zeigt es unter dem Namen "
                + "dieser Erweiterung, nicht unter Chess.com.");
        add("Connected", "Verbunden");
        add("Not connected", "Nicht verbunden");
        add("Connecting", "Verbindet …");
        add("Reconnecting", "Verbindet neu …");
        add("Discord account", "Discord-Konto");
        add("Disconnect", "Trennen");
        add("Forgets the Discord link on this phone.", "Vergisst die Verbindung zu Discord auf diesem Handy.");
        add("What friends see", "Was Freunde sehen");
        add("Show my chess.com activity", "Zeigen, was ich mache");
        add("A game, a review, a puzzle: whatever is open on this phone.",
            "Eine Partie, eine Analyse, ein Puzzle: was gerade offen ist.");
        add("Status while connected", "Status, solange verbunden");
        add("Idle", "Abwesend");
        add("Do not disturb", "Bitte nicht stören");
        add("While connected, Discord keeps this status on every device you use. Invisible is not offered: it would "
            + "hide the activity too. The link can be removed in Discord under Settings - Authorized Apps.",
            "Solange du verbunden bist, gilt der Status auf allen deinen Geräten. Unsichtbar gibt es hier nicht, "
                + "dann wäre auch die Aktivität weg. Trennen kannst du auch in Discord: Einstellungen, Autorisierte "
                + "Apps.");
        add("What is kept", "Was gespeichert wird");
        add("Keep logs on this phone", "Protokoll auf dem Handy führen");
        add("This app's own entries; other apps and games do not appear.",
            "Nur Einträge dieser App, nichts von anderen Apps.");
        add("On this phone", "Auf dem Handy");
        add("Nothing yet.", "Noch nichts.");
        add("Unknown.", "Unbekannt.");
        add("The log", "Das Protokoll");
        add("Open the log", "Protokoll öffnen");
        add("To read, copy or share it.", "Zum Lesen, Kopieren oder Teilen.");
        add("Clear", "Leeren");
        add("Deletes what is kept on this phone.", "Löscht, was auf dem Handy gespeichert ist.");
        add("Logs stay on this phone and are sent nowhere unless you copy or share them. Android hides the logs of "
            + "other apps, so the system's own messages are not here.",
            "Das Protokoll bleibt auf dem Handy, außer du kopierst oder teilst es. Android zeigt nur die Einträge "
                + "dieser App.");
        add("No features were selected when this app was patched.", "Beim Patchen wurde nichts ausgewählt.");
        add("Run the setup again", "Einrichtung noch mal starten");
        add("Everything you chose stays until you change it.", "Alles bleibt, wie es ist, bis du es änderst.");
        add("What's new", "Neu in dieser Version");
        add("The latest changes in a few lines.", "Die letzten Änderungen in ein paar Zeilen.");
        add("Finish the setup", "Einrichtung fertig machen");
        add("You left it half way. It goes on where you were.",
            "Du hast mittendrin aufgehört. Es geht da weiter, wo du warst.");
        add("Go on", "Weitermachen");
        add("No, thanks", "Nein, danke");
        add("Got it", "Verstanden");
        add("Open the setup", "Einrichtung öffnen");
        add("Nothing found", "Nichts gefunden");
        add("Try another word, such as voice or depth.", "Versuch ein anderes Wort, zum Beispiel Stimme oder Tiefe.");
        add("Reset this page", "Seite zurücksetzen");
        add("Puts everything on this page back to how it came.",
            "Stellt alles auf dieser Seite auf den Anfang zurück.");
        add("Dark Wood", "Dunkles Holz");
        add("Burled Wood", "Maserholz");
        add("Marble", "Marmor");
        add("Stone", "Stein");
        add("Metal", "Metall");
        add("Tournament", "Turnier");
        add("Glass", "Glas");
        add("Daily", "Täglich");
        add("Self-test", "Selbsttest");
        add("Checks on this phone whether every part of the coach works.",
            "Prüft auf deinem Handy, ob beim Coach alles klappt.");
    }
}
