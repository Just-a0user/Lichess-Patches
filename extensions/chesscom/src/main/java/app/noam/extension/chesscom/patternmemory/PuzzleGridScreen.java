package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The puzzles from your own games as a grid of small boards; a tap starts there and goes on with the rest. */
final class PuzzleGridScreen extends CoachUi {
    private static final int COLUMNS = 2, PAGE = 12;

    private final PatternMiner.Report report;
    private final Runnable chesscom, coach;
    private Motif filter;
    private int shown = PAGE;

    private PuzzleGridScreen(Activity activity, PatternMiner.Report report, Runnable chesscom, Runnable coach) {
        super(activity);
        this.report = report;
        this.chesscom = chesscom;
        this.coach = coach;
    }

    /** {@code chesscom} plays them on chess.com's own board, null without that; {@code coach} opens the report. */
    static void show(Activity activity, PatternMiner.Report report, Runnable chesscom, Runnable coach) {
        PuzzleGridScreen screen = new PuzzleGridScreen(activity, report, chesscom, coach);
        LinearLayout root = screen.page("Meine Fehler-Puzzles");
        screen.fill();
        screen.showFullScreen(root);
    }

    private void fill() {
        column.removeAllViews();
        Repetition repetition = CoachSettings.repetition();
        Set<String> done = CoachSettings.donePuzzles();
        long today = CoachSettings.today();
        List<Puzzle> all = repetition.today(report.puzzles, done, today, Integer.MAX_VALUE);
        List<Puzzle> open = new ArrayList<>();
        Map<Motif, Integer> kinds = new EnumMap<>(Motif.class);
        for (Puzzle puzzle : all) {
            Integer count = kinds.get(puzzle.motif);
            kinds.put(puzzle.motif, count == null ? 1 : count + 1);
            if (filter == null || filter == puzzle.motif) open.add(puzzle);
        }
        if (filter != null && open.isEmpty()) {
            // The last puzzle of this kind is solved.
            filter = null;
            open = all;
        }

        if (all.isEmpty()) {
            row(card(), "Für heute fertig", "Neue Puzzles kommen mit neuen Partien, falsch gelöste in ein paar Tagen.", null);
        } else {
            List<Puzzle> practice = open.subList(0, Math.min(open.size(), CoachSettings.puzzleCount()));
            addButton(button("Üben (" + practice.size() + ")", true, () -> practise(practice, 0)));
            if (kinds.size() > 1) chips(kinds, all.size());
            int due = repetition.dueCount(open, today);
            if (due > 0) {
                header("Heute wieder dran", due);
                grid(open.subList(0, due), true);
            }
            if (open.size() > due) {
                header("Neu aus deinen Partien", open.size() - due);
                List<Puzzle> fresh = open.subList(due, open.size());
                grid(fresh.subList(0, Math.min(shown, fresh.size())), false);
                if (fresh.size() > shown) {
                    addButton(button("Mehr anzeigen", false, () -> {
                        shown += PAGE;
                        fill();
                    }));
                }
            }
        }

        header("Mehr");
        LinearLayout more = card();
        if (chesscom != null && !all.isEmpty()) {
            row(more, "Auf Chess.coms Brett spielen", "Dort zählt nur der eine beste Zug.", () -> {
                dismiss();
                chesscom.run();
            });
            divider(more);
        }
        row(more, "Coach öffnen", "Bericht, Fehlermuster und Analyse", () -> {
            dismiss();
            coach.run();
        });
    }

    private void chips(Map<Motif, Integer> kinds, int total) {
        HorizontalScrollView scroll = new HorizontalScrollView(getContext());
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(getContext());
        row.setPadding(dp(12), dp(4), dp(12), dp(4));
        row.addView(chip("Alle " + total, filter == null, null));
        for (Map.Entry<Motif, Integer> kind : kinds.entrySet()) {
            row.addView(chip(kind.getKey().label + " " + kind.getValue(), filter == kind.getKey(), kind.getKey()));
        }
        scroll.addView(row);
        column.addView(scroll, wide());
    }

    private View chip(String label, boolean chosen, Motif motif) {
        TextView view = text(label, 14, chosen ? onAccent() : TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(dp(14), dp(9), dp(14), dp(9));
        view.setBackground(ripple(chosen ? accent : card, 18));
        view.setOnClickListener(v -> {
            filter = motif;
            shown = PAGE;
            fill();
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(4), 0, dp(4), 0);
        view.setLayoutParams(params);
        return view;
    }

    private void grid(List<Puzzle> puzzles, boolean due) {
        for (int i = 0; i < puzzles.size(); i += COLUMNS) {
            LinearLayout row = new LinearLayout(getContext());
            for (int k = i; k < i + COLUMNS; k++) {
                View cell = k < puzzles.size() ? cell(puzzles, k, due) : new View(getContext());
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                    k < puzzles.size() ? ViewGroup.LayoutParams.WRAP_CONTENT : 1, 1f);
                params.setMargins(dp(4), dp(4), dp(4), dp(4));
                row.addView(cell, params);
            }
            LinearLayout.LayoutParams params = wide();
            params.setMargins(dp(8), 0, dp(8), 0);
            column.addView(row, params);
        }
    }

    private View cell(List<Puzzle> puzzles, int index, boolean due) {
        Puzzle puzzle = puzzles.get(index);
        LinearLayout cell = new LinearLayout(getContext());
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(8), dp(8), dp(8), dp(10));
        cell.setBackground(ripple(card, 10));
        BoardView board = new BoardView(getContext());
        board.show(puzzle.fen, puzzle.whiteToMove, null);
        board.small();
        cell.addView(board, wide());
        TextView kind = text(puzzle.motif.label, 14, TEXT);
        kind.setTypeface(Typeface.DEFAULT_BOLD);
        kind.setSingleLine(true);
        kind.setEllipsize(android.text.TextUtils.TruncateAt.END);
        kind.setPadding(0, dp(8), 0, 0);
        cell.addView(kind, wide());
        TextView detail = text(due ? "Wiederholung" : puzzle.opponent == null ? puzzle.whiteToMove ? "Weiß am Zug"
            : "Schwarz am Zug" : "gegen " + puzzle.opponent, 12.5f, due ? judgmentColor("mistake") : SOFT);
        detail.setSingleLine(true);
        detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cell.addView(detail, wide());
        cell.setContentDescription(puzzle.motif.label + ", " + detail.getText());
        // Drawn and tapped as one thing, not as a board to play on.
        board.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.setOnClickListener(v -> practise(puzzles, index));
        return cell;
    }

    /** From the tapped puzzle to the end, then the ones before it. */
    private void practise(List<Puzzle> puzzles, int from) {
        List<Puzzle> order = new ArrayList<>(puzzles.subList(from, puzzles.size()));
        order.addAll(puzzles.subList(0, from));
        PuzzleScreen.show(activity, order, this::fill);
    }
}
