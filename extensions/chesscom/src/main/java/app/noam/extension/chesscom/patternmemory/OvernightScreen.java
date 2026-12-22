package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;

/**
 * The overnight analysis with the app open: how far it is, and a black screensaver that keeps the display
 * on, dimmed, with everything moving so nothing burns in. Closing it leaves the analysis running.
 */
final class OvernightScreen extends CoachUi {
    private static final long SAVER_AFTER_MS = 20_000, REFRESH_MS = 1_000;
    private static final float SAVER_BRIGHTNESS = 0.02f;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView position, status, facts, stop, background;
    private ProgressBar bar;
    private Saver saver;
    private long touchedAt = SystemClock.elapsedRealtime();

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            update();
            handler.postDelayed(this, REFRESH_MS);
        }
    };

    private OvernightScreen(Activity activity) {
        super(activity);
    }

    static void show(Activity activity) {
        new OvernightScreen(activity).build();
    }

    private void build() {
        LinearLayout page = page("Nacht-Analyse");
        LinearLayout card = card();
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        position = text("", 22, TEXT);
        position.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        card.addView(position);
        status = text("", 16, TEXT);
        card.addView(status);
        bar = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        LinearLayout.LayoutParams barParams = wide();
        barParams.setMargins(0, dp(12), 0, dp(8));
        card.addView(bar, barParams);
        facts = text("", 14, SOFT);
        card.addView(facts);

        LinearLayout options = card();
        Switch toggle = new Switch(getContext());
        toggle.setText("Bildschirmschoner");
        toggle.setTextColor(TEXT);
        toggle.setTextSize(16);
        toggle.setPadding(dp(16), dp(14), dp(16), dp(14));
        toggle.setChecked(CoachSettings.nightScreensaver());
        toggle.setOnCheckedChangeListener((v, on) -> {
            CoachSettings.setNightScreensaver(on);
            touchedAt = SystemClock.elapsedRealtime();
            update();
        });
        options.addView(toggle, wide());
        TextView explain = text("An: Das Display bleibt an, fast schwarz, und zeigt Uhr und Fortschritt. "
            + "Aus: Das Display geht normal aus, die Analyse läuft weiter.", 13.5f, SOFT);
        explain.setPadding(dp(16), 0, dp(16), dp(14));
        options.addView(explain);

        background = button("Im Hintergrund weiter", true, this::dismiss);
        addButton(background);
        stop = button("Beenden", false, () -> {
            if (Overnight.isRunning()) Overnight.stop();
            else dismiss();
            update();
        });
        addButton(stop);

        FrameLayout root = new FrameLayout(getContext());
        root.addView(page);
        saver = new Saver(getContext());
        saver.setVisibility(View.GONE);
        root.addView(saver, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT));
        showFullScreen(root);
        handler.post(refresh);
    }

    private void update() {
        boolean running = Overnight.isRunning();
        String where = Overnight.position();
        position.setText(running ? where.isEmpty() ? "Startet" : where : "Fertig");
        status.setText(running ? Overnight.status : Overnight.result);
        bar.setIndeterminate(running && Overnight.games == 0);
        bar.setProgress(running ? (int) (Overnight.fraction() * 1000) : 1000);
        StringBuilder more = new StringBuilder();
        for (String part : new String[]{Overnight.timeLeft(), Overnight.temperature()}) {
            if (!part.isEmpty()) more.append(more.length() > 0 ? " · " : "").append(part);
        }
        if (running && Overnight.games > 0 && !OvernightService.active) {
            more.append(more.length() > 0 ? "\n" : "").append("Läuft nur, solange die App offen ist.");
        }
        facts.setText(more);
        stop.setText(running ? "Beenden" : "Schließen");
        background.setVisibility(running && OvernightService.active ? View.VISIBLE : View.GONE);

        boolean keepOn = running && CoachSettings.nightScreensaver();
        saver(keepOn && SystemClock.elapsedRealtime() - touchedAt >= SAVER_AFTER_MS);
        Window window = getWindow();
        if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        saver.invalidate();
    }

    private void saver(boolean on) {
        if (on == (saver.getVisibility() == View.VISIBLE)) return;
        saver.setVisibility(on ? View.VISIBLE : View.GONE);
        Window window = getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        params.screenBrightness = on ? SAVER_BRIGHTNESS : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        window.setAttributes(params);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController bars = window.getInsetsController();
            if (bars == null) return;
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            if (on) bars.hide(WindowInsets.Type.systemBars());
            else bars.show(WindowInsets.Type.systemBars());
        } else {
            saver.setSystemUiVisibility(on ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        touchedAt = SystemClock.elapsedRealtime();
        if (saver != null && saver.getVisibility() == View.VISIBLE) {
            // The touch that wakes the screen must not press a button under it.
            if (event.getActionMasked() == MotionEvent.ACTION_UP) saver(false);
            return true;
        }
        return super.dispatchTouchEvent(event);
    }

    @Override
    protected void onDismissed() {
        handler.removeCallbacksAndMessages(null);
    }

    /** A dim clock with a king and the progress; it moves to another place every 20 seconds. */
    static final class Saver extends View {
        private static final long MOVE_MS = 20_000;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Saver(Context context) {
            super(context);
            setBackgroundColor(0xFF000000);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float unit = Math.min(getWidth(), getHeight()) / 10f;
            long step = SystemClock.elapsedRealtime() / MOVE_MS;
            // Two steps without a common factor visit the whole screen before a place repeats.
            float free = Math.max(0, getHeight() - unit * 6.4f), side = Math.max(0, getWidth() - unit * 7f);
            float left = side * (step * 3 % 8) / 7f, top = unit * 0.2f + free * (step * 5 % 13) / 12f;

            canvas.saveLayerAlpha(left, top, left + unit * 7f, top + unit * 6.2f, 150);
            BoardView.drawPiece(canvas, paint, 'K', left + unit * 2.4f, top, unit * 2.2f);
            canvas.restore();

            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(0xFF9A9A9A);
            paint.setTextSize(unit * 1.6f);
            float centre = left + unit * 3.5f;
            canvas.drawText(DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()), centre, top + unit * 3.8f, paint);
            paint.setColor(0xFF6E6E6E);
            paint.setTextSize(unit * 0.45f);
            canvas.drawText(Overnight.position(), centre, top + unit * 4.6f, paint);
            String left2 = Overnight.timeLeft(), heat = Overnight.temperature();
            canvas.drawText(left2.isEmpty() ? heat : heat.isEmpty() ? left2 : left2 + " · " + heat, centre,
                top + unit * 5.2f, paint);
            if (Overnight.status.startsWith("Pause")) canvas.drawText(Overnight.status, centre, top + unit * 5.8f, paint);
        }
    }
}
