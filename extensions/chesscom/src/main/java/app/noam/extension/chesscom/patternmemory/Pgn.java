package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.List;

import app.noam.extension.chesscom.lichesspuzzle.San;

/** A game or a position as text to copy into another chess program. Plain Java. */
final class Pgn {
    private Pgn() {}

    static String of(CoachGame game) {
        StringBuilder out = new StringBuilder();
        tag(out, "Event", "?");
        tag(out, "Site", game.link == null ? "Chess.com" : game.link);
        tag(out, "Date", game.date);
        tag(out, "White", game.white);
        tag(out, "Black", game.black);
        tag(out, "Result", result(game));
        if (game.baseSeconds > 0) tag(out, "TimeControl", game.baseSeconds + (game.incrementSeconds > 0 ? "+" + game.incrementSeconds : ""));
        if (game.opening != null) tag(out, "Opening", game.opening);
        List<String> moves = new ArrayList<>();
        for (CoachPly ply : game.plies) moves.add(ply.uci);
        String text = moves.isEmpty() ? "" : San.movetext(FenReplay.START, String.join(" ", moves));
        return out.append('\n').append(wrap((text == null ? "" : text + " ") + result(game))).append('\n').toString();
    }

    private static String result(CoachGame game) {
        String result = game.result == null ? "" : game.result;
        return result.equals("1-0") || result.equals("0-1") || result.equals("1/2-1/2") ? result : "*";
    }

    private static void tag(StringBuilder out, String name, String value) {
        out.append('[').append(name).append(" \"").append(value == null || value.isEmpty() ? "?"
            : value.replace("\\", "\\\\").replace("\"", "\\\"")).append("\"]\n");
    }

    /** Lines of at most 80 characters, as the format asks for. */
    private static String wrap(String text) {
        StringBuilder out = new StringBuilder();
        int line = 0;
        for (String word : text.split(" ")) {
            if (line > 0 && line + 1 + word.length() > 80) {
                out.append('\n');
                line = 0;
            }
            if (line > 0) {
                out.append(' ');
                line++;
            }
            out.append(word);
            line += word.length();
        }
        return out.toString();
    }

    /** A position with who is to move, for a chat. */
    static String position(String fen, String title) {
        return (title == null || title.isEmpty() ? "" : title + ". ") + (fen.contains(" w ") ? "Weiß" : "Schwarz") + " am Zug.\n" + fen;
    }
}
