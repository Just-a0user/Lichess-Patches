package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.gamereview.CoachAnalyzer;
import app.noam.extension.chesscom.gamereview.CoachBridge;

/**
 * Pattern Memory Coach: what keeps going wrong in your finished games, and puzzles made from those
 * mistakes. Opening it loads the games chess.com has no review for yet, analyses them with Stockfish
 * (as far as the settings allow) and shows the report. Nothing here runs during a game.
 */
public final class PatternMemoryScreen {
    private PatternMemoryScreen() {}

    public static void show(Activity activity) {
        open(activity, false);
    }

    /** {@code force}: analyse now, whatever the automatic analysis and its conditions say. */
    private static void open(Activity activity, boolean force) {
        if (activity == null) return;
        boolean analyse = force || CoachSettings.autoAnalyze();
        if (analyse && CoachSettings.username().isEmpty()) {
            askName(activity, () -> open(activity, force), () -> run(activity, false, null));
            return;
        }
        String wait = analyse && !force ? CoachAnalyzer.waitReason(activity) : null;
        if (wait != null) {
            run(activity, false, wait + " Die automatische Analyse wartet. Über \"Jetzt analysieren\" startest du sie trotzdem.");
            return;
        }
        run(activity, analyse, null);
    }

    private static void askName(Activity activity, Runnable done, Runnable skip) {
        EditText field = new EditText(activity);
        field.setSingleLine(true);
        field.setHint("Dein Chess.com-Name");
        field.setText(CoachSettings.username());
        FrameLayout box = new FrameLayout(activity);
        box.setPadding(48, 16, 48, 0);
        box.addView(field);
        new AlertDialog.Builder(activity).setTitle("Wie heißt du auf Chess.com?")
            .setMessage("Damit lädt der Coach deine Partien und analysiert die neuen. Gesendet wird nur dieser Name, an die öffentliche Chess.com-Schnittstelle.")
            .setView(box)
            .setPositiveButton("Weiter", (d, w) -> {
                CoachSettings.setUsername(field.getText().toString());
                if (CoachSettings.username().isEmpty()) skip.run(); else done.run();
            })
            .setNegativeButton("Ohne Analyse öffnen", (d, w) -> skip.run())
            .show();
    }

    private static void run(Activity activity, boolean analyse, String firstNote) {
        AtomicBoolean cancel = new AtomicBoolean();
        TextView progress = new TextView(activity);
        progress.setTextSize(15);
        progress.setPadding(48, 24, 48, 0);
        progress.setText(analyse ? "Suche neue Partien auf Chess.com …" : "Lese gespeicherte Partien …");
        AlertDialog loading = new AlertDialog.Builder(activity)
            .setTitle("Pattern Memory")
            .setView(progress)
            .setCancelable(false)
            .setNegativeButton("Abbrechen", (d, w) -> cancel.set(true))
            .show();
        new Thread(() -> {
            String note = firstNote;
            PatternMiner.Report report = null;
            try {
                if (analyse) note = analyseNew(activity, cancel, progress);
                List<CoachGame> games = all(activity);
                String user = CoachSettings.username();
                if (user.isEmpty()) user = PatternMiner.detectUser(games);
                report = PatternMiner.mine(games, user, CoachSettings.options());
            } catch (Throwable t) {
                Utils.logError("The Pattern Memory report failed", t);
                note = "Der Bericht ließ sich nicht erstellen.";
            }
            PatternMiner.Report result = report;
            String shownNote = note;
            activity.runOnUiThread(() -> {
                try {
                    loading.dismiss();
                } catch (RuntimeException ignored) {
                    // The screen is gone already.
                }
                if (result == null || result.games == 0) showEmpty(activity, shownNote);
                else showReport(activity, result, shownNote);
            });
        }, "pattern-memory").start();
    }

    /** Loads the games with no analysis yet and analyses them. Returns a note for the report, or null. */
    private static String analyseNew(Activity activity, AtomicBoolean cancel, TextView progress) {
        if (!CoachAnalyzer.engineAvailable()) {
            return "Es ist kein Stockfish eingerichtet, deshalb werden neue Partien nicht analysiert. "
                + "Wähl beim Patchen \"Stockfish analysis\" aus oder richte den Computer ein.";
        }
        Set<String> known = new HashSet<>();
        for (CoachGame game : all(activity)) known.add(CoachStore.key(game));
        List<GameFetcher.Raw> raws;
        try {
            raws = GameFetcher.fetch(CoachSettings.username(), CoachSettings.gameCount(), CoachSettings.timeClasses(),
                CoachSettings.ratedOnly(), known, cancel::get);
        } catch (IOException e) {
            Utils.logError("The games could not be loaded", e);
            return e.getMessage();
        }
        if (raws.isEmpty()) return null;
        CoachAnalyzer.Outcome outcome = CoachAnalyzer.analyse(activity, raws, new CoachAnalyzer.Listener() {
            @Override
            public void progress(int game, int games, int ply, int plies) {
                activity.runOnUiThread(() -> progress.setText(String.format(Locale.GERMAN,
                    "Analysiere Partie %d von %d\nStellung %d von %d", game, games, ply, plies)));
            }

            @Override
            public boolean cancelled() {
                return cancel.get();
            }
        });
        if (outcome.problem != null) return outcome.problem + " (" + outcome.analysed + " neue Partien analysiert.)";
        return null;
    }

    private static List<CoachGame> all(Activity activity) {
        return CoachBridge.allGames(activity);
    }

    private static void showEmpty(Activity activity, String note) {
        String text = (note == null ? "" : note + "\n\n")
            + "Noch keine Partien. Der Coach analysiert deine letzten Chess.com-Partien selbst, sobald dein Name und "
            + "Stockfish eingerichtet sind (Einstellungen → Pattern Memory Coach).";
        new AlertDialog.Builder(activity).setTitle("Pattern Memory").setMessage(text)
            .setPositiveButton("Jetzt analysieren", (d, w) -> open(activity, true))
            .setNeutralButton("Sicherung", (d, w) -> DataBackup.show(activity))
            .setNegativeButton("Schließen", null).show();
    }

    private static void showReport(Activity activity, PatternMiner.Report report, String note) {
        StringBuilder text = new StringBuilder();
        if (note != null) text.append(note).append("\n\n");
        text.append(String.format(Locale.GERMAN, "%s: %d Partien, %d Züge, %d Fehler\n\n",
            report.user, report.games, report.moves, report.mistakes));
        text.append("Deine häufigsten Fehler\n");
        int shown = 0;
        for (PatternMiner.Pattern p : report.patterns) {
            if (shown++ >= CoachSettings.patternCount()) break;
            text.append(String.format(Locale.GERMAN, "• %s (%s): %d× in %d Partien%s\n", p.motif.label, p.phase.label,
                p.count, p.games, p.trend.isEmpty() ? "" : ", " + p.trend));
        }
        if (!report.openings.isEmpty()) {
            text.append("\nDein Eröffnungs-Repertoire\n");
            int n = 0;
            for (PatternMiner.OpeningStat o : report.openings) {
                if (n++ >= 5) break;
                text.append(String.format(Locale.GERMAN, "• %s: %s\n  %d Partien (%d Siege, %d Remis, %d Niederlagen), %d Fehler in den ersten 10 Zügen\n",
                    o.white ? "Weiß" : "Schwarz", o.moves, o.games, o.wins, o.draws, o.losses, o.mistakes));
                if (!o.deviations.isEmpty()) {
                    PatternMiner.Deviation d = o.deviations.get(0);
                    text.append(String.format(Locale.GERMAN, "  Hier weichst du ab: Zug %d, du spielst %s, besser ist %s (%d×)\n",
                        d.moveNumber, d.playedSan, d.bestSan, d.count));
                }
            }
        }
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextSize(15);
        view.setPadding(48, 24, 48, 24);
        Button backup = new Button(activity);
        backup.setText("Sicherung");
        backup.setOnClickListener(v -> DataBackup.show(activity));
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(view);
        content.addView(backup);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(content);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity).setTitle("Pattern Memory")
            .setView(scroll).setNegativeButton("Schließen", null)
            .setNeutralButton("Jetzt analysieren", (d, w) -> open(activity, true));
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
