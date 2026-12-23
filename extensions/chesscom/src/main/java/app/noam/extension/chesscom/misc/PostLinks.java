package app.noam.extension.chesscom.misc;

import android.net.Uri;
import android.webkit.WebView;

import java.util.Map;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.diagnostics.Diagnostics;
import app.noam.extension.chesscom.patternmemory.Proof;

/**
 * Notifications about a member's post come with a link that starts at "/member/". The app opens it as it is,
 * and without a host Android looks for a file on the phone: "Webpage not available". Here it gets its host.
 */
public final class PostLinks {
    private static final String SITE = "https://www.chess.com";

    private PostLinks() {}

    /** The notification's link as the app reads it to pick a screen; only posts are touched. */
    public static Uri parse(String link) {
        String fixed = isPost(link) ? SITE + link : link;
        if (isPost(link)) Proof.seen(Proof.POST);
        return Features.diagnosticsPatched() ? Diagnostics.parse(fixed) : Uri.parse(fixed);
    }

    public static void loadUrl(WebView view, String url) {
        String fixed = page(url);
        if (Features.diagnosticsPatched()) Diagnostics.loadUrl(view, fixed);
        else view.loadUrl(fixed);
    }

    public static void loadUrl(WebView view, String url, Map<String, String> headers) {
        String fixed = page(url);
        if (Features.diagnosticsPatched()) Diagnostics.loadUrl(view, fixed, headers);
        else view.loadUrl(fixed, headers);
    }

    static boolean isPost(String link) {
        return link != null && link.startsWith("/member/") && link.contains("/activity/");
    }

    /** A page's address: one that starts with a single slash can only be meant for chess.com. */
    static String page(String url) {
        return url != null && url.startsWith("/") && !url.startsWith("//") ? SITE + url : url;
    }
}
