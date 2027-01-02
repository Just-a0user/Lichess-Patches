package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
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
    private TextView position, status, facts, stop, background, start;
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
        toggle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        CoachStyle.style(toggle, look, getContext().getResources().getDisplayMetrics().density);
        toggle.setPadding(dp(16), dp(14), dp(16), dp(14));
        toggle.setChecked(CoachSettings.nightScreensaver());
        toggle.setOnCheckedChangeListener((v, on) -> {
            CoachSettings.setNightScreensaver(on);
            touchedAt = SystemClock.elapsedRealtime();
            update();
        });
        options.addView(toggle, wide());
        TextView explain = text("An: Das Display bleibt an, fast schwarz. Uhr und Fortschritt fliegen umher, damit nichts einbrennt. Nimmst du das "
            + "Handy in die Hand, werden sie langsam. "
            + "Aus: Das Display geht normal aus, die Analyse läuft weiter.", 13.5f, SOFT);
        explain.setPadding(dp(16), 0, dp(16), dp(14));
        options.addView(explain);

        start = button("Starten", true, () -> {
            Overnight.begin(activity);
            update();
        });
        addButton(start);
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
        // Nothing ran yet: the page says what will happen and waits for the button.
        boolean fresh = !running && Overnight.result.isEmpty();
        position.setText(fresh ? "Bereit" : running ? where.isEmpty() ? "Startet" : where : "Fertig");
        status.setText(fresh ? plan() : running ? Overnight.status : Overnight.result);
        bar.setVisibility(fresh ? View.GONE : View.VISIBLE);
        start.setVisibility(running ? View.GONE : View.VISIBLE);
        start.setText(fresh ? "Starten" : "Noch einmal starten");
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
    }

    /** What a start does, by the settings. */
    private static String plan() {
        int games = CoachSettings.nightGames();
        return (games == 0 ? "Alle Partien, die der Coach noch nicht kennt" : "Bis zu " + games + " Partien, die der Coach noch nicht kennt")
            + ", mit Tiefe " + CoachSettings.nightDepth() + "." + (CoachSettings.nightAgain() ? " Danach rechnet er ältere gründlicher nach." : "")
            + (CoachSettings.nightChargingOnly() ? " Steck das Handy ans Ladekabel." : "") + " Wird es zu warm, macht er Pause.";
    }

    private void saver(boolean on) {
        if (on == (saver.getVisibility() == View.VISIBLE)) return;
        saver.setVisibility(on ? View.VISIBLE : View.GONE);
        saver.run(on);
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
        if (saver != null) saver.run(false);
    }

    /**
     * A dim clock with a king and the progress that bounces around like the DVD logo, so no pixel shows the
     * same thing for long. Taking the phone in the hand slows it down to read it.
     */
    static final class Saver extends View implements SensorEventListener {
        private static final long FRAME_MS = 33, CALM_MS = 1_500;
        /** Change of the acceleration, in m/s², that counts as moving the phone. */
        private static final float MOVED = 0.6f;
        /** Dim, and with little blue, which wears out first on an OLED. */
        private static final int[] COLORS = {0xFF9A9A9A, 0xFF8F9A78, 0xFF9A8A6E, 0xFF7F938F, 0xFF9A7F7A};

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Bounce bounce = new Bounce(System.nanoTime());
        private final float[] last = new float[3];
        private boolean measured, listening;
        private long movedAt = -CALM_MS, frameAt;

        Saver(Context context) {
            super(context);
            setBackgroundColor(0xFF000000);
        }

        /** Listens for movement only while it is on. */
        void run(boolean on) {
            SensorManager sensors = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
            Sensor sensor = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            frameAt = 0;
            if (on == listening || sensor == null) return;
            listening = on;
            measured = false;
            if (on) sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI);
            else sensors.unregisterListener(this);
        }

        @Override
        public void onSensorChanged(SensorEvent event) {
            float change = 0;
            for (int i = 0; i < 3; i++) {
                change += Math.abs(event.values[i] - last[i]);
                last[i] = event.values[i];
            }
            if (measured && change > MOVED) movedAt = SystemClock.elapsedRealtime();
            measured = true;
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {}

        @Override
        protected void onDraw(Canvas canvas) {
            float unit = Math.min(getWidth(), getHeight()) / 10f;
            long now = SystemClock.elapsedRealtime();
            float seconds = frameAt == 0 ? 0 : (now - frameAt) / 1000f;
            frameAt = now;
            bounce.step(seconds, getWidth() - unit * 6f, getHeight() - unit * 5.9f, unit * 1.6f, now - movedAt < CALM_MS);
            float left = bounce.x, top = bounce.y, centre = left + unit * 3f;
            int color = COLORS[bounce.bounces % COLORS.length];

            canvas.saveLayerAlpha(left, top, left + unit * 6f, top + unit * 5.9f, 150);
            BoardView.drawPiece(canvas, paint, 'K', left + unit * 1.9f, top, unit * 2.2f);
            canvas.restore();

            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setColor(color);
            paint.setTextSize(unit * 1.6f);
            canvas.drawText(DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()), centre, top + unit * 3.7f, paint);
            paint.setTextSize(unit * 0.42f);
            paint.setAlpha(190);
            canvas.drawText(Overnight.position(), centre, top + unit * 4.4f, paint);
            String time = Overnight.timeLeft(), heat = Overnight.temperature();
            canvas.drawText(time.isEmpty() ? heat : heat.isEmpty() ? time : time + " · " + heat, centre,
                top + unit * 5f, paint);
            if (Overnight.status.startsWith("Pause")) canvas.drawText(Overnight.status, centre, top + unit * 5.6f, paint);
            postInvalidateDelayed(FRAME_MS);
        }
    }
}
