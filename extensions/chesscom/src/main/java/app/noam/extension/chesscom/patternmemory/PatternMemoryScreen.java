package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.gamereview.CoachBridge;

/**
 * Pattern Memory Coach: what keeps going wrong in your saved reviews, and puzzles made from
 * those mistakes. Reads finished reviews only; nothing here runs during a game.
 */
public final class PatternMemoryScreen {
    private PatternMemoryScreen() {}

    public static void show(Activity activity) {
        if (activity == null) return;
        AlertDialog loading = new AlertDialog.Builder(activity)
            .setTitle("Pattern Memory")
            .setMessage("Analysiere gespeicherte Partien ...")
            .show();
        new Thread(() -> {
            PatternMiner.Report report = null;
            try {
                List<CoachGame> games = CoachBridge.games(activity);
                report = PatternMiner.mine(games, PatternMiner.detectUser(games));
            } catch (Throwable t) {
                Utils.logError("The Pattern Memory report failed", t);
            }
            PatternMiner.Report result = report;
            activity.runOnUiThread(() -> {
                loading.dismiss();
                if (result == null || result.games == 0) {
                    new AlertDialog.Builder(activity).setTitle("Pattern Memory")
                        .setMessage("Noch keine Partien. Lass erst ein paar Partien im Game Review mit Stockfish analysieren, dann siehst du hier deine Muster.")
                        .setPositiveButton("OK", null).show();
                } else {
                    showReport(activity, result);
                }
            });
        }, "pattern-memory").start();
    }

    private static void showReport(Activity activity, PatternMiner.Report report) {
        StringBuilder text = new StringBuilder();
        text.append(String.format(Locale.GERMAN, "%s: %d Partien, %d Züge, %d Fehler\n\n",
            report.user, report.games, report.moves, report.mistakes));
        text.append("Deine häufigsten Fehler\n");
        int shown = 0;
        for (PatternMiner.Pattern p : report.patterns) {
            if (shown++ >= 8) break;
            text.append(String.format(Locale.GERMAN, "• %s (%s): %d× in %d Partien%s\n", p.motif.label, p.phase.label,
                p.count, p.games, p.trend.isEmpty() ? "" : ", " + p.trend));
        }
        if (!report.openings.isEmpty()) {
            text.append("\nEröffnungen, die dich Punkte kosten\n");
            int n = 0;
            for (PatternMiner.OpeningStat o : report.openings) {
                if (n++ >= 5) break;
                text.append(String.format(Locale.GERMAN, "• %s mit %s: %d Partien, %d Fehler in den ersten 10 Zügen\n",
                    o.white ? "Weiß" : "Schwarz", o.moves, o.games, o.mistakes));
            }
        }
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextSize(15);
        view.setPadding(48, 24, 48, 24);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(view);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle("Pattern Memory")
            .setView(scroll).setNegativeButton("Schließen", null);
        if (!report.puzzles.isEmpty()) {
            builder.setPositiveButton("Puzzles (" + report.puzzles.size() + ")",
                (d, w) -> showPuzzle(activity, report.puzzles, 0));
        }
        builder.show();
    }

    private static void showPuzzle(Activity activity, List<Puzzle> puzzles, int index) {
        Puzzle puzzle = puzzles.get(index);
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 24);

        TextView title = new TextView(activity);
        title.setText((puzzle.whiteToMove ? "Weiß" : "Schwarz") + " am Zug. Finde den besten Zug.");
        title.setTextSize(15);
        layout.addView(title);

        TextView board = new TextView(activity);
        board.setTypeface(Typeface.MONOSPACE);
        board.setTextSize(22);
        board.setText(boardText(puzzle.fen, puzzle.whiteToMove));
        layout.addView(board);

        TextView answer = new TextView(activity);
        answer.setTextSize(15);
        answer.setVisibility(View.GONE);
        answer.setText("Lösung: " + puzzle.solutionSan + "\n\n" + puzzle.explanation
            + (puzzle.opponent == null ? "" : "\n\nPartie gegen " + puzzle.opponent
            + (puzzle.gameDate == null ? "" : " (" + puzzle.gameDate + ")")));
        layout.addView(answer);

        Button reveal = new Button(activity);
        reveal.setText("Lösung zeigen");
        reveal.setOnClickListener(v -> {
            answer.setVisibility(View.VISIBLE);
            reveal.setVisibility(View.GONE);
        });
        layout.addView(reveal);

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(layout);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
            .setTitle("Puzzle " + (index + 1) + " / " + puzzles.size() + " · " + puzzle.motif.label)
            .setView(scroll).setNegativeButton("Schließen", null);
        if (index + 1 < puzzles.size()) {
            builder.setPositiveButton("Weiter", (d, w) -> showPuzzle(activity, puzzles, index + 1));
        }
        builder.show();
    }

    /** The position as text, the side to move at the bottom. */
    static String boardText(String fen, boolean whiteAtBottom) {
        char[] board = BoardUtil.parseBoard(fen);
        StringBuilder out = new StringBuilder();
        for (int row = 0; row < 8; row++) {
            int r = whiteAtBottom ? row : 7 - row;
            out.append(whiteAtBottom ? 8 - row : row + 1).append(' ');
            for (int col = 0; col < 8; col++) {
                int f = whiteAtBottom ? col : 7 - col;
                char p = board[r * 8 + f];
                out.append(p == '.' ? '·' : symbol(p)).append(' ');
            }
            out.append('\n');
        }
        out.append("  ");
        for (int col = 0; col < 8; col++) out.append((char) ((whiteAtBottom ? 'a' + col : 'h' - col))).append(' ');
        return out.toString();
    }

    private static char symbol(char p) {
        switch (p) {
            case 'K': return '♔'; case 'Q': return '♕'; case 'R': return '♖';
            case 'B': return '♗'; case 'N': return '♘'; case 'P': return '♙';
            case 'k': return '♚'; case 'q': return '♛'; case 'r': return '♜';
            case 'b': return '♝'; case 'n': return '♞'; default: return '♟';
        }
    }
}
