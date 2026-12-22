package app.noam.extension.chesscom.patternmemory;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Your own openings as a tree of positions: which moves are fine in each, which one went wrong in your games
 * and what the opponents answered. Plain Java.
 */
final class Repertoire {
    /** One position. */
    static final class Node {
        /** Your moves that were no mistake, and the opponent's answers, by how often they were played. */
        final Map<String, Integer> moves = new LinkedHashMap<>();
        /** The engine's move, when you went wrong here or it differs from yours. */
        String best;
        /** Your mistakes here, by move. */
        final Map<String, CoachPly> mistakes = new HashMap<>();
        int wrong, visits;

        /** The move to show: your usual one when it was fine, else the engine's. */
        String answer() {
            String usual = most();
            return usual != null ? usual : best;
        }

        private String most() {
            String usual = null;
            for (Map.Entry<String, Integer> move : moves.entrySet()) {
                if (usual == null || move.getValue() > moves.get(usual)) usual = move.getKey();
            }
            return usual;
        }

        boolean fine(String uci) {
            return moves.containsKey(uci) || uci.equals(best);
        }
    }

    final boolean white;
    int games;
    private final Map<String, Node> nodes = new HashMap<>();

    Repertoire(boolean white) {
        this.white = white;
    }

    static Repertoire of(List<CoachGame> games, String user, boolean white) {
        Repertoire repertoire = new Repertoire(white);
        for (CoachGame game : games) {
            Boolean side = PatternMiner.sideOf(game, user);
            if (side == null || side != white) continue;
            repertoire.games++;
            for (CoachPly ply : game.plies) {
                if (ply.index >= PatternMiner.OPENING_PLIES) break;
                Node node = repertoire.nodes.computeIfAbsent(key(ply.fenBefore), k -> new Node());
                if (ply.white == white) {
                    if (ply.bestMove != null) node.best = ply.bestMove;
                    if (ply.isMistake()) {
                        node.mistakes.put(ply.uci, ply);
                        node.wrong++;
                        continue;
                    }
                }
                node.moves.merge(ply.uci, 1, Integer::sum);
            }
        }
        return repertoire;
    }

    /** Positions are the same whatever way they came about, so the move counters do not count. */
    private static String key(String fen) {
        String[] fields = fen.trim().split(" +");
        return fields.length < 4 ? fen : fields[0] + ' ' + fields[1] + ' ' + fields[2];
    }

    Node at(String fen) {
        return nodes.get(key(fen));
    }

    boolean empty() {
        return games == 0;
    }

    /** What the opponent plays: the least practised answer, among those the one that leads to more of your mistakes. */
    String reply(String fen) {
        Node node = at(fen);
        if (node == null) return null;
        String chosen = null;
        int visits = 0, weight = 0;
        for (Map.Entry<String, Integer> move : node.moves.entrySet()) {
            String next = after(fen, move.getKey());
            Node then = next == null ? null : at(next);
            if (then == null || then.answer() == null) continue;
            int value = move.getValue() + 5 * wrong(next, 4);
            if (chosen == null || then.visits < visits || then.visits == visits && value > weight) {
                chosen = move.getKey();
                visits = then.visits;
                weight = value;
            }
        }
        return chosen;
    }

    /** Your mistakes in the positions that follow, a few moves deep. */
    private int wrong(String fen, int depth) {
        Node node = fen == null ? null : at(fen);
        if (node == null || depth == 0) return 0;
        int most = 0;
        for (String move : node.moves.keySet()) most = Math.max(most, wrong(after(fen, move), depth - 1));
        return node.wrong + most;
    }

    static String after(String fen, String uci) {
        List<String> fens = FenReplay.fens(fen, Arrays.asList(uci, null));
        return fens.size() < 2 ? null : fens.get(1);
    }
}
