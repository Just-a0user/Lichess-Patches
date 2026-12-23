package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachAnalyzer;
import app.noam.extension.chesscom.gamereview.CoachBridge;

/**
 * Pattern Memory Coach: what keeps going wrong in your finished games, and puzzles made from those
 * mistakes. Opening it loads the games chess.com has no review for yet, analyses them with Stockfish
 * (as far as the settings allow) and shows the report. Nothing here runs during a game.
 */
public final class PatternMemoryScreen {
    private PatternMemoryScreen() {}

    public static void show(Activity activity) {
        open(activity, false);
    }

    /** The puzzles from your mistakes as a grid, without analysing anything first. */
    public static void puzzles(Activity activity, Runnable chesscom) {
        if (activity == null) return;
        CoachUser.refresh(activity);
        load(activity, false, null, (report, games, note) -> {
            if (report == null || report.games == 0) showEmpty(activity, note);
            else PuzzleGridScreen.show(activity, report, chesscom, () -> show(activity));
        });
    }

    /** What a finished load opens, on the main thread; no report when it failed. */
    private interface Opened {
        void open(PatternMiner.Report report, List<CoachGame> games, String note);
    }

    /** {@code force}: analyse now, whatever the automatic analysis and its conditions say. */
    private static void open(Activity activity, boolean force) {
        if (activity == null) return;
        CoachUser.refresh(activity);
        if (Overnight.isRunning()) {
            // One engine at a time: the report opens with what the night has finished so far.
            if (force) Overnight.open(activity);
            else run(activity, false, "Die Nacht-Analyse läuft gerade: " + Overnight.status);
            return;
        }
        boolean analyse = force || CoachSettings.autoAnalyze();
        if (analyse && CoachSettings.username().isEmpty()) {
            askName(activity, () -> open(activity, force), () -> run(activity, false, null));
            return;
        }
        String wait = analyse && !force ? CoachAnalyzer.waitReason(activity) : null;
        if (wait != null) {
            run(activity, false, wait + " Die automatische Analyse wartet. Über \"Jetzt analysieren\" startest du sie trotzdem.");
            return;
        }
        run(activity, analyse, null);
    }

    private static void askName(Activity activity, Runnable done, Runnable skip) {
        EditText field = new EditText(activity);
        field.setSingleLine(true);
        field.setHint("Dein Chess.com-Name");
        field.setText(CoachSettings.username());
        FrameLayout box = new FrameLayout(activity);
        box.setPadding(48, 16, 48, 0);
        box.addView(field);
        new AlertDialog.Builder(activity).setTitle("Wie heißt du auf Chess.com?")
            .setMessage("Damit lädt der Coach deine Partien und analysiert die neuen. Gesendet wird nur dieser Name, an die öffentliche Chess.com-Schnittstelle.")
            .setView(box)
            .setPositiveButton("Weiter", (d, w) -> {
                CoachSettings.setUsername(field.getText().toString());
                if (CoachSettings.username().isEmpty()) skip.run(); else done.run();
            })
            .setNegativeButton("Ohne Analyse öffnen", (d, w) -> skip.run())
            .show();
    }

    private static void run(Activity activity, boolean analyse, String firstNote) {
        load(activity, analyse, firstNote, (report, games, note) -> {
            if (report == null || report.games == 0) showEmpty(activity, note);
            else ReportScreen.show(activity, report, games, note, () -> open(activity, true));
        });
    }

    private static void load(Activity activity, boolean analyse, String firstNote, Opened opened) {
        AtomicBoolean cancel = new AtomicBoolean();
        TextView progress = new TextView(activity);
        progress.setTextSize(15);
        progress.setPadding(48, 24, 48, 0);
        progress.setText(analyse ? "Suche neue Partien auf Chess.com …" : "Lese gespeicherte Partien …");
        AlertDialog loading = new AlertDialog.Builder(activity)
            .setTitle("Coach")
            .setView(progress)
            .setCancelable(false)
            .setNegativeButton("Abbrechen", (d, w) -> cancel.set(true))
            .show();
        // A dark screen would slow the analysis down or end it.
        if (analyse) loading.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            String note = firstNote;
            PatternMiner.Report report = null;
            List<CoachGame> loaded = new ArrayList<>();
            try {
                if (analyse) note = analyseNew(activity, cancel, progress);
                List<CoachGame> games = all(activity);
                loaded = games;
                String user = CoachSettings.username();
                if (user.isEmpty()) user = PatternMiner.detectUser(games);
                PatternMiner.Options options = CoachSettings.options();
                // The solved and the waiting ones are left out later, so the limit comes after that.
                options.puzzleLimit = Integer.MAX_VALUE;
                report = PatternMiner.mine(games, user, options);
                report.threats = Threats.of(games, user,
                    new Repeated(games, user, options.repeatedClasses, options.repeatedTimes));
                report.chances = WonGames.of(games, user);
                report.mates = Mates.of(games, user);
            } catch (Throwable t) {
                Utils.logError("The Pattern Memory report failed", t);
                note = "Der Bericht ließ sich nicht erstellen.";
            }
            PatternMiner.Report result = report;
            String shownNote = note;
            List<CoachGame> kept = loaded;
            activity.runOnUiThread(() -> {
                try {
                    loading.dismiss();
                } catch (RuntimeException ignored) {
                    // The screen is gone already.
                }
                if (!activity.isFinishing() && !activity.isDestroyed()) opened.open(result, kept, shownNote);
            });
        }, "pattern-memory").start();
    }

    /** Loads the games with no analysis yet and analyses them. Returns a note for the report, or null. */
    private static String analyseNew(Activity activity, AtomicBoolean cancel, TextView progress) {
        if (!CoachAnalyzer.engineAvailable()) {
            return "Es ist kein Stockfish eingerichtet, deshalb werden neue Partien nicht analysiert. "
                + "Wähl beim Patchen \"Stockfish analysis\" aus oder richte den Computer ein.";
        }
        Set<String> known = new HashSet<>();
        for (CoachGame game : all(activity)) known.add(CoachStore.key(game));
        List<GameFetcher.Raw> raws;
        Map<String, GameFetcher.Raw> seen = new HashMap<>();
        try {
            raws = GameFetcher.fetch(CoachSettings.username(), CoachSettings.gameCount(), CoachSettings.timeClasses(),
                CoachSettings.ratedOnly(), known, seen, cancel::get);
            CoachStore.update(activity, seen);
        } catch (IOException e) {
            Utils.logError("The games could not be loaded", e);
            return e.getMessage();
        }
        if (raws.isEmpty()) return null;
        long started = SystemClock.elapsedRealtime();
        CoachAnalyzer.Outcome outcome = CoachAnalyzer.analyse(activity, raws, new CoachAnalyzer.Listener() {
            @Override
            public void progress(int game, int games, int ply, int plies) {
                double done = (game - 1 + (ply - 1) / (double) plies) / games;
                long passed = SystemClock.elapsedRealtime() - started;
                String left = done <= 0 || passed < 10_000 ? "" : String.format(Locale.GERMAN, "\nNoch etwa %d min",
                    Math.max(1, Math.round(passed / done * (1 - done) / 60_000)));
                activity.runOnUiThread(() -> progress.setText(String.format(Locale.GERMAN,
                    "Analysiere Partie %d von %d\nStellung %d von %d%s", game, games, ply, plies, left)));
            }

            @Override
            public boolean cancelled() {
                return cancel.get();
            }
        });
        if (outcome.problem != null) return outcome.problem + " (" + outcome.analysed + " neue Partien analysiert.)";
        return null;
    }

    private static List<CoachGame> all(Activity activity) {
        return CoachBridge.allGames(activity);
    }

    private static void showEmpty(Activity activity, String note) {
        String text = (note == null ? "" : note + "\n\n")
            + "Noch keine Partien. Der Coach analysiert deine letzten Chess.com-Partien selbst, sobald dein Name und "
            + "Stockfish eingerichtet sind (Einstellungen → Pattern Memory Coach).";
        new AlertDialog.Builder(activity).setTitle("Coach").setMessage(text)
            .setPositiveButton("Jetzt analysieren", (d, w) -> open(activity, true))
            .setNegativeButton("Schließen", null).show();
    }
}
