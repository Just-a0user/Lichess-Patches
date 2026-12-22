package app.noam.extension.chesscom.gamereview;

import android.content.Context;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.noam.extension.chesscom.patternmemory.CoachGame;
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

    /**
     * Each side's accuracy in percent (white, black) from the coach's own search, worked out as a review on
     * the phone does it; null for a game without moves.
     */
    public static float[] accuracy(CoachGame game) {
        int n = game.plies.size();
        if (n == 0) return null;
        // The mating move leaves a position without an evaluation, so it does not count.
        if (Math.abs(game.plies.get(n - 1).scoreAfter) >= LichessMath.MATE_SCORE) n--;
        double[] after = new double[n];
        for (int i = 0; i < n; i++) after[i] = LichessMath.winPercent(game.plies.get(i).scoreAfter, 0);
        List<double[]> white = new ArrayList<>(), black = new ArrayList<>();
        List<double[]> moves = LichessMath.weightedMoves(after, true);
        for (int i = 0; i < moves.size(); i++) (i % 2 == 0 ? white : black).add(moves.get(i));
        return new float[]{Math.round(LichessMath.accuracy(white)), Math.round(LichessMath.accuracy(black))};
    }

    /** The review on screen, when it was made on this phone or the computer. */
    private static volatile ReviewData open;

    static void opened(ReviewData data) {
        open = data;
    }

    /** The game of the review on screen, or null when chess.com made that review itself. */
    public static CoachGame openGame() {
        ReviewData data = open;
        return data == null ? null : convert(data);
    }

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
            game.plies.add(ply);
        }
        return game;
    }
}
