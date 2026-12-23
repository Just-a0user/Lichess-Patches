package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.Utils;

/** Green ticks and red crosses for every part of the coach, with a text to send when something is wrong. */
public final class SelfTestScreen extends CoachUi {
    private final List<SelfTest.Item> items = new ArrayList<>();
    private boolean running, closed;
    /** What you said about the voice: heard it or not; null before you were asked. */
    private Boolean heard;

    private SelfTestScreen(Activity activity) {
        super(activity);
    }

    public static void show(Activity activity) {
        SelfTestScreen screen = new SelfTestScreen(activity);
        LinearLayout root = screen.page("Selbsttest");
        screen.setOnDismissListener(d -> {
            screen.closed = true;
            CoachVoice.stop();
        });
        screen.start();
        screen.showFullScreen(root);
    }

    private void start() {
        running = true;
        heard = null;
        items.clear();
        fill();
        Context app = activity.getApplicationContext();
        new Thread(() -> {
            SelfTest.run(app, () -> closed, item -> activity.runOnUiThread(() -> {
                if (closed) return;
                items.add(item);
                fill();
            }));
            activity.runOnUiThread(() -> {
                running = false;
                if (!closed) fill();
            });
        }, "coach-selftest").start();
    }

    private void fill() {
        column.removeAllViews();
        row(card(), running ? "Wird getestet …" : SelfTest.verdict(result()), running
            ? "Das dauert etwa eine halbe Minute." : "Bei offenen Punkten steht, was du tun kannst.", null);
        if (!items.isEmpty()) {
            LinearLayout list = card();
            for (SelfTest.Item item : result()) {
                if (list.getChildCount() > 0) divider(list);
                add(list, item);
            }
        }
        if (running) return;
        for (SelfTest.Item item : items) if (SelfTest.VOICE.equals(item.title)) askVoice(item);
        addButton(button("Ergebnis kopieren", true, this::copy));
        addButton(button("Noch mal testen", false, this::start));
        note("Im Ergebnis stehen dein Handy, die App-Version und diese Punkte. Dein Name und deine Partien sind nicht dabei.");
    }

    /** The items with your own word on the voice, which no program can hear. */
    private List<SelfTest.Item> result() {
        List<SelfTest.Item> out = new ArrayList<>();
        for (SelfTest.Item item : items) {
            if (!SelfTest.VOICE.equals(item.title) || heard == null) out.add(item);
            else out.add(new SelfTest.Item(item.title, heard ? SelfTest.State.GOOD : SelfTest.State.BAD,
                item.detail + (heard ? " Du hast sie gehört." : " Du hast nichts gehört."
                + (CoachVoice.ownProblem() == null ? "" : " Meldung: " + CoachVoice.ownProblem()))));
        }
        return out;
    }

    private void askVoice(SelfTest.Item item) {
        if (item.state == SelfTest.State.BAD) return;
        header("Hörst du die Stimme?");
        LinearLayout tools = tools();
        tool(tools, "Abspielen", () -> CoachVoice.sample(activity));
        tool(tools, "Ja", () -> answer(true));
        tool(tools, "Nein", () -> answer(false));
    }

    private void answer(boolean yes) {
        heard = yes;
        fill();
    }

    private void add(LinearLayout into, SelfTest.Item item) {
        LinearLayout row = row(into, item.title, item.detail, SelfTest.NOTIFICATIONS.equals(item.title)
            && item.state == SelfTest.State.OPEN ? this::notifications : null);
        boolean good = item.state == SelfTest.State.GOOD, bad = item.state == SelfTest.State.BAD;
        TextView mark = text(good ? "✓" : bad ? "✕" : item.state == SelfTest.State.OPEN ? "?" : "–", 16, good || bad ? 0xFFFFFFFF : TEXT);
        mark.setTypeface(Typeface.DEFAULT_BOLD);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(CoachStyle.fill(good ? 0xFF5D8A3A : bad ? 0xFFB33430 : 0x33FFFFFF, dp(16)));
        mark.setContentDescription(item.state.sign);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(32), dp(32));
        params.setMarginEnd(dp(14));
        row.addView(mark, 0, params);
    }

    private void notifications() {
        try {
            Intent intent = Build.VERSION.SDK_INT >= 26
                ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, activity.getPackageName())
                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.getPackageName(), null));
            activity.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Utils.toast("Öffne die Handy-Einstellungen → Apps → Chess.com → Benachrichtigungen.");
        }
    }

    private void copy() {
        ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText("Selbsttest", SelfTest.report(activity, result())));
        Utils.toast("Kopiert. Füg den Text dort ein, wo du den Fehler meldest.");
    }
}
