package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Positions you marked, the newest first, each with a note of your own. Plain Java. */
final class Kept {
    static final int MOST = 200;
    private static final int LONGEST = 300;

    static final class Position {
        /** The game and the half-move, as in {@link Puzzle#key}. */
        final String key;
        final String fen, title, note;

        Position(String key, String fen, String title, String note) {
            this.key = key;
            this.fen = fen;
            this.title = clean(title);
            this.note = clean(note);
        }

        String game() {
            return key.substring(0, key.lastIndexOf('#'));
        }

        int ply() {
            return Integer.parseInt(key.substring(key.lastIndexOf('#') + 1));
        }
    }

    final List<Position> positions = new ArrayList<>();

    static String key(String game, int ply) {
        return game + "#" + ply;
    }

    static Kept decode(String text) {
        Kept kept = new Kept();
        for (String line : (text == null ? "" : text).split("\n")) {
            String[] f = line.split("\t", -1);
            if (f.length == 4 && f[0].matches(".+#\\d{1,5}") && kept.at(f[0]) < 0) {
                kept.positions.add(new Position(f[0], f[1], f[2], f[3]));
            }
        }
        return kept;
    }

    String encode() {
        StringBuilder out = new StringBuilder();
        for (Position p : positions) {
            out.append(p.key).append('\t').append(p.fen).append('\t').append(p.title).append('\t').append(p.note).append('\n');
        }
        return out.toString();
    }

    private int at(String key) {
        for (int i = 0; i < positions.size(); i++) if (positions.get(i).key.equals(key)) return i;
        return -1;
    }

    Position get(String key) {
        int at = at(key);
        return at < 0 ? null : positions.get(at);
    }

    /** Puts a position first, or in its place when it is there already with another note. */
    void put(Position position) {
        int at = at(position.key);
        if (at >= 0) positions.set(at, position);
        else positions.add(0, position);
        while (positions.size() > MOST) positions.remove(positions.size() - 1);
    }

    /** Adds what is not there yet, behind the own ones. */
    void add(Kept other) {
        for (Position position : other.positions) if (at(position.key) < 0 && positions.size() < MOST) positions.add(position);
    }

    boolean remove(String key) {
        int at = at(key);
        if (at < 0) return false;
        positions.remove(at);
        return true;
    }

    /** Notes on games: a line each with the game, a tab and the text. */
    static Map<String, String> notes(String text) {
        Map<String, String> notes = new LinkedHashMap<>();
        for (String line : (text == null ? "" : text).split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0 && tab < line.length() - 1) notes.put(line.substring(0, tab), line.substring(tab + 1));
        }
        return notes;
    }

    static String encode(Map<String, String> notes) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> note : notes.entrySet()) {
            out.append(note.getKey()).append('\t').append(note.getValue()).append('\n');
        }
        return out.toString();
    }

    /** One line without the characters that hold the list together. */
    static String clean(String text) {
        String line = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        return line.length() <= LONGEST ? line : line.substring(0, LONGEST).trim();
    }
}
