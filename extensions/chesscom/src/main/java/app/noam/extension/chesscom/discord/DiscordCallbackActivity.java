package app.noam.extension.chesscom.discord;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;

import app.noam.extension.chesscom.Utils;

/**
 * Where Discord's browser login comes back to. It keeps the tokens, says how it went and closes;
 * there is nothing to look at here.
 */
public final class DiscordCallbackActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Turned meanwhile: the login is already being completed, and its code works only once.
        if (state != null) {
            finish();
            return;
        }
        final Uri redirect = getIntent() == null ? null : getIntent().getData();
        new Thread(() -> {
            String message;
            try {
                String name = DiscordAuth.complete(this, redirect);
                runOnUiThread(DiscordPresence::refresh);
                message = name.isEmpty() ? Utils.said("Discord connected", "Discord ist verbunden")
                    : Utils.said("Discord connected as ", "Discord ist verbunden als ") + name;
            } catch (Throwable failure) {
                Utils.log("Discord login: " + failure);
                String reason = failure.getMessage();
                message = reason == null || reason.isEmpty() ? Utils.said("Discord could not be connected.", "Discord ließ sich nicht verbinden.") : reason;
            }
            final String shown = message;
            runOnUiThread(() -> {
                Utils.toast(shown);
                finish();
            });
        }, "MorpheDiscordLogin").start();
    }
}
