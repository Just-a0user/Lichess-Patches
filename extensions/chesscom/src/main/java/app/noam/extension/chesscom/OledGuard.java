package app.noam.extension.chesscom;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import java.lang.ref.WeakReference;

/**
 * Lowers the risk of OLED burn-in: moves the picture by a couple of dp once a minute, and dims the
 * screen after a while without a touch. It cannot rule burn-in out.
 */
final class OledGuard {
    private static final long TICK_MS = 15_000, IDLE_MS = 180_000;
    private static final int TICKS_PER_SHIFT = 4;
    private static final float DIM = 0.15f;
    private static final int[][] STEPS = {{0, 0}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
    private static final String TAG = "morphe_oled_guard";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static WeakReference<Activity> current = new WeakReference<>(null);
    private static long lastTouch;
    private static int ticks, step;
    private static boolean dimmed;
    private static float before;

    private static final Runnable TICK = new Runnable() {
        @Override
        public void run() {
            Activity activity = current.get();
            if (activity == null) return;
            try {
                if (++ticks % TICKS_PER_SHIFT == 0) shift(activity, ++step % STEPS.length);
                if (!dimmed && SystemClock.uptimeMillis() - lastTouch >= IDLE_MS) dim(activity);
            } catch (Throwable t) {
                Utils.logError("The OLED protector failed", t);
            }
            MAIN.postDelayed(this, TICK_MS);
        }
    };

    private OledGuard() {}

    static void onResumed(Activity activity) {
        MAIN.removeCallbacks(TICK);
        if (!Features.isEnabled(Features.OLED_GUARD)) return;
        current = new WeakReference<>(activity);
        lastTouch = SystemClock.uptimeMillis();
        watchTouches(activity);
        MAIN.postDelayed(TICK, TICK_MS);
    }

    static void onPaused(Activity activity) {
        if (current.get() != activity) return;
        MAIN.removeCallbacks(TICK);
        undim(activity);
        shift(activity, 0);
        current = new WeakReference<>(null);
    }

    /** A view on top that sees each touch and lets it through. */
    private static void watchTouches(Activity activity) {
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        View watcher = decor.findViewWithTag(TAG);
        if (watcher != null) {
            watcher.bringToFront();
            return;
        }
        watcher = new View(activity) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent event) {
                lastTouch = SystemClock.uptimeMillis();
                Activity live = current.get();
                if (live != null) undim(live);
                return false;
            }
        };
        watcher.setTag(TAG);
        decor.addView(watcher, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private static void shift(Activity activity, int index) {
        View content = activity.findViewById(android.R.id.content);
        if (content == null) return;
        content.setTranslationX(STEPS[index][0] * Utils.dp(2));
        content.setTranslationY(STEPS[index][1] * Utils.dp(2));
    }

    private static void dim(Activity activity) {
        WindowManager.LayoutParams params = activity.getWindow().getAttributes();
        before = params.screenBrightness;
        params.screenBrightness = Math.min(DIM, systemBrightness(activity) / 2f);
        activity.getWindow().setAttributes(params);
        dimmed = true;
    }

    /** So dimming never makes an already dark screen brighter. */
    private static float systemBrightness(Context context) {
        int value = Settings.System.getInt(context.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
        return Math.max(0.02f, Math.min(1f, value / 255f));
    }

    private static void undim(Activity activity) {
        if (!dimmed) return;
        WindowManager.LayoutParams params = activity.getWindow().getAttributes();
        params.screenBrightness = before;
        activity.getWindow().setAttributes(params);
        dimmed = false;
    }
}
