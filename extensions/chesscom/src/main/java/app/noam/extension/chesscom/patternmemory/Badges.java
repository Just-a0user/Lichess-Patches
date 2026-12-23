package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import app.noam.extension.chesscom.gamereview.BoardUtil;

/** Goals in three steps each, worked out from your analysed games and what you practised. Plain Java. */
final class Badges {
    /** Fewer moves of yours than this are no game to be proud of. */
    private static final int SHORT = 10;

    static final class Badge {
        final String id, title, task;
        final int[] steps;
        final int have;

        Badge(String id, String title, String task, int have, int... steps) {
            this.id = id;
            this.title = title;
            this.task = task;
            this.have = have;
            this.steps = steps;
        }

        /** How many steps are done, 0 to 3. */
        int level() {
            int level = 0;
            while (level < steps.length && have >= steps[level]) level++;
            return level;
        }

        /** What the next step needs, or the last one when all are done. */
        int need() {
            return steps[Math.min(level(), steps.length - 1)];
        }

        boolean complete() {
            return level() == steps.length;
        }

        String describe() {
            return task.replace("#", String.valueOf(need()));
        }

        String key(int level) {
            return id + ":" + level;
        }
    }

    final List<Badge> all = new ArrayList<>();

    static Badges of(List<CoachGame> games, String user, int streak, int solved, int guessed) {
        List<CoachGame> mine = new ArrayList<>();
        for (CoachGame game : games) if (PatternMiner.sideOf(game, user) != null && !game.plies.isEmpty()) mine.add(game);
        Collections.sort(mine, (a, b) -> order(a).compareTo(order(b)));

        int queen = 0, mostQueen = 0, clean = 0, mostClean = 0, sharp = 0, mates = 0, comebacks = 0;
        for (CoachGame game : mine) {
            boolean white = PatternMiner.sideOf(game, user);
            boolean won = Recap.won(game, white);
            int moves = 0;
            boolean lostQueen = false, blunder = false, behind = false;
            for (CoachPly ply : game.plies) {
                float yours = white ? ply.scoreBefore : -ply.scoreBefore;
                if (yours <= -3) behind = true;
                if (ply.white != white) continue;
                moves++;
                blunder |= "blunder".equals(ply.judgment);
                lostQueen |= hangsQueen(ply);
            }
            if (won && Recap.mated(game, white)) mates++;
            if (won && behind) comebacks++;
            if (moves < SHORT) continue;
            queen = lostQueen ? 0 : queen + 1;
            clean = blunder ? 0 : clean + 1;
            mostQueen = Math.max(mostQueen, queen);
            mostClean = Math.max(mostClean, clean);
            if (Recap.accuracy(game, white) >= 80) sharp++;
        }

        Badges badges = new Badges();
        badges.all.add(new Badge("queen", "Dame in Sicherheit", "# Partien in Folge ohne eingestellte Dame", mostQueen, 5, 15, 40));
        badges.all.add(new Badge("clean", "Ohne Patzer", "# Partien in Folge ohne Patzer", mostClean, 2, 5, 10));
        badges.all.add(new Badge("sharp", "Scharfes Auge", "# Partien mit mindestens 80 % Genauigkeit", sharp, 3, 15, 50));
        badges.all.add(new Badge("mate", "Mattsetzer", "# Partien mit Matt gewonnen", mates, 5, 25, 100));
        badges.all.add(new Badge("comeback", "Nie aufgeben", "# Partien aus klar schlechter Stellung gewonnen", comebacks, 3, 10, 30));
        badges.all.add(new Badge("streak", "Dranbleiben", "# Tage in Folge den Tagesplan geschafft", streak, 3, 7, 30));
        badges.all.add(new Badge("solved", "Aus Fehlern gelernt", "# eigene Fehler-Puzzles gelöst", solved, 10, 50, 200));
        badges.all.add(new Badge("guess", "Richtig geraten", "# Züge bei Rate den Zug gefunden", guessed, 5, 25, 100));
        return badges;
    }

    /** By the day and then the game's number, oldest first. */
    static String order(CoachGame game) {
        String key = CoachGame.key(game.link, "");
        String id = key.substring(key.indexOf('/') + 1);
        StringBuilder out = new StringBuilder(game.date == null ? "" : game.date).append('|');
        for (int i = id.length(); i < 20; i++) out.append('0');
        return out.append(id).toString();
    }

    /** A mistake whose best answer takes your queen, unless your move took the other one. */
    private static boolean hangsQueen(CoachPly ply) {
        if (!ply.isMistake() || ply.lineAfter.isEmpty()) return false;
        char[] board = BoardUtil.parseBoard(ply.fenBefore);
        int target = BoardUtil.square(ply.uci, 2);
        if (target >= 0 && Character.toLowerCase(board[target]) == 'q') return false;
        BoardUtil.apply(board, ply.uci);
        int taken = BoardUtil.square(ply.lineAfter.get(0), 2);
        return taken >= 0 && board[taken] == (ply.white ? 'Q' : 'q');
    }

    /** Steps done over all badges, and how many there are. */
    int done() {
        int done = 0;
        for (Badge badge : all) done += badge.level();
        return done;
    }

    int total() {
        int total = 0;
        for (Badge badge : all) total += badge.steps.length;
        return total;
    }

    /** The unfinished badge closest to its next step. */
    Badge next() {
        Badge next = null;
        for (Badge badge : all) {
            if (badge.complete()) continue;
            if (next == null || (float) badge.have / badge.need() > (float) next.have / next.need()) next = badge;
        }
        return next;
    }

    /** The keys of every step done, to tell new ones from those already shown. */
    Set<String> keys() {
        Set<String> keys = new TreeSet<>();
        for (Badge badge : all) for (int level = 1; level <= badge.level(); level++) keys.add(badge.key(level));
        return keys;
    }

    /** The badges whose latest step is not among {@code shown}. */
    List<Badge> fresh(Set<String> shown) {
        List<Badge> fresh = new ArrayList<>();
        for (Badge badge : all) if (badge.level() > 0 && !shown.contains(badge.key(badge.level()))) fresh.add(badge);
        return fresh;
    }
}
