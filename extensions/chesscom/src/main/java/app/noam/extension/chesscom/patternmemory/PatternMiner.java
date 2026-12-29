package app.noam.extension.chesscom.patternmemory;

import app.noam.extension.chesscom.lichesspuzzle.San;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Goes through many reviewed games and finds what keeps going wrong: recurring motifs by phase,
 * openings that cost you moves, and puzzles made from your own mistakes.
 */
public final class PatternMiner {
    private PatternMiner() {}

    public static final int PUZZLE_LIMIT = 50;
    private static final int RECENT_GAMES = 10;

    /** What a report counts as recent, how many puzzles it keeps and which moves become puzzles. */
    public static final class Options {
        public int recentGames = RECENT_GAMES;
        /** How hard the puzzles picked first are, from {@link Choice#EASY} to {@link Choice#HARD}. */
        public int level;
        public int puzzleLimit = PUZZLE_LIMIT;
        /** Inaccuracies become puzzles too, not only mistakes and blunders. */
        public boolean inaccuracyPuzzles;
        /** The time controls in which only repeated mistakes count, and how often is repeated; see {@link Repeated}. */
        public int repeatedClasses;
        public int repeatedTimes = 3;
        /** Which trainer the puzzles come from: all of them, the openings, or the mistakes after the opening. */
        public int trainer = TRAINER_ALL;
    }

    public static final int TRAINER_ALL = 0, TRAINER_OPENINGS = 1, TRAINER_MISTAKES = 2;
    /** Half-moves that still count as the opening. */
    public static final int OPENING_PLIES = 20;

    public static final class Pattern {
        public Motif motif;
        public Phase phase;
        public int count;
        public int games;
        public int recent, earlier;
        public String trend = "";
        public float totalLoss;
        public final List<Puzzle> examples = new ArrayList<>();
    }

    public static final class OpeningStat {
        public boolean white;
        /** Numbered SAN of the first moves. */
        public String moves;
        public int games;
        public int mistakes;
        public float averageLoss;
        public int wins, draws, losses;
        /** The games it was played in, for the opening trainer. */
        public final List<CoachGame> played = new ArrayList<>();
        /** Where you leave the best line, the most frequent first. */
        public final List<Deviation> deviations = new ArrayList<>();
    }

    /** The first move of a game in this opening where you went wrong. */
    public static final class Deviation {
        public String fen;
        /** Your move number, e.g. 7. */
        public int moveNumber;
        public String playedSan, bestSan;
        public int count;
        public Puzzle puzzle;
    }

    public static final class Report {
        public String user;
        public int games;
        public int moves;
        /** How many of the moves are from the latest games. */
        int recentMoves;
        public int mistakes;
        /** Mistakes left out because they happened only once. */
        public int slips;
        public final List<Pattern> patterns = new ArrayList<>();
        public final List<OpeningStat> openings = new ArrayList<>();
        public final List<Puzzle> puzzles = new ArrayList<>();
        /** What you overlooked, and the games you should have won; filled in for the report's screen only. */
        List<Puzzle> threats = new ArrayList<>();
        List<WonGames.Chance> chances = new ArrayList<>();
        List<Puzzle> mates = new ArrayList<>();
        /** Quiet positions of yours, and easy puzzles from Lichess when a pack is on the phone. */
        List<Puzzle> calm = new ArrayList<>(), easy = new ArrayList<>();
        /** Mistakes against the clock. */
        public final TimeStats time = new TimeStats();
    }

    /** The name that appears in the most games: that is you. */
    public static String detectUser(List<CoachGame> games) {
        Map<String, Integer> seen = new HashMap<>();
        for (CoachGame g : games) {
            for (String name : new String[]{g.white, g.black}) {
                if (name != null && !name.isEmpty()) seen.merge(name.toLowerCase(Locale.ROOT), 1, Integer::sum);
            }
        }
        String best = null;
        int bestCount = 0;
        for (Map.Entry<String, Integer> e : seen.entrySet()) {
            if (e.getValue() > bestCount) {
                best = e.getKey();
                bestCount = e.getValue();
            }
        }
        return best;
    }

    public static Report mine(List<CoachGame> input, String user) {
        return mine(input, user, new Options());
    }

    public static Report mine(List<CoachGame> input, String user, Options options) {
        Report report = new Report();
        report.user = user;
        List<CoachGame> games = new ArrayList<>(input);
        Collections.sort(games, Comparator.comparing(Badges::order));

        Map<String, Pattern> patterns = new LinkedHashMap<>();
        Map<String, Set<String>> patternGames = new HashMap<>();
        Map<String, OpeningStat> openings = new LinkedHashMap<>();
        Map<String, Float> openingLoss = new HashMap<>();
        Map<String, Puzzle> seen = new HashMap<>();
        List<Puzzle> puzzles = new ArrayList<>();
        // How many of your games came after each puzzle's.
        List<Integer> ago = new ArrayList<>();

        Repeated repeated = new Repeated(games, user, options.repeatedClasses, options.repeatedTimes);
        // Games between other players do not push yours out of the recent ones.
        int gameIndex = 0, total = 0;
        for (CoachGame game : games) if (sideOf(game, user) != null) total++;
        for (CoachGame game : games) {
            Boolean userIsWhite = sideOf(game, user);
            if (userIsWhite == null) continue;
            report.games++;
            report.time.add(game, userIsWhite);
            boolean recent = gameIndex >= total - options.recentGames;
            gameIndex++;

            // Opening line you chose in this game.
            List<String> firstMoves = new ArrayList<>();
            for (int i = 0; i < game.plies.size() && i < 8; i++) firstMoves.add(game.plies.get(i).uci);
            String key = userIsWhite + ":" + String.join(" ", firstMoves);
            OpeningStat opening = openings.get(key);
            if (opening == null && firstMoves.size() >= 4) {
                opening = new OpeningStat();
                opening.white = userIsWhite;
                opening.moves = san(game.startFen, firstMoves);
                openings.put(key, opening);
            }
            if (opening != null) {
                opening.games++;
                opening.played.add(game);
                String outcome = game.result == null ? "" : game.result;
                if (outcome.equals("1/2-1/2")) opening.draws++;
                else if (outcome.equals("1-0")) { if (userIsWhite) opening.wins++; else opening.losses++; }
                else if (outcome.equals("0-1")) { if (userIsWhite) opening.losses++; else opening.wins++; }
            }
            boolean deviated = false;

            for (CoachPly ply : game.plies) {
                if (ply.white != userIsWhite) continue;
                report.moves++;
                if (recent) report.recentMoves++;
                if (ply.index < OPENING_PLIES && opening != null) openingLoss.merge(key, ply.loss(), Float::sum);
                if (!ply.isMistake()) continue;
                report.mistakes++;
                if (ply.index < OPENING_PLIES && opening != null) opening.mistakes++;

                Motifs.Result why = Motifs.classify(ply);
                if (!repeated.counts(game, ply, why)) {
                    report.slips++;
                    continue;
                }
                if (!deviated && opening != null && ply.index < OPENING_PLIES && ply.bestMove != null
                    && !ply.bestMove.equals(ply.uci)) {
                    deviated = true;
                    addDeviation(opening, game, ply, why);
                }
                Phase phase = Motifs.phase(app.noam.extension.chesscom.gamereview.BoardUtil.parseBoard(ply.fenBefore), ply.index);
                String pKey = why.motif + "/" + phase;
                Pattern p = patterns.get(pKey);
                if (p == null) {
                    p = new Pattern();
                    p.motif = why.motif;
                    p.phase = phase;
                    patterns.put(pKey, p);
                }
                p.count++;
                p.totalLoss += ply.loss();
                if (recent) p.recent++; else p.earlier++;
                patternGames.computeIfAbsent(pKey, k -> new HashSet<>()).add(game.id);

                boolean big = options.inaccuracyPuzzles
                    || "mistake".equals(ply.judgment) || "blunder".equals(ply.judgment);
                Puzzle known = seen.get(Repertoire.key(ply.fenBefore));
                if (known != null && !known.key.startsWith(CoachGame.key(game) + "#")) {
                    // The same position went wrong again: still one puzzle, but a more important one.
                    known.times++;
                    if (puzzles.contains(known)) ago.set(puzzles.indexOf(known), total - gameIndex);
                } else if (known == null && big && ply.bestMove != null) {
                    Puzzle puzzle = puzzle(game, ply, why);
                    seen.put(Repertoire.key(ply.fenBefore), puzzle);
                    p.examples.add(puzzle);
                    if (options.trainer == TRAINER_ALL || ply.index < OPENING_PLIES == (options.trainer == TRAINER_OPENINGS)) {
                        puzzles.add(puzzle);
                        ago.add(total - gameIndex);
                    }
                }
            }
        }

        for (Map.Entry<String, Pattern> e : patterns.entrySet()) {
            Pattern p = e.getValue();
            p.games = patternGames.get(e.getKey()).size();
            p.trend = Texts.trend(p.recent, report.recentMoves, p.earlier, report.moves - report.recentMoves);
            report.patterns.add(p);
        }
        Collections.sort(report.patterns, (a, b) -> Integer.compare(b.count, a.count));

        for (Map.Entry<String, OpeningStat> e : openings.entrySet()) {
            OpeningStat o = e.getValue();
            if (o.games < 2) continue;
            Float loss = openingLoss.get(e.getKey());
            o.averageLoss = loss == null ? 0f : loss / o.games;
            Collections.sort(o.deviations, (a, b) -> Integer.compare(b.count, a.count));
            report.openings.add(o);
        }
        Collections.sort(report.openings, (a, b) -> a.mistakes != b.mistakes
            ? Integer.compare(b.mistakes, a.mistakes) : Integer.compare(b.games, a.games));

        report.puzzles.addAll(Choice.pick(puzzles, ago, options.level, options.puzzleLimit));
        return report;
    }

    private static void addDeviation(OpeningStat opening, CoachGame game, CoachPly ply, Motifs.Result why) {
        for (Deviation d : opening.deviations) {
            if (d.fen.equals(ply.fenBefore) && d.playedSan.equals(san(ply.fenBefore, ply.uci))) {
                d.count++;
                return;
            }
        }
        Deviation d = new Deviation();
        d.fen = ply.fenBefore;
        d.moveNumber = ply.index / 2 + 1;
        d.playedSan = san(ply.fenBefore, ply.uci);
        d.bestSan = san(ply.fenBefore, ply.bestMove);
        d.count = 1;
        d.puzzle = puzzle(game, ply, why);
        opening.deviations.add(d);
    }

    static Puzzle puzzle(CoachGame game, CoachPly ply, Motifs.Result why) {
        Puzzle puzzle = new Puzzle();
        puzzle.fen = ply.fenBefore;
        puzzle.whiteToMove = ply.white;
        puzzle.solutionUci = ply.bestMove;
        puzzle.solutionSan = san(ply.fenBefore, ply.bestMove);
        puzzle.alternatives.addAll(ply.alternatives);
        puzzle.playedUci = ply.uci;
        puzzle.playedSan = san(ply.fenBefore, ply.uci);
        puzzle.solutionText = Texts.move(ply.fenBefore, ply.bestMove);
        puzzle.playedText = Texts.move(ply.fenBefore, ply.uci);
        puzzle.motif = why.motif;
        puzzle.loss = ply.loss();
        puzzle.hardness = Choice.hardness(Strategy.idea(ply.fenBefore, ply.bestMove, Motifs.owed(ply.before, ply.fenBefore, ply.bestMove)));
        puzzle.explanation = Explainer.explain(ply, why);
        puzzle.source = ply;
        puzzle.game = game;
        puzzle.gameLink = game.link;
        puzzle.gameDate = game.date;
        puzzle.opponent = ply.white ? game.black : game.white;
        puzzle.ply = ply.index;
        puzzle.judgment = ply.judgment;
        puzzle.key = CoachGame.key(game) + "#" + ply.index;
        if (ply.index > 0 && ply.index <= game.plies.size()) {
            CoachPly before = game.plies.get(ply.index - 1);
            puzzle.setupFen = before.fenBefore;
            puzzle.setupUci = before.uci;
        }
        return puzzle;
    }

    static Boolean sideOf(CoachGame game, String user) {
        if (user == null) return null;
        if (game.white != null && game.white.equalsIgnoreCase(user)) return Boolean.TRUE;
        if (game.black != null && game.black.equalsIgnoreCase(user)) return Boolean.FALSE;
        return null;
    }

    /** One move in SAN from a FEN, or the UCI text when it cannot be read. */
    static String san(String fen, String uci) {
        try {
            String text = San.movetext(fen, uci);
            return text == null ? uci : text.replaceFirst("^\\d+\\.(\\.\\.)?\\s*", "");
        } catch (RuntimeException e) {
            return uci;
        }
    }

    /** Numbered SAN for a list of moves from the start position. */
    private static String san(String startFen, List<String> moves) {
        try {
            String text = San.movetext(startFen == null ? FenReplay.START : startFen, String.join(" ", moves));
            return text == null ? String.join(" ", moves) : text;
        } catch (RuntimeException e) {
            return String.join(" ", moves);
        }
    }

    /** Count of mistakes per motif, for a quick summary. */
    public static Map<Motif, Integer> byMotif(Report report) {
        Map<Motif, Integer> counts = new EnumMap<>(Motif.class);
        for (Pattern p : report.patterns) counts.merge(p.motif, p.count, Integer::sum);
        return counts;
    }
}
