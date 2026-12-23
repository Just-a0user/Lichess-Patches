package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the moves out of a PGN: plain Java, no Android types. */
public final class PgnMoves {
    private static final Pattern HEADER = Pattern.compile("^\\[(\\w+)\\s+\"(.*)\"\\]\\s*$");
    private static final Pattern NUMBER = Pattern.compile("^\\d+\\.+");

    private static final Pattern CLOCK = Pattern.compile("\\[%clk (\\d+):(\\d+):(\\d+(?:\\.\\d+)?)\\]");

    private PgnMoves() {}

    /** Seconds left on the mover's clock after every move; empty unless each of the moves has one. */
    public static List<Float> clocks(String pgn, int moves) {
        List<Float> clocks = new ArrayList<>();
        Matcher m = CLOCK.matcher(pgn == null ? "" : pgn);
        while (m.find()) {
            clocks.add(Integer.parseInt(m.group(1)) * 3600 + Integer.parseInt(m.group(2)) * 60 + Float.parseFloat(m.group(3)));
        }
        return clocks.size() == moves ? clocks : new ArrayList<>();
    }

    /** Base time and increment in seconds from "600" or "180+2"; zeros for a daily game ("1/86400"). */
    public static int[] timeControl(String text) {
        try {
            if (text == null || text.isEmpty() || text.contains("/")) return new int[]{0, 0};
            String[] parts = text.split("\\+");
            return new int[]{Integer.parseInt(parts[0].trim()), parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 0};
        } catch (NumberFormatException e) {
            return new int[]{0, 0};
        }
    }

    /** The opening's name from chess.com's link to it ("ECOUrl"), without the moves behind it; or null. */
    public static String opening(String url) {
        if (url == null) return null;
        String name = url.substring(url.lastIndexOf('/') + 1);
        name = name.replaceAll("-?\\d+\\..*$", "").replace("...", "").replace('-', ' ').trim();
        return name.isEmpty() || name.equals("Undefined") ? null : name;
    }

    /** The value of a header such as "Link", or null. */
    public static String header(String pgn, String name) {
        if (pgn == null) return null;
        for (String line : pgn.split("\n")) {
            Matcher m = HEADER.matcher(line.trim());
            if (m.matches() && m.group(1).equalsIgnoreCase(name)) return m.group(2);
        }
        return null;
    }

    /**
     * The moves in SAN, in order. Null when the game does not start from the normal position
     * (a FEN header, Chess960 and other variants), because the coach replays from the start.
     */
    public static List<String> sans(String pgn) {
        if (pgn == null) return null;
        String variant = header(pgn, "Variant");
        if (variant != null && !variant.equalsIgnoreCase("Standard") && !variant.equalsIgnoreCase("Chess")) return null;
        String fen = header(pgn, "FEN");
        // Some PGNs name the normal position too.
        if (fen != null ? !fen.startsWith(FenReplay.START.substring(0, FenReplay.START.indexOf(' ') + 7))
            : "1".equals(header(pgn, "SetUp"))) return null;

        StringBuilder text = new StringBuilder();
        for (String line : pgn.split("\n")) {
            String trimmed = line.trim();
            // A line that begins with "[%clk" is the rest of a comment, not a header.
            if (trimmed.startsWith("[") && !trimmed.startsWith("[%") || trimmed.isEmpty()) continue;
            text.append(trimmed).append(' ');
        }
        String movetext = text.toString().replaceAll("\\{[^}]*\\}", " ").replaceAll(";[^\n]*", " ");
        // Variations, which can nest.
        StringBuilder flat = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < movetext.length(); i++) {
            char c = movetext.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth = Math.max(0, depth - 1);
            else if (depth == 0) flat.append(c);
        }

        List<String> moves = new ArrayList<>();
        for (String token : flat.toString().trim().split("\\s+")) {
            if (token.isEmpty() || token.startsWith("$")) continue;
            if (token.equals("1-0") || token.equals("0-1") || token.equals("1/2-1/2") || token.equals("*")) continue;
            String move = NUMBER.matcher(token).replaceFirst("");
            move = move.replaceAll("[!?]+$", "");
            if (move.isEmpty()) continue;
            moves.add(move);
        }
        return moves;
    }
}
