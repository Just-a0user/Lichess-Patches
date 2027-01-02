package app.noam.extension.chesscom.gamereview;

import android.content.Context;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.patternmemory.Accuracies;
import app.noam.extension.chesscom.patternmemory.CoachGame;
import app.noam.extension.chesscom.patternmemory.GameFetcher;
import app.noam.extension.chesscom.patternmemory.Marks;
import app.noam.extension.chesscom.patternmemory.ReviewCoach;
import app.noam.extension.chesscom.patternmemory.CoachPly;
import app.noam.extension.chesscom.patternmemory.FenReplay;

/**
 * Hands the Pattern Memory Coach the reviews this phone has already saved, as plain data. The
 * coach never touches the engine or a running game: it only reads finished reviews.
 */
public final class CoachBridge {
    private CoachBridge() {}

    /** The games the coach analysed itself, then the saved Game Review ones it did not already have. */
    public static List<CoachGame> allGames(Context context) {
        List<CoachGame> games = new ArrayList<>(app.noam.extension.chesscom.patternmemory.CoachStore.load(context));
        Set<String> keys = new HashSet<>();
        for (CoachGame game : games) keys.add(CoachGame.key(game));
        for (CoachGame game : games(context)) if (keys.add(CoachGame.key(game))) games.add(game);
        Marks.apply(context, games);
        return games;
    }

    public static List<CoachGame> games(Context context) {
        List<CoachGame> games = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ReviewData data : SavedReviews.loadAll(context)) {
            CoachGame game = convert(data);
            if (game == null) continue;
            // The same game can be saved once per reviewer.
            StringBuilder moves = new StringBuilder();
            for (CoachPly ply : game.plies) moves.append(ply.uci).append(' ');
            String id = game.link != null ? game.link : moves.toString();
            if (!seen.add(id)) continue;
            game.id = id;
            games.add(game);
        }
        return games;
    }

    /** See {@link LichessMath#accuracy(CoachGame)}. */
    public static float[] accuracy(CoachGame game) {
        return LichessMath.accuracy(game);
    }

    /** The PGN and address of the game the review screen asked for last, whoever reviews it. */
    private static volatile String[] requested;

    static void requested(String pgn, String link) {
        requested = pgn == null || pgn.isEmpty() ? null : new String[]{pgn, link};
        // Another review is on its way; the last one's game must not answer for it.
        open = null;
        words = false;
    }

    /** The game the review screen shows, not analysed; null when it is not known or does not start normally. */
    public static app.noam.extension.chesscom.patternmemory.GameFetcher.Raw requestedGame() {
        String[] game = requested;
        return game == null ? null : app.noam.extension.chesscom.patternmemory.GameFetcher.Raw.of(game[0], game[1]);
    }

    static String requestedPgn() {
        String[] game = requested;
        return game == null ? null : game[0];
    }

    /** The review on screen, when it was made on this phone or the computer. */
    private static volatile ReviewData open;

    /** Whether the open review's own bubble and Explain panel hold the coach's words. */
    private static volatile boolean words;

    static void wordsShown(boolean shown) {
        words = shown;
    }

    public static boolean wordsShown() {
        return words;
    }

    /** Keeps the accuracy of a review that came without the game's address, once that is found by its moves. */
    static void recordUnlinked(String pgn, ReviewData data) {
        if (!Features.patternMemoryPatched() || !Features.isEnabled(Features.PATTERN_MEMORY)) return;
        new Thread(() -> {
            try {
                GameFetcher.Raw raw = GameFetcher.Raw.of(pgn, null);
                if (raw == null) return;
                String link = null;
                for (CoachGame game : allGames(Utils.context())) {
                    if (game.link != null && ReviewCoach.same(java.util.Collections.singletonList(game), raw) != null) {
                        link = game.link;
                        break;
                    }
                }
                if (link == null) link = GameFetcher.link(raw);
                if (link == null) return;
                Accuracies.record(link, data.whiteAccuracy, data.blackAccuracy, data.white);
                Accuracies.recorded();
            } catch (Throwable t) {
                Utils.logError("The reviewed game's address was not found, so the history has no accuracy for it", t);
            }
        }, "coach-link").start();
    }

    static void opened(ReviewData data) {
        open = data;
    }

    /** The game of the review on screen, or null when chess.com made that review itself. */
    public static CoachGame openGame() {
        ReviewData data = open;
        return data == null ? null : convert(data);
    }

    /** What a move is, by White's scores before and after it, as strict as the settings say; null for a good one. */
    public static String judgment(float before, int beforeMate, float after, int afterMate, boolean white) {
        return LichessMath.judgment(before, beforeMate, after, afterMate, white,
            app.noam.extension.chesscom.patternmemory.CoachSettings.sensitivity());
    }

    /** A review made on this phone or the computer is on screen, whether or not the coach can read its game. */
    public static boolean reviewOpen() {
        return open != null;
    }

    /** Null as well for a game from a position of its own or Chess960: the coach would explain a board that never was. */
    static CoachGame convert(ReviewData data) {
        if (data.plies == null || data.sans == null) return null;
        int count = Math.min(data.plies.length, data.sans.length);
        List<String> moves = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            if (data.sans[i] == null || data.sans[i].length() < 4) break;
            moves.add(data.sans[i]);
        }
        if (moves.isEmpty()) return null;
        List<String> fens = FenReplay.fens(null, moves);
        CoachGame game = new CoachGame();
        game.white = data.white;
        game.black = data.black;
        game.date = data.date;
        game.result = data.result;
        game.link = data.link;
        game.startFen = FenReplay.START;
        for (int i = 0; i < fens.size() && i < moves.size(); i++) {
            ReviewData.Ply source = data.plies[i];
            if (source == null || !BoardUtil.plausible(fens.get(i), moves.get(i))) return null;
            CoachPly ply = new CoachPly();
            ply.index = i;
            ply.uci = moves.get(i);
            ply.white = i % 2 == 0;
            ply.fenBefore = fens.get(i);
            ply.scoreBefore = source.scoreBefore;
            ply.scoreAfter = source.scoreAfter;
            ply.judgment = source.judgment;
            ply.bestMove = source.bestMove;
            ply.lineAfter = new ArrayList<>(source.lineAfter);
            ply.mark = data.marks != null && i < data.marks.length ? Marks.special(data.marks[i]) : null;
            ply.tricky = data.marks != null && i < data.marks.length && LocalAnalysisFlow.TRICKY.equals(data.marks[i]);
            game.plies.add(ply);
        }
        return game.connect();
    }
}
