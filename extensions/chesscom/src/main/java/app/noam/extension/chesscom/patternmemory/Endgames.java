package app.noam.extension.chesscom.patternmemory;

import java.util.Random;

import app.noam.extension.chesscom.gamereview.BoardUtil;
import app.noam.extension.chesscom.lichesspuzzle.San;

/** The endgames everyone has to be able to win, always with you as White and to move. Plain Java. */
enum Endgames {
    TWO_ROOKS("Matt mit zwei Türmen", "Ein Turm sperrt eine Reihe, der andere gibt auf der nächsten Schach. So geht es Reihe für Reihe "
        + "an den Rand. Kommt der König zu nah, zieh den Turm weit auf die andere Seite.", "RR"),
    QUEEN("Matt mit der Dame", "Mach den Platz des Königs mit der Dame immer kleiner. Steht er am Rand, hol deinen König dazu. "
        + "Lass ihm immer ein Feld, sonst ist es patt.", "Q"),
    ROOK("Matt mit dem Turm", "Der Turm sperrt den König ein, dein König hilft mit. Stehen sich die Könige direkt gegenüber, gibst "
        + "du mit dem Turm Schach und drängst ihn eine Reihe zurück.", "R"),
    PAWN("Bauer und König", "Dein König geht vor den Bauern und macht ihm den Weg frei. Der Bauer zieht erst, wenn der König Platz hat.",
        "8/4k3/8/3K4/8/3P4/8/8 w - - 0 1", "4k3/8/4K3/4P3/8/8/8/8 w - - 0 1", "8/8/4k3/8/4K3/8/4P3/8 w - - 0 1",
        "2k5/8/2K5/8/2P5/8/8/8 w - - 0 1"),
    PAWNS("Zwei Bauern gegen einen", "Mach aus deiner Mehrheit einen Freibauern. Er lockt den König weg, und dein König holt sich den Rest.",
        "8/5p1k/8/8/8/8/PP3K2/8 w - - 0 1", "8/8/1p1k4/8/1P1K4/8/5P2/8 w - - 0 1", "8/6p1/4k3/8/4K3/8/P5P1/8 w - - 0 1");

    final String label, method;
    /** The pieces to place at random, or the positions to choose from. */
    private final String[] setups;

    Endgames(String label, String method, String... setups) {
        this.label = label;
        this.method = method;
        this.setups = setups;
    }

    String position(Random random) {
        if (setups[0].length() > 2) return setups[random.nextInt(setups.length)];
        while (true) {
            char[] board = new char[64];
            java.util.Arrays.fill(board, '.');
            // The other king starts in the middle, or there would be little left to do.
            int king = (2 + random.nextInt(4)) * 8 + 2 + random.nextInt(4);
            board[king] = 'k';
            boolean fits = true;
            for (char piece : ("K" + setups[0]).toCharArray()) {
                int square = random.nextInt(64);
                // Two squares away, so neither the kings touch nor a piece is lost at once.
                boolean near = Math.max(Math.abs(square / 8 - king / 8), Math.abs(square % 8 - king % 8)) < 2;
                fits &= board[square] == '.' && !near;
                if (fits) board[square] = piece;
            }
            if (!fits || BoardUtil.attacked(board, king, true)) continue;
            String fen = BoardUtil.placement(board) + " w - - 0 1";
            if (!San.legal(fen).isEmpty()) return fen;
        }
    }

    WonGames.Chance chance(Random random) {
        WonGames.Chance chance = new WonGames.Chance();
        chance.white = true;
        chance.fen = position(random);
        chance.endgame = this;
        return chance;
    }
}
