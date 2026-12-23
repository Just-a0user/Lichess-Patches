package app.noam.extension.chesscom.settings;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;

import app.noam.extension.chesscom.OverlayDialog;
import app.noam.extension.chesscom.Utils;

/**
 * The Sigma Patches screen in a dialog, for a root mount, where the activity the patch declares
 * in the manifest does not exist.
 */
final class SettingsDialog extends OverlayDialog {
    /** What was open when the phone was turned: the dialog goes with its activity and comes back with the next one. */
    private static String turnedPage;
    private static Bundle turned;

    private final Activity activity;
    private SettingsScreen screen;
    private boolean away;

    private SettingsDialog(Activity activity) {
        super(activity, android.R.style.Theme_Material_NoActionBar);
        this.activity = activity;
    }

    /** Shows the screen over the activity in front; nothing needs to be in the manifest. */
    static boolean show(Context context, String page) {
        return show(context instanceof Activity ? (Activity) context : Utils.topActivity(), page, null);
    }

    private static boolean show(Activity activity, String page, Bundle saved) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            Utils.toast(failed());
            return false;
        }
        try {
            new SettingsDialog(activity).open(page, saved);
            return true;
        } catch (Throwable throwable) {
            Utils.logError("Could not show the settings dialog", throwable);
            Utils.toast(failed());
            return false;
        }
    }

    private static String failed() {
        return SettingsViews.t("Couldn't open that screen. Try again from the More tab.",
            "Das ging nicht auf. Versuch es noch mal über den Tab Mehr.");
    }

    /** After the phone was turned: the same page again over the new activity. */
    static void onScreenShown(Activity activity) {
        if (turned == null) return;
        Bundle saved = turned;
        turned = null;
        show(activity, turnedPage, saved);
    }

    private void open(String page, Bundle saved) {
        screen = new SettingsScreen(getContext());
        screen.owner(activity);
        screen.onClose(this::dismiss);
        screen.window(getWindow());
        showFullScreen(screen.create(page, null, saved));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        // There is no other window here, so back closes the screen, as it does on a normal install.
        if (screen == null || !screen.goBack()) dismiss();
    }

    /** Back from another screen or dialog: something may have been set there, or allowed. */
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && away && screen != null) screen.resume();
        away = !hasFocus;
    }

    @Override
    protected void ownerGone() {
        if (screen != null && activity.isChangingConfigurations()) {
            turnedPage = screen.page();
            turned = new Bundle();
            screen.save(turned);
        }
        super.ownerGone();
    }

    @Override
    protected void onDismissed() {
        if (screen != null) {
            screen.closed();
            screen = null;
        }
    }
}
