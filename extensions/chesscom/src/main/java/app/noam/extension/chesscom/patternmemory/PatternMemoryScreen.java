package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.LinearLayout;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachAnalyzer;
import app.noam.extension.chesscom.gamereview.CoachBridge;
import app.noam.extension.chesscom.gamereview.Highlights;

/**
 * Pattern Memory Coach: what keeps going wrong in your finished games, and puzzles made from those
 * mistakes. Opening it loads the games chess.com has no review for yet, analyses them with Stockfish
 * (as far as the settings allow) and shows the report. Nothing here runs during a game.
 */
public final class PatternMemoryScreen {
    /** The wait on screen, so a second tap does not start everything twice; main thread only. */
    private static CoachDialog waiting;

    private PatternMemoryScreen() {}

    /** Opens at once with what the coach knows; new games wait there for a tap. */
    public static void show(Activity activity) {
        show(activity, null);
    }

    private static void show(Activity activity, Runnable closed) {
        if (activity == null) return;
        CoachUser.refresh(activity);
        load(activity, null, Overnight.isRunning() ? "Die Nacht-Analyse läuft gerade: " + Overnight.status : null,
            (report, games, note) -> opened(activity, report, games, note, closed));
    }

    private static void opened(Activity activity, PatternMiner.Report report, List<CoachGame> games, String note, Runnable closed) {
        if (report == null || report.games == 0) new Empty(activity, closed).open(note);
        else ReportScreen.show(activity, report, games, note, closed);
    }

    /** Analyses the newest games now, for the end of the setup. */
    public static void analyse(Activity activity) {
        analyse(activity, null, false, null);
    }

    /**
     * Analyses games and then shows the coach with them.
     *
     * @param games  what {@link #look} found, or null to look first
     * @param older  games from before the newest one known are wanted
     * @param page   closes the page this was started from, once there is a new one to show; or null
     */
    static void analyse(Activity activity, List<GameFetcher.Raw> games, boolean older, Runnable page) {
        if (activity == null) return;
        if (Overnight.isRunning()) {
            // One engine at a time.
            OvernightScreen.show(activity);
            return;
        }
        CoachUser.refresh(activity);
        if (CoachSettings.username().isEmpty()) {
            askName(activity, () -> analyse(activity, games, older, page));
            return;
        }
        load(activity, new Job(games, older), null, (report, all, note) -> {
            if (page != null) page.run();
            opened(activity, report, all, note, null);
        });
    }

    /** What to analyse, and how it went. */
    private static final class Job {
        final List<GameFetcher.Raw> found;
        final boolean older;
        int analysed;
        /** Nothing was wrong, there is just nothing to analyse. */
        boolean nothing;

        Job(List<GameFetcher.Raw> found, boolean older) {
            this.found = found;
            this.older = older;
        }
    }

    /** Looks for games you played since the newest one the coach has; {@code then} runs on the main thread if there are any. */
    static void look(Activity activity, List<CoachGame> games, java.util.function.Consumer<List<GameFetcher.Raw>> then) {
        String user = CoachSettings.username();
        if (!CoachSettings.autoAnalyze() || user.isEmpty() || Overnight.isRunning() || !CoachAnalyzer.engineAvailable()) return;
        new Thread(() -> {
            try {
                List<GameFetcher.Raw> found = fetch(activity, games, user, false, () -> activity.isDestroyed());
                if (!found.isEmpty()) activity.runOnUiThread(() -> then.accept(found));
            } catch (Throwable t) {
                // Without a network the coach simply shows what it has.
                Utils.logError("No look for new games", t);
            }
        }, "coach-look").start();
    }

    private static List<GameFetcher.Raw> fetch(Activity activity, List<CoachGame> games, String user, boolean older,
                                               GameFetcher.Cancel cancel) throws IOException {
        Set<String> known = CoachStore.keys(games);
        Map<String, GameFetcher.Raw> seen = new HashMap<>();
        List<GameFetcher.Raw> found = GameFetcher.fetch(user, CoachSettings.gameCount(), CoachSettings.timeClasses(),
            CoachSettings.ratedOnly(), known, seen, older ? 0 : GameFetcher.newest(games), cancel);
        CoachStore.update(activity, seen);
        return found;
    }

    /** The puzzles from your mistakes as a grid. {@code chesscom} gets what to do once chess.com's board is ready. */
    public static void puzzles(Activity activity, java.util.function.Consumer<Runnable> chesscom) {
        if (activity == null) return;
        CoachUser.refresh(activity);
        load(activity, null, null, (report, games, note) -> {
            if (report == null || report.games == 0) new Empty(activity, null).open(note);
            else PuzzleGridScreen.show(activity, report, chesscom, () -> show(activity));
        });
    }

    /** The widget's puzzle of the day, or the coach when there is none; {@code closed} runs when that is left. */
    public static void daily(Activity activity, Runnable closed) {
        if (activity == null) return;
        load(activity, null, null, (report, games, note) -> {
            Daily.Entry entry = CoachSettings.daily().today(CoachSettings.today());
            Puzzle today = null;
            if (report != null && entry != null) {
                for (Puzzle puzzle : report.puzzles) if (puzzle.key.equals(entry.key)) today = puzzle;
            }
            if (today != null) PuzzleScreen.show(activity, java.util.Collections.singletonList(today), closed);
            else opened(activity, report, games, note, closed);
        });
    }

    /** Today's plan, from the reminder. */
    public static void day(Activity activity, Runnable closed) {
        if (activity == null) return;
        load(activity, null, null, (report, games, note) -> {
            if (report == null || report.games == 0) opened(activity, report, games, note, closed);
            else DayScreen.show(activity, report, games, closed);
        });
    }

    /** What a finished load opens, on the main thread; no report when it failed. */
    private interface Opened {
        void open(PatternMiner.Report report, List<CoachGame> games, String note);
    }

    private static void askName(Activity activity, Runnable done) {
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
            .other("Abbrechen", null).open();
    }

    private static void load(Activity activity, Job job, String firstNote, Opened opened) {
        if (waiting != null && waiting.isShowing()) return;
        AtomicBoolean cancel = new AtomicBoolean();
        CoachDialog loading = CoachDialog.loading(activity, "Coach",
            job != null ? "Suche neue Partien auf Chess.com …" : "Lese gespeicherte Partien …", "Abbrechen", () -> cancel.set(true));
        if (loading == null) return;
        waiting = loading;
        // A dark screen would slow the analysis down or end it.
        if (job != null) loading.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else loading.later();
        new Thread(() -> {
            String note = firstNote;
            PatternMiner.Report report = null;
            List<CoachGame> loaded = new ArrayList<>();
            try {
                if (job != null) note = analyseNew(activity, job, cancel, loading);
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
                // Cancelled is cancelled; only games that were finished until then are worth a new page.
                if (cancel.get() && (job == null || job.analysed == 0)) return;
                if (job != null && job.nothing) {
                    Utils.toast("Keine neuen Partien. Der Coach kennt schon alle.");
                    return;
                }
                if (!activity.isFinishing() && !activity.isDestroyed()) opened.open(result, kept, shownNote);
            });
        }, "pattern-memory").start();
    }

    /** Loads the games with no analysis yet and analyses them. Returns a note for the report, or null. */
    private static String analyseNew(Activity activity, Job job, AtomicBoolean cancel, CoachDialog loading) {
        if (!CoachAnalyzer.engineAvailable()) {
            return "Es ist kein Stockfish eingerichtet, deshalb werden neue Partien nicht analysiert. "
                + "Wähl beim Patchen \"Stockfish analysis\" aus oder richte den Computer ein.";
        }
        List<GameFetcher.Raw> raws = job.found;
        try {
            if (raws == null) raws = fetch(activity, all(activity), CoachSettings.username(), job.older, cancel::get);
        } catch (IOException e) {
            Utils.logError("The games could not be loaded", e);
            return e.getMessage();
        }
        // Some may have been analysed since they were found.
        Set<String> known = CoachStore.keys(all(activity));
        List<GameFetcher.Raw> open = new ArrayList<>();
        for (GameFetcher.Raw raw : raws) if (CoachStore.known(known, raw) == null) open.add(raw);
        raws = open;
        if (raws.isEmpty()) {
            job.nothing = !all(activity).isEmpty();
            return job.nothing || cancel.get() ? null : "Auf Chess.com gibt es für " + CoachSettings.username()
                + " keine passende Partie. Schau in den Einstellungen nach, welche Zeitkontrollen an sind.";
        }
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
        job.analysed = outcome.analysed;
        String special = outcome.analysed == 0 || cancel.get() ? null : special(activity, raws, cancel, loading);
        if (outcome.problem != null) return outcome.problem + " (" + outcome.analysed + " neue Partien analysiert.)";
        return special;
    }

    /** Looks for Brilliant, Great and Tricky moves in the games just analysed; what it found in words, or null. */
    private static String special(Activity activity, List<GameFetcher.Raw> raws, AtomicBoolean cancel, CoachDialog loading) {
        activity.runOnUiThread(() -> loading.say("Suche besondere Züge …"));
        Set<String> wanted = new java.util.HashSet<>();
        for (GameFetcher.Raw raw : raws) wanted.add(CoachStore.key(raw.link, String.join(" ", raw.uci)));
        List<CoachGame> games = new ArrayList<>();
        for (CoachGame game : CoachStore.load(activity)) if (wanted.contains(game.id)) games.add(game);
        Highlights.find(activity, games, false, new Highlights.Control() {
            @Override
            public void progress(int done, int count) {
                activity.runOnUiThread(() -> loading.fraction(done / (float) count));
            }

            @Override
            public boolean cancelled() {
                return cancel.get();
            }
        });
        Marks.apply(activity, games);
        String found = Marks.count(Marks.of(games, CoachSettings.username(), null));
        return found.isEmpty() ? null : "Besondere Züge gefunden: " + found + ". Sie stehen unter Partien.";
    }

    private static List<CoachGame> all(Activity activity) {
        return CoachBridge.allGames(activity);
    }

    /** The coach before it knows a single game: what it needs, and the two ways on. */
    private static final class Empty extends CoachUi {
        private Runnable closed;

        Empty(Activity activity, Runnable closed) {
            super(activity);
            this.closed = closed;
        }

        @Override
        protected void onDismissed() {
            Runnable run = closed;
            closed = null;
            if (run != null) run.run();
        }

        /** Another page takes over, so whoever waits for this one waits for nothing: the host stays. */
        private void replaced() {
            closed = null;
            dismiss();
        }

        void open(String note) {
            LinearLayout root = page("Coach");
            String name = CoachSettings.username();
            empty("coach", "Noch keine Partien", "Der Coach schaut sich deine letzten Partien an und zeigt dir, welche Fehler "
                + "du immer wieder machst.");
            if (note != null) row(card(), "info", "Hinweis", note, null);
            addButton(button("Jetzt analysieren", true, () -> analyse(activity, null, true, this::replaced)));
            LinearLayout more = card();
            row(more, "person", name.isEmpty() ? "Dein Chess.com-Name fehlt noch" : name, name.isEmpty()
                ? "Tipp hier, um ihn einzugeben" : "Dein Chess.com-Name. Tipp hier, um ihn zu ändern.", () ->
                askName(activity, () -> analyse(activity, null, true, this::replaced)));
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
