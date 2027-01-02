package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachAnalyzer;
import app.noam.extension.chesscom.gamereview.CoachBridge;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.theme.Accent;

/**
 * After a game against a person: once its screen is left, the coach looks the finished game up in chess.com's
 * public data, analyses it and offers the recap in a small bar. While the game is on screen only its screen's
 * name is noticed; nothing is loaded or searched, and the next game stops whatever is still going on.
 */
public final class AfterGame {
    private static final String GAME = "com.chess.realchess.ui.game.RealGameActivity";
    private static final String REVIEW = "com.chess.gamereview.v2.GameReviewActivity";
    /** chess.com's public data can be a little behind. */
    private static final long[] TRIES = {4_000, 30_000, 120_000, 300_000};
    private static final long BAR_MS = 15_000;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** When the game's screen was first seen, in ms; 0 while there is nothing to recap. */
    private static long playedAt;
    private static volatile boolean working;
    /** A recap that is ready but has not been offered yet. */
    private static CoachGame ready;
    private static final Runnable LOOK = AfterGame::look;
    private static int tries;

    private AfterGame() {}

    /** Called for every screen that comes to the front. Never throws. */
    public static void onActivityResumed(Activity activity) {
        try {
            if (!Features.patternMemoryPatched() || !Features.isEnabled(Features.PATTERN_MEMORY)
                || !CoachSettings.afterGame()) return;
            if (GameReview.isLiveMatch(activity)) {
                MAIN.removeCallbacks(LOOK);
                if (playedAt == 0 && GAME.equals(activity.getClass().getName())) playedAt = System.currentTimeMillis();
                return;
            }
            if (!activity.getClass().getName().startsWith("com.chess.")) return;
            if (ready != null) offer(activity);
            if (playedAt == 0 || working) return;
            tries = 0;
            MAIN.removeCallbacks(LOOK);
            MAIN.postDelayed(LOOK, TRIES[0]);
        } catch (Throwable t) {
            Utils.logError("The recap after a game failed", t);
        }
    }

    private static boolean busy() {
        Activity top = Utils.topActivity();
        return top == null || GameReview.isLiveMatch(top) || REVIEW.equals(top.getClass().getName()) || Overnight.isRunning();
    }

    private static void look() {
        // Overlays such as the review run an engine of their own; leaving them comes back here.
        if (playedAt == 0 || working || busy() || CoachSettings.username().isEmpty() || !CoachAnalyzer.engineAvailable()
            || CoachAnalyzer.waitReason(Utils.context()) != null) return;
        long since = playedAt;
        working = true;
        new Thread(() -> {
            CoachGame game = null;
            boolean stopped = false;
            try {
                game = newest(since);
                stopped = game == null && busy();
            } catch (Throwable t) {
                Utils.logError("The game just played could not be looked at", t);
            }
            CoachGame found = game;
            boolean interrupted = stopped;
            MAIN.post(() -> finished(found, interrupted));
        }, "coach-after-game").start();
    }

    private static void finished(CoachGame game, boolean interrupted) {
        working = false;
        if (game != null) {
            playedAt = 0;
            ready = game;
            Activity top = Utils.resumedActivity();
            if (top != null && !GameReview.isLiveMatch(top) && top.getClass().getName().startsWith("com.chess.")) offer(top);
        } else if (!interrupted && ++tries < TRIES.length) {
            MAIN.postDelayed(LOOK, TRIES[tries]);
        } else if (!interrupted) {
            // Aborted, a variant, or a time control the coach leaves out.
            playedAt = 0;
        }
    }

    /** The newest game that ended after {@code since}, analysed; null when there is none yet or it was stopped. */
    private static CoachGame newest(long since) throws IOException {
        android.content.Context context = Utils.context();
        List<CoachGame> games = CoachBridge.allGames(context);
        GameFetcher.Raw raw = GameFetcher.latest(CoachSettings.username(), CoachSettings.timeClasses(),
            CoachSettings.ratedOnly(), since / 1000);
        if (raw == null) return null;
        CoachGame known = ReviewCoach.same(games, raw);
        if (known != null) return known;
        CoachAnalyzer.Plan plan = new CoachAnalyzer.Plan();
        // The app is in use meanwhile, so the phone keeps some of its power.
        if (plan.threads == 0) plan.threads = 2;
        plan.background = true;
        CoachAnalyzer.analyse(context, Collections.singletonList(raw), plan, new CoachAnalyzer.Listener() {
            @Override
            public void progress(int game, int games, int ply, int plies) {}

            @Override
            public boolean cancelled() {
                return busy();
            }
        });
        CoachGame analysed = ReviewCoach.same(CoachStore.load(context), raw);
        if (analysed != null) {
            List<CoachGame> one = Collections.singletonList(analysed);
            app.noam.extension.chesscom.gamereview.Highlights.find(context, one, true,
                new app.noam.extension.chesscom.gamereview.Highlights.Control() {
                    @Override
                    public void progress(int done, int count) {}

                    @Override
                    public boolean cancelled() {
                        return busy();
                    }
                });
            Marks.apply(context, one);
        }
        return analysed;
    }

    /** A bar over the app's bottom bar; it goes away by itself. */
    private static void offer(Activity activity) {
        CoachGame game = ready;
        ready = null;
        Recap recap = game == null ? null : Recap.of(game, CoachSettings.username());
        if (recap == null) return;
        float density = activity.getResources().getDisplayMetrics().density;
        CoachStyle.Look look = CoachStyle.look(activity);
        LinearLayout bar = new LinearLayout(activity);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(CoachStyle.card(look.light ? look.card : CoachStyle.mix(look.card, 0xFFFFFFFF, 0.08f), Math.round(12 * density), Math.max(1, Math.round(density))));
        bar.setElevation(8 * density);
        int pad = Math.round(14 * density);
        bar.setPadding(pad, pad / 2, pad / 2, pad / 2);
        TextView words = new TextView(activity);
        words.setText("Dein Fazit gegen " + recap.opponent + " ist fertig");
        words.setTextColor(look.text);
        words.setTextSize(15);
        bar.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView open = new TextView(activity);
        open.setText("Ansehen");
        open.setTextSize(15);
        open.setTypeface(Typeface.DEFAULT_BOLD);
        open.setGravity(Gravity.CENTER);
        open.setTextColor(CoachStyle.contrast(Accent.current()));
        open.setBackground(CoachStyle.button(Accent.current(), Math.round(8 * density), Math.round(3 * density)));
        open.setPadding(pad, pad * 2 / 3, pad, pad * 2 / 3 + Math.round(3 * density));
        open.setMinHeight(Math.round(44 * density));
        open.setOnClickListener(v -> {
            remove(bar);
            RecapScreen.show(activity, game);
        });
        bar.addView(open);
        TextView close = new TextView(activity);
        close.setText("×");
        close.setTextSize(22);
        close.setTextColor(look.soft);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("Schließen");
        close.setOnClickListener(v -> remove(bar));
        bar.addView(close, new LinearLayout.LayoutParams(Math.round(44 * density), Math.round(44 * density)));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        int side = Math.round(12 * density);
        params.setMargins(side, 0, side, Math.round(120 * density));
        activity.addContentView(bar, params);
        Proof.seen(Proof.RECAP);
        bar.postDelayed(() -> remove(bar), BAR_MS);
    }

    private static void remove(View view) {
        if (view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
    }
}
