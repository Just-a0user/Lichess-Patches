package app.noam.extension.chesscom.diagnostics;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps the shape of a link and drops what is private in it, so that the report can be sent to someone. */
public final class Redact {
    // LINK and MAIL begin only where a word does: tried at every letter, a line of 100 kB would take minutes.
    private static final Pattern LINK = Pattern.compile("(?:(?<![a-zA-Z0-9+.-])[a-zA-Z][a-zA-Z0-9+.-]*+:/{1,3}|/)[^\\s\"'<>,)\\]}]+");
    private static final Pattern MEMBER = Pattern.compile("(?i)(/(?:member|members|user|users|profile|player|@|"
        + "games/archive|stats/\\w+/\\w+|(?:blog|messages|message)/compose)/)[^/?#\\s]+");
    private static final Pattern VALUE = Pattern.compile("([?&#;]?[^?&#=;\\s]+)=([^&#;\\s]*)");
    private static final Pattern MAIL = Pattern.compile("(?<![\\w.+-])[\\w.+-]++(?:@|%40)[\\w-]+\\.[\\w.-]+");
    /** Long runs that look like a token: a UUID, which names a post, is not one. */
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_+=-]{24,}(?:\\.[A-Za-z0-9_+=-]{8,})*");
    /** Words written together, as in "KotlinNullPointerException" and "GAME_REVIEW_READY", or a line of dashes. */
    private static final Pattern NAME = Pattern.compile("[=_+-]+|[A-Z_]+|"
        + "(?:(?:[A-Z]*+[a-z]{2,}+|(?:Of|At|In|On|To|Is|No|By|If|Id|Or|As|Up|Io|Ui|Do|Db)(?=[A-Z]))[_-]?+)++[A-Z]*+");
    private static final Pattern UUID = Pattern.compile("[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    private Redact() {}

    /** A stack trace or a log: links, mails and tokens go, the names of classes and methods stay. */
    public static String trace(String text) {
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) if (!lines[i].contains("\tat ")) lines[i] = text(lines[i]);
        return String.join("\n", lines);
    }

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
            boolean id = UUID.matcher(tokens.group()).matches() || NAME.matcher(tokens.group()).matches();
            tokens.appendReplacement(out, Matcher.quoteReplacement(id ? tokens.group() : "<" + tokens.group().length() + " Zeichen>"));
        }
        return tokens.appendTail(out).toString();
    }
}
