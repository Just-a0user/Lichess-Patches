package app.noam.extension.chesscom.settings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.patternmemory.PatternMemoryScreen;

/**
 * Hosts {@link SettingsScreen} in a window of its own. A root mount only gets the stock app's
 * manifest, so this activity cannot be started there; {@link #show(Context, String)} then shows
 * the same screen in a dialog instead.
 */
public final class MorpheSettingsActivity extends Activity {
    public static final String EXTRA_PAGE = "morphe_page";
    /** Set by the coach's widget: the puzzle of the day opens over the page, and closing it closes both. */
    public static final String EXTRA_DAILY = "morphe_daily";
    /** Set by the coach's reminder: today's plan opens over the page. */
    public static final String EXTRA_DAY = "morphe_day";
    private static final String EXTRA_MARK = "morphe_mark";

    private SettingsScreen screen;
    /** The callback while back has something to do in here; without one Android shows where back leads. */
    private Object backCallback;

    /** Opens the screen: its own window when the app's manifest has it, else a dialog. */
    public static boolean show(Context context, String page) {
        if (context == null) return false;
        Intent intent = new Intent(context, MorpheSettingsActivity.class);
        if (page != null) intent.putExtra(EXTRA_PAGE, page);
        if (!(context instanceof Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
            return true;
        } catch (Throwable throwable) {
            Utils.logError("The app's manifest has no " + MorpheSettingsActivity.class.getName()
                + "; showing the screen in a dialog", throwable);
            return SettingsDialog.show(context, page);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        screen = new SettingsScreen(this);
        screen.window(getWindow());
        screen.onClose(this::finish);
        screen.onBackChanged(this::updateBack);
        // Every page is a window of its own here, as before the dialog existed.
        screen.pages((page, mark) -> startActivity(new Intent(this, MorpheSettingsActivity.class)
            .putExtra(EXTRA_PAGE, page).putExtra(EXTRA_MARK, mark)));
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setContentView(screen.create(getIntent().getStringExtra(EXTRA_PAGE), getIntent().getStringExtra(EXTRA_MARK),
            savedInstanceState));
        if (savedInstanceState == null) daily(getIntent());
    }

    private void daily(Intent intent) {
        if (intent.getBooleanExtra(EXTRA_DAILY, false)) PatternMemoryScreen.daily(this, this::finish);
        else if (intent.getBooleanExtra(EXTRA_DAY, false)) PatternMemoryScreen.day(this, this::finish);
    }

    /** Whether this is the setup, which nothing may open over. */
    boolean settingUp() {
        return screen != null && screen.settingUp();
    }

    /** Android 13 and later asks a callback; one that is always there would hide the picture of the page below. */
    private void updateBack() {
        if (Build.VERSION.SDK_INT < 33 || screen == null || screen.canGoBack() == (backCallback != null)) return;
        if (backCallback != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback) backCallback);
            backCallback = null;
        } else {
            OnBackInvokedCallback callback = this::back;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
            backCallback = callback;
        }
    }

    private void back() {
        if (!screen.goBack()) finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        back();
    }

    @Override
    protected void onResume() {
        super.onResume();
        screen.resume();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        screen.resume();
    }

    @Override
    protected void onDestroy() {
        screen.closed();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        screen.save(outState);
    }
}
