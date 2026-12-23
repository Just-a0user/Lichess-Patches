package app.noam.extension.chesscom.diagnostics;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;

/**
 * Writes down which screens and web pages the app opens, with which link and from where in its code. It only
 * watches: every call the patch sends through here goes on to where the app meant it to go, unchanged. Links
 * are stripped of names and values before they are kept, and nothing leaves the phone by itself.
 */
public final class Diagnostics {
    private static final String FILE = "morphe-diagnose.txt";
    private static final int KEEP = 160_000;
    private static final Pattern PRINTED_LINK = Pattern.compile("(\\w+)=((?:[a-z][a-z0-9+.-]*:/)?/[^\\s,)]*)");
    private static final long[] LOOKS = {3000, 10000, 25000};

    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "morphe-diagnose");
        thread.setDaemon(true);
        return thread;
    });
    /** The intent each screen was last seen with: a running screen can be handed a new one. */
    private static final Map<Activity, Intent> INTENTS = new WeakHashMap<>();

    private Diagnostics() {}

    // What the patch calls in place of the app's own calls.

    public static void loadUrl(WebView view, String url) {
        page(view, "loadUrl", url);
        view.loadUrl(url);
    }

    public static void loadUrl(WebView view, String url, Map<String, String> headers) {
        page(view, "loadUrl", url);
        view.loadUrl(url, headers);
    }

    public static void loadDataWithBaseURL(WebView view, String base, String data, String mime, String encoding, String history) {
        page(view, "loadDataWithBaseURL (" + (data == null ? 0 : data.length()) + " Zeichen)", base);
        view.loadDataWithBaseURL(base, data, mime, encoding, history);
    }

    /** Only links without a host, and those to a post, are written down: the app parses a great many. */
    public static Uri parse(String text) {
        try {
            if (text != null && (text.startsWith("/") || text.startsWith("file:") || text.contains("/activity/"))) {
                add("Uri.parse " + Redact.link(text) + caller());
            }
        } catch (Throwable t) {
            failed(t);
        }
        return Uri.parse(text);
    }

    // What the patch calls at the start of the app's own web page callbacks.

    public static void pageStarted(WebView view, String url, android.graphics.Bitmap icon) {
        safely(() -> "Seite beginnt: " + Redact.link(url));
    }

    public static void pageFinished(WebView view, String url) {
        safely(() -> "Seite fertig: " + Redact.link(url));
    }

    public static void pageError(WebView view, WebResourceRequest request, WebResourceError error) {
        safely(() -> "FEHLER " + frame(request) + " " + error.getErrorCode() + " " + error.getDescription() + ": "
            + Redact.link(String.valueOf(request.getUrl())));
    }

    public static void httpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
        safely(() -> "HTTP " + response.getStatusCode() + " " + frame(request) + ": "
            + Redact.link(String.valueOf(request.getUrl())));
    }

    public static void console(ConsoleMessage message) {
        safely(() -> "Konsole " + message.messageLevel() + ": " + shortened(Redact.text(message.message())));
    }

    private interface Text { String get(); }

    private static void safely(Text text) {
        try {
            add(text.get());
        } catch (Throwable t) {
            failed(t);
        }
    }

    private static String frame(WebResourceRequest request) {
        return request.isForMainFrame() ? "(ganze Seite)" : "(Teil der Seite)";
    }

    private static void page(WebView view, String what, String url) {
        try {
            add(what + " " + Redact.link(url) + " in " + view.getClass().getName() + caller());
            Handler handler = new Handler(Looper.getMainLooper());
            for (long delay : LOOKS) handler.postDelayed(() -> look(view, delay), delay);
        } catch (Throwable t) {
            failed(t);
        }
    }

    /** What has become of a web page after a while; an empty one has no height although it is loaded. */
    private static void look(WebView view, long delay) {
        safely(() -> "Webseite nach " + delay / 1000 + " s: " + Redact.link(view.getUrl()) + ", geladen "
            + view.getProgress() + " %, Inhalt " + view.getContentHeight() + " hoch, Fläche " + view.getWidth() + "x"
            + view.getHeight() + (view.isShown() ? "" : ", nicht sichtbar"));
    }

    /** Something else worth knowing, without anything private in it. */
    public static void note(String line) {
        if (Features.diagnosticsPatched()) add(line);
    }

    // Screens.

    public static void onActivityCreated(Activity activity) {
        if (!Features.diagnosticsPatched() || activity instanceof DiagnosticsActivity) return;
        try {
            Intent intent = activity.getIntent();
            INTENTS.put(activity, intent);
            add("Seite geöffnet: " + activity.getClass().getName() + describe(intent, activity.getClassLoader()));
        } catch (Throwable t) {
            failed(t);
        }
    }

    public static void onActivityResumed(Activity activity) {
        if (!Features.diagnosticsPatched() || activity instanceof DiagnosticsActivity) return;
        try {
            Intent intent = activity.getIntent();
            boolean changed = INTENTS.put(activity, intent) != intent;
            add("Seite vorne: " + activity.getClass().getSimpleName()
                + (changed ? " mit neuem Aufruf" + describe(intent, activity.getClassLoader()) : ""));
            // Finds pages that were opened in a way the patch does not see.
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (!activity.isFinishing() && activity.getWindow() != null) looks(activity.getWindow().getDecorView());
            }, 5000);
        } catch (Throwable t) {
            failed(t);
        }
    }

    private static void looks(View view) {
        if (view instanceof WebView) {
            look((WebView) view, 5000);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) looks(group.getChildAt(i));
        }
    }

    /** What a screen was opened with: links are shown, of everything else only the kind. */
    static String describe(Intent intent, ClassLoader loader) {
        if (intent == null) return "";
        StringBuilder out = new StringBuilder();
        if (intent.getAction() != null) out.append("\n    Aktion ").append(intent.getAction());
        if (intent.getData() != null) out.append("\n    Link ").append(Redact.link(intent.getData().toString()));
        Bundle extras = intent.getExtras();
        if (extras == null) return out.toString();
        extras = new Bundle(extras);
        extras.setClassLoader(loader);
        for (String key : extras.keySet()) {
            out.append("\n    ").append(key).append(" = ");
            Object value = extras.get(key);
            if (value == null) out.append("null");
            else if (value instanceof Boolean) out.append(value);
            else if (value instanceof CharSequence) {
                String text = value.toString();
                out.append(Redact.isLink(text) ? Redact.link(text) : "Text (" + text.length() + " Zeichen)");
            } else {
                out.append(value.getClass().getName());
                Matcher links = PRINTED_LINK.matcher(String.valueOf(value));
                for (int i = 0; i < 5 && links.find(); i++) {
                    out.append(' ').append(links.group(1)).append('=').append(Redact.link(links.group(2)));
                }
            }
        }
        return out.toString();
    }

    /** The places in the app's code that led here, nearest first. */
    private static String caller() {
        StringBuilder out = new StringBuilder();
        int count = 0;
        for (StackTraceElement element : new Throwable().getStackTrace()) {
            String name = element.getClassName();
            if (name.startsWith("app.noam.") || name.startsWith("android.") || name.startsWith("java.")
                || name.startsWith("com.android.") || name.startsWith("kotlin")) continue;
            out.append("\n    < ").append(name).append('.').append(element.getMethodName());
            if (++count == 12) break;
        }
        return out.toString();
    }

    private static String shortened(String text) {
        return text.length() <= 400 ? text : text.substring(0, 400) + "…";
    }

    private static void failed(Throwable t) {
        add("Diagnose: " + t);
    }

    // The file.

    private static void add(String line) {
        Context context = Utils.context();
        if (context == null) return;
        String entry = new SimpleDateFormat("dd.MM. HH:mm:ss.SSS", Locale.GERMANY).format(new Date()) + "  " + line + "\n";
        WRITER.execute(() -> {
            try {
                File file = file(context);
                if (file.length() > KEEP) {
                    String kept = read(file);
                    kept = kept.substring(kept.length() / 2);
                    write(file, kept.substring(kept.indexOf('\n') + 1), false);
                }
                write(file, entry, true);
            } catch (Throwable t) {
                Utils.logError("The diagnosis could not be written", t);
            }
        });
    }

    private static File file(Context context) {
        return new File(context.getFilesDir(), FILE);
    }

    private static void write(File file, String text, boolean append) throws java.io.IOException {
        try (FileOutputStream out = new FileOutputStream(file, append)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static String read(File file) throws java.io.IOException {
        if (!file.isFile()) return "";
        StringBuilder out = new StringBuilder();
        try (InputStreamReader in = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            char[] chunk = new char[8192];
            for (int read; (read = in.read(chunk)) > 0; ) out.append(chunk, 0, read);
        }
        return out.toString();
    }

    static void clear(Context context) {
        WRITER.execute(() -> file(context).delete());
    }

    /** The whole report; takes a moment, so not on the main thread. */
    static String report(Context context) {
        String kept;
        try {
            kept = WRITER.submit(() -> read(file(context))).get();
        } catch (Exception e) {
            kept = "nicht lesbar: " + e;
        }
        return "Sigma Patches Diagnose\n" + device(context) + "\n--- Verlauf ---\n"
            + (kept.isEmpty() ? "Noch nichts.\n" : kept) + "\n--- Webansicht (System-Log) ---\n" + system();
    }

    private static String device(Context context) {
        StringBuilder out = new StringBuilder();
        out.append("Handy: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(", Android ")
            .append(Build.VERSION.RELEASE).append(" (").append(Build.VERSION.SDK_INT).append(")\n");
        try {
            PackageInfo app = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            out.append("App: ").append(app.packageName).append(' ').append(app.versionName).append('\n');
        } catch (Exception e) {
            out.append("App: ").append(e).append('\n');
        }
        try {
            PackageInfo web = Build.VERSION.SDK_INT >= 26 ? WebView.getCurrentWebViewPackage() : null;
            out.append("WebView: ").append(web == null ? "unbekannt" : web.packageName + " " + web.versionName).append('\n');
        } catch (Throwable t) {
            out.append("WebView: ").append(t).append('\n');
        }
        try {
            ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network network = Build.VERSION.SDK_INT >= 23 ? manager.getActiveNetwork() : null;
            NetworkCapabilities can = network == null ? null : manager.getNetworkCapabilities(network);
            LinkProperties link = network == null ? null : manager.getLinkProperties(network);
            out.append("Netz: ").append(can == null ? "keins" : can.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "WLAN" : "mobil/anderes")
                .append(", VPN ").append(can != null && can.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? "an" : "aus")
                .append(", privates DNS ").append(link != null && Build.VERSION.SDK_INT >= 28 && link.isPrivateDnsActive() ? "an" : "aus")
                .append('\n');
        } catch (Throwable t) {
            out.append("Netz: ").append(t).append('\n');
        }
        return out.toString();
    }

    /** The web view's own lines from this app's log, the newest ones. */
    private static String system() {
        ArrayDeque<String> lines = new ArrayDeque<>();
        Process process = null;
        try {
            process = new ProcessBuilder("logcat", "-d", "-v", "time", "chromium:V", "WebViewFactory:V", "cr_AwContents:V",
                "WebView:V", "*:S").redirectErrorStream(true).start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                for (String line; (line = reader.readLine()) != null; ) {
                    lines.add(shortened(Redact.text(line)));
                    if (lines.size() > 80) lines.remove();
                }
            }
        } catch (Throwable t) {
            lines.add("nicht lesbar: " + t);
        } finally {
            if (process != null) process.destroy();
        }
        return lines.isEmpty() ? "Nichts.\n" : String.join("\n", lines) + "\n";
    }
}
