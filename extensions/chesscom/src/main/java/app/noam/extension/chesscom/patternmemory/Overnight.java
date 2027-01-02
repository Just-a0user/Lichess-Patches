package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachAnalyzer;
import app.noam.extension.chesscom.gamereview.CoachBridge;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.gamereview.Highlights;

/**
 * The overnight analysis: many finished games, deeper than usual, with an engine on every fast core of the
 * phone. It watches the temperature and the charge all the time (see {@link HeatGuard}) and waits while a
 * game against a person is on screen. {@link OvernightService} keeps it alive in the background; the
 * work itself is here, so it still runs with the app open when the service cannot start.
 */
public final class Overnight {
    private static final long PAUSE_STEP_MS = 5_000, SENSOR_MS = 3_000;
    /** How many seconds ahead Android guesses the heat; it does not answer more often than once a second. */
    private static final int HEAT_FORECAST_S = 10;
    private static final String LIVE_PAUSE = "Pause: Eine Live-Partie läuft";

    /** What the screen and the notification show. Written by the worker, read from anywhere. */
    static volatile boolean running, stopping;
    static volatile int game, games, analysed;
    public static volatile String status = "", result = "";
    static volatile float celsius = Float.NaN;
    static volatile long startedAt;
    /** Time spent working, without the breaks, for the estimate. */
    private static volatile long workedMs;
    private static volatile int percent;

    private Overnight() {}

    public static boolean isRunning() {
        return running;
    }

    /** Starts it unless it runs already; null, or why it cannot start. */
    static synchronized String start(Context context) {
        if (running) return null;
        CoachUser.refresh(context);
        if (CoachSettings.username().isEmpty()) return "Melde dich bei Chess.com an oder trag deinen Namen in den Coach-Einstellungen ein.";
        if (!CoachAnalyzer.engineAvailable()) {
            return "Es ist kein Stockfish eingerichtet. Wähl beim Patchen \"Stockfish analysis\" aus.";
        }
        Context app = context.getApplicationContext();
        running = true;
        stopping = false;
        game = games = analysed = percent = 0;
        workedMs = 0;
        startedAt = SystemClock.elapsedRealtime();
        status = "Suche Partien auf Chess.com …";
        result = "";
        OvernightService.start(app);
        new Thread(() -> work(app), "coach-overnight").start();
        return null;
    }

    static void stop() {
        if (running) {
            stopping = true;
            status = "Wird beendet …";
        }
    }

    private static void work(Context context) {
        PowerManager.WakeLock lock = null;
        String note = null;
        try {
            // Only held while this runs, and let go below whatever happens.
            PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            try {
                lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PatternMemory:overnight");
                lock.setReferenceCounted(false);
                lock.acquire();
            } catch (SecurityException e) {
                Utils.logError("The overnight analysis runs without a wake lock", e);
            }
            note = analyse(context, power);
        } catch (Throwable t) {
            Utils.logError("The overnight analysis failed", t);
            note = "Die Analyse ist mit einem Fehler abgebrochen.";
        } finally {
            if (lock != null && lock.isHeld()) lock.release();
            result = summary(context, note);
            status = "Fertig";
            running = false;
            OvernightService.finished(context, result);
        }
    }

    /** Returns why it ended early, or null. */
    private static String analyse(Context context, PowerManager power) {
        String note = null;
        int limit = CoachSettings.nightGames() == 0 ? GameFetcher.ALL : CoachSettings.nightGames();
        int depth = CoachSettings.nightDepth();
        Set<String> known = CoachStore.keys(CoachBridge.allGames(context));
        Map<String, GameFetcher.Raw> seen = new HashMap<>();
        List<GameFetcher.Raw> jobs = new ArrayList<>();
        try {
            jobs.addAll(GameFetcher.fetch(CoachSettings.username(), limit, CoachSettings.timeClasses(),
                CoachSettings.ratedOnly(), known, seen, () -> stopping));
            CoachStore.update(context, seen);
        } catch (IOException e) {
            Utils.logError("The games could not be loaded", e);
            note = e.getMessage();
        }
        if (CoachSettings.nightAgain()) jobs.addAll(older(context, depth, limit - jobs.size()));
        games = jobs.size();
        if (stopping) return note;

        CoachAnalyzer.Plan plan = new CoachAnalyzer.Plan();
        plan.depth = depth;
        plan.background = true;
        // The phone's own power is the point; the computer only when it is the one chosen, or all there is.
        if (plan.engine != CoachSettings.ENGINE_COMPUTER && Features.stockfishPatched()) {
            plan.engine = CoachSettings.ENGINE_PHONE;
            // Every fast core, whatever the setting for the daytime says.
            plan.threads = 0;
        }
        Watch watch = new Watch(context, power, plan.engine == CoachSettings.ENGINE_PHONE);
        int failures = 0, done = 0;
        while (done < jobs.size() && !watch.cancelled()) {
            // The analyzer refuses to start during a live game; that is a wait, not a failure.
            if (liveGame()) {
                watch.mode();
                sleep(PAUSE_STEP_MS);
                continue;
            }
            watch.offset = done;
            CoachAnalyzer.Outcome outcome = CoachAnalyzer.analyse(context, jobs.subList(done, jobs.size()), plan, watch);
            done += outcome.done;
            analysed += outcome.analysed;
            if (outcome.problem == null) break;
            // A long night can lose the engines once; new ones go on with the game they were at.
            if (liveGame()) continue;
            failures = outcome.analysed > 0 ? 1 : failures + 1;
            if (failures >= 3) return outcome.problem;
            sleep(PAUSE_STEP_MS);
        }
        watch.searching = true;
        Highlights.find(context, CoachBridge.allGames(context), true, watch);
        return watch.note != null ? watch.note : note;
    }

    /** Games analysed less deeply than this night does, newest first. */
    private static List<GameFetcher.Raw> older(Context context, int depth, int max) {
        List<CoachGame> stored = new ArrayList<>();
        for (CoachGame g : CoachStore.load(context)) if (g.depth < depth) stored.add(g);
        Collections.sort(stored, (a, b) -> (b.date == null ? "" : b.date).compareTo(a.date == null ? "" : a.date));
        List<GameFetcher.Raw> raws = new ArrayList<>();
        for (CoachGame g : stored) {
            if (raws.size() >= max) break;
            raws.add(GameFetcher.Raw.of(g));
        }
        return raws;
    }

    private static boolean liveGame() {
        return GameReview.isLiveMatch(Utils.topActivity());
    }

    /** Watches over the engines: heat, charge, live games and the time limit. */
    private static final class Watch implements CoachAnalyzer.Listener, Highlights.Control {
        private final Context context;
        private final PowerManager power;
        private final boolean phone;
        private final HeatGuard guard = new HeatGuard(CoachSettings.nightHeat(), CoachSettings.nightChargingOnly());
        private final long endsAt;
        private HeatGuard.Mode strength = HeatGuard.Mode.FULL;
        private long sensorsAt, askedAt;
        /** Why it pauses, as the sensors last said, or null. */
        private String pausedFor;
        private boolean working;
        /** The analysis is done, it looks for the special moves in the games. */
        boolean searching;
        int offset;
        String note;

        Watch(Context context, PowerManager power, boolean phone) {
            this.context = context;
            this.power = power;
            this.phone = phone;
            int hours = CoachSettings.nightHours();
            endsAt = hours == 0 ? Long.MAX_VALUE : startedAt + hours * 3_600_000L;
        }

        @Override
        public void progress(int number, int total, int ply, int plies) {
            game = offset + number;
            percent = plies == 0 ? 0 : 100 * (ply - 1) / plies;
        }

        @Override
        public void progress(int done, int total) {}

        @Override
        public boolean cancelled() {
            return stopping || note != null;
        }

        @Override
        public HeatGuard.Mode mode() {
            long now = SystemClock.elapsedRealtime();
            // A pause is not work, so it does not count towards the estimate.
            if (working) workedMs += now - askedAt;
            askedAt = now;
            if (now >= endsAt) note = "Die eingestellte Zeit ist um.";
            if (cancelled()) return HeatGuard.Mode.PAUSE;
            if (sensorsAt == 0 || now - sensorsAt >= SENSOR_MS) {
                sensorsAt = now;
                pausedFor = sensors();
            }
            String pause = liveGame() ? LIVE_PAUSE : pausedFor;
            working = pause == null;
            if (stopping) return HeatGuard.Mode.PAUSE;
            status = pause != null ? pause : searching ? "Sucht deine besonderen Züge"
                : strength == HeatGuard.Mode.SLOW ? "Halbe Kraft, damit das Handy kühl bleibt" : "Volle Kraft";
            return working ? strength : HeatGuard.Mode.PAUSE;
        }

        /** Why to pause, or null. */
        private String sensors() {
            Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int tenths = battery == null ? 0 : battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            // 0 is what phones without a sensor report.
            celsius = tenths == 0 ? Float.NaN : tenths / 10f;
            boolean plugged = battery != null && battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            int level = battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = battery == null ? 100 : battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) level = level * 100 / scale;
            int thermal = Build.VERSION.SDK_INT >= 29 ? power.getCurrentThermalStatus() : -1;
            float headroom = Build.VERSION.SDK_INT >= 30 ? power.getThermalHeadroom(HEAT_FORECAST_S) : Float.NaN;
            strength = guard.update(celsius, thermal, headroom, plugged, level);
            // With the computer doing the work the phone's heat is not the analysis' doing.
            if (!phone && guard.reason() == HeatGuard.Reason.HEAT) strength = HeatGuard.Mode.FULL;
            if (strength != HeatGuard.Mode.PAUSE) return null;
            switch (guard.reason()) {
                case HEAT: return "Pause: Das Handy kühlt ab";
                case NOT_CHARGING: return "Pause: Steck das Ladekabel ein";
                default: return "Pause: Der Akku lädt erst wieder auf";
            }
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            stopping = true;
        }
    }

    private static String summary(Context context, String note) {
        StringBuilder out = new StringBuilder();
        if (analysed > 0) {
            out.append(analysed == 1 ? "1 Partie analysiert." : analysed + " Partien analysiert.");
            try {
                List<CoachGame> all = CoachBridge.allGames(context);
                PatternMiner.Report report = PatternMiner.mine(all, CoachSettings.username(), CoachSettings.options());
                if (!report.patterns.isEmpty()) {
                    out.append(" Häufigster Fehler: ").append(report.patterns.get(0).motif.label).append('.');
                }
            } catch (RuntimeException e) {
                Utils.logError("The overnight summary failed", e);
            }
        } else if (note == null && !stopping) {
            out.append("Keine neuen Partien. Deine anderen sind schon analysiert.");
        } else if (note == null) {
            out.append("Beendet, bevor eine Partie fertig war.");
        }
        if (note != null) out.append(out.length() > 0 ? " " : "").append(note);
        return out.toString();
    }

    /** "Partie 12 von 100", or an empty text before the games are known. */
    static String position() {
        return games == 0 ? "" : String.format(Locale.GERMAN, "Partie %d von %d", Math.max(1, game), games);
    }

    /** How far the whole night is, 0..1. */
    static float fraction() {
        return games == 0 ? 0f : Math.min(1f, (Math.max(0, game - 1) + percent / 100f) / games);
    }

    /** The time left without breaks, or an empty text while there is nothing to go by. */
    static String timeLeft() {
        float done = fraction();
        if (!running || done <= 0f || workedMs < 60_000) return "";
        long minutes = (long) (workedMs / done * (1 - done) / 60_000);
        return minutes < 1 ? "fast fertig" : minutes < 60 ? "noch etwa " + minutes + " min"
            : String.format(Locale.GERMAN, "noch etwa %d h %02d min", minutes / 60, minutes % 60);
    }

    static String temperature() {
        return Float.isNaN(celsius) ? "" : String.format(Locale.GERMAN, "Akku %.0f °C", celsius);
    }

    /** The page with the start button, or with how far it is. */
    public static void open(Activity activity) {
        if (activity != null) OvernightScreen.show(activity);
    }

    /** Asks for what is missing and starts. */
    static void begin(Activity activity) {
        if (GameReview.isLiveMatch(activity)) {
            Utils.toast("Erst nach deiner Partie.");
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 0);
        }
        String problem = start(activity);
        if (problem != null) Utils.toast(problem);
    }
}
