package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the moves out of a PGN: plain Java, no Android types. */
public final class PgnMoves {
    private static final Pattern HEADER = Pattern.compile("^\\[(\\w+)\\s+\"(.*)\"\\]\\s*$");
    private static final Pattern NUMBER = Pattern.compile("^\\d+\\.+");

    private PgnMoves() {}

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
        if (header(pgn, "FEN") != null || "1".equals(header(pgn, "SetUp"))) return null;

        StringBuilder text = new StringBuilder();
        for (String line : pgn.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("[") || trimmed.isEmpty()) continue;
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
