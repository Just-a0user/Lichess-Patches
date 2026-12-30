package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The people you have played more than once, and what decided those games. Only finished games. Plain Java. */
final class Rivals {
    /** From so many games on somebody is on the list. */
    static final int ENOUGH = 2;

    static final class Rival {
        final String name;
        /** The newest first. */
        final List<CoachGame> games = new ArrayList<>();
        int wins, draws, losses;
        /** Your mistakes against them, by family. */
        final Map<Family, Integer> mistakes = new EnumMap<>(Family.class);

        Rival(String name) {
            this.name = name;
        }

        String results() {
            return count(games.size(), "Partie", "Partien") + ": " + count(wins, "Sieg", "Siege") + ", " + draws + " Remis, "
                + count(losses, "Niederlage", "Niederlagen");
        }

        /** What cost you the most against them, or null without a mistake. */
        Family worst() {
            Family worst = null;
            for (Map.Entry<Family, Integer> entry : mistakes.entrySet()) {
                // Inaccurate moves are the rest and say little.
                if (entry.getKey() == Family.OTHER) continue;
                if (worst == null || entry.getValue() > mistakes.get(worst)) worst = entry.getKey();
            }
            return worst != null ? worst : mistakes.isEmpty() ? null : Family.OTHER;
        }

        String advice() {
            Family worst = worst();
            if (worst == null) return "Gegen " + name + " hast du bisher keinen Fehler gemacht, den der Coach gefunden hat.";
            int times = mistakes.get(worst);
            return "Am häufigsten gegen " + name + ": " + worst.label + " (" + times + "×)." + (games.size() < 5
                ? " Das sind erst wenige Partien, also nur ein Hinweis." : "");
        }
    }

    private Rivals() {}

    static List<Rival> of(List<CoachGame> games, String user) {
        Map<String, Rival> rivals = new HashMap<>();
        for (CoachGame game : games) {
            Boolean white = PatternMiner.sideOf(game, user);
            String name = white == null ? null : white ? game.black : game.white;
            if (name == null || name.isEmpty()) continue;
            Rival rival = rivals.computeIfAbsent(name.toLowerCase(Locale.ROOT), key -> new Rival(name));
            rival.games.add(game);
            int result = GameFilter.result(game, white);
            if (result == GameFilter.WON) rival.wins++;
            else if (result == GameFilter.LOST) rival.losses++;
            else if (result == GameFilter.DRAWN) rival.draws++;
        }
        List<Rival> found = new ArrayList<>();
        for (Rival rival : rivals.values()) {
            if (rival.games.size() < ENOUGH) continue;
            Collections.sort(rival.games, (a, b) -> Badges.order(b).compareTo(Badges.order(a)));
            for (PatternMiner.Pattern pattern : PatternMiner.mine(rival.games, user, options()).patterns) {
                rival.mistakes.merge(Family.of(pattern.motif), pattern.count, Integer::sum);
            }
            found.add(rival);
        }
        Collections.sort(found, (a, b) -> a.games.size() != b.games.size() ? Integer.compare(b.games.size(), a.games.size())
            : a.name.compareToIgnoreCase(b.name));
        return found;
    }

    private static PatternMiner.Options options() {
        PatternMiner.Options options = new PatternMiner.Options();
        options.level = Choice.HARD;
        return options;
    }

    /** Your mistakes against them as puzzles, the costliest first. */
    static List<Puzzle> puzzles(Rival rival, String user) {
        List<Puzzle> puzzles = new ArrayList<>(PatternMiner.mine(rival.games, user, options()).puzzles);
        Collections.sort(puzzles, (a, b) -> Float.compare(b.loss, a.loss));
        return puzzles;
    }

    private static String count(int number, String one, String many) {
        return number + " " + (number == 1 ? one : many);
    }
}
