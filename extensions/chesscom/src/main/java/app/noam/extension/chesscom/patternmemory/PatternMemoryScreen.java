package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.LinearLayout;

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
    /** The wait on screen, so a second tap does not start everything twice; main thread only. */
    private static CoachDialog waiting;

    private PatternMemoryScreen() {}

    public static void show(Activity activity) {
        open(activity, false);
    }

    /** Analyses the new games now, whatever the automatic analysis is set to. */
    public static void analyse(Activity activity) {
        open(activity, true);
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

    /** The widget's puzzle of the day; {@code closed} runs when there is nothing left to see. */
    public static void daily(Activity activity, Runnable closed) {
        if (activity == null) return;
        load(activity, false, null, (report, games, note) -> {
            Daily.Entry entry = CoachSettings.daily().today(CoachSettings.today());
            Puzzle today = null;
            if (report != null && entry != null) {
                for (Puzzle puzzle : report.puzzles) if (puzzle.key.equals(entry.key)) today = puzzle;
            }
            if (today != null) {
                PuzzleScreen.show(activity, java.util.Collections.singletonList(today), closed);
                return;
            }
            Utils.toast("Noch kein Puzzle für heute. Lass den Coach zuerst Partien analysieren.");
            closed.run();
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
            run(activity, false, wait + " Die automatische Analyse wartet. Im Reiter Partien startest du sie trotzdem.");
            return;
        }
        run(activity, analyse, null);
    }

    private static void askName(Activity activity, Runnable done, Runnable skip) {
        CoachDialog dialog = CoachDialog.of(activity, "Wie heißt du auf Chess.com?");
        if (dialog == null) return;
        dialog.message("Damit lädt der Coach deine Partien und analysiert die neuen. Gesendet wird nur dieser Name, an die "
                + "öffentliche Chess.com-Schnittstelle.")
            .field(CoachSettings.username(), "Dein Chess.com-Name", false, "Weiter", typed -> {
                String name = CoachUser.clean(typed);
                if (name == null) return "Das ist kein Chess.com-Name. Er hat keine Leerzeichen.";
                CoachSettings.setUsername(name);
                // After this dialog has closed.
                new android.os.Handler(android.os.Looper.getMainLooper()).post(done);
                return null;
            })
            .other("Ohne Analyse", skip).open();
    }

    private static void run(Activity activity, boolean analyse, String firstNote) {
        load(activity, analyse, firstNote, (report, games, note) -> {
            if (report == null || report.games == 0) showEmpty(activity, note);
            else ReportScreen.show(activity, report, games, note, () -> open(activity, true));
        });
    }

    private static void load(Activity activity, boolean analyse, String firstNote, Opened opened) {
        if (waiting != null && waiting.isShowing()) return;
        AtomicBoolean cancel = new AtomicBoolean();
        CoachDialog loading = CoachDialog.loading(activity, "Coach",
            analyse ? "Suche neue Partien auf Chess.com …" : "Lese gespeicherte Partien …", "Abbrechen", () -> cancel.set(true));
        if (loading == null) return;
        waiting = loading;
        // A dark screen would slow the analysis down or end it.
        if (analyse) loading.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else loading.later();
        new Thread(() -> {
            String note = firstNote;
            PatternMiner.Report report = null;
            List<CoachGame> loaded = new ArrayList<>();
            try {
                if (analyse) note = analyseNew(activity, cancel, loading);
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
                report.calm = Calm.of(games, user, new java.util.Random());
                report.easy = Easy.of(app.noam.extension.chesscom.lichesspuzzle.EasyPuzzles.some(activity,
                    Easy.rating(CoachSettings.answers().level()), 80));
            } catch (Throwable t) {
                Utils.logError("The Pattern Memory report failed", t);
                note = "Der Bericht ließ sich nicht erstellen.";
            }
            if (report != null) CoachWidget.keep(activity.getApplicationContext(), report.puzzles);
            PatternMiner.Report result = report;
            String shownNote = note;
            List<CoachGame> kept = loaded;
            activity.runOnUiThread(() -> {
                loading.dismiss();
                waiting = null;
                // Without an analysis there is nothing worth showing after "Abbrechen".
                if (!analyse && cancel.get()) return;
                if (!activity.isFinishing() && !activity.isDestroyed()) opened.open(result, kept, shownNote);
            });
        }, "pattern-memory").start();
    }

    /** Loads the games with no analysis yet and analyses them. Returns a note for the report, or null. */
    private static String analyseNew(Activity activity, AtomicBoolean cancel, CoachDialog loading) {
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
                activity.runOnUiThread(() -> {
                    loading.say(String.format(Locale.GERMAN, "Analysiere Partie %d von %d%s", game, games, left));
                    loading.fraction((float) done);
                });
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
        new Empty(activity).open(note);
    }

    /** The coach before it knows a single game: what it needs, and the two ways on. */
    private static final class Empty extends CoachUi {
        Empty(Activity activity) {
            super(activity);
        }

        void open(String note) {
            LinearLayout root = page("Coach");
            String name = CoachSettings.username();
            empty("coach", "Noch keine Partien", "Der Coach schaut sich deine letzten Partien an und zeigt dir, welche Fehler "
                + "du immer wieder machst.");
            if (note != null) row(card(), "info", "Hinweis", note, null);
            addButton(button("Jetzt analysieren", true, () -> {
                dismiss();
                analyse(activity);
            }));
            LinearLayout more = card();
            row(more, "person", name.isEmpty() ? "Dein Chess.com-Name fehlt noch" : name, name.isEmpty()
                ? "Tipp hier, um ihn einzugeben" : "Dein Chess.com-Name. Tipp hier, um ihn zu ändern.", () ->
                askName(activity, () -> {
                    dismiss();
                    PatternMemoryScreen.show(activity);
                }, () -> { }));
            divider(more);
            row(more, "tune", "Einrichtung", "Partien, Stimme und Aussehen in zwei Minuten einstellen", () -> {
                dismiss();
                app.noam.extension.chesscom.settings.MorpheSettingsActivity.show(activity,
                    app.noam.extension.chesscom.Features.PAGE_WELCOME);
            });
            note("Nur fertige Partien. Die Analyse läuft auf dem Handy oder deinem Computer.");
            showFullScreen(root);
        }
    }
}
