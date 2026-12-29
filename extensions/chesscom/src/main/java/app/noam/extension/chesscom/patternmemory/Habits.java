package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** When and against what you lose: results by opening and by time of day. Plain Java. */
final class Habits {
    /** Fewer games than this in a group are chance. */
    static final int ENOUGH = 4;
    /** And this many are needed before the coach gives advice from it. */
    private static final int SURE = 20;
    private static final String[] TIMES = {"Nachts (0 bis 6 Uhr)", "Vormittags (6 bis 12 Uhr)", "Nachmittags (12 bis 18 Uhr)",
        "Abends (18 bis 24 Uhr)"};

    static final class Group {
        final String name;
        int games, wins, draws, losses;

        Group(String name) {
            this.name = name;
        }

        /** Points from 100: a win is one, a draw half. */
        int score() {
            return games == 0 ? 0 : Math.round(100f * (wins + draws / 2f) / games);
        }

        String describe() {
            return score() + " % der Punkte · " + games + " Partien (" + wins + " Siege, " + draws + " Remis, " + losses
                + " Niederlagen)";
        }

        private void add(int result) {
            games++;
            if (result == GameFilter.DRAWN) draws++;
            else if (result == GameFilter.WON) wins++;
            else losses++;
        }
    }

    /** The openings with enough games, the worst first; and the times of day in order. */
    final List<Group> openings = new ArrayList<>(), times = new ArrayList<>();
    /** Games without a time of day, from before the coach kept it. */
    int untimed;

    static Habits of(List<CoachGame> games, String user, TimeZone zone) {
        Habits habits = new Habits();
        Map<String, Group> openings = new HashMap<>();
        Group[] times = new Group[TIMES.length];
        for (int i = 0; i < times.length; i++) times[i] = new Group(TIMES[i]);
        for (CoachGame game : games) {
            Boolean white = PatternMiner.sideOf(game, user);
            int result = white == null ? GameFilter.ALL : GameFilter.result(game, white);
            if (result == GameFilter.ALL) continue;
            String name = (white ? "Mit Weiß: " : "Mit Schwarz: ") + opening(game);
            openings.computeIfAbsent(name, Group::new).add(result);
            if (game.end == 0) {
                habits.untimed++;
                continue;
            }
            long local = game.end * 1000 + zone.getOffset(game.end * 1000);
            times[(int) (Math.floorMod(local, 86_400_000L) / 21_600_000L)].add(result);
        }
        for (Group group : openings.values()) if (group.games >= ENOUGH) habits.openings.add(group);
        habits.openings.sort((a, b) -> a.score() != b.score() ? Integer.compare(a.score(), b.score())
            : Integer.compare(b.games, a.games));
        for (Group group : times) if (group.games > 0) habits.times.add(group);
        return habits;
    }

    /** The first two words of its name ("Sicilian Defense"), else its first moves. */
    private static String opening(CoachGame game) {
        if (game.opening != null) {
            String[] words = game.opening.split(" ");
            int count = words.length > 2 && words[2].matches("Defense|Game|Opening|Gambit|Attack|System") ? 3 : 2;
            return String.join(" ", java.util.Arrays.asList(words).subList(0, Math.min(count, words.length)));
        }
        StringBuilder moves = new StringBuilder();
        for (int i = 0; i < 3 && i < game.plies.size(); i++) {
            CoachPly ply = game.plies.get(i);
            if (i > 0) moves.append(", ");
            moves.append(Texts.move(ply.fenBefore, ply.uci));
        }
        return moves.toString();
    }

    /** The time of day that stands out, or null. */
    String advice() {
        Group worst = null, best = null;
        for (Group group : times) {
            if (group.games < SURE) continue;
            if (worst == null || group.score() < worst.score()) worst = group;
            if (best == null || group.score() > best.score()) best = group;
        }
        if (worst == null || best == worst || Rates.points(best.score() / 100.0, best.games, worst.score() / 100.0, worst.games, Rates.MANY) == 0) return null;
        return worst.name.substring(0, worst.name.indexOf(' ')) + " holst du am wenigsten Punkte ("
            + worst.score() + " %), " + best.name.substring(0, best.name.indexOf(' ')).toLowerCase(java.util.Locale.GERMAN)
            + " am meisten (" + best.score() + " %).";
    }
}
