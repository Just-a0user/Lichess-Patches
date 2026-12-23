package app.noam.extension.chesscom.diagnostics;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps the shape of a link and drops what is private in it, so that the report can be sent to someone. */
final class Redact {
    private static final Pattern LINK = Pattern.compile("(?:[a-zA-Z][a-zA-Z0-9+.-]*:/{1,3}|/)[^\\s\"'<>,)\\]}]+");
    private static final Pattern MEMBER = Pattern.compile("(?i)(/(?:member|members|user|users|profile|player)/)[^/?#\\s]+");
    private static final Pattern VALUE = Pattern.compile("([?&#;]?[^?&#=;\\s]+)=([^&#;\\s]*)");
    private static final Pattern MAIL = Pattern.compile("[\\w.+-]+(?:@|%40)[\\w-]+\\.[\\w.-]+");
    /** Long runs that look like a token: a UUID, which names a post, is not one. */
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_+=-]{24,}(?:\\.[A-Za-z0-9_+=-]{8,})*");
    private static final Pattern UUID = Pattern.compile("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    private Redact() {}

    /** A link without names, query values, user info and tokens. */
    static String link(String link) {
        if (link == null) return "null";
        if (link.startsWith("data:") || link.startsWith("javascript:")) {
            return link.substring(0, link.indexOf(':') + 1) + "… (" + link.length() + " Zeichen)";
        }
        int cut = -1;
        for (int i = 0; i < link.length() && cut < 0; i++) {
            if (link.charAt(i) == '?' || link.charAt(i) == '#') cut = i;
        }
        String path = cut < 0 ? link : link.substring(0, cut), rest = cut < 0 ? "" : link.substring(cut);
        path = path.replaceFirst("(://)[^/@]*@", "$1…@");
        path = MEMBER.matcher(path).replaceAll("$1<name>");
        if (!rest.isEmpty()) {
            Matcher values = VALUE.matcher(rest);
            StringBuffer names = new StringBuffer();
            boolean any = false;
            while (values.find()) {
                any = true;
                values.appendReplacement(names, Matcher.quoteReplacement(values.group(1) + "=…"));
            }
            rest = any ? values.appendTail(names).toString() : rest.charAt(0) + "…";
        }
        return tokens(path + rest);
    }

    /** Any text, with each link in it made safe. */
    static String text(String text) {
        if (text == null) return "null";
        Matcher links = LINK.matcher(text);
        StringBuffer out = new StringBuffer();
        while (links.find()) links.appendReplacement(out, Matcher.quoteReplacement(link(links.group())));
        return tokens(links.appendTail(out).toString());
    }

    /** Whether a value is a link worth showing; everything else is only described. */
    static boolean isLink(String text) {
        return text != null && text.indexOf(' ') < 0 && (text.contains("://") || text.startsWith("/"));
    }

    private static String tokens(String text) {
        Matcher tokens = TOKEN.matcher(MAIL.matcher(text).replaceAll("<mail>"));
        StringBuffer out = new StringBuffer();
        while (tokens.find()) {
            boolean id = UUID.matcher(tokens.group()).matches();
            tokens.appendReplacement(out, Matcher.quoteReplacement(id ? tokens.group() : "<" + tokens.group().length() + " Zeichen>"));
        }
        return tokens.appendTail(out).toString();
    }
}
