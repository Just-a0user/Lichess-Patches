package app.noam.extension.chesscom.lichesspuzzle;

import android.content.Context;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.CoachBridge;
import app.noam.extension.chesscom.patternmemory.CoachGame;
import app.noam.extension.chesscom.patternmemory.CoachSettings;
import app.noam.extension.chesscom.patternmemory.PatternMiner;
import app.noam.extension.chesscom.patternmemory.Puzzle;

/**
 * The puzzles made from your own mistakes, handed to chess.com's puzzle screen the way the Lichess
 * ones are. Their numbers start far above the Lichess ones, so the two never mix.
 */
final class CoachPuzzleQueue {
    /** Puzzle numbers from here up are the coach's; LichessPuzzles adds its own base to them. */
    static final long NUMBER_BASE = 1_000_000_000L;
    /** What the puzzle screen shows as the puzzle's rating. */
    private static final int RATING = 1000;

    private static final List<Puzzle> puzzles = new ArrayList<>();
    private static final Set<Long> claimed = new HashSet<>();
    private static int next;

    private CoachPuzzleQueue() {}

    static boolean isCoach(long number) {
        return number >= NUMBER_BASE;
    }

    /** Builds the queue from the games on the phone, those due again first, then the worst mistakes; false when it is empty. */
    static synchronized boolean prepare(Context context) {
        puzzles.clear();
        claimed.clear();
        next = 0;
        try {
            List<CoachGame> games = CoachBridge.allGames(context);
            String user = CoachSettings.username();
            if (user.isEmpty()) user = PatternMiner.detectUser(games);
            PatternMiner.Options options = CoachSettings.options();
            // The report keeps its own limit; the queue takes the worst ones left after the solved are dropped.
            options.puzzleLimit = Integer.MAX_VALUE;
            List<Puzzle> playable = new ArrayList<>();
            for (Puzzle puzzle : PatternMiner.mine(games, user, options).puzzles) {
                // The puzzle screen plays the opponent's move first, so the first move of a game has none.
                if (puzzle.setupFen == null || puzzle.setupUci == null || puzzle.solutionUci == null) continue;
                // It accepts one move only, so a puzzle with equally good ones stays on the coach's own board.
                if (!puzzle.alternatives.isEmpty()) continue;
                playable.add(puzzle);
            }
            puzzles.addAll(CoachSettings.repetition().today(playable, CoachSettings.donePuzzles(),
                CoachSettings.today(), CoachSettings.puzzleCount()));
        } catch (RuntimeException e) {
            Utils.logError("The coach puzzles could not be built", e);
        }
        return !puzzles.isEmpty();
    }

    /** The next puzzles the screen has not been given, in the Lichess puzzles' format. */
    static synchronized List<PuzzleStore.Puzzle> take(int count) {
        List<PuzzleStore.Puzzle> out = new ArrayList<>();
        while (out.size() < count && next < puzzles.size()) {
            Puzzle puzzle = puzzles.get(next);
            out.add(new PuzzleStore.Puzzle(NUMBER_BASE + next, puzzle.setupFen,
                puzzle.setupUci + " " + puzzle.solutionUci, RATING));
            next++;
        }
        return out;
    }

    static synchronized Puzzle puzzle(long number) {
        long index = number - NUMBER_BASE;
        return index >= 0 && index < puzzles.size() ? puzzles.get((int) index) : null;
    }

    /** True the first time a puzzle is answered in this session; later tries do not count again. */
    static synchronized boolean claim(long number) {
        return claimed.add(number);
    }

    /** Every puzzle of the session has been answered. */
    static synchronized boolean finished() {
        return claimed.size() >= puzzles.size();
    }
}
