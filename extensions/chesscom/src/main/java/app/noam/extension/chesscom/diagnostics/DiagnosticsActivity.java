package app.noam.extension.chesscom.diagnostics;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** The report, behind an app icon of its own: it has to open where signing in is what does not work. */
public final class DiagnosticsActivity extends Activity {
    private TextView text;
    private String report = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Sigma Diagnose");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF121212);
        root.setFitsSystemWindows(true);

        root.addView(label("Sigma Diagnose", 22, 0xFFFFFFFF, true));
        root.addView(label("1. Auf Leeren tippen.\n2. In Chess.com den Fehler auslösen und 30 Sekunden warten.\n"
            + "3. Hierher zurück und auf Kopieren tippen.\n\nNamen, Mailadressen und Werte aus Links werden "
            + "weggelassen. Es wird nichts von selbst gesendet.", 14, 0xFFB3B3B3, false));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setPadding(dp(14), dp(4), dp(14), dp(8));
        buttons.addView(button("Kopieren", 0xFF5D9948, view -> {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Diagnose", report));
            Toast.makeText(this, "Kopiert", Toast.LENGTH_SHORT).show();
        }));
        buttons.addView(button("Teilen", 0xFF3A3A3A, view -> startActivity(Intent.createChooser(
            new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report), "Diagnose teilen"))));
        buttons.addView(button("Leeren", 0xFF3A3A3A, view -> {
            Diagnostics.clear(getApplicationContext());
            load();
        }));
        root.addView(buttons);

        text = label("", 11, 0xFF9FD3A0, false);
        text.setTypeface(Typeface.MONOSPACE);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        new Thread(() -> {
            String read = Diagnostics.report(getApplicationContext());
            runOnUiThread(() -> {
                report = read;
                text.setText(read);
            });
        }, "morphe-diagnose-read").start();
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setPadding(dp(18), dp(12), dp(18), dp(6));
        if (bold) label.setTypeface(Typeface.DEFAULT_BOLD);
        return label;
    }

    private Button button(String value, int color, View.OnClickListener tap) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextColor(0xFFFFFFFF);
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(8));
        button.setBackground(background);
        button.setOnClickListener(tap);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(48), 1f);
        params.setMargins(dp(4), 0, dp(4), 0);
        button.setLayoutParams(params);
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
