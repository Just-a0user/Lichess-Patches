package app.noam.extension.chesscom.patternmemory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import app.noam.extension.chesscom.gamereview.BoardUtil;

/**
 * One thing to learn after the other, in the order beginners lose games by. A stage is done when your real games
 * show it, not when its exercises are solved. Plain Java.
 */
final class LearnPlan {
    /** Fewer half-moves than this say nothing about you. */
    private static final int SHORT = 20;
    /** Your moves that belong to the opening, and to an endgame worth the name. */
    private static final int OPENING = 10, ENDGAME = 5;

    enum Stage {
        SAFE("Nichts mehr einstellen", "höchstens eine Figur eingestellt", 7, 10,
            "Schau vor jedem Zug: Kann dein Gegner danach etwas mit Gewinn schlagen? Eine Figur ohne Schutz nimmt er "
                + "einfach. Zwei Sekunden Kontrolle bringen dir mehr als jede Eröffnung."),
        LISTEN("Drohungen sehen", "keine Drohung übersehen", 7, 10,
            "Frag dich nach jedem Zug des Gegners: Was will er damit? Greift er etwas an? Erst wenn du das weißt, suchst "
                + "du deinen eigenen Zug."),
        TAKE("Geschenke nehmen", "keinen Materialgewinn liegen gelassen", 7, 10,
            "Auch dein Gegner stellt Figuren ein. Geh vor jedem Zug alle Schlagzüge durch und schau, ob einer davon etwas "
                + "gewinnt."),
        MATE("Matt sehen", "kein kurzes Matt verpasst oder zugelassen", 8, 10,
            "Schau dir bei jedem Zug zuerst die Schachs an, deine und die vom Gegner. So findest du Matt in einem oder zwei "
                + "Zügen und wirst selbst nicht überrascht."),
        OPENING_PLAY("Gut starten", "rechtzeitig rochiert und fast ohne Fehler durch die ersten 10 Züge", 7, 10,
            "Drei Dinge reichen: Bauer in die Mitte, Springer und Läufer heraus, dann rochieren. Beweg am Anfang keine Figur "
                + "zweimal, wenn du nicht musst."),
        WIN("Gewonnenes gewinnen", "einen klaren Vorsprung auch gewonnen", 4, 5,
            "Wenn du vorne liegst, tausch Figuren und nimm dir Zeit. Je weniger Figuren auf dem Brett stehen, desto leichter "
                + "ist der Rest. Pass auf, dass du kein Patt machst."),
        END("Sicheres Endspiel", "im Endspiel höchstens einen Fehler gemacht", 4, 5,
            "Im Endspiel wird der König stark: Bring ihn in die Mitte. Freibauern gehören nach vorne, und Türme stehen "
                + "gut dahinter.");

        /** The goal reads "In 7 von 10 Partien …". */
        final String title, goal, lesson;
        final int need, window;

        Stage(String title, String goal, int need, int window, String lesson) {
            this.title = title;
            this.goal = goal;
            this.need = need;
            this.window = window;
            this.lesson = lesson;
        }

        /** Whether the puzzle practises just this. */
        boolean trains(Puzzle puzzle) {
            if (puzzle.calm) return false;
            switch (this) {
                case LISTEN: return puzzle.threat;
                case TAKE: return !puzzle.threat && puzzle.motif != null && Family.of(puzzle.motif) == Family.GIFT;
                case MATE: return puzzle.mate > 0;
                default: return false;
            }
        }
    }

    /** One of the games a stage looks at. */
    static final class Sample {
        final CoachGame game;
        final boolean good;

        Sample(CoachGame game, boolean good) {
            this.game = game;
            this.good = good;
        }
    }

    static final class Step {
        final Stage stage;
        /** Newest first, at most the stage's window. */
        final List<Sample> samples = new ArrayList<>();
        /** Done now or some time before. */
        boolean passed;

        Step(Stage stage) {
            this.stage = stage;
        }

        int good() {
            int good = 0;
            for (Sample sample : samples) if (sample.good) good++;
            return good;
        }

        boolean fulfilled() {
            return good() >= stage.need;
        }

        /** Done once, but your latest games have lost it again. */
        boolean slipping() {
            return passed && samples.size() >= stage.window && good() < stage.need - 1;
        }

        /** How the game did for this stage: "Geschafft · bisher 4 von 7", the count only if the game is in it. */
        String after(CoachGame game, boolean white) {
            Boolean good = LearnPlan.good(stage, game, white);
            boolean counts = false;
            for (Sample sample : samples) counts |= sample.game == game || game.link != null && game.link.equals(sample.game.link);
            return (good == null ? "Kam in dieser Partie nicht vor" : good ? "Geschafft" : "Diesmal noch nicht")
                + (counts || good == null ? " · bisher " + good() + " von " + stage.need : game.plies.size() < SHORT ? " · zu kurz, um zu zählen" : "");
        }

        String goal() {
            return "In " + stage.need + " von " + stage.window + " Partien " + stage.goal;
        }

        String count() {
            if (samples.isEmpty()) return "noch keine passende Partie";
            return good() + " von " + stage.need + (samples.size() < stage.window
                ? " · erst " + samples.size() + (samples.size() == 1 ? " passende Partie" : " passende Partien") : "");
        }
    }

    final List<Step> steps = new ArrayList<>();

    /** {@code passed}: the names of the stages done before. */
    static LearnPlan of(List<CoachGame> games, String user, Set<String> passed) {
        List<CoachGame> newest = new ArrayList<>(), bullet = new ArrayList<>();
        for (CoachGame game : games) {
            if (PatternMiner.sideOf(game, user) == null || game.plies.size() < SHORT) continue;
            (Repeated.timeClass(game) == Repeated.BULLET ? bullet : newest).add(game);
        }
        // With seconds on the clock nobody shows what they know; only who plays nothing else is measured by it.
        if (newest.isEmpty()) newest = bullet;
        Collections.sort(newest, (a, b) -> Badges.order(b).compareTo(Badges.order(a)));
        LearnPlan plan = new LearnPlan();
        for (Stage stage : Stage.values()) {
            Step step = new Step(stage);
            for (CoachGame game : newest) {
                if (step.samples.size() >= stage.window) break;
                Boolean good = good(stage, game, PatternMiner.sideOf(game, user));
                if (good != null) step.samples.add(new Sample(game, good));
            }
            step.passed = passed.contains(stage.name()) || step.fulfilled();
            plan.steps.add(step);
        }
        return plan;
    }

    /** The stage to work on: the first not done yet or lost again, or null once all are done. */
    Step current() {
        for (Step step : steps) if (!step.passed || step.slipping()) return step;
        return null;
    }

    int done() {
        int done = 0;
        for (Step step : steps) if (step.passed) done++;
        return done;
    }

    Set<String> passed() {
        Set<String> names = new java.util.TreeSet<>();
        for (Step step : steps) if (step.passed) names.add(step.stage.name());
        return names;
    }

    /** Whether the game shows the stage's skill; null when it has nothing to say about it. */
    static Boolean good(Stage stage, CoachGame game, boolean white) {
        switch (stage) {
            case SAFE: return count(game, white, EnumSet.of(Motif.HANGING_PIECE, Motif.BAD_TRADE)) <= 1;
            case LISTEN: return count(game, white, EnumSet.of(Motif.IGNORED_THREAT, Motif.ALLOWED_ATTACK, Motif.ALLOWED_FORK, Motif.ALLOWED_PIN,
                Motif.ALLOWED_SKEWER)) == 0;
            case TAKE: return count(game, white, EnumSet.of(Motif.MISSED_CAPTURE, Motif.MISSED_TACTIC)) == 0;
            case MATE: return count(game, white, EnumSet.of(Motif.MISSED_MATE, Motif.ALLOWED_MATE)) == 0
                && Mates.of(Arrays.asList(game), white ? game.white : game.black).isEmpty();
            case OPENING_PLAY: return opening(game, white);
            case WIN: return ahead(game, white) ? Recap.won(game, white) : null;
            default: return endgame(game, white);
        }
    }

    private static boolean serious(CoachPly ply) {
        return "mistake".equals(ply.judgment) || "blunder".equals(ply.judgment);
    }

    private static int count(CoachGame game, boolean white, Set<Motif> motifs) {
        int count = 0;
        for (CoachPly ply : game.plies) {
            if (ply.white == white && serious(ply) && motifs.contains(Motifs.classify(ply).motif)) count++;
        }
        return count;
    }

    /** The king in safety, or no queens left to fear, after your first ten moves, and at most one mistake in them. */
    private static Boolean opening(CoachGame game, boolean white) {
        int moves = 0, mistakes = 0;
        boolean castled = false;
        char[] board = null;
        for (CoachPly ply : game.plies) {
            if (ply.white != white) continue;
            if (++moves > OPENING) break;
            board = BoardUtil.parseBoard(ply.fenBefore);
            int from = BoardUtil.square(ply.uci, 0);
            castled |= from >= 0 && Character.toLowerCase(board[from]) == 'k' && castles(ply.uci);
            if (serious(ply)) mistakes++;
            BoardUtil.apply(board, ply.uci);
        }
        if (moves < OPENING || board == null) return null;
        String left = new String(board);
        boolean queens = left.indexOf('Q') >= 0 || left.indexOf('q') >= 0;
        return (castled || !queens) && mistakes <= 1;
    }

    /** A king's move over two files, or onto its own rook as some write it. */
    private static boolean castles(String uci) {
        return uci.charAt(1) == uci.charAt(3) && Math.abs(uci.charAt(0) - uci.charAt(2)) >= 2;
    }

    private static boolean ahead(CoachGame game, boolean white) {
        for (CoachPly ply : game.plies) {
            if (ply.white == white && (white ? ply.scoreBefore : -ply.scoreBefore) >= WonGames.WINNING) return true;
        }
        return false;
    }

    private static Boolean endgame(CoachGame game, boolean white) {
        int moves = 0, mistakes = 0;
        for (CoachPly ply : game.plies) {
            if (ply.white != white || Motifs.phase(BoardUtil.parseBoard(ply.fenBefore), ply.index) != Phase.ENDGAME) continue;
            moves++;
            if (serious(ply)) mistakes++;
        }
        return moves < ENDGAME ? null : mistakes <= 1;
    }
}
