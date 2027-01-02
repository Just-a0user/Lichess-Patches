package app.noam.extension.chesscom.patternmemory;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.noam.extension.chesscom.Features;
import app.noam.extension.chesscom.Utils;
import app.noam.extension.chesscom.gamereview.GameReview;
import app.noam.extension.chesscom.lichesspuzzle.San;
import app.noam.extension.chesscom.stockfish.Engine;

/** A finished game you should have won, played on against Stockfish from the last position you were winning in. */
final class PlayOnScreen extends CoachUi {
    private static final int GOOD = 0xFF81B64C, BAD = 0xFFFA6A5E;
    private static final int DEPTH = 10;
    private static final String[] RIVALS = {"Sehr leicht", "Leicht", "Mittel", "Voll"};

    private WonGames.Chance chance;
    private final Handler handler = new Handler(Looper.getMainLooper());
    /** The engine is only touched on this thread. */
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile Engine engine;
    private BoardView board;
    private final java.util.Random random = new java.util.Random();
    private TextView verdict, explanation, back, hint, rival;
    /** Every position since the start, the current one last, and the moves between them. */
    private final List<String> fens = new ArrayList<>(), moves = new ArrayList<>();
    /** Answers of the engine to an older position are dropped. */
    private int turn;
    private volatile boolean closed;

    private PlayOnScreen(Activity activity, WonGames.Chance chance) {
        super(activity);
        this.chance = chance;
    }

    static void show(Activity activity, WonGames.Chance chance) {
        if (!Features.stockfishPatched()) {
            Utils.toast("Dafür brauchst du den Patch \"Stockfish analysis\".");
            return;
        }
        if (GameReview.isLiveMatch(activity)) {
            Utils.toast("Erst nach deiner Partie.");
            return;
        }
        new PlayOnScreen(activity, chance).build();
    }

    private void build() {
        Endgames endgame = chance.endgame;
        LinearLayout root = page(endgame != null ? endgame.label : chance.again ? "Ab dem Fehler" : "Gewinn die Partie");
        line(16, TEXT, false).setText(endgame != null ? endgame.method : chance.again ? "Gegen " + chance.opponent() + ", Zug "
            + chance.moveNumber + ". Hier ist dir der Fehler passiert. Du bist " + (chance.white ? "Weiß" : "Schwarz") + ", spiel ab hier neu." : "Gegen " + chance.opponent() + " standest du hier auf Gewinn (" + chance.advantage()
            + "). Du bist " + (chance.white ? "Weiß" : "Schwarz") + " und am Zug.");
        board = addBoard();
        verdict = line(18, TEXT, true);
        explanation = line(16, TEXT, false);
        LinearLayout tools = tools();
        back = tool(tools, "Zug zurück", this::takeBack);
        hint = tool(tools, "Tipp", this::hint);
        tool(tools, "Drehen", board::flip);
        // An endgame is only learnt against the best defence.
        if (endgame == null) addButton(rival = button("", false, this::pickRival));
        addButton(button("Neu starten", false, this::start));
        if (endgame != null) {
            addButton(button("Neue Stellung", true, () -> {
                String old = chance.fen;
                for (int i = 0; i < 20 && old.equals(chance.fen); i++) chance = endgame.chance(random);
                start();
            }));
        }
        note(endgame != null ? "Stockfish verteidigt auf deinem Handy mit voller Stärke." : "Stockfish spielt auf deinem Handy. Sehr leicht macht selbst Fehler, Leicht ist etwa 1300, Mittel etwa 1700, Voll ist volle Stärke.");
        start();
        showFullScreen(root);
    }

    private void start() {
        fens.clear();
        moves.clear();
        fens.add(chance.fen);
        verdict.setTextColor(TEXT);
        verdict.setText("Du bist am Zug");
        if (chance.endgame != null) {
            explanation.setText("");
            ask();
            return;
        }
        String then = Texts.move(chance.fen, chance.played.uci);
        explanation.setText(chance.played.isMistake() ? "In der Partie hast du hier " + then + " gespielt. Such etwas Besseres." : "");
        label();
        ask();
    }

    private void label() {
        rival.setText("Gegner: " + RIVALS[CoachSettings.rivalIndex()]);
    }

    private void pickRival() {
        CoachDialog dialog = CoachDialog.of(activity, "Wie stark ist dein Gegner?");
        if (dialog == null) return;
        String[] details = {"Macht selbst Fehler", "Etwa 1300", "Etwa 1700", "Volle Stärke"};
        for (int i = 0; i < RIVALS.length; i++) {
            int index = i;
            dialog.choice("swords", RIVALS[i], details[i], i == CoachSettings.rivalIndex() ? "Jetzt" : null, () -> {
                CoachSettings.setRivalIndex(index);
                label();
            });
        }
        dialog.open();
    }

    private String fen() {
        return fens.get(fens.size() - 1);
    }

    private boolean yours() {
        return fen().contains(" w ") == chance.white;
    }

    private void ask() {
        turn++;
        board.show(fen(), chance.white, uci -> promote(board, uci, this::moved));
        String last = moves.isEmpty() ? chance.before : moves.get(moves.size() - 1);
        if (last != null) board.lastMove(last);
        back.setAlpha(moves.isEmpty() ? 0.4f : 1f);
    }

    private void moved(String uci) {
        explanation.setText("");
        push(uci, this::reply);
    }

    private void push(String uci, Runnable then) {
        String next = Repertoire.after(fen(), uci);
        if (next == null) return;
        int mine = ++turn;
        board.play(uci, () -> {
            if (mine != turn) return;
            moves.add(uci);
            fens.add(next);
            back.setAlpha(1f);
            if (!over()) then.run();
        });
    }

    private void reply() {
        int mine = turn;
        String now = fen();
        verdict.setTextColor(TEXT);
        verdict.setText("Stockfish überlegt …");
        int strength = chance.endgame != null ? 0 : CoachSettings.RIVALS[CoachSettings.rivalIndex()];
        search(now, strength, result -> {
            if (mine != turn) return;
            push(result, () -> {
                verdict.setText("Du bist am Zug");
                ask();
                look();
            });
        });
    }

    /** After some moves from a mistake on: how it stands now, against how it stood in the game. */
    private void look() {
        if (!chance.again || moves.size() != 2 * Replays.LOOK_AFTER) return;
        int mine = turn;
        analyse(fen(), 0, result -> {
            if (mine != turn || !result.valid()) return;
            float now = chance.white ? result.score : -result.score;
            explanation.setText(Replays.verdict(now, chance.white ? chance.played.scoreAfter : -chance.played.scoreAfter));
        });
    }

    /** The move to play in the position. */
    private void search(String fen, int strength, java.util.function.Consumer<String> then) {
        analyse(fen, strength, result -> then.accept(result.moves.get(strength >= 0 ? 0
            : WeakPlay.pick(result.lineScores, result.moves.size(), fen.contains(" w "), random))));
    }

    /** {@code strength}: a rating, 0 for all it can, -1 for several lines to choose a weak move from. */
    private void analyse(String fen, int strength, java.util.function.Consumer<Engine.Result> then) {
        worker.execute(() -> {
            Engine.Result result = null;
            try {
                if (engine == null || !engine.ready()) {
                    engine = new Engine(1, 32);
                    if (!engine.start(activity.getApplicationContext())) engine = null;
                }
                if (engine != null && !closed) {
                    engine.setStrength(Math.max(0, strength));
                    result = strength < 0 ? engine.analyse(fen, WeakPlay.DEPTH, WeakPlay.LINES, null) : engine.analyse(fen, DEPTH, 1, null);
                }
            } catch (RuntimeException e) {
                Utils.logError("Stockfish could not play on", e);
            }
            Engine.Result found = result;
            handler.post(() -> {
                if (closed) return;
                if (found == null || found.moves.isEmpty()) {
                    verdict.setTextColor(BAD);
                    verdict.setText("Stockfish antwortet nicht. Tipp auf Zurück und versuch es noch mal.");
                } else {
                    then.accept(found);
                }
            });
        });
    }

    private void hint() {
        if (!yours() || San.legal(fen()).isEmpty()) return;
        int mine = turn;
        search(fen(), 0, result -> {
            if (mine != turn) return;
            ask();
            String best = result;
            board.arrow(best, BoardView.GREEN);
            String idea = Strategy.idea(fen(), best);
            explanation.setText("Gut ist " + Texts.move(fen(), best) + "." + (idea.isEmpty() ? "" : " Der Zug " + idea + "."));
        });
    }

    /** Back to your last decision, also while Stockfish is thinking or after the end. */
    private void takeBack() {
        if (moves.isEmpty()) return;
        do {
            moves.remove(moves.size() - 1);
            fens.remove(fens.size() - 1);
        } while (!moves.isEmpty() && !yours());
        verdict.setTextColor(TEXT);
        verdict.setText("Du bist am Zug");
        explanation.setText("");
        ask();
    }

    private boolean over() {
        String now = fen();
        String end = null;
        boolean won = false;
        if (San.checkmate(now)) {
            won = !yours();
            end = won ? "Matt! Du hast gewonnen." : "Matt. Diesmal hat Stockfish gewonnen.";
        } else if (San.legal(now).isEmpty()) {
            end = "Patt, also Remis. Lass dem König immer ein Feld oder gib Schach.";
        } else if (San.insufficientMaterial(now)) {
            end = "Remis: Es ist zu wenig Material für ein Matt da.";
        } else if (Integer.parseInt(now.split(" ")[4]) >= 100) {
            end = "Remis: 50 Züge ohne Bauernzug und ohne Schlagen.";
        } else if (repeated(now)) {
            end = "Remis: Die Stellung stand zum dritten Mal auf dem Brett.";
        }
        if (end == null) return false;
        if (!chance.again) Practice.practised(chance.endgame != null ? LearnPlan.Stage.END : LearnPlan.Stage.WIN, DayPlan.GOALS[DayPlan.THEME]);
        turn++;
        board.show(now, chance.white, null);
        board.lastMove(moves.get(moves.size() - 1));
        back.setAlpha(1f);
        verdict.setTextColor(won ? GOOD : BAD);
        verdict.setText(end);
        explanation.setText(won ? "Genau so bringst du es auch in der Partie nach Hause."
            : "Mit Zurück gehst du zu deinem letzten Zug, mit Von vorn fängst du neu an.");
        return true;
    }

    private boolean repeated(String now) {
        String key = position(now);
        int count = 0;
        for (String fen : fens) if (position(fen).equals(key)) count++;
        return count >= 3;
    }

    private static String position(String fen) {
        String[] fields = fen.split(" ");
        return fields[0] + fields[1] + fields[2];
    }

    @Override
    protected void onDismissed() {
        if (closed) return;
        closed = true;
        handler.removeCallbacksAndMessages(null);
        Engine running = engine;
        if (running != null) running.stopSearch();
        worker.execute(() -> {
            if (engine != null) engine.quit();
        });
        worker.shutdown();
    }
}
