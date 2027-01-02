package app.noam.extension.chesscom.patternmemory;

import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.board.AppBoard;
import app.noam.extension.chesscom.gamereview.CoachBridge;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.stockfish.Engine;

/**
 * Tries every part of the coach on this phone. What can be tried is tried; what only shows inside chess.com's own
 * screens is taken from {@link Proof}, and says so when it has not come up yet.
 */
final class SelfTest {
    enum State {
        /** Tried and works. */ GOOD("OK"),
        /** Needs you: a setting, a permission, or something that has not come up yet. */ OPEN("OFFEN"),
        /** Tried and does not work. */ BAD("FEHLER"),
        /** Not in this app, or switched off. */ OFF("AUS");

        final String sign;

        State(String sign) {
            this.sign = sign;
        }
    }

    static final class Item {
        final String title, detail;
        final State state;

        Item(String title, State state, String detail) {
            this.title = title;
            this.state = state;
            this.detail = detail;
        }
    }

    static final String VOICE = "Stimme", MOVES = "Züge in der Partieanalyse", BOARD = "Chess.com-Brett im Coach", NOTIFICATIONS = "Benachrichtigungen";
    /** A quiet middlegame; the engine only has to answer. */
    private static final String POSITION = "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3";
    private static final int DEPTH = 12;

    private SelfTest() {}

    /** One after the other, off the main thread; {@code found} gets each as soon as it is known. */
    static List<Item> run(Context context, BooleanSupplier cancelled, Consumer<Item> found) {
        List<Item> items = new ArrayList<>();
        List<Try> tries = new ArrayList<>();
        tries.add(new Try("Diese Chess.com-Version", SelfTest::fits));
        tries.add(new Try("Dein Name", SelfTest::name));
        tries.add(new Try("Deine Partien laden", SelfTest::games));
        tries.add(new Try("Gespeicherte Partien", SelfTest::store));
        tries.add(new Try("Stockfish", SelfTest::engine));
        tries.add(new Try(VOICE, SelfTest::voice));
        tries.add(new Try("Partieanalyse mit Stockfish", SelfTest::review));
        tries.add(new Try("Erklärung in der Sprechblase", SelfTest::bubble));
        tries.add(new Try("Knopf \"Warum?\"", (title, c) -> seen(title, c, Proof.WHY, Features.arrowsReviewsPatched()
            && CoachSettings.reviewButton(), "Öffne eine Partieanalyse. Der Knopf ist unten in der Leiste.")));
        tries.add(new Try(MOVES, (title, c) -> seen(title, c, Proof.WALK, Features.gameReviewPatched() && CoachSettings.reviewButton(),
            "Analysiere eine Partie mit Stockfish, geh zu einem Fehler und tipp auf \"Warum?\".")));
        tries.add(new Try(BOARD, SelfTest::board));
        tries.add(new Try("Genauigkeit im Spielverlauf", (title, c) -> seen(title, c, Proof.HISTORY,
            CoachSettings.historyAccuracy(), "Analysiere eine Partie und geh zurück zur Startseite.")));
        tries.add(new Try("Fazit nach der Partie", (title, c) -> seen(title, c, Proof.RECAP, CoachSettings.afterGame(),
            "Spiel eine Live-Partie zu Ende und warte auf der Startseite ein paar Minuten.")));
        tries.add(new Try(NOTIFICATIONS, SelfTest::notifications));
        for (Try one : tries) {
            if (cancelled.getAsBoolean()) break;
            Item item;
            try {
                item = one.check.run(one.title, context);
            } catch (Throwable t) {
                Utils.logError("Self-test: " + one.title, t);
                item = new Item(one.title, State.BAD, "Der Test selbst ist fehlgeschlagen: " + t.getClass().getSimpleName());
            }
            items.add(item);
            found.accept(item);
        }
        return items;
    }

    private interface Check {
        Item run(String title, Context context) throws Exception;
    }

    private static final class Try {
        final String title;
        final Check check;

        Try(String title, Check check) {
            this.title = title;
            this.check = check;
        }
    }

    /** What the patches had to leave out because this version of chess.com is built differently. */
    private static Item fits(String title, Context context) {
        String left = Features.leftOut();
        if (left.isEmpty()) return new Item(title, State.GOOD, "Alle eingeschalteten Patches passen.");
        return new Item(title, State.BAD, "Diese Patches passen noch nicht und sind weggelassen:\n" + left.replace("|", "\n"));
    }

    /** The name itself stays out of it: the result is made to be sent to somebody. */
    private static Item name(String title, Context context) {
        CoachUser.refresh(context);
        if (!CoachUser.found().isEmpty()) return new Item(title, State.GOOD, "Aus der App erkannt.");
        if (!CoachSettings.username().isEmpty()) return new Item(title, State.GOOD, "Von dir eingetragen. Die App selbst hat ihn nicht verraten.");
        return new Item(title, State.OPEN, "Nicht gefunden. Trag ihn in den Coach-Einstellungen ein.");
    }

    private static Item games(String title, Context context) {
        String user = CoachSettings.username();
        if (user.isEmpty()) return new Item(title, State.OPEN, "Erst brauche ich deinen Namen.");
        long started = SystemClock.elapsedRealtime();
        try {
            GameFetcher.Raw raw = GameFetcher.latest(user, CoachSettings.timeClasses(), CoachSettings.ratedOnly(), 0);
            return raw == null ? new Item(title, State.OPEN, "Chess.com antwortet, aber diesen Monat passt keine Partie zu deinen Einstellungen.")
                : new Item(title, State.GOOD, "Chess.com hat in " + seconds(started) + " geantwortet.");
        } catch (Exception e) {
            return new Item(title, State.BAD, "Chess.com antwortet nicht: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
    }

    private static Item store(String title, Context context) {
        int count = CoachBridge.allGames(context).size();
        long free = context.getFilesDir().getUsableSpace() / (1024 * 1024);
        if (free < 200) return new Item(title, State.OPEN, count + " Partien. Dein Handy hat nur noch " + free + " MB frei.");
        return count == 0 ? new Item(title, State.OPEN, "Noch keine. Tipp im Coach auf \"Jetzt analysieren\".")
            : new Item(title, State.GOOD, count + (count == 1 ? " Partie ist da." : " Partien sind da."));
    }

    private static Item engine(String title, Context context) {
        if (!Features.stockfishPatched()) return new Item(title, State.OFF, "Der Patch \"Stockfish analysis\" fehlt.");
        if (GameReview.isLiveMatch(Utils.topActivity())) return new Item(title, State.OPEN, "Erst nach deiner Partie.");
        long started = SystemClock.elapsedRealtime();
        Engine engine = new Engine(1, 16);
        try {
            if (!engine.start(context)) return new Item(title, State.BAD, "Startet nicht.");
            String start = seconds(started);
            long searched = SystemClock.elapsedRealtime();
            Engine.Result result = engine.analyse(POSITION, DEPTH, 1, null);
            if (!result.valid() || result.moves.isEmpty()) return new Item(title, State.BAD, "Startet, findet aber keinen Zug.");
            return new Item(title, State.GOOD, "Startet in " + start + ", Tiefe " + DEPTH + " in " + seconds(searched) + ".");
        } finally {
            engine.quit();
        }
    }

    private static Item voice(String title, Context context) {
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        boolean mute = audio != null && audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
        String loud = mute ? " Deine Medienlautstärke steht auf 0." : "";
        OwnVoice.retry();
        if (CoachSettings.voiceEngine() != 0 || !Features.coachVoicePatched()) {
            return new Item(title, mute ? State.OPEN : State.GOOD, "Die Stimme deines Handys ist eingestellt." + loud);
        }
        if (!OwnVoice.usable(context)) return new Item(title, State.BAD, "Die Coach-Stimme fehlt in der App. Patch mit \"Coach voice\" neu.");
        long started = SystemClock.elapsedRealtime();
        String problem = OwnVoice.load(context);
        if (problem != null) return new Item(title, State.BAD, "Lädt nicht: " + problem);
        return new Item(title, mute ? State.OPEN : State.GOOD, "Die Coach-Stimme ist geladen (" + seconds(started) + ")." + loud);
    }

    private static Item review(String title, Context context) {
        if (!Features.gameReviewPatched()) return new Item(title, State.OFF, "Der Patch \"Unlimited Game Review\" fehlt.");
        String problem = Proof.problem(context, Proof.REVIEW);
        if (problem != null) return new Item(title, State.BAD, "Die letzte ist abgebrochen: " + problem);
        return seen(title, context, Proof.REVIEW, true, "Öffne eine beendete Partie, tipp auf die Partieanalyse und wähl Stockfish.");
    }

    private static Item bubble(String title, Context context) {
        if (!Features.gameReviewPatched()) return new Item(title, State.OFF, "Der Patch \"Unlimited Game Review\" fehlt.");
        if (!Utils.german()) return new Item(title, State.OPEN, "Dein Handy muss auf Deutsch gestellt sein.");
        try {
            Class.forName("com.chess.compengine.entities.SpeechSentence", false, context.getClassLoader())
                .getDeclaredConstructor(String.class, int.class, List.class, List.class, List.class);
        } catch (ReflectiveOperationException e) {
            return new Item(title, State.BAD, "Diese Chess.com-Version hat die Sprechblase anders gebaut.");
        }
        return seen(title, context, Proof.BUBBLE, true, "Analysiere eine Partie mit \"Local Stockfish\".");
    }

    private static Item board(String title, Context context) {
        if (!AppBoard.wanted()) return new Item(title, State.OFF, "Ausgeschaltet. Der Coach nimmt sein eigenes Brett.");
        if (AppBoard.working()) return new Item(title, State.GOOD, "Der Coach benutzt das Brett von Chess.com.");
        if (AppBoard.failed()) return new Item(title, State.BAD, "Klappt auf diesem Handy noch nicht, der Coach nimmt sein eigenes. "
            + "Kopier das Ergebnis, darin steht der Grund.");
        return seen(title, context, Proof.BOARD, true, "Öffne im Coach ein Puzzle oder eine Erklärung.");
    }

    private static Item seen(String title, Context context, String what, boolean on, String how) {
        if (!on) return new Item(title, State.OFF, "Ausgeschaltet.");
        long at = Proof.when(context, what);
        return at == 0 ? new Item(title, State.OPEN, "Noch nicht vorgekommen. " + how)
            : new Item(title, State.GOOD, "Hat auf diesem Handy geklappt, zuletzt " + ago(System.currentTimeMillis() - at) + ".");
    }

    private static Item notifications(String title, Context context) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        boolean allowed = Build.VERSION.SDK_INT < 24 || manager == null || manager.areNotificationsEnabled();
        return allowed ? new Item(title, State.GOOD, "Erlaubt.")
            : new Item(title, State.OPEN, "Nicht erlaubt. Die Nacht-Analyse und der Tagesplan können dir nichts melden.");
    }

    static String ago(long ms) {
        long minutes = Math.max(0, ms) / 60_000;
        if (minutes < 2) return "gerade eben";
        if (minutes < 60) return "vor " + minutes + " Minuten";
        long hours = minutes / 60;
        if (hours < 24) return hours == 1 ? "vor einer Stunde" : "vor " + hours + " Stunden";
        return hours < 48 ? "gestern" : "vor " + hours / 24 + " Tagen";
    }

    private static String seconds(long since) {
        return String.format(Locale.GERMAN, "%.1f s", (SystemClock.elapsedRealtime() - since) / 1000f);
    }

    /** One line for the top of the page. */
    static String verdict(List<Item> items) {
        int bad = count(items, State.BAD), open = count(items, State.OPEN);
        if (bad > 0) return bad == 1 ? "1 Teil funktioniert nicht" : bad + " Teile funktionieren nicht";
        return open == 0 ? "Alles läuft" : open == 1 ? "Kein Fehler, 1 Punkt ist noch offen" : "Kein Fehler, " + open + " Punkte sind noch offen";
    }

    private static int count(List<Item> items, State state, String title) {
        int count = 0;
        for (Item item : items) if (item.state == state && item.title.equals(title)) count++;
        return count;
    }

    private static int count(List<Item> items, State state) {
        int count = 0;
        for (Item item : items) if (item.state == state) count++;
        return count;
    }

    /** The result as text to send: the phone and the app, no names and no games. */
    static String report(Context context, List<Item> items) {
        StringBuilder out = new StringBuilder("Sigma Patches Selbsttest\nHandy: ").append(Build.MANUFACTURER).append(' ')
            .append(Build.MODEL).append(", Android ").append(Build.VERSION.RELEASE).append('\n');
        try {
            PackageInfo app = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            out.append("App: ").append(app.packageName).append(' ').append(app.versionName).append('\n');
        } catch (Exception ignored) {
            // The rest still helps.
        }
        for (Item item : items) out.append('[').append(item.state.sign).append("] ").append(item.title).append(": ").append(item.detail).append('\n');
        if (AppBoard.failed() || count(items, State.OPEN, MOVES) > 0) out.append('\n').append(AppBoard.report());
        return out.toString();
    }
}
